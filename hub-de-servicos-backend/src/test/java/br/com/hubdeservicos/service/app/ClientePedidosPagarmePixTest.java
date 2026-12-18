package br.com.hubdeservicos.service.app;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.content;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import br.com.hubdeservicos.entity.usuario.StatusUsuario;
import br.com.hubdeservicos.entity.app.PagamentoAnuncioPixEntity;
import br.com.hubdeservicos.entity.usuario.UsuarioEntity;
import br.com.hubdeservicos.dto.app.PagamentoAnuncioDTO.EnderecoCobranca;
import br.com.hubdeservicos.service.configuracao.AmbienteServicosService.Ambiente;
import br.com.hubdeservicos.service.configuracao.ConfiguracoesExternasService.StoneVO;
import br.com.hubdeservicos.service.credenciamento.AutenticacaoPagarme.ContaVO;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.lang.reflect.Constructor;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

class ClientePedidosPagarmePixTest {
    private static final String ORIGEM = "https://api.pagar.me/core/v5";
    private static final UUID PAGAMENTO = UUID.fromString("6f1c2b4a-9e4f-4f3f-8f61-2a3b4c5d6e7f");

    private final RestClient.Builder builder = RestClient.builder();
    private final MockRestServiceServer servidor = MockRestServiceServer.bindTo(builder).build();
    private final ObjectMapper json = new ObjectMapper();
    private final ClientePedidosPagarme cliente = new ClientePedidosPagarme(builder.build(), json);

    @Test
    void criaPedidoPixComSplitParaRecebedorEDevolveQrCode() {
        servidor.expect(requestTo(ORIGEM + "/orders"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(header("Authorization", "Basic " + java.util.Base64.getEncoder()
                        .encodeToString("sk_test_demo:".getBytes(StandardCharsets.UTF_8))))
                .andExpect(header("Idempotency-Key", PAGAMENTO.toString()))
                .andExpect(content().json("""
                        {"code":"hub-pix-%s","customer":{"name":"Empresa Teste","email":"empresa@example.test",
                        "document":"32359813811","document_type":"CPF","type":"individual",
                        "phones":{"mobile_phone":{"country_code":"55","area_code":"11","number":"988887777"}},
                        "address":{"line_1":"123, Rua Teste, Centro","line_2":"Sala 2","zip_code":"01001000",
                        "city":"São Paulo","state":"SP","country":"BR"}},
                        "items":[{"amount":2500,"quantity":1}],
                        "payments":[{"payment_method":"pix","pix":{"expires_in":3600},
                        "split":[{"amount":100,"type":"percentage","recipient_id":"re_12345678"}]}],
                        "closed":true}
                        """.formatted(PAGAMENTO)))
                .andRespond(withSuccess("""
                        {"id":"or_12345678","code":"hub-pix-%s","status":"pending",
                        "charges":[{"id":"ch_12345678","status":"pending","last_transaction":
                        {"id":"tran_12345678","status":"waiting_payment","qr_code":"00020126580014BR.GOV.BCB.PIX",
                        "qr_code_url":"https://api.pagar.me/pix/or_12345678","end_to_end_id":"E12345678202612131400",
                        "expires_at":"2026-12-13T18:00:00Z"}}]}
                        """.formatted(PAGAMENTO), MediaType.APPLICATION_JSON));

        var remoto = cliente.criarPedidoPix(conta(), pagamento(), usuario(), "32359813811", endereco(), 3600);

        assertThat(remoto.id()).isEqualTo("or_12345678");
        assertThat(remoto.codigo()).isEqualTo("hub-pix-" + PAGAMENTO);
        assertThat(remoto.status()).isEqualTo("pending");
        assertThat(remoto.idCobranca()).isEqualTo("ch_12345678");
        assertThat(remoto.idTransacao()).isEqualTo("tran_12345678");
        assertThat(remoto.qrCode()).startsWith("000201");
        assertThat(remoto.qrCodeUrl()).isEqualTo("https://api.pagar.me/pix/or_12345678");
        assertThat(remoto.endToEndId()).isEqualTo("E12345678202612131400");
        assertThat(remoto.expiraEm()).isEqualTo(Instant.parse("2026-12-13T18:00:00Z"));
        servidor.verify();
    }

    @Test
    void consultaPedidoPixPago() {
        servidor.expect(requestTo(ORIGEM + "/orders/or_12345678"))
                .andExpect(method(HttpMethod.GET))
                .andRespond(withSuccess("""
                        {"id":"or_12345678","status":"paid","charges":[{"id":"ch_12345678","status":"paid",
                        "last_transaction":{"id":"tran_12345678","status":"paid","qr_code":"000201"}}]}
                        """, MediaType.APPLICATION_JSON));

        var remoto = cliente.consultarPedidoPix(conta(), "or_12345678");

        assertThat(remoto.status()).isEqualTo("paid");
        assertThat(remoto.statusCobranca()).isEqualTo("paid");
        assertThat(remoto.statusTransacao()).isEqualTo("paid");
        servidor.verify();
    }

    @Test
    void consultaPedidoDeCartaoDevolveIdDaCobranca() {
        servidor.expect(requestTo(ORIGEM + "/orders/or_12345678"))
                .andExpect(method(HttpMethod.GET))
                .andRespond(withSuccess("""
                        {"id":"or_12345678","status":"paid","charges":[{"id":"ch_12345678","status":"paid",
                        "last_transaction":{"id":"tran_12345678","status":"paid"}}]}
                        """, MediaType.APPLICATION_JSON));

        var remoto = cliente.consultarPedido(conta(), "or_12345678");

        assertThat(remoto.id()).isEqualTo("or_12345678");
        assertThat(remoto.status()).isEqualTo("paid");
        assertThat(remoto.idCobranca()).isEqualTo("ch_12345678");
        servidor.verify();
    }

    @Test
    void estornaCobrancaComDeleteEInterpretaCanceladaComReembolso() {
        servidor.expect(requestTo(ORIGEM + "/charges/ch_12345678"))
                .andExpect(method(HttpMethod.DELETE))
                .andExpect(header("Authorization", "Basic " + java.util.Base64.getEncoder()
                        .encodeToString("sk_test_demo:".getBytes(StandardCharsets.UTF_8))))
                .andRespond(withSuccess("""
                        {"id":"ch_12345678","status":"canceled","canceled_amount":2500,
                        "last_transaction":{"id":"tran_12345678","status":"refunded"}}
                        """, MediaType.APPLICATION_JSON));

        var retorno = cliente.estornarCobranca(conta(), "ch_12345678");

        assertThat(retorno.id()).isEqualTo("ch_12345678");
        assertThat(retorno.status()).isEqualTo("canceled");
        assertThat(retorno.statusTransacao()).isEqualTo("refunded");
        servidor.verify();
    }

    @Test
    void recusaEstornoDeCobrancaForaDoPadraoAntesDeChamarProvedor() {
        assertThatThrownBy(() -> cliente.estornarCobranca(conta(), "../../pedidos"))
                .isInstanceOf(ClientePedidosPagarme.FalhaPagarme.class)
                .hasMessageContaining("inválido");
    }

    @Test
    void recusaIdentificadorDePedidoForaDoPadraoAntesDeChamarProvedor() {
        assertThatThrownBy(() -> cliente.consultarPedidoPix(conta(), "../../clientes"))
                .isInstanceOf(ClientePedidosPagarme.FalhaPagarme.class)
                .hasMessageContaining("inválido");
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

    private PagamentoAnuncioPixEntity pagamento() {
        Instant agora = Instant.parse("2026-12-13T17:00:00Z");
        return new PagamentoAnuncioPixEntity(PAGAMENTO, UUID.randomUUID(), UUID.randomUUID(),
                "a".repeat(64), "DEV", 2500, 1000, 1500, "re_12345678",
                json.createObjectNode(), agora.plusSeconds(3600), agora);
    }

    private static UsuarioEntity usuario() {
        var usuario = new UsuarioEntity("empresa@example.test", "hash", "empresa@example.test",
                StatusUsuario.ATIVO);
        usuario.atualizarNome("Empresa Teste");
        usuario.atualizarTelefone("+5511988887777");
        return usuario;
    }

    private static EnderecoCobranca endereco() {
        return new EnderecoCobranca("01001000", "Rua Teste", "123", "Sala 2", "Centro", "São Paulo", "SP");
    }
}
