package br.com.hubdeservicos.service.app;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.headerDoesNotExist;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;

import br.com.hubdeservicos.service.configuracao.AmbienteServicosService.Ambiente;
import br.com.hubdeservicos.service.configuracao.ConfiguracoesExternasService.StoneVO;
import br.com.hubdeservicos.dto.cartao.CartoesTokenizacaoDTO.CartaoParaTokenizarDTO;
import br.com.hubdeservicos.service.credenciamento.AutenticacaoPagarme.ContaVO;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.lang.reflect.Constructor;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

class ClienteCartoesPagarmeTest {
    private static final String CUSTOMER = "cus_12345678";
    private final RestClient.Builder builder = RestClient.builder();
    private final MockRestServiceServer servidor = MockRestServiceServer.bindTo(builder).build();
    private final ClienteCartoesPagarme cliente = new ClienteCartoesPagarme(builder.build(), new ObjectMapper());

    @Test
    void listaArrayDataEDevolveSomenteResumoSeguro() {
        servidor.expect(requestTo(ClienteCartoesPagarme.ORIGEM + "/customers/" + CUSTOMER + "/cards?size=100"))
                .andExpect(method(HttpMethod.GET))
                .andExpect(header("Authorization", "Basic " + java.util.Base64.getEncoder()
                        .encodeToString("sk_test_demo:".getBytes(StandardCharsets.UTF_8))))
                .andRespond(withSuccess("{\"data\":[{\"id\":\"card_12345678\",\"brand\":\"Visa\",\"last_four_digits\":\"4242\",\"number\":\"4242424242424242\",\"cvv\":\"123\"}]}", MediaType.APPLICATION_JSON));

        var cartoes = cliente.listar(conta(), CUSTOMER);

        assertThat(cartoes).containsExactly(new br.com.hubdeservicos.dto.cartao.CartoesTokenizacaoDTO.CartaoResumoDTO(
                "card_12345678", "Visa", "4242"));
        servidor.verify();
    }

    @Test
    void percorreCursorParaListarTodosOsCartoes() {
        String rota = ClienteCartoesPagarme.ORIGEM + "/customers/" + CUSTOMER + "/cards";
        servidor.expect(requestTo(rota + "?size=100"))
                .andRespond(withSuccess("{\"data\":[{\"id\":\"card_12345678\",\"brand\":\"Visa\",\"last_four_digits\":\"4242\"}],\"paging\":{\"forward_cursor\":\"proxima-pagina\"}}", MediaType.APPLICATION_JSON));
        servidor.expect(requestTo(rota + "?size=100&forward_cursor=proxima-pagina"))
                .andRespond(withSuccess("{\"data\":[{\"id\":\"card_87654321\",\"brand\":\"Mastercard\",\"last_four_digits\":\"1234\"}],\"paging\":{\"forward_cursor\":null}}", MediaType.APPLICATION_JSON));

        assertThat(cliente.listar(conta(), CUSTOMER)).extracting("id")
                .containsExactly("card_12345678", "card_87654321");
        servidor.verify();
    }

    @Test
    void excluiCartaoNaRotaDaCarteira() {
        servidor.expect(requestTo(ClienteCartoesPagarme.ORIGEM + "/customers/" + CUSTOMER + "/cards/card_12345678"))
                .andExpect(method(HttpMethod.DELETE)).andRespond(withSuccess());
        cliente.excluir(conta(), CUSTOMER, "card_12345678");
        servidor.verify();
    }

    @Test
    void criaCartaoEnviandoSomenteToken() {
        servidor.expect(requestTo(ClienteCartoesPagarme.ORIGEM + "/customers/" + CUSTOMER + "/cards"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(org.springframework.test.web.client.match.MockRestRequestMatchers.content()
                        .json("{\"token\":\"token_12345678\"}"))
                .andRespond(withSuccess("{\"id\":\"card_12345678\",\"brand\":\"Visa\",\"last_four_digits\":\"4242\"}", MediaType.APPLICATION_JSON));
        assertThat(cliente.criar(conta(), CUSTOMER, "token_12345678").ultimosQuatro()).isEqualTo("4242");
        servidor.verify();
    }

    @Test
    void tokenizaCartaoComChavePublicaEEnviaDadosSomenteAoEndpointDeTokens() {
        servidor.expect(requestTo(ClienteCartoesPagarme.ORIGEM + "/tokens?appId=pk_test_demo"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(headerDoesNotExist("Authorization"))
                .andExpect(header("Content-Type", "application/json"))
                .andExpect(org.springframework.test.web.client.match.MockRestRequestMatchers.content().json("""
                        {"type":"card","card":{"number":"4111111111111111","holder_name":"Teste Titular",
                        "holder_document":"32359813811","exp_month":"11","exp_year":"29","cvv":"123","label":"Conecta Cheff"}}
                        """))
                .andRespond(withSuccess("{\"id\":\"token_12345678\"}", MediaType.APPLICATION_JSON));
        var dados = new CartaoParaTokenizarDTO("4111111111111111", "Teste Titular", "32359813811",
                "11", "29", "123", "Conecta Cheff");

        assertThat(cliente.tokenizar(conta(), dados)).isEqualTo("token_12345678");
        servidor.verify();
    }

    @Test
    void informaStatusSeguroQuandoPagarmeRecusaCriacao() {
        servidor.expect(requestTo(ClienteCartoesPagarme.ORIGEM + "/customers/" + CUSTOMER + "/cards"))
                .andExpect(method(HttpMethod.POST))
                .andRespond(withStatus(HttpStatus.UNPROCESSABLE_ENTITY)
                        .contentType(MediaType.APPLICATION_JSON).body("{\"message\":\"dados sensíveis omitidos\"}"));

        org.assertj.core.api.Assertions.assertThatThrownBy(() -> cliente.criar(conta(), CUSTOMER, "token_12345678"))
                .hasMessageContaining("HTTP 422")
                .hasMessageNotContaining("dados sensíveis omitidos");
        servidor.verify();
    }

    private static ContaVO conta() {
        try {
            StoneVO stone = new StoneVO(Ambiente.DEV, "acct_demo", "pk_test_demo", null, "sk_test_demo");
            Constructor<ContaVO> construtor = ContaVO.class.getDeclaredConstructor(StoneVO.class);
            construtor.setAccessible(true);
            return construtor.newInstance(stone);
        } catch (ReflectiveOperationException erro) {
            throw new AssertionError(erro);
        }
    }
}
