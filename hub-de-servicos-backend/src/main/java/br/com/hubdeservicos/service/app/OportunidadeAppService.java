package br.com.hubdeservicos.service.app;

import br.com.hubdeservicos.dto.app.OportunidadeAppDTO.JornadaBean;
import br.com.hubdeservicos.dto.app.OportunidadeAppDTO.LocalizacaoBean;
import br.com.hubdeservicos.dto.app.OportunidadeAppDTO.OportunidadeDetalheBean;
import br.com.hubdeservicos.dto.app.OportunidadeAppDTO.OportunidadeListaBean;
import br.com.hubdeservicos.dto.app.OportunidadeAppDTO.PagamentoBean;
import br.com.hubdeservicos.dto.app.OportunidadeAppDTO.ServicoBean;
import br.com.hubdeservicos.dto.app.OportunidadeAppDTO.VagaBean;
import br.com.hubdeservicos.entity.app.OportunidadeJornadaEntity;
import br.com.hubdeservicos.entity.app.OportunidadeTrabalhoEntity;
import br.com.hubdeservicos.entity.app.OportunidadeVagaEntity;
import br.com.hubdeservicos.entity.app.PagamentoAnuncioEntity;
import br.com.hubdeservicos.entity.app.PagamentoAnuncioPixEntity;
import br.com.hubdeservicos.entity.app.ServicoContratadoEntity;
import br.com.hubdeservicos.entity.usuario.PapelUsuario;
import br.com.hubdeservicos.repository.app.OportunidadeJornadaRepository;
import br.com.hubdeservicos.repository.app.OportunidadeTrabalhoRepository;
import br.com.hubdeservicos.repository.app.OportunidadeVagaRepository;
import br.com.hubdeservicos.repository.app.PagamentoAnuncioPixRepository;
import br.com.hubdeservicos.repository.app.PagamentoAnuncioRepository;
import br.com.hubdeservicos.repository.app.ServicoContratadoRepository;
import br.com.hubdeservicos.service.administracao.PermissoesPlataformaService;
import br.com.hubdeservicos.service.autenticacao.AutenticacaoService;
import br.com.hubdeservicos.service.autenticacao.IdentidadeJwtVO;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class OportunidadeAppService {
    private final AutenticacaoService autenticacao;
    private final PermissoesPlataformaService permissoes;
    private final OportunidadeTrabalhoRepository oportunidades;
    private final OportunidadeVagaRepository vagas;
    private final OportunidadeJornadaRepository jornadas;
    private final ServicoContratadoRepository servicos;
    private final PagamentoAnuncioRepository pagamentosCartao;
    private final PagamentoAnuncioPixRepository pagamentosPix;

    public OportunidadeAppService(AutenticacaoService autenticacao, PermissoesPlataformaService permissoes,
            OportunidadeTrabalhoRepository oportunidades, OportunidadeVagaRepository vagas,
            OportunidadeJornadaRepository jornadas, ServicoContratadoRepository servicos,
            PagamentoAnuncioRepository pagamentosCartao, PagamentoAnuncioPixRepository pagamentosPix) {
        this.autenticacao = autenticacao;
        this.permissoes = permissoes;
        this.oportunidades = oportunidades;
        this.vagas = vagas;
        this.jornadas = jornadas;
        this.servicos = servicos;
        this.pagamentosCartao = pagamentosCartao;
        this.pagamentosPix = pagamentosPix;
    }

    @Transactional(readOnly = true)
    public List<OportunidadeListaBean> listar(IdentidadeJwtVO identidade) {
        UUID idUsuario = autorizar(identidade);
        UUID idAplicacao = identidade.getIdAplicacao();
        List<OportunidadeTrabalhoEntity> encontradas = oportunidades
                .findByIdUsuarioAndIdAplicacaoOrderByCriadoEmDescIdAsc(idUsuario, idAplicacao);
        if (encontradas.isEmpty()) {
            return List.of();
        }
        List<UUID> ids = encontradas.stream().map(OportunidadeTrabalhoEntity::getId).toList();
        Map<UUID, List<String>> vagasPorOportunidade = vagas.findByIdOportunidadeInOrdenadas(ids).stream()
                .collect(Collectors.groupingBy(OportunidadeVagaEntity::getIdOportunidade,
                        Collectors.mapping(OportunidadeVagaEntity::getRotulo, Collectors.toList())));
        Map<UUID, Long> servicosPorOportunidade = servicos.contarPorOportunidades(ids).stream()
                .collect(Collectors.toMap(ServicoContratadoRepository.ContagemServicos::getIdOportunidade,
                        ServicoContratadoRepository.ContagemServicos::getQuantidade));
        return encontradas.stream().map(oportunidade -> new OportunidadeListaBean(
                oportunidade.getId(), oportunidade.getCriadoEm(),
                vagasPorOportunidade.getOrDefault(oportunidade.getId(), List.of()),
                oportunidade.getLocalizacaoRotulo(),
                servicosPorOportunidade.getOrDefault(oportunidade.getId(), 0L))).toList();
    }

    @Transactional(readOnly = true)
    public OportunidadeDetalheBean consultar(IdentidadeJwtVO identidade, UUID id) {
        UUID idUsuario = autorizar(identidade);
        var oportunidade = oportunidades.findByIdAndIdUsuarioAndIdAplicacao(id, idUsuario,
                identidade.getIdAplicacao()).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND,
                        "Oportunidade de trabalho não encontrada."));
        List<VagaBean> vagasBean = vagas.findByIdOportunidadeOrderByOrdemAsc(id).stream()
                .map(vaga -> new VagaBean(vaga.getRotulo(), vaga.isPersonalizada())).toList();
        List<JornadaBean> jornadasBean = jornadas.findByIdOportunidadeOrderByDataInicioAscHoraInicioAscIdAsc(id).stream()
                .map(OportunidadeAppService::jornada).toList();
        List<ServicoContratadoEntity> servicosEntidades = servicos
                .findByIdOportunidadeOrderByTipoServicoAscSequenciaAsc(id);

        Map<UUID, PagamentoAnuncioEntity> cartoes = new HashMap<>();
        List<UUID> idsCartao = servicosEntidades.stream().map(ServicoContratadoEntity::getIdPagamentoAnuncio)
                .filter(valor -> valor != null).distinct().toList();
        if (!idsCartao.isEmpty()) {
            for (PagamentoAnuncioEntity pagamento : pagamentosCartao.findAllById(idsCartao)) {
                cartoes.put(pagamento.getId(), pagamento);
            }
        }
        Map<UUID, PagamentoAnuncioPixEntity> pix = new HashMap<>();
        List<UUID> idsPix = servicosEntidades.stream().map(ServicoContratadoEntity::getIdPagamentoAnuncioPix)
                .filter(valor -> valor != null).distinct().toList();
        if (!idsPix.isEmpty()) {
            for (PagamentoAnuncioPixEntity pagamento : pagamentosPix.findAllById(idsPix)) {
                pix.put(pagamento.getId(), pagamento);
            }
        }

        List<ServicoBean> servicosBean = new ArrayList<>();
        for (ServicoContratadoEntity servico : servicosEntidades) {
            PagamentoBean pagamento;
            if (servico.getIdPagamentoAnuncio() != null) {
                PagamentoAnuncioEntity entidade = cartoes.get(servico.getIdPagamentoAnuncio());
                if (entidade == null) {
                    throw new IllegalStateException("Pagamento do serviço contratado não encontrado.");
                }
                pagamento = new PagamentoBean("CARTAO", entidade.getId(), entidade.getStatus());
            } else {
                PagamentoAnuncioPixEntity entidade = pix.get(servico.getIdPagamentoAnuncioPix());
                if (entidade == null) {
                    throw new IllegalStateException("Pagamento PIX do serviço contratado não encontrado.");
                }
                pagamento = new PagamentoBean("PIX", entidade.getId(), entidade.getStatus());
            }
            servicosBean.add(new ServicoBean(servico.getId(), servico.getTipoServico(),
                    servico.getSequencia(), servico.getInicioEm(), servico.getFimEm(),
                    servico.getValorCentavos(), servico.getSituacaoPagamento(),
                    servico.getSituacaoExecucao(), pagamento, servico.getCriadoEm()));
        }
        LocalizacaoBean localizacao = oportunidade.getLocalizacaoLatitude() == null
                || oportunidade.getLocalizacaoLongitude() == null ? null
                : new LocalizacaoBean(oportunidade.getLocalizacaoLatitude(),
                        oportunidade.getLocalizacaoLongitude(), oportunidade.getLocalizacaoRotulo());
        return new OportunidadeDetalheBean(oportunidade.getId(), oportunidade.getCriadoEm(),
                oportunidade.getAtualizadoEm(), vagasBean, localizacao, jornadasBean, servicosBean);
    }

    private static JornadaBean jornada(OportunidadeJornadaEntity jornada) {
        return new JornadaBean(jornada.getModalidade(), jornada.getDataInicio(), jornada.getDataFim(),
                jornada.getHoraInicio(), jornada.getHoraFim());
    }

    private UUID autorizar(IdentidadeJwtVO identidade) {
        if (identidade == null) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                    "Apenas contas Empresa podem consultar oportunidades de trabalho.");
        }
        UUID idUsuario = autenticacao.consultarUsuario(AutenticacaoAppService.SLUG, identidade).getId();
        if (!permissoes.consultarPapeis(idUsuario).contains(PapelUsuario.EMPRESA)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                    "Apenas contas Empresa podem consultar oportunidades de trabalho.");
        }
        return idUsuario;
    }
}
