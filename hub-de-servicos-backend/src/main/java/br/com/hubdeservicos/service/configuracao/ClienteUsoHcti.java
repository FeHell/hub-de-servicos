package br.com.hubdeservicos.service.configuracao;

import br.com.hubdeservicos.dto.configuracao.CreditosHctiBean;
import br.com.hubdeservicos.service.configuracao.ConfiguracoesExternasService.HctiVO;
import com.fasterxml.jackson.databind.JsonNode;
import java.net.http.HttpClient;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.format.DateTimeParseException;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.server.ResponseStatusException;

@Component
public class ClienteUsoHcti {
    private final RestClient cliente;
    private final Clock relogio;

    @Autowired
    public ClienteUsoHcti(Clock relogio) {
        this(criarCliente(), relogio);
    }

    ClienteUsoHcti(RestClient cliente, Clock relogio) {
        this.cliente = cliente;
        this.relogio = relogio;
    }

    private static RestClient criarCliente() {
        var http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(3))
                .followRedirects(HttpClient.Redirect.NEVER).build();
        var factory = new JdkClientHttpRequestFactory(http);
        factory.setReadTimeout(Duration.ofSeconds(8));
        return RestClient.builder().requestFactory(factory).build();
    }

    public CreditosHctiBean consultar(HctiVO configuracao) {
        try {
            var resposta = cliente.get().uri("https://hcti.io/v1/usage")
                    .headers(headers -> headers.setBasicAuth(configuracao.apiId(), configuracao.apiKey()))
                    .accept(MediaType.APPLICATION_JSON).retrieve()
                    .onStatus(status -> !status.is2xxSuccessful(), (pedido, retorno) -> {
                        String mensagem = switch (retorno.getStatusCode().value()) {
                            case 401 -> "Credenciais recusadas pelo HCTI. Confira o API ID e a API Key.";
                            case 403 -> "A chave não tem acesso ao consumo. Confira a permissão usage:read no HCTI.";
                            case 429 -> "Limite do HCTI atingido. Confira o plano e tente novamente mais tarde.";
                            default -> "O HCTI não pôde atender à consulta. Tente novamente mais tarde.";
                        };
                        throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, mensagem);
                    }).body(JsonNode.class);
            return resumir(resposta, configuracao.cota());
        } catch (ResourceAccessException erro) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                    "Não foi possível conectar ao HCTI. Tente novamente.");
        } catch (RestClientException | DateTimeParseException erro) {
            throw respostaInvalida();
        }
    }

    private CreditosHctiBean resumir(JsonNode resposta, Integer cota) {
        if (resposta == null || !resposta.path("per_billing_period").isArray()) {
            throw respostaInvalida();
        }
        var resumo = new CreditosHctiBean();
        resumo.setCota(cota);
        Instant agora = relogio.instant();
        // O HCTI ordena os ciclos do mais antigo ao mais recente. Um fim nulo indica ciclo aberto.
        var ciclos = resposta.get("per_billing_period");
        for (int i = ciclos.size() - 1; i >= 0; i--) {
            var ciclo = ciclos.get(i);
            Instant inicio = Instant.parse(ciclo.path("start").asText());
            Instant fim = ciclo.path("end").isNull() ? null : Instant.parse(ciclo.path("end").asText());
            if (agora.isBefore(inicio) || (fim != null && !agora.isBefore(fim))) {
                continue;
            }
            var total = ciclo.path("total_images");
            if (!total.isIntegralNumber() || !total.canConvertToLong() || total.longValue() < 0) {
                throw respostaInvalida();
            }
            resumo.setInicio(inicio);
            resumo.setFim(fim);
            resumo.setConsumidos(total.longValue());
            if (cota != null) {
                resumo.setDisponiveis(Math.max(0L, cota - total.longValue()));
            }
            break;
        }
        return resumo;
    }

    private static ResponseStatusException respostaInvalida() {
        var erro = new ResponseStatusException(HttpStatus.BAD_GATEWAY,
                "O HCTI retornou dados de consumo inválidos. Tente novamente.");
        return erro;
    }
}
