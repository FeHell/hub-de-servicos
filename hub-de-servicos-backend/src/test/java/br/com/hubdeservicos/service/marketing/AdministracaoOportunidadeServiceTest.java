package br.com.hubdeservicos.service.marketing;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import br.com.hubdeservicos.dto.marketing.OportunidadeAdminDTO.OportunidadeDetalheBean;
import br.com.hubdeservicos.entity.app.OportunidadeTrabalhoEntity;
import br.com.hubdeservicos.entity.app.PagamentoAnuncioEntity;
import br.com.hubdeservicos.entity.app.PagamentoAnuncioPixEntity;
import br.com.hubdeservicos.entity.app.ServicoContratadoEntity;
import br.com.hubdeservicos.entity.app.SituacaoPagamentoServico;
import br.com.hubdeservicos.entity.app.TipoServicoContratado;
import br.com.hubdeservicos.repository.aplicacao.AplicacaoRepository;
import br.com.hubdeservicos.repository.app.OportunidadeJornadaRepository;
import br.com.hubdeservicos.repository.app.OportunidadeTrabalhoRepository;
import br.com.hubdeservicos.repository.app.OportunidadeVagaRepository;
import br.com.hubdeservicos.repository.app.PagamentoAnuncioPixRepository;
import br.com.hubdeservicos.repository.app.PagamentoAnuncioRepository;
import br.com.hubdeservicos.repository.app.ServicoContratadoRepository;
import br.com.hubdeservicos.repository.usuario.UsuarioRepository;
import br.com.hubdeservicos.service.app.ClientePedidosPagarme;
import br.com.hubdeservicos.service.app.PagamentoAnuncioPersistencia;
import br.com.hubdeservicos.service.app.PagamentoAnuncioPixPersistencia;
import br.com.hubdeservicos.service.configuracao.AmbienteServicosService;
import br.com.hubdeservicos.service.configuracao.AmbienteServicosService.Ambiente;
import br.com.hubdeservicos.service.configuracao.ConfiguracoesExternasService.StoneVO;
import br.com.hubdeservicos.service.credenciamento.AutenticacaoPagarme;
import br.com.hubdeservicos.service.credenciamento.AutenticacaoPagarme.ContaVO;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.lang.reflect.Constructor;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

@ExtendWith(MockitoExtension.class)
class AdministracaoOportunidadeServiceTest {
    private static final UUID OPORTUNIDADE = UUID.fromString("11111111-1111-4111-8111-111111111111");
    private static final UUID USUARIO = UUID.fromString("22222222-2222-4222-8222-222222222222");
    private static final UUID APLICACAO = UUID.fromString("33333333-3333-4333-8333-333333333333");
    private static final UUID PAGAMENTO = UUID.fromString("44444444-4444-4444-8444-444444444444");
    private static final Instant AGORA = Instant.parse("2026-12-17T12:00:00Z");
    private static final Clock RELOGIO = Clock.fixed(AGORA, ZoneOffset.UTC);

    @Mock private OportunidadeTrabalhoRepository oportunidades;
    @Mock private OportunidadeVagaRepository vagas;
    @Mock private OportunidadeJornadaRepository jornadas;
    @Mock private ServicoContratadoRepository servicos;
    @Mock private PagamentoAnuncioRepository pagamentosCartao;
    @Mock private PagamentoAnuncioPixRepository pagamentosPix;
    @Mock private UsuarioRepository usuarios;
    @Mock private AplicacaoRepository aplicacoes;
    @Mock private AmbienteServicosService ambientes;
    @Mock private AutenticacaoPagarme autenticacaoPagarme;
    @Mock private ClientePedidosPagarme clientePagarme;
    @Mock private PagamentoAnuncioPixPersistencia persistenciaPix;
    @Mock private PagamentoAnuncioPersistencia persistenciaCartao;

    private AdministracaoOportunidadeService servico;

    @BeforeEach
    void preparar() {
        var real = new AdministracaoOportunidadeService(oportunidades, vagas, jornadas, servicos,
                pagamentosCartao, pagamentosPix, usuarios, aplicacoes, ambientes, autenticacaoPagarme,
                clientePagarme, persistenciaPix, persistenciaCartao, RELOGIO);
        servico = spy(real);
        lenient().when(ambientes.atual()).thenReturn(Ambiente.DEV);
        lenient().when(autenticacaoPagarme.selecionarConta()).thenReturn(conta(Ambiente.DEV));
        lenient().doReturn(new OportunidadeDetalheBean(OPORTUNIDADE, AGORA, AGORA, null, null, List.of(), null,
                List.of(), List.of(), null)).when(servico).consultar(OPORTUNIDADE);
        lenient().when(oportunidades.findById(OPORTUNIDADE)).thenReturn(Optional.of(oportunidade()));
    }

    @Test
    void estornaPagamentoPixPagoEAtualizaLocalmente() {
        var pagamento = pagamentoPix("PAGO", "DEV", "ch_12345678");
        prepararPix(pagamento);
        when(clientePagarme.estornarCobranca(any(), eq("ch_12345678")))
                .thenReturn(new ClientePedidosPagarme.CobrancaPixRemota(
                        "ch_12345678", "canceled", "tran_12345678", "refunded", null, null, null, null));

        servico.estornar(OPORTUNIDADE);

        verify(clientePagarme).estornarCobranca(any(), eq("ch_12345678"));
        verify(persistenciaPix).atualizarSituacao(eq(PAGAMENTO), eq("ESTORNADO"), any(), eq("ch_12345678"),
                any(), any(), any(), any(), any(), any(), any(), any(), any(), any());
        verify(persistenciaCartao, never()).atualizar(any(), any(), any(), any(), any(), any(), any(), any());
    }

    @Test
    void estornaPagamentoCartaoPagoConsultandoACobrancaDoPedido() {
        var pagamento = pagamentoCartao("PAGO", "DEV");
        prepararCartao(pagamento);
        when(clientePagarme.consultarPedido(any(), eq("or_12345678")))
                .thenReturn(new ClientePedidosPagarme.PedidoRemoto("or_12345678", "paid", "ch_87654321", ""));
        when(clientePagarme.estornarCobranca(any(), eq("ch_87654321")))
                .thenReturn(new ClientePedidosPagarme.CobrancaPixRemota(
                        "ch_87654321", "canceled", "tran_87654321", "refunded", null, null, null, null));

        servico.estornar(OPORTUNIDADE);

        verify(persistenciaCartao).atualizar(eq(PAGAMENTO), eq(USUARIO), eq(APLICACAO), eq("ESTORNADO"),
                eq("or_12345678"), eq("refunded"), any(), eq(AGORA));
        verify(persistenciaPix, never()).atualizarSituacao(any(), any(), any(), any(), any(), any(), any(),
                any(), any(), any(), any(), any(), any(), any());
    }

    @Test
    void recusaEstornoQuandoPagamentoNaoEstaPago() {
        prepararPix(pagamentoPix("PENDENTE", "DEV", "ch_12345678"));

        assertThatThrownBy(() -> servico.estornar(OPORTUNIDADE))
                .isInstanceOf(ResponseStatusException.class)
                .extracting(excecao -> ((ResponseStatusException) excecao).getStatusCode())
                .isEqualTo(HttpStatus.CONFLICT);
        verify(clientePagarme, never()).estornarCobranca(any(), any());
        verify(persistenciaPix, never()).atualizarSituacao(any(), any(), any(), any(), any(), any(), any(),
                any(), any(), any(), any(), any(), any(), any());
    }

    @Test
    void recusaEstornoQuandoAmbienteDivergeDoDevModeGlobal() {
        prepararPix(pagamentoPix("PAGO", "PROD", "ch_12345678"));

        assertThatThrownBy(() -> servico.estornar(OPORTUNIDADE))
                .isInstanceOf(ResponseStatusException.class)
                .extracting(excecao -> ((ResponseStatusException) excecao).getStatusCode())
                .isEqualTo(HttpStatus.CONFLICT);
        verify(clientePagarme, never()).estornarCobranca(any(), any());
    }

    @Test
    void falhaDoProvedorViraBadGatewaySemAtualizacaoLocal() {
        prepararPix(pagamentoPix("PAGO", "DEV", "ch_12345678"));
        when(clientePagarme.estornarCobranca(any(), eq("ch_12345678")))
                .thenThrow(new ClientePedidosPagarme.FalhaPagarme(502, "indisponível"));

        assertThatThrownBy(() -> servico.estornar(OPORTUNIDADE))
                .isInstanceOf(ResponseStatusException.class)
                .extracting(excecao -> ((ResponseStatusException) excecao).getStatusCode())
                .isEqualTo(HttpStatus.BAD_GATEWAY);
        verify(persistenciaPix, never()).atualizarSituacao(any(), any(), any(), any(), any(), any(), any(),
                any(), any(), any(), any(), any(), any(), any());
    }

    private void prepararPix(PagamentoAnuncioPixEntity pagamento) {
        lenient().when(pagamentosPix.findById(PAGAMENTO)).thenReturn(Optional.of(pagamento));
        lenient().when(servicos.findByIdOportunidadeOrderByTipoServicoAscSequenciaAsc(OPORTUNIDADE))
                .thenReturn(List.of(servico(null, PAGAMENTO)));
    }

    private void prepararCartao(PagamentoAnuncioEntity pagamento) {
        lenient().when(pagamentosCartao.findById(PAGAMENTO)).thenReturn(Optional.of(pagamento));
        lenient().when(servicos.findByIdOportunidadeOrderByTipoServicoAscSequenciaAsc(OPORTUNIDADE))
                .thenReturn(List.of(servico(PAGAMENTO, null)));
    }

    private static OportunidadeTrabalhoEntity oportunidade() {
        return new OportunidadeTrabalhoEntity(OPORTUNIDADE, USUARIO, APLICACAO, null, null, null, null, AGORA);
    }

    private static ServicoContratadoEntity servico(UUID idPagamentoCartao, UUID idPagamentoPix) {
        return new ServicoContratadoEntity(UUID.randomUUID(), OPORTUNIDADE, USUARIO,
                TipoServicoContratado.PUSH, (short) 1, idPagamentoCartao, idPagamentoPix, 500,
                SituacaoPagamentoServico.PAGO, AGORA, null, AGORA);
    }

    private static PagamentoAnuncioPixEntity pagamentoPix(String status, String ambiente, String idCobranca) {
        var pagamento = new PagamentoAnuncioPixEntity(PAGAMENTO, USUARIO, APLICACAO, "a".repeat(64),
                ambiente, 500, 500, 700, "re_12345678", new ObjectMapper().createObjectNode(),
                AGORA.plusSeconds(3600), AGORA);
        pagamento.atualizarSituacao(status, "or_12345678", idCobranca, "tran_12345678", null, "paid", "paid",
                null, null, null, "ok", null, AGORA);
        return pagamento;
    }

    private static PagamentoAnuncioEntity pagamentoCartao(String status, String ambiente) {
        var pagamento = new PagamentoAnuncioEntity(PAGAMENTO, USUARIO, APLICACAO, "a".repeat(64), ambiente,
                500, 500, 700, "cus_12345678", "card_12345678", "visa", "4242", "re_12345678",
                new ObjectMapper().createObjectNode(), AGORA);
        pagamento.atualizarResultado(status, "or_12345678", "paid", "ok", AGORA);
        return pagamento;
    }

    private static ContaVO conta(Ambiente ambiente) {
        try {
            var stone = new StoneVO(ambiente, "acct_demo", "pk_test_demo", "re_12345678", "sk_test_demo");
            Constructor<ContaVO> construtor = ContaVO.class.getDeclaredConstructor(StoneVO.class);
            construtor.setAccessible(true);
            return construtor.newInstance(stone);
        } catch (ReflectiveOperationException erro) {
            throw new AssertionError(erro);
        }
    }
}
