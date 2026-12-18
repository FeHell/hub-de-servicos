package br.com.hubdeservicos.service.app;

import br.com.hubdeservicos.dto.app.JornadaTrabalhoDTO;
import br.com.hubdeservicos.entity.app.OportunidadeJornadaEntity;
import br.com.hubdeservicos.entity.app.OportunidadeTrabalhoEntity;
import br.com.hubdeservicos.entity.app.OportunidadeVagaEntity;
import br.com.hubdeservicos.entity.app.ServicoContratadoEntity;
import br.com.hubdeservicos.entity.app.SituacaoPagamentoServico;
import br.com.hubdeservicos.entity.app.TipoServicoContratado;
import br.com.hubdeservicos.entity.app.PagamentoAnuncioEntity;
import br.com.hubdeservicos.entity.app.PagamentoAnuncioPixEntity;
import br.com.hubdeservicos.entity.usuario.UsuarioEntity;
import br.com.hubdeservicos.repository.app.OportunidadeJornadaRepository;
import br.com.hubdeservicos.repository.app.OportunidadeTrabalhoRepository;
import br.com.hubdeservicos.repository.app.OportunidadeVagaRepository;
import br.com.hubdeservicos.repository.app.ServicoContratadoRepository;
import br.com.hubdeservicos.repository.usuario.UsuarioRepository;
import com.fasterxml.jackson.databind.JsonNode;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class ContratacaoOportunidadeService {
    private static final Logger LOG = LoggerFactory.getLogger(ContratacaoOportunidadeService.class);

    private final UsuarioRepository usuarios;
    private final OportunidadeTrabalhoRepository oportunidades;
    private final OportunidadeVagaRepository vagas;
    private final OportunidadeJornadaRepository jornadas;
    private final ServicoContratadoRepository servicos;

    public ContratacaoOportunidadeService(UsuarioRepository usuarios,
            OportunidadeTrabalhoRepository oportunidades, OportunidadeVagaRepository vagas,
            OportunidadeJornadaRepository jornadas, ServicoContratadoRepository servicos) {
        this.usuarios = usuarios;
        this.oportunidades = oportunidades;
        this.vagas = vagas;
        this.jornadas = jornadas;
        this.servicos = servicos;
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void confirmarCartao(PagamentoAnuncioEntity pagamento, Instant agora) {
        if (jaContratado(pagamento.getId(), false)) {
            atualizarSituacaoServicos(pagamento.getId(), false, SituacaoPagamentoServico.PAGO, agora);
            return;
        }
        contratar(pagamento.getId(), false, pagamento.getIdUsuario(), pagamento.getIdAplicacao(),
                pagamento.getValorCentavos(), pagamento.getDadosAnuncio(), SituacaoPagamentoServico.PAGO, agora);
    }

    /**
     * Materializa a oportunidade já na geração do QR Code PIX, com os serviços
     * ainda {@code PENDENTE}. A confirmação posterior do pagamento apenas
     * promove esses serviços para {@code PAGO} (webhook/consulta no provedor).
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public void registrarPix(PagamentoAnuncioPixEntity pagamento, Instant agora) {
        contratar(pagamento.getId(), true, pagamento.getIdUsuario(), pagamento.getIdAplicacao(),
                pagamento.getValorCentavos(), pagamento.getDadosAnuncio(), SituacaoPagamentoServico.PENDENTE, agora);
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void confirmarPix(PagamentoAnuncioPixEntity pagamento, Instant agora) {
        if (jaContratado(pagamento.getId(), true)) {
            atualizarSituacaoServicos(pagamento.getId(), true, SituacaoPagamentoServico.PAGO, agora);
            return;
        }
        contratar(pagamento.getId(), true, pagamento.getIdUsuario(), pagamento.getIdAplicacao(),
                pagamento.getValorCentavos(), pagamento.getDadosAnuncio(), SituacaoPagamentoServico.PAGO, agora);
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void estornarCartao(PagamentoAnuncioEntity pagamento, Instant agora) {
        if (!jaContratado(pagamento.getId(), false)) {
            LOG.warn("Estorno de cartão sem serviços contratados localizáveis. pagamento={}", pagamento.getId());
            return;
        }
        atualizarSituacaoServicos(pagamento.getId(), false, SituacaoPagamentoServico.ESTORNADO, agora);
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void estornarPix(PagamentoAnuncioPixEntity pagamento, Instant agora) {
        if (!jaContratado(pagamento.getId(), true)) {
            LOG.warn("Estorno PIX sem serviços contratados localizáveis. pagamento={} pix=true", pagamento.getId());
            return;
        }
        atualizarSituacaoServicos(pagamento.getId(), true, SituacaoPagamentoServico.ESTORNADO, agora);
    }

    private void atualizarSituacaoServicos(UUID idPagamento, boolean pix,
            SituacaoPagamentoServico novaSituacao, Instant agora) {
        List<ServicoContratadoEntity> contratados = pix
                ? servicos.findByIdPagamentoAnuncioPixOrderByTipoServicoAscSequenciaAsc(idPagamento)
                : servicos.findByIdPagamentoAnuncioOrderByTipoServicoAscSequenciaAsc(idPagamento);
        boolean mudou = false;
        for (ServicoContratadoEntity servico : contratados) {
            if (servico.getSituacaoPagamento() != novaSituacao) {
                servico.atualizarSituacaoPagamento(novaSituacao, agora);
                mudou = true;
            }
        }
        if (mudou) {
            servicos.saveAllAndFlush(contratados);
            LOG.info("Situação dos serviços contratados atualizada. pagamento={} pix={} situacao={} quantidade={}",
                    idPagamento, pix, novaSituacao, contratados.size());
        }
    }

    static void validarMunicipioPush(boolean push, UsuarioEntity empresa) {
        if (push && empresa.getMunicipioAtual() == null) {
            throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_ENTITY,
                    "Selecione o município na Home antes de contratar a divulgação por push.");
        }
    }

    private void contratar(UUID idPagamento, boolean pix, UUID idUsuario, UUID idAplicacao,
            long valorPagoCentavos, JsonNode snapshot, SituacaoPagamentoServico situacaoInicial, Instant agora) {
        if (jaContratado(idPagamento, pix)) {
            LOG.info("Confirmação de pagamento repetida ignorada na contratação. pagamento={} pix={}",
                    idPagamento, pix);
            return;
        }
        UsuarioEntity empresa = usuarios.bloquearPorId(idUsuario).orElseThrow(() ->
                new ResponseStatusException(HttpStatus.NOT_FOUND, "Empresa não encontrada."));
        if (jaContratado(idPagamento, pix)) {
            LOG.info("Confirmação de pagamento repetida ignorada após bloqueio da empresa. pagamento={} pix={}",
                    idPagamento, pix);
            return;
        }
        if (snapshot == null || snapshot.isNull()) {
            throw new IllegalStateException("Pagamento confirmado sem snapshot do anúncio.");
        }
        JsonNode jornadasSnapshot = snapshot.get("jornadas");
        if (jornadasSnapshot == null || jornadasSnapshot.isNull()) {
            LOG.warn("Pagamento legado sem jornadas no snapshot; contratação não materializada. pagamento={} usuario={}",
                    idPagamento, idUsuario);
            return;
        }
        if (!jornadasSnapshot.isArray() || jornadasSnapshot.isEmpty()) {
            throw new IllegalStateException("Snapshot do pagamento com jornadas inválidas.");
        }

        List<String> vagasSelecionadas = textos(snapshot, "vagas");
        List<String> vagasPersonalizadas = textos(snapshot, "vagasPersonalizadas");
        List<JornadaTrabalhoDTO> jornadasContratadas = JornadaTrabalhoValidador.deJson(jornadasSnapshot);
        if (jornadasContratadas.isEmpty()) {
            throw new IllegalStateException("Snapshot do pagamento sem jornadas.");
        }

        BigDecimal latitude = null;
        BigDecimal longitude = null;
        String rotuloLocalizacao = null;
        if (empresa.getLocalizacaoVagaRotulo() != null && empresa.getLocalizacaoVagaLatitude() != null
                && empresa.getLocalizacaoVagaLongitude() != null) {
            latitude = empresa.getLocalizacaoVagaLatitude();
            longitude = empresa.getLocalizacaoVagaLongitude();
            rotuloLocalizacao = empresa.getLocalizacaoVagaRotulo();
        }

        UUID idOportunidade = UUID.randomUUID();
        Integer municipio = empresa.getMunicipioAtual() == null ? null : empresa.getMunicipioAtual().getCodigoIbge();
        oportunidades.saveAndFlush(new OportunidadeTrabalhoEntity(idOportunidade, idUsuario, idAplicacao,
                municipio, latitude, longitude, rotuloLocalizacao, agora));

        List<OportunidadeVagaEntity> vagasEntidades = montarVagas(idOportunidade,
                vagasSelecionadas, vagasPersonalizadas);
        if (!vagasEntidades.isEmpty()) {
            vagas.saveAllAndFlush(vagasEntidades);
        }

        List<OportunidadeJornadaEntity> jornadasEntidades = montarJornadas(idOportunidade,
                jornadasContratadas, agora);
        jornadas.saveAllAndFlush(jornadasEntidades);

        List<ServicoContratadoEntity> servicosEntidades = montarServicos(idOportunidade, idUsuario,
                idPagamento, pix, snapshot, situacaoInicial, agora);
        long totalServicos = 0;
        for (ServicoContratadoEntity servico : servicosEntidades) {
            totalServicos = Math.addExact(totalServicos, servico.getValorCentavos());
        }
        if (servicosEntidades.isEmpty() || totalServicos != valorPagoCentavos) {
            throw new IllegalStateException("A soma dos serviços contratados não corresponde ao valor pago.");
        }
        servicos.saveAllAndFlush(servicosEntidades);

        LOG.info("Contratação materializada. oportunidade={} pagamento={} pix={} usuario={} aplicacao={} vagas={} jornadas={} servicos={} situacaoPagamento={}",
                idOportunidade, idPagamento, pix, idUsuario, idAplicacao, vagasEntidades.size(),
                jornadasEntidades.size(), servicosEntidades.size(), situacaoInicial);
    }

    private boolean jaContratado(UUID idPagamento, boolean pix) {
        return pix ? servicos.existsByIdPagamentoAnuncioPix(idPagamento)
                : servicos.existsByIdPagamentoAnuncio(idPagamento);
    }

    private static List<OportunidadeVagaEntity> montarVagas(UUID idOportunidade,
            List<String> selecionadas, List<String> personalizadas) {
        List<OportunidadeVagaEntity> entidades = new ArrayList<>();
        Set<String> rotulos = new HashSet<>();
        short ordem = 0;
        for (String rotulo : selecionadas) {
            adicionarVaga(idOportunidade, rotulo, false, ordem++, rotulos, entidades);
        }
        for (String rotulo : personalizadas) {
            adicionarVaga(idOportunidade, rotulo, true, ordem++, rotulos, entidades);
        }
        return entidades;
    }

    private static void adicionarVaga(UUID idOportunidade, String rotulo, boolean personalizada, short ordem,
            Set<String> rotulos, List<OportunidadeVagaEntity> entidades) {
        String normalizado = normalizar(rotulo);
        if (normalizado.isEmpty() || !rotulos.add(normalizado.toLowerCase(Locale.ROOT))) {
            throw new IllegalStateException("Snapshot do pagamento com vagas vazias ou duplicadas.");
        }
        entidades.add(new OportunidadeVagaEntity(UUID.randomUUID(), idOportunidade, normalizado,
                personalizada, ordem));
    }

    private static List<OportunidadeJornadaEntity> montarJornadas(UUID idOportunidade,
            List<JornadaTrabalhoDTO> jornadasContratadas, Instant agora) {
        List<OportunidadeJornadaEntity> entidades = new ArrayList<>();
        Set<String> chaves = new HashSet<>();
        for (JornadaTrabalhoDTO jornada : jornadasContratadas) {
            String chave = JornadaTrabalhoValidador.chaveCanonica(jornada);
            if (!chaves.add(chave)) {
                throw new IllegalStateException("Snapshot do pagamento com jornadas duplicadas.");
            }
            entidades.add(new OportunidadeJornadaEntity(UUID.randomUUID(), idOportunidade,
                    jornada.modalidade(), jornada.dataInicio(), jornada.dataFim(), jornada.horaInicio(),
                    jornada.horaFim(), chave, agora));
        }
        return entidades;
    }

    private static List<ServicoContratadoEntity> montarServicos(UUID idOportunidade, UUID idUsuario,
            UUID idPagamento, boolean pix, JsonNode snapshot, SituacaoPagamentoServico situacaoInicial,
            Instant agora) {
        List<ServicoContratadoEntity> entidades = new ArrayList<>();
        if (snapshot.path("push").asBoolean(false)) {
            long valorPush = obrigatorioLong(snapshot, "precoPushPorDataCentavos");
            List<LocalDateTime> datas = datasPush(snapshot);
            if (datas.isEmpty()) {
                throw new IllegalStateException("Snapshot do pagamento com push sem datas.");
            }
            for (int indice = 0; indice < datas.size(); indice++) {
                Instant inicio = datas.get(indice).atZone(JornadaTrabalhoValidador.ZONA_PLATAFORMA).toInstant();
                entidades.add(new ServicoContratadoEntity(UUID.randomUUID(), idOportunidade, idUsuario,
                        TipoServicoContratado.PUSH, (short) (indice + 1),
                        pix ? null : idPagamento, pix ? idPagamento : null, valorPush, situacaoInicial,
                        inicio, null, agora));
            }
        }
        if (snapshot.path("banner").asBoolean(false)) {
            long valorBanner = obrigatorioLong(snapshot, "precoBannerPorPeriodoCentavos");
            int periodos = obrigatorioInt(snapshot, "periodosBanner");
            int horasPorPeriodo = obrigatorioInt(snapshot, "horasPorPeriodoBanner");
            String textoInicio = textoObrigatorio(snapshot, "inicioBanner");
            LocalDateTime inicioBanner = LocalDateTime.parse(textoInicio);
            if (periodos < 1 || horasPorPeriodo < 1 || periodos > Short.MAX_VALUE) {
                throw new IllegalStateException("Snapshot do pagamento com banner inválido.");
            }
            for (int periodo = 1; periodo <= periodos; periodo++) {
                LocalDateTime inicioLocal = inicioBanner.plusHours((long) (periodo - 1) * horasPorPeriodo);
                LocalDateTime fimLocal = inicioLocal.plusHours(horasPorPeriodo);
                Instant inicio = inicioLocal.atZone(JornadaTrabalhoValidador.ZONA_PLATAFORMA).toInstant();
                Instant fim = fimLocal.atZone(JornadaTrabalhoValidador.ZONA_PLATAFORMA).toInstant();
                entidades.add(new ServicoContratadoEntity(UUID.randomUUID(), idOportunidade, idUsuario,
                        TipoServicoContratado.BANNER, (short) periodo,
                        pix ? null : idPagamento, pix ? idPagamento : null, valorBanner, situacaoInicial,
                        inicio, fim, agora));
            }
        }
        return entidades;
    }

    private static List<String> textos(JsonNode snapshot, String campo) {
        JsonNode no = snapshot.get(campo);
        if (no == null || !no.isArray()) {
            throw new IllegalStateException("Snapshot do pagamento sem a lista " + campo + ".");
        }
        List<String> valores = new ArrayList<>();
        for (JsonNode item : no) {
            if (!item.isTextual()) {
                throw new IllegalStateException("Snapshot do pagamento com item inválido em " + campo + ".");
            }
            valores.add(item.asText());
        }
        return valores;
    }

    private static List<LocalDateTime> datasPush(JsonNode snapshot) {
        List<LocalDateTime> datas = new ArrayList<>();
        for (String texto : textos(snapshot, "datasPush")) {
            datas.add(LocalDateTime.parse(texto));
        }
        datas.sort(LocalDateTime::compareTo);
        return datas;
    }

    private static String textoObrigatorio(JsonNode snapshot, String campo) {
        JsonNode valor = snapshot.get(campo);
        if (valor == null || !valor.isTextual() || valor.asText().isBlank()) {
            throw new IllegalStateException("Snapshot do pagamento sem o campo " + campo + ".");
        }
        return valor.asText();
    }

    private static long obrigatorioLong(JsonNode snapshot, String campo) {
        JsonNode valor = snapshot.get(campo);
        if (valor == null || !valor.canConvertToLong() || valor.asLong() <= 0) {
            throw new IllegalStateException("Snapshot do pagamento com valor inválido em " + campo + ".");
        }
        return valor.asLong();
    }

    private static int obrigatorioInt(JsonNode snapshot, String campo) {
        JsonNode valor = snapshot.get(campo);
        if (valor == null || !valor.canConvertToInt() || valor.asInt() <= 0) {
            throw new IllegalStateException("Snapshot do pagamento com valor inválido em " + campo + ".");
        }
        return valor.asInt();
    }

    private static String normalizar(String valor) {
        return valor == null ? "" : valor.strip().replaceAll("\\s+", " ");
    }
}
