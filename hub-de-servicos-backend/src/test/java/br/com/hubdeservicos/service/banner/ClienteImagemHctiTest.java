package br.com.hubdeservicos.service.banner;

import static br.com.hubdeservicos.service.configuracao.AmbienteServicosService.Ambiente.DEV;
import static org.assertj.core.api.Assertions.*;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.*;
import static org.springframework.test.web.client.response.MockRestResponseCreators.*;

import br.com.hubdeservicos.service.configuracao.ConfiguracoesExternasService.HctiVO;
import java.net.SocketTimeoutException;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

class ClienteImagemHctiTest {
    private final RestClient.Builder builder = RestClient.builder();
    private final MockRestServiceServer servidor = MockRestServiceServer.bindTo(builder).build();
    private final ClienteImagemHcti cliente = new ClienteImagemHcti(builder.build());
    private final HctiVO conta = new HctiVO(DEV, "teste", "segredo", 50);
    private final ConteudoBanner.Jornada jornada = new ConteudoBanner.Jornada("20/01/2027", "17:00 às 01:00 (+1 dia)");
    private final ConteudoBanner.Dados dados = new ConteudoBanner.Dados(
            List.of("Garçom", "Cozinheira", "Barman", "Pizzaiolo"), List.of(jornada));
    private final ArteBanner.Arte arte = new ArteBanner().montar("Restaurante", dados);

    @Test
    void enviaSomenteHtmlSeguroEValidaUrlDeImagem() {
        servidor.expect(requestTo("https://hcti.io/v1/image")).andExpect(method(HttpMethod.POST))
                .andExpect(header("Authorization", "Basic dGVzdGU6c2VncmVkbw=="))
                .andExpect(jsonPath("$.html").value(arte.html())).andExpect(jsonPath("$.css").value(arte.css()))
                .andExpect(jsonPath("$.device_scale").value(3))
                .andRespond(withSuccess("{\"url\":\"https://hcti.io/v1/image/abc-123\"}", MediaType.APPLICATION_JSON));
        assertThat(cliente.gerar(conta, arte)).isEqualTo("https://hcti.io/v1/image/abc-123.png");
        assertThat(org.springframework.web.util.HtmlUtils.htmlUnescape(arte.html()))
                .contains("Garçom", "Cozinheira", "Barman", "+1 vaga", "20/01/2027", "(+1 dia)");
        servidor.verify();
    }

    @Test
    void escapaTextoDaVagaENaoAdicionaHorarioAusente() {
        var teste = new ConteudoBanner.Dados(List.of("<script>x</script>"), List.of());
        String html = new ArteBanner().montar("Empresa", teste).html();
        assertThat(html).contains("&lt;script&gt;").doesNotContain("<script>", "00:00");
    }

    @ParameterizedTest
    @ValueSource(strings = {"{}", "{\"url\":\"https://hcti.io.example/v1/image/abc\"}", "{\"url\":\"file:///tmp/banner\"}"})
    void rejeitaRespostaInvalida(String json) {
        servidor.expect(anything()).andRespond(withSuccess(json, MediaType.APPLICATION_JSON));
        assertThatThrownBy(() -> cliente.gerar(conta, arte)).hasMessage("HCTI_RESPOSTA_INVALIDA");
    }

    @Test
    void cotaNaoExpoeRespostaDoFornecedor() {
        servidor.expect(anything()).andRespond(withStatus(HttpStatus.TOO_MANY_REQUESTS).body("segredo"));
        assertThatThrownBy(() -> cliente.gerar(conta, arte)).hasMessage("HCTI_HTTP_429").hasNoCause();
    }

    @Test
    void timeoutNaoRepetePost() {
        servidor.expect(anything()).andRespond(withException(new SocketTimeoutException()));
        assertThatThrownBy(() -> cliente.gerar(conta, arte)).hasMessage("HCTI_RESULTADO_INCERTO");
        servidor.verify();
    }
}
