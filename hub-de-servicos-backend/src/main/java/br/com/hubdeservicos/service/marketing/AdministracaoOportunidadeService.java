package br.com.hubdeservicos.service.marketing;

import br.com.hubdeservicos.dto.administracao.ContratosAdministrativos.PaginaBean;
import br.com.hubdeservicos.dto.marketing.OportunidadeAdminDTO.AplicacaoBean;
import br.com.hubdeservicos.dto.marketing.OportunidadeAdminDTO.CartaoBean;
import br.com.hubdeservicos.dto.marketing.OportunidadeAdminDTO.EmpresaDetalheBean;
import br.com.hubdeservicos.dto.marketing.OportunidadeAdminDTO.EmpresaResumoBean;
import br.com.hubdeservicos.dto.marketing.OportunidadeAdminDTO.JornadaBean;
import br.com.hubdeservicos.dto.marketing.OportunidadeAdminDTO.LocalizacaoBean;
import br.com.hubdeservicos.dto.marketing.OportunidadeAdminDTO.OportunidadeDetalheBean;
import br.com.hubdeservicos.dto.marketing.OportunidadeAdminDTO.OportunidadeListaBean;
import br.com.hubdeservicos.dto.marketing.OportunidadeAdminDTO.PagamentoBean;
import br.com.hubdeservicos.dto.marketing.OportunidadeAdminDTO.PixBean;
import br.com.hubdeservicos.dto.marketing.OportunidadeAdminDTO.ServicoBean;
import br.com.hubdeservicos.dto.marketing.OportunidadeAdminDTO.SituacaoExecucaoAgregada;
import br.com.hubdeservicos.dto.marketing.OportunidadeAdminDTO.VagaBean;
import br.com.hubdeservicos.entity.app.ModalidadeJornada;
import br.com.hubdeservicos.entity.app.OportunidadeJornadaEntity;
import br.com.hubdeservicos.entity.app.OportunidadeTrabalhoEntity;
import br.com.hubdeservicos.entity.app.OportunidadeVagaEntity;
import br.com.hubdeservicos.entity.app.ServicoContratadoEntity;
import br.com.hubdeservicos.entity.app.SituacaoExecucaoServico;
import br.com.hubdeservicos.entity.app.TipoServicoContratado;
import br.com.hubdeservicos.entity.usuario.UsuarioEntity;
import br.com.hubdeservicos.repository.aplicacao.AplicacaoRepository;
import br.com.hubdeservicos.repository.app.OportunidadeJornadaRepository;
import br.com.hubdeservicos.repository.app.OportunidadeTrabalhoRepository;
import br.com.hubdeservicos.repository.app.OportunidadeVagaRepository;
import br.com.hubdeservicos.repository.app.PagamentoAnuncioPixRepository;
import br.com.hubdeservicos.repository.app.PagamentoAnuncioRepository;
import br.com.hubdeservicos.repository.app.ServicoContratadoRepository;
import br.com.hubdeservicos.repository.app.ServicoContratadoRepository.ResumoServico;
import br.com.hubdeservicos.repository.usuario.UsuarioRepository;
import br.com.hubdeservicos.service.app.ClientePedidosPagarme;
import br.com.hubdeservicos.service.app.JornadaTrabalhoValidador;
import br.com.hubdeservicos.service.app.PagamentoAnuncioPersistencia;
import br.com.hubdeservicos.service.app.PagamentoAnuncioPixPersistencia;
import br.com.hubdeservicos.service.configuracao.AmbienteServicosService;
import br.com.hubdeservicos.service.credenciamento.AutenticacaoPagarme;
import br.com.hubdeservicos.service.credenciamento.AutenticacaoPagarme.ContaVO;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
@PreAuthorize("@acessoAdministrativo.plataforma(authentication)")
public class AdministracaoOportunidadeService {
    private static final Logger LOG = LoggerFactory.getLogger(AdministracaoOportunidadeService.class);

    private final OportunidadeTrabalhoRepository oportunidades;
    private final OportunidadeVagaRepository vagas;
    private final OportunidadeJornadaRepository jornadas;
    private final ServicoContratadoRepository servicos;
    private final PagamentoAnuncioRepository pagamentosCartao;
    private final PagamentoAnuncioPixRepository pagamentosPix;
    private final UsuarioRepository usuarios;
    private final AplicacaoRepository aplicacoes;
    private final AmbienteServicosService ambientes;
    private final AutenticacaoPagarme autenticacaoPagarme;
    private final ClientePedidosPagarme clientePagarme;
    private final PagamentoAnuncioPixPersistencia persistenciaPix;
    private final PagamentoAnuncioPersistencia persistenciaCartao;
    private final Clock relogio;

    public AdministracaoOportunidadeService(OportunidadeTrabalhoRepository oportunidades,
            OportunidadeVagaRepository vagas, OportunidadeJornadaRepository jornadas,
            ServicoContratadoRepository servicos, PagamentoAnuncioRepository pagamentosCartao,
            PagamentoAnuncioPixRepository pagamentosPix, UsuarioRepository usuarios,
            AplicacaoRepository aplicacoes, AmbienteServicosService ambientes,
            AutenticacaoPagarme autenticacaoPagarme, ClientePedidosPagarme clientePagarme,
            PagamentoAnuncioPixPersistencia persistenciaPix,
            PagamentoAnuncioPersistencia persistenciaCartao, Clock relogio) {
        this.oportunidades = oportunidades;
        this.vagas = vagas;
        this.jornadas = jornadas;
        this.servicos = servicos;
        this.pagamentosCartao = pagamentosCartao;
        this.pagamentosPix = pagamentosPix;
        this.usuarios = usuarios;
        this.aplicacoes = aplicacoes;
        this.ambientes = ambientes;
        this.autenticacaoPagarme = autenticacaoPagarme;
        this.clientePagarme = clientePagarme;
        this.persistenciaPix = persistenciaPix;
        this.persistenciaCartao = persistenciaCartao;
        this.relogio = relogio;
    }

    @Transactional(readOnly = true)
    public PaginaBean<OportunidadeListaBean> pesquisar(String empresa, String vaga,
            TipoServicoContratado tipoServico, SituacaoExecucaoServico situacaoExecucao,
            ModalidadeJornada modalidade, LocalDate criadoDe, LocalDate criadoAte, int pagina, int tamanho) {
        if (criadoDe != null && criadoAte != null && criadoDe.isAfter(criadoAte)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "A data inicial do período não pode ser posterior à data final.");
        }
        var requisicao = PaginaBean.requisicao(pagina, tamanho,
                Sort.by(Sort.Direction.DESC, "criadoEm").and(Sort.by(Sort.Direction.ASC, "id")));
        String empresaNormalizada = normalizarTermo(empresa);
        String vagaNormalizada = normalizarTermo(vaga);
        // Parâmetros de filtro sempre preenchidos evitam comparecimento nulo sem tipo no PostgreSQL.
        Instant criadoDeInstante = criadoDe == null ? Instant.EPOCH
                : criadoDe.atStartOfDay(JornadaTrabalhoValidador.ZONA_PLATAFORMA).toInstant();
        Instant criadoAteInstante = criadoAte == null ? Instant.parse("9999-12-31T23:59:59Z")
                : criadoAte.plusDays(1).atStartOfDay(JornadaTrabalhoValidador.ZONA_PLATAFORMA).toInstant()
                        .minusNanos(1);
        var paginaEntidades = oportunidades.pesquisar(empresaNormalizada, vagaNormalizada,
                tipoServico == null ? "" : tipoServico.name(),
                situacaoExecucao == null ? "" : situacaoExecucao.name(),
                modalidade == null ? "" : modalidade.name(),
                criadoDeInstante, criadoAteInstante, requisicao);
        if (paginaEntidades.isEmpty()) {
            return PaginaBean.de(paginaEntidades.map(oportunidade -> new OportunidadeListaBean(
                    oportunidade.getId(), oportunidade.getCriadoEm(), null, List.of(), 0, List.of(),
                    0, 0, 0, SituacaoExecucaoAgregada.PENDENTE)));
        }
        List<OportunidadeTrabalhoEntity> encontradas = paginaEntidades.getContent();
        List<UUID> ids = encontradas.stream().map(OportunidadeTrabalhoEntity::getId).toList();
        Map<UUID, List<String>> vagasPorOportunidade = vagas.findByIdOportunidadeInOrdenadas(ids).stream()
                .collect(Collectors.groupingBy(OportunidadeVagaEntity::getIdOportunidade,
                        Collectors.mapping(OportunidadeVagaEntity::getRotulo, Collectors.toList())));
        Map<UUID, List<OportunidadeJornadaEntity>> jornadasPorOportunidade = jornadas
                .findByIdOportunidadeInOrdenadas(ids).stream()
                .collect(Collectors.groupingBy(OportunidadeJornadaEntity::getIdOportunidade));
        Map<UUID, List<ResumoServico>> servicosPorOportunidade = servicos.resumirPorOportunidades(ids).stream()
                .collect(Collectors.groupingBy(ResumoServico::getIdOportunidade));
        List<UUID> idsEmpresas = encontradas.stream().map(OportunidadeTrabalhoEntity::getIdUsuario)
                .distinct().toList();
        Map<UUID, UsuarioEntity> empresas = usuarios.findAllById(idsEmpresas).stream()
                .collect(Collectors.toMap(UsuarioEntity::getId, Function.identity()));

        return PaginaBean.de(paginaEntidades.map(oportunidade -> {
            UsuarioEntity conta = empresas.get(oportunidade.getIdUsuario());
            if (conta == null) {
                throw new IllegalStateException("Empresa da oportunidade não encontrada.");
            }
            List<OportunidadeJornadaEntity> jornadasOportunidade =
                    jornadasPorOportunidade.getOrDefault(oportunidade.getId(), List.of());
            Set<ModalidadeJornada> modalidades = EnumSet.noneOf(ModalidadeJornada.class);
            for (OportunidadeJornadaEntity jornada : jornadasOportunidade) {
                modalidades.add(jornada.getModalidade());
            }
            long quantidadePush = 0;
            long quantidadeBanner = 0;
            long valorTotal = 0;
            Set<SituacaoExecucaoServico> situacoes = EnumSet.noneOf(SituacaoExecucaoServico.class);
            for (ResumoServico resumo : servicosPorOportunidade.getOrDefault(oportunidade.getId(), List.of())) {
                if (resumo.getTipoServico() == TipoServicoContratado.PUSH) {
                    quantidadePush = Math.addExact(quantidadePush, resumo.getQuantidade());
                } else {
                    quantidadeBanner = Math.addExact(quantidadeBanner, resumo.getQuantidade());
                }
                valorTotal = Math.addExact(valorTotal, resumo.getValorCentavos());
                situacoes.add(resumo.getSituacaoExecucao());
            }
            SituacaoExecucaoAgregada situacaoAgregada;
            if (situacoes.isEmpty()) {
                situacaoAgregada = SituacaoExecucaoAgregada.PENDENTE;
            } else if (situacoes.size() == 1) {
                situacaoAgregada = SituacaoExecucaoAgregada.valueOf(
                        situacoes.iterator().next().name());
            } else {
                situacaoAgregada = SituacaoExecucaoAgregada.MISTA;
            }
            return new OportunidadeListaBean(oportunidade.getId(), oportunidade.getCriadoEm(),
                    new EmpresaResumoBean(conta.getId(), conta.getNome(), conta.getLogin(), conta.getEmail()),
                    vagasPorOportunidade.getOrDefault(oportunidade.getId(), List.of()),
                    jornadasOportunidade.size(), new ArrayList<>(modalidades), quantidadePush, quantidadeBanner,
                    valorTotal, situacaoAgregada);
        }));
    }

    @Transactional(readOnly = true)
    public OportunidadeDetalheBean consultar(UUID id) {
        var oportunidade = oportunidades.findById(id).orElseThrow(() -> new ResponseStatusException(
                HttpStatus.NOT_FOUND, "Oportunidade de trabalho não encontrada."));
        UsuarioEntity empresa = usuarios.findById(oportunidade.getIdUsuario()).orElseThrow(() ->
                new IllegalStateException("Empresa da oportunidade não encontrada."));
        var aplicacao = aplicacoes.findById(oportunidade.getIdAplicacao()).orElseThrow(() ->
                new IllegalStateException("Aplicação da oportunidade não encontrada."));
        List<VagaBean> vagasBean = vagas.findByIdOportunidadeOrderByOrdemAsc(id).stream()
                .map(vaga -> new VagaBean(vaga.getRotulo(), vaga.isPersonalizada())).toList();
        List<JornadaBean> jornadasBean = jornadas.findByIdOportunidadeOrderByDataInicioAscHoraInicioAscIdAsc(id).stream()
                .map(jornada -> new JornadaBean(jornada.getId(), jornada.getModalidade(),
                        jornada.getDataInicio(), jornada.getDataFim(), jornada.getHoraInicio(),
                        jornada.getHoraFim(), jornada.getCriadoEm()))
                .toList();
        List<ServicoContratadoEntity> servicosEntidades = servicos
                .findByIdOportunidadeOrderByTipoServicoAscSequenciaAsc(id);
        if (servicosEntidades.isEmpty()) {
            throw new IllegalStateException("Oportunidade sem serviços contratados.");
        }
        List<ServicoBean> servicosBean = servicosEntidades.stream()
                .map(servico -> new ServicoBean(servico.getId(), servico.getTipoServico(),
                        servico.getSequencia(), servico.getInicioEm(), servico.getFimEm(),
                        servico.getValorCentavos(), servico.getSituacaoPagamento(),
                        servico.getSituacaoExecucao(), servico.getMotivoExecucao(),
                        servico.getCriadoEm(), servico.getAtualizadoEm()))
                .toList();
        PagamentoBean pagamento = pagamento(servicosEntidades);
        LocalizacaoBean localizacao = oportunidade.getLocalizacaoLatitude() == null
                || oportunidade.getLocalizacaoLongitude() == null ? null
                : new LocalizacaoBean(oportunidade.getLocalizacaoLatitude(),
                        oportunidade.getLocalizacaoLongitude(), oportunidade.getLocalizacaoRotulo());
        return new OportunidadeDetalheBean(oportunidade.getId(), oportunidade.getCriadoEm(),
                oportunidade.getAtualizadoEm(),
                new EmpresaDetalheBean(empresa.getId(), empresa.getNome(), empresa.getLogin(),
                        empresa.getEmail(), empresa.getTelefone()),
                new AplicacaoBean(aplicacao.getId(), aplicacao.getSlug(), aplicacao.getNome()),
                vagasBean, localizacao, jornadasBean, servicosBean, pagamento);
    }

    /**
     * Estorna no provedor (Pagar.me) um pagamento {@code PAGO} vinculado à
     * oportunidade e reflete o estorno localmente (pagamento e serviços).
     * Sem transação aberta durante a chamada externa: a atualização local usa
     * as unidades transacionais de persistência já existentes. O ambiente é o
     * global {@code DEV_MODE} — nunca se troca o modo para estornar outro ambiente.
     */
    public OportunidadeDetalheBean estornar(UUID id) {
        oportunidades.findById(id).orElseThrow(() -> new ResponseStatusException(
                HttpStatus.NOT_FOUND, "Oportunidade de trabalho não encontrada."));
        List<ServicoContratadoEntity> servicosEntidades = servicos
                .findByIdOportunidadeOrderByTipoServicoAscSequenciaAsc(id);
        if (servicosEntidades.isEmpty()) {
            throw new IllegalStateException("Oportunidade sem serviços contratados.");
        }
        ServicoContratadoEntity primeiro = servicosEntidades.getFirst();
        Instant agora = relogio.instant();
        if (primeiro.getIdPagamentoAnuncio() != null) {
            UUID idPagamento = primeiro.getIdPagamentoAnuncio();
            var pagamento = pagamentosCartao.findById(idPagamento).orElseThrow(() ->
                    new IllegalStateException("Pagamento da oportunidade não encontrado."));
            validarEstornavel(pagamento.getStatus(), pagamento.getAmbiente());
            ContaVO conta = contaDoAmbiente(pagamento.getAmbiente());
            if (pagamento.getIdPedidoPagarme() == null || pagamento.getIdPedidoPagarme().isBlank()) {
                throw new ResponseStatusException(HttpStatus.CONFLICT,
                        "O pagamento ainda não tem pedido no provedor para estorno.");
            }
            String idCobranca;
            try {
                idCobranca = clientePagarme.consultarPedido(conta, pagamento.getIdPedidoPagarme()).idCobranca();
            } catch (ClientePedidosPagarme.FalhaPagarme erro) {
                LOG.error("Falha ao consultar pedido para estorno. oportunidade={} pagamento={} ambiente={} operacao={} http={} codigo={} diagnostico={}",
                        id, pagamento.getId(), pagamento.getAmbiente(), erro.getOperacao(),
                        erro.getStatusHttp(), erro.getCodigo(), erro.getDiagnosticoSeguro(), erro);
                throw new ResponseStatusException(HttpStatus.BAD_GATEWAY,
                        "Não foi possível consultar a cobrança no provedor para o estorno.");
            }
            var retorno = executarEstorno(conta, idCobranca, pagamento.getId(), false);
            String statusPedido = retorno.statusTransacao() != null && !retorno.statusTransacao().isBlank()
                    ? retorno.statusTransacao() : retorno.status();
            persistenciaCartao.atualizar(pagamento.getId(), pagamento.getIdUsuario(), pagamento.getIdAplicacao(),
                    "ESTORNADO", pagamento.getIdPedidoPagarme(), statusPedido,
                    "Pagamento estornado pelo administrador.", agora);
        } else {
            UUID idPagamento = primeiro.getIdPagamentoAnuncioPix();
            if (idPagamento == null) {
                throw new IllegalStateException("Serviço contratado sem referência de pagamento.");
            }
            var pagamento = pagamentosPix.findById(idPagamento).orElseThrow(() ->
                    new IllegalStateException("Pagamento PIX da oportunidade não encontrado."));
            validarEstornavel(pagamento.getStatus(), pagamento.getAmbiente());
            ContaVO conta = contaDoAmbiente(pagamento.getAmbiente());
            String idCobranca = pagamento.getIdCobrancaPagarme();
            if ((idCobranca == null || idCobranca.isBlank())
                    && pagamento.getIdPedidoPagarme() != null && !pagamento.getIdPedidoPagarme().isBlank()) {
                try {
                    idCobranca = clientePagarme.consultarPedidoPix(conta, pagamento.getIdPedidoPagarme())
                            .idCobranca();
                } catch (ClientePedidosPagarme.FalhaPagarme erro) {
                    LOG.error("Falha ao consultar pedido PIX para estorno. oportunidade={} pagamento={} ambiente={} operacao={} http={} codigo={} diagnostico={}",
                            id, pagamento.getId(), pagamento.getAmbiente(), erro.getOperacao(),
                            erro.getStatusHttp(), erro.getCodigo(), erro.getDiagnosticoSeguro(), erro);
                    throw new ResponseStatusException(HttpStatus.BAD_GATEWAY,
                            "Não foi possível consultar a cobrança PIX no provedor para o estorno.");
                }
            }
            var retorno = executarEstorno(conta, idCobranca, pagamento.getId(), true);
            persistenciaPix.atualizarSituacao(pagamento.getId(), "ESTORNADO",
                    pagamento.getIdPedidoPagarme(), idCobranca,
                    retorno.idTransacao() != null && !retorno.idTransacao().isBlank()
                            ? retorno.idTransacao() : pagamento.getIdTransacaoPagarme(),
                    pagamento.getEndToEndId(), pagamento.getStatusPedidoPagarme(), retorno.status(),
                    pagamento.getQrCode(), pagamento.getQrCodeUrl(), pagamento.getExpiraEm(),
                    "Pagamento PIX estornado pelo administrador.", null, agora);
        }
        LOG.info("Estorno administrativo confirmado. oportunidade={}", id);
        return consultar(id);
    }

    private void validarEstornavel(String status, String ambiente) {
        if (!"PAGO".equals(status)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Apenas pagamentos com status PAGO podem ser estornados.");
        }
        if (!ambiente.equals(ambientes.atual().name())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "O ambiente global mudou desde a criação do pagamento; o estorno não foi tentado.");
        }
    }

    private ContaVO contaDoAmbiente(String ambiente) {
        ContaVO conta = autenticacaoPagarme.selecionarConta();
        if (!conta.getAmbiente().name().equals(ambiente)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "A conta ativa não corresponde ao ambiente do pagamento; o estorno não foi tentado.");
        }
        return conta;
    }

    private ClientePedidosPagarme.CobrancaPixRemota executarEstorno(ContaVO conta, String idCobranca,
            UUID idPagamento, boolean pix) {
        if (idCobranca == null || idCobranca.isBlank()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "A cobrança ainda não está disponível no provedor para estorno.");
        }
        ClientePedidosPagarme.CobrancaPixRemota retorno;
        try {
            LOG.info("Solicitado estorno de cobrança no provedor. pagamento={} pix={} ambiente={}",
                    idPagamento, pix, conta.getAmbiente());
            retorno = clientePagarme.estornarCobranca(conta, idCobranca);
        } catch (ClientePedidosPagarme.FalhaPagarme erro) {
            LOG.error("Falha ao estornar cobrança no provedor. pagamento={} pix={} ambiente={} operacao={} http={} codigo={} diagnostico={}",
                    idPagamento, pix, conta.getAmbiente(), erro.getOperacao(), erro.getStatusHttp(),
                    erro.getCodigo(), erro.getDiagnosticoSeguro(), erro);
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY,
                    "Não foi possível estornar o pagamento no provedor.");
        }
        if (!estornadoNoProvedor(retorno)) {
            LOG.error("Provedor não confirmou o estorno. pagamento={} pix={} status={} statusTransacao={}",
                    idPagamento, pix, retorno.status(), retorno.statusTransacao());
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY,
                    "O provedor ainda não confirmou o estorno; tente novamente em instantes.");
        }
        return retorno;
    }

    private static boolean estornadoNoProvedor(ClientePedidosPagarme.CobrancaPixRemota retorno) {
        String cobranca = retorno.status() == null ? "" : retorno.status().toLowerCase(Locale.ROOT);
        String transacao = retorno.statusTransacao() == null ? ""
                : retorno.statusTransacao().toLowerCase(Locale.ROOT);
        return "canceled".equals(cobranca) || "cancelled".equals(cobranca)
                || "refunded".equals(transacao) || "pending_refund".equals(transacao);
    }

    private PagamentoBean pagamento(List<ServicoContratadoEntity> servicosEntidades) {
        ServicoContratadoEntity primeiro = servicosEntidades.getFirst();
        if (primeiro.getIdPagamentoAnuncio() != null) {
            UUID idPagamento = primeiro.getIdPagamentoAnuncio();
            var pagamento = pagamentosCartao.findById(idPagamento).orElseThrow(() ->
                    new IllegalStateException("Pagamento da oportunidade não encontrado."));
            return new PagamentoBean("CARTAO", pagamento.getId(), pagamento.getAmbiente(),
                    pagamento.getStatus(), pagamento.getValorCentavos(), pagamento.getPrecoPushCentavos(),
                    pagamento.getPrecoBannerCentavos(), pagamento.getIdRecebedorPlataforma(),
                    pagamento.getMensagem(), pagamento.getCriadoEm(), pagamento.getAtualizadoEm(),
                    new CartaoBean(pagamento.getIdCustomerPagarme(), pagamento.getIdCartaoPagarme(),
                            pagamento.getBandeira(), pagamento.getUltimosQuatro(),
                            pagamento.getIdPedidoPagarme(), pagamento.getStatusPedidoPagarme()),
                    null);
        }
        UUID idPagamento = primeiro.getIdPagamentoAnuncioPix();
        if (idPagamento == null) {
            throw new IllegalStateException("Serviço contratado sem referência de pagamento.");
        }
        var pagamento = pagamentosPix.findById(idPagamento).orElseThrow(() ->
                new IllegalStateException("Pagamento PIX da oportunidade não encontrado."));
        return new PagamentoBean("PIX", pagamento.getId(), pagamento.getAmbiente(),
                pagamento.getStatus(), pagamento.getValorCentavos(), pagamento.getPrecoPushCentavos(),
                pagamento.getPrecoBannerCentavos(), pagamento.getIdRecebedorPlataforma(),
                pagamento.getMensagem(), pagamento.getCriadoEm(), pagamento.getAtualizadoEm(), null,
                new PixBean(pagamento.getIdPedidoPagarme(), pagamento.getIdCobrancaPagarme(),
                        pagamento.getIdTransacaoPagarme(), pagamento.getEndToEndId(),
                        pagamento.getStatusPedidoPagarme(), pagamento.getStatusCobrancaPagarme(),
                        pagamento.getExpiraEm(), pagamento.getQrCode(), pagamento.getQrCodeUrl(),
                        pagamento.getUltimoEventoId()));
    }

    private static String normalizarTermo(String texto) {
        if (texto == null || texto.isBlank()) {
            return "";
        }
        return texto.strip().toLowerCase(Locale.ROOT).replace("!", "!!").replace("%", "!%").replace("_", "!_");
    }
}
