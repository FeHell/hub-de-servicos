package br.com.hubdeservicos.service.app;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.timeout;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import br.com.hubdeservicos.dto.app.PagamentoPixDTO.Pedido;
import br.com.hubdeservicos.dto.app.JornadaTrabalhoDTO;
import br.com.hubdeservicos.entity.app.ModalidadeJornada;
import java.time.LocalDate;
import java.time.LocalTime;
import br.com.hubdeservicos.dto.app.PagamentoAnuncioDTO.EnderecoCobranca;
import br.com.hubdeservicos.dto.autenticacao.UsuarioAutenticadoBean;
import br.com.hubdeservicos.dto.configuracao.ContratosConfiguracao.ParametrosAnuncioBean;
import br.com.hubdeservicos.entity.app.PagamentoAnuncioPixEntity;
import br.com.hubdeservicos.entity.usuario.PapelUsuario;
import br.com.hubdeservicos.entity.usuario.MunicipioEntity;
import br.com.hubdeservicos.entity.usuario.StatusUsuario;
import br.com.hubdeservicos.entity.usuario.UsuarioEntity;
import br.com.hubdeservicos.repository.app.PagamentoAnuncioPixRepository;
import br.com.hubdeservicos.repository.app.PagamentoAnuncioRepository;
import br.com.hubdeservicos.repository.usuario.UsuarioRepository;
import br.com.hubdeservicos.service.administracao.PermissoesPlataformaService;
import br.com.hubdeservicos.service.autenticacao.AutenticacaoService;
import br.com.hubdeservicos.service.autenticacao.IdentidadeJwtVO;
import br.com.hubdeservicos.service.configuracao.AmbienteServicosService;
import br.com.hubdeservicos.service.configuracao.AmbienteServicosService.Ambiente;
import br.com.hubdeservicos.service.configuracao.ConfiguracoesExternasService.StoneVO;
import br.com.hubdeservicos.service.configuracao.ParametrosAnuncioService;
import br.com.hubdeservicos.service.credenciamento.AutenticacaoPagarme;
import br.com.hubdeservicos.service.credenciamento.AutenticacaoPagarme.ContaVO;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.lang.reflect.Constructor;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

@ExtendWith(MockitoExtension.class)
class PagamentoPixServiceTest {
    private static final UUID USUARIO = UUID.fromString("11111111-1111-4111-8111-111111111111");
    private static final UUID APLICACAO = UUID.fromString("22222222-2222-4222-8222-222222222222");
    private static final UUID IDEMPOTENCIA = UUID.fromString("33333333-3333-4333-8333-333333333333");
    private static final Instant AGORA = Instant.parse("2026-12-13T12:00:00Z");
    private static final Clock RELOGIO = Clock.fixed(AGORA, ZoneOffset.UTC);

    @Mock private UsuarioRepository usuarios;
    @Mock private PagamentoAnuncioPixPersistencia persistencia;
    @Mock private ParametrosAnuncioService parametros;
    @Mock private AmbienteServicosService ambientes;
    @Mock private AutenticacaoPagarme autenticacaoPagarme;
    @Mock private ClientePedidosPagarme clientePagarme;
    @Mock private AutenticacaoService autenticacao;
    @Mock private PermissoesPlataformaService permissoes;

    private final ObjectMapper json = new ObjectMapper();
    private PagamentoPixService servico;

    @org.junit.jupiter.api.BeforeEach
    void prepararServico() {
        servico = new PagamentoPixService(usuarios, persistencia, parametros, ambientes,
                autenticacaoPagarme, clientePagarme, autenticacao, permissoes, json, RELOGIO,
                new JornadaTrabalhoValidador(RELOGIO));
    }

    @Test
    void exigeMunicipioAntesDeCobrarPushSemAfetarBanner() {
        var empresa = new UsuarioEntity("empresa", "hash", "empresa@example.test", StatusUsuario.ATIVO);
        ContratacaoOportunidadeService.validarMunicipioPush(false, empresa);
        assertThatThrownBy(() -> ContratacaoOportunidadeService.validarMunicipioPush(true, empresa))
                .isInstanceOfSatisfying(ResponseStatusException.class,
                        erro -> assertThat(erro.getStatusCode()).isEqualTo(HttpStatus.UNPROCESSABLE_ENTITY));
    }

    @Test
    void chaveNovaSubstituiPixPendenteERepeticaoDaChavePreservaACobranca() {
        var repositorio = mock(PagamentoAnuncioPixRepository.class);
        var contratacoes = mock(ContratacaoOportunidadeService.class);
        var dados = new PagamentoAnuncioPixPersistencia(repositorio, mock(PagamentoAnuncioRepository.class),
                usuarios, contratacoes);
        when(usuarios.bloquearPorId(USUARIO)).thenReturn(Optional.of(usuario()));
        var anterior = pagamentoPendente();
        var novo = new PagamentoAnuncioPixEntity(UUID.randomUUID(), USUARIO, APLICACAO,
                anterior.getHashRequisicao(), "DEV", 1000, 1000, 500, conta().getRecipientMaster(),
                json.createObjectNode(), AGORA.plusSeconds(3600), AGORA);
        when(repositorio.findFirstByIdUsuarioAndIdAplicacaoAndAmbienteAndStatusInOrderByCriadoEmDesc(
                eq(USUARIO), eq(APLICACAO), eq("DEV"), any())).thenReturn(Optional.of(anterior));
        when(repositorio.saveAndFlush(novo)).thenReturn(novo);

        var registro = dados.registrar(novo, AGORA);
        assertThat(registro.criado()).isTrue();
        assertThat(registro.pagamento().getId()).isEqualTo(novo.getId());
        assertThat(registro.idPixAnterior()).isEqualTo(anterior.getId());
        assertThat(anterior.getStatus()).isEqualTo("PENDENTE");

        when(repositorio.findByIdUsuarioAndIdAplicacaoAndIdempotencia(USUARIO, APLICACAO, novo.getId()))
                .thenReturn(Optional.of(novo));
        var repetido = dados.registrar(novo, AGORA);
        assertThat(repetido.criado()).isFalse();
        assertThat(repetido.pagamento()).isSameAs(novo);
        assertThat(repetido.idPixAnterior()).isNull();
        verify(repositorio).saveAndFlush(any());
        // A oportunidade nasce na geração do QR Code, uma única vez por pagamento novo.
        verify(contratacoes).registrarPix(eq(novo), eq(AGORA));
    }

    @Test
    void falhaNaBuscaDoPixAnteriorNaoInterrompeCartao() {
        when(persistencia.localizarAberto(USUARIO, APLICACAO, "DEV"))
                .thenThrow(new IllegalStateException("Indisponível"));

        servico.cancelarPixAbertoEmSegundoPlano(USUARIO, APLICACAO, "DEV");

        verify(persistencia).localizarAberto(USUARIO, APLICACAO, "DEV");
        verifyNoInteractions(clientePagarme);
    }

    @Test
    void geraNovoQrComPrecoRecalculadoMesmoSeFalharOCancelamentoAnterior() {
        IdentidadeJwtVO identidade = identidade();
        autorizar();
        when(persistencia.localizarPorIdempotencia(USUARIO, APLICACAO, IDEMPOTENCIA))
                .thenReturn(Optional.empty());
        when(ambientes.atual()).thenReturn(Ambiente.DEV);
        var conta = conta();
        when(autenticacaoPagarme.selecionarConta()).thenReturn(conta);
        var usuario = usuario();
        when(usuarios.findById(USUARIO)).thenReturn(Optional.of(usuario));
        when(parametros.consultar()).thenReturn(new ParametrosAnuncioBean(
                new BigDecimal("10.00"), new BigDecimal("5.00"), 10, 48));
        var novo = pagamento(conta);
        UUID idAnterior = UUID.randomUUID();
        when(persistencia.localizarPorId(idAnterior, USUARIO, APLICACAO))
                .thenThrow(new IllegalStateException("Falha simulada de cancelamento"));
        when(persistencia.registrar(any(PagamentoAnuncioPixEntity.class), any(Instant.class)))
                .thenReturn(new PagamentoAnuncioPixPersistencia.Registro(novo, true, idAnterior));
        when(clientePagarme.criarPedidoPix(eq(conta), eq(novo), eq(usuario), eq("32359813811"),
                any(EnderecoCobranca.class), eq(3600)))
                .thenReturn(new ClientePedidosPagarme.PedidoPixRemoto("or_12345678", "hub-pix-" + novo.getId(),
                        "pending", "ch_12345678", "pending", "tran_12345678", "waiting_payment",
                        "E12345678", "00020126580014BR.GOV.BCB.PIX", "https://api.pagar.me/pix/or_12345678",
                        AGORA.plusSeconds(3600), ""));
        when(persistencia.atualizarCriacao(any(), any(), any(), anyString(), any(), any(), any(), any(),
                any(), any(), any(), any(), any(), any())).thenAnswer(inv -> {
                    novo.registrarPix("or_12345678", "ch_12345678", "tran_12345678", "pending", "pending",
                            "00020126580014BR.GOV.BCB.PIX", "https://api.pagar.me/pix/or_12345678",
                            AGORA.plusSeconds(3600), "PENDENTE",
                            "PIX gerado. Pague com o QR Code ou o código copia e cola.", AGORA);
                    return novo;
                });

        var resposta = servico.gerar(identidade, pedido());

        assertThat(resposta.id()).isEqualTo(novo.getId());
        assertThat(resposta.status()).isEqualTo("PENDENTE");
        assertThat(resposta.totalCentavos()).isEqualTo(1000);
        assertThat(resposta.qrCode()).startsWith("000201");
        assertThat(resposta.qrCodeUrl()).isEqualTo("https://api.pagar.me/pix/or_12345678");
        assertThat(resposta.expiraEm()).isEqualTo(AGORA.plusSeconds(3600));
        verify(persistencia).registrar(any(PagamentoAnuncioPixEntity.class), eq(AGORA));
        verify(persistencia, timeout(2000)).localizarPorId(idAnterior, USUARIO, APLICACAO);
        verify(persistencia, never()).localizarPorId(novo.getId(), USUARIO, APLICACAO);
    }

    @Test
    void webhookReconsultaPedidoNoProvedorEAplicaPagamento() {
        var pagamento = pagamentoPendente();
        when(persistencia.localizarPorPedidoOuCobranca("or_12345678", null))
                .thenReturn(Optional.of(pagamento));
        when(ambientes.atual()).thenReturn(Ambiente.DEV);
        var conta = conta();
        when(autenticacaoPagarme.selecionarConta()).thenReturn(conta);
        when(clientePagarme.consultarPedidoPix(conta, "or_12345678"))
                .thenReturn(new ClientePedidosPagarme.PedidoPixRemoto("or_12345678", "hub-pix-" + pagamento.getId(),
                        "paid", "ch_12345678", "paid", "tran_12345678", "paid", "E12345678",
                        "000201", "https://api.pagar.me/pix/or_12345678", AGORA.plusSeconds(3600), ""));
        when(persistencia.atualizarSituacao(any(), any(), any(), any(), any(), any(), any(), any(), any(),
                any(), any(), any(), any(), any())).thenAnswer(inv -> {
                    pagamento.atualizarSituacao("PAGO", "or_12345678", "ch_12345678", "tran_12345678",
                            "E12345678", "paid", "paid", "000201", "https://api.pagar.me/pix/or_12345678",
                            AGORA.plusSeconds(3600), "Pagamento PIX confirmado.", "evt_1", AGORA);
                    return pagamento;
                });

        servico.processarWebhook("""
                {"id":"evt_1","type":"order.paid","data":{"id":"or_12345678","status":"paid"}}
                """);

        var captorStatus = ArgumentCaptor.forClass(String.class);
        var captorEvento = ArgumentCaptor.forClass(String.class);
        verify(persistencia).atualizarSituacao(any(), captorStatus.capture(), any(), any(), any(), any(),
                any(), any(), any(), any(), any(), any(), captorEvento.capture(), any());
        assertThat(captorStatus.getValue()).isEqualTo("PAGO");
        assertThat(captorEvento.getValue()).isEqualTo("evt_1");
        assertThat(pagamento.getStatus()).isEqualTo("PAGO");
    }

    @Test
    void webhookRepetidoNaoReconsultaNemAtualiza() {
        var pagamento = pagamentoPendente();
        pagamento.atualizarSituacao("PENDENTE", "or_12345678", "ch_12345678", "tran_12345678", null,
                "pending", "pending", "000201", "https://api.pagar.me/pix/or_12345678",
                AGORA.plusSeconds(3600), "aguardando", "evt_1", AGORA);
        when(persistencia.localizarPorPedidoOuCobranca("or_12345678", null))
                .thenReturn(Optional.of(pagamento));
        when(ambientes.atual()).thenReturn(Ambiente.DEV);

        servico.processarWebhook("""
                {"id":"evt_1","type":"order.paid","data":{"id":"or_12345678"}}
                """);

        verifyNoInteractions(clientePagarme);
        verify(persistencia, never()).atualizarSituacao(any(), any(), any(), any(), any(), any(), any(),
                any(), any(), any(), any(), any(), any(), any());
    }

    @Test
    void pollingDeOutroUsuarioRetornaNaoEncontrado() {
        autorizar();
        when(persistencia.localizarPorId(IDEMPOTENCIA, USUARIO, APLICACAO)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> servico.consultar(identidade(), IDEMPOTENCIA))
                .isInstanceOfSatisfying(ResponseStatusException.class,
                        erro -> assertThat(erro.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND));
    }

    @Test
    void recusaPagadorComDocumentoInvalidoAntesDeCriarCobranca() {
        autorizar();
        when(persistencia.localizarPorIdempotencia(USUARIO, APLICACAO, IDEMPOTENCIA))
                .thenReturn(Optional.empty());
        when(ambientes.atual()).thenReturn(Ambiente.DEV);
        when(autenticacaoPagarme.selecionarConta()).thenReturn(conta());
        var usuario = usuario();
        usuario.atualizarDocumentoPagador("00000000000");
        when(usuarios.findById(USUARIO)).thenReturn(Optional.of(usuario));

        assertThatThrownBy(() -> servico.gerar(identidade(), pedido()))
                .isInstanceOfSatisfying(ResponseStatusException.class,
                        erro -> assertThat(erro.getStatusCode()).isEqualTo(HttpStatus.UNPROCESSABLE_ENTITY));

        verifyNoInteractions(clientePagarme);
        verify(persistencia, never()).registrar(any(), any());
    }

    @Test
    void incluiJornadasEmOrdemCanonicaNoHashENoSnapshot() {
        autorizar();
        when(persistencia.localizarPorIdempotencia(USUARIO, APLICACAO, IDEMPOTENCIA))
                .thenReturn(Optional.empty());
        when(ambientes.atual()).thenReturn(Ambiente.DEV);
        var conta = conta();
        when(autenticacaoPagarme.selecionarConta()).thenReturn(conta);
        when(usuarios.findById(USUARIO)).thenReturn(Optional.of(usuario()));
        when(parametros.consultar()).thenReturn(new ParametrosAnuncioBean(
                new BigDecimal("10.00"), new BigDecimal("5.00"), 10, 48));
        var criados = new java.util.ArrayDeque<PagamentoAnuncioPixEntity>();
        when(persistencia.registrar(any(PagamentoAnuncioPixEntity.class), any(Instant.class)))
                .thenAnswer(inv -> {
                    PagamentoAnuncioPixEntity pagamento = inv.getArgument(0);
                    criados.add(pagamento);
                    return new PagamentoAnuncioPixPersistencia.Registro(pagamento, true, null);
                });
        when(clientePagarme.criarPedidoPix(any(), any(), any(), any(), any(), eq(3600)))
                .thenAnswer(inv -> {
                    PagamentoAnuncioPixEntity pagamento = inv.getArgument(1);
                    return new ClientePedidosPagarme.PedidoPixRemoto("or_12345678", "hub-pix-" + pagamento.getId(),
                            "pending", "ch_12345678", "pending", "tran_12345678", "waiting_payment",
                            "E12345678", "000201", "https://api.pagar.me/pix/or_12345678",
                            AGORA.plusSeconds(3600), "");
                });
        when(persistencia.atualizarCriacao(any(), any(), any(), anyString(), any(), any(), any(), any(),
                any(), any(), any(), any(), any(), any())).thenAnswer(inv -> {
                    PagamentoAnuncioPixEntity pagamento = criados.poll();
                    pagamento.registrarPix("or_12345678", "ch_12345678", "tran_12345678", "pending", "pending",
                            "000201", "https://api.pagar.me/pix/or_12345678", AGORA.plusSeconds(3600),
                            "PENDENTE", "PIX gerado.", AGORA);
                    return pagamento;
                });

        var especifica = new JornadaTrabalhoDTO(ModalidadeJornada.DATA_ESPECIFICA,
                LocalDate.of(2027, 1, 10), null, LocalTime.of(10, 0), LocalTime.of(12, 0));
        var intervalo = new JornadaTrabalhoDTO(ModalidadeJornada.INTERVALO_DATAS,
                LocalDate.of(2027, 1, 11), LocalDate.of(2027, 1, 13),
                LocalTime.of(18, 0), LocalTime.of(23, 0));
        var outraJornada = new JornadaTrabalhoDTO(ModalidadeJornada.DATA_ESPECIFICA,
                LocalDate.of(2027, 1, 10), null, LocalTime.of(13, 0), LocalTime.of(15, 0));

        servico.gerar(identidade(), pedidoComJornadas(List.of(intervalo, especifica)));
        servico.gerar(identidade(), pedidoComJornadas(List.of(especifica, intervalo)));
        servico.gerar(identidade(), pedidoComJornadas(List.of(intervalo, outraJornada)));

        var captor = ArgumentCaptor.forClass(PagamentoAnuncioPixEntity.class);
        verify(persistencia, org.mockito.Mockito.times(3)).registrar(captor.capture(), any(Instant.class));
        var jornadasCanonicas = captor.getAllValues().get(0).getDadosAnuncio().path("jornadas");
        assertThat(jornadasCanonicas).hasSize(2);
        assertThat(jornadasCanonicas.get(0).path("modalidade").asText()).isEqualTo("DATA_ESPECIFICA");
        assertThat(jornadasCanonicas.get(1).path("modalidade").asText()).isEqualTo("INTERVALO_DATAS");
        assertThat(captor.getAllValues().get(0).getDadosAnuncio().path("jornadas"))
                .isEqualTo(captor.getAllValues().get(1).getDadosAnuncio().path("jornadas"));
        assertThat(captor.getAllValues().get(0).getHashRequisicao())
                .hasSize(64)
                .isEqualTo(captor.getAllValues().get(1).getHashRequisicao())
                .isNotEqualTo(captor.getAllValues().get(2).getHashRequisicao());
        assertThat(captor.getAllValues().get(2).getDadosAnuncio().path("jornadas"))
                .isNotEqualTo(jornadasCanonicas);
    }

    @Test
    void rejeitaJornadaInvalidaAntesDeConsultarPersistenciaOuProvedor() {
        autorizar();
        var duplicada = new JornadaTrabalhoDTO(ModalidadeJornada.DATA_ESPECIFICA,
                LocalDate.of(2027, 1, 10), null, LocalTime.of(10, 0), LocalTime.of(12, 0));
        var pedido = new Pedido(IDEMPOTENCIA, Set.of("GARCOM"), List.of(), true,
                List.of(LocalDateTime.of(2027, 1, 10, 12, 0)), false, 0, null,
                List.of(duplicada, duplicada));

        assertThatThrownBy(() -> servico.gerar(identidade(), pedido))
                .isInstanceOfSatisfying(ResponseStatusException.class,
                        erro -> assertThat(erro.getStatusCode()).isEqualTo(HttpStatus.UNPROCESSABLE_ENTITY));

        verifyNoInteractions(persistencia, clientePagarme);
    }

    private static Pedido pedidoComJornadas(List<JornadaTrabalhoDTO> jornadas) {
        return new Pedido(IDEMPOTENCIA, Set.of("GARCOM"), List.of(), true,
                List.of(LocalDateTime.of(2027, 1, 10, 12, 0)), false, 0, null, jornadas);
    }

    private void autorizar() {
        var bean = new UsuarioAutenticadoBean();
        bean.setId(USUARIO);
        lenient().when(autenticacao.consultarUsuario(any(), any())).thenReturn(bean);
        lenient().when(permissoes.consultarPapeis(USUARIO)).thenReturn(List.of(PapelUsuario.EMPRESA));
    }

    private static IdentidadeJwtVO identidade() {
        return new IdentidadeJwtVO(USUARIO, APLICACAO, UUID.randomUUID(), "app");
    }

    private static Pedido pedido() {
        return new Pedido(IDEMPOTENCIA, Set.of("GARCOM"), List.of(), true,
                List.of(LocalDateTime.of(2027, 1, 10, 12, 0)), false, 0, null,
                List.of(new JornadaTrabalhoDTO(ModalidadeJornada.DATA_ESPECIFICA,
                        LocalDate.of(2027, 1, 10), null, LocalTime.of(10, 0), LocalTime.of(12, 0))));
    }

    private static UsuarioEntity usuario() {
        var usuario = new UsuarioEntity("empresa@example.test", "hash", "empresa@example.test",
                StatusUsuario.ATIVO);
        usuario.atualizarNome("Empresa Teste");
        usuario.atualizarMunicipio(mock(MunicipioEntity.class), AGORA, true);
        usuario.atualizarTelefone("+5511988887777");
        usuario.atualizarDocumentoPagador("32359813811");
        usuario.atualizarEnderecoCobranca("01001000", "Rua Teste", "123", "Sala 2", "Centro",
                "São Paulo", "SP");
        return usuario;
    }

    private PagamentoAnuncioPixEntity pagamento(ContaVO conta) {
        return new PagamentoAnuncioPixEntity(IDEMPOTENCIA, USUARIO, APLICACAO, "a".repeat(64),
                conta.getAmbiente().name(), 1000, 1000, 500, conta.getRecipientMaster(),
                json.createObjectNode(), AGORA.plusSeconds(3600), AGORA);
    }

    private PagamentoAnuncioPixEntity pagamentoPendente() {
        var pagamento = pagamento(conta());
        pagamento.registrarPix("or_12345678", "ch_12345678", "tran_12345678", "pending", "pending",
                "000201", "https://api.pagar.me/pix/or_12345678", AGORA.plusSeconds(3600),
                "PENDENTE", "PIX gerado.", AGORA);
        return pagamento;
    }

    private static ContaVO conta() {
        try {
            StoneVO stone = new StoneVO(Ambiente.DEV, "acct_demo", "pk_test_demo",
                    "re_12345678", "sk_test_demo");
            Constructor<ContaVO> construtor = ContaVO.class.getDeclaredConstructor(StoneVO.class);
            construtor.setAccessible(true);
            return construtor.newInstance(stone);
        } catch (ReflectiveOperationException erro) {
            throw new AssertionError(erro);
        }
    }
}
