package br.com.hubdeservicos.service.banner;

import br.com.hubdeservicos.service.banner.ArteBanner.Arte;
import br.com.hubdeservicos.service.configuracao.ConfiguracoesExternasService.HctiVO;
import com.fasterxml.jackson.databind.JsonNode;
import java.net.http.HttpClient;
import java.time.Duration;
import java.util.Map;
import java.util.regex.Pattern;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

@Component
public class ClienteImagemHcti {
    private static final Pattern URL = Pattern.compile("https://hcti[.]io/v1/image/[a-zA-Z0-9_-]{1,100}([.]png)?");
    private final RestClient cliente;

    @Autowired
    public ClienteImagemHcti() {
        var http = HttpClient.newBuilder().followRedirects(HttpClient.Redirect.NEVER)
                .connectTimeout(Duration.ofSeconds(4)).build();
        var factory = new JdkClientHttpRequestFactory(http);
        factory.setReadTimeout(Duration.ofSeconds(25));
        this.cliente = RestClient.builder().requestFactory(factory).build();
    }

    ClienteImagemHcti(RestClient cliente) {
        this.cliente = cliente;
    }

    public static class Falha extends RuntimeException {
        public Falha(String motivo) { super(motivo); }
    }

    public String gerar(HctiVO conta, Arte arte) {
        try {
            var resposta = cliente.post().uri("https://hcti.io/v1/image")
                    .headers(h -> h.setBasicAuth(conta.apiId(), conta.apiKey()))
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(Map.of("html", arte.html(), "css", arte.css(), "selector", "article",
                            "viewport_width", 352, "viewport_height", 188, "device_scale", 3))
                    .retrieve().onStatus(s -> !s.is2xxSuccessful(), (req, res) -> {
                        int status = res.getStatusCode().value();
                        throw new Falha("HCTI_HTTP_" + status);
                    }).body(JsonNode.class);
            String url = resposta == null ? "" : resposta.path("url").asText("");
            if (!valida(url)) throw new Falha("HCTI_RESPOSTA_INVALIDA");
            return url.endsWith(".png") ? url : url + ".png";
        } catch (RestClientException erro) {
            // Uma resposta perdida pode ter consumido um crédito. Não repetir o POST às cegas.
            throw new Falha("HCTI_RESULTADO_INCERTO");
        }
    }

    public static boolean valida(String url) {
        return url != null && URL.matcher(url).matches();
    }
}
