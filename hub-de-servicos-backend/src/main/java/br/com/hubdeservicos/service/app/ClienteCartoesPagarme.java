package br.com.hubdeservicos.service.app;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.util.UriUtils;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import br.com.hubdeservicos.dto.cartao.CartoesTokenizacaoDTO.CartaoParaTokenizarDTO;
import br.com.hubdeservicos.dto.cartao.CartoesTokenizacaoDTO.CartaoResumoDTO;
import br.com.hubdeservicos.service.credenciamento.AutenticacaoPagarme.ContaVO;

@Component
public class ClienteCartoesPagarme {
    static final String ORIGEM = "https://api.pagar.me/core/v5";
    private static final Pattern CUSTOMER_ID = Pattern.compile("cus_[A-Za-z0-9_-]{1,76}");
    private static final Pattern CARTAO_ID = Pattern.compile("card_[A-Za-z0-9_-]{1,74}");

    private final RestClient cliente;
    private final ObjectMapper json;

    @Autowired
    public ClienteCartoesPagarme(ObjectMapper json) {
        this(RestClient.builder().build(), json);
    }

    ClienteCartoesPagarme(RestClient cliente, ObjectMapper json) {
        this.cliente = cliente;
        this.json = json;
    }

    public String tokenizar(ContaVO conta, CartaoParaTokenizarDTO dados) {
        String publicKey = conta.getPublicKey();
        boolean chavePublicaValida = publicKey != null && (conta.getAmbiente().name().equals("DEV")
                ? publicKey.matches("pk_test_[A-Za-z0-9_-]+")
                : publicKey.matches("pk_[A-Za-z0-9_-]+") && !publicKey.startsWith("pk_test_"));
        if (!chavePublicaValida) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                    "Chave pública Pagar.me indisponível para o ambiente selecionado.");
        }
        try {
            Map<String, Object> cartao = new LinkedHashMap<>();
            cartao.put("number", dados.number());
            cartao.put("holder_name", dados.holderName());
            cartao.put("holder_document", dados.holderDocument());
            cartao.put("exp_month", dados.expMonth());
            cartao.put("exp_year", dados.expYear());
            cartao.put("cvv", dados.cvv());
            if (dados.label() != null && !dados.label().isBlank()) cartao.put("label", dados.label());
            String corpo = json.writeValueAsString(Map.of("type", "card", "card", cartao));
            String rota = "/tokens?appId=" + UriUtils.encodeQueryParam(publicKey, StandardCharsets.UTF_8);
            String resposta = cliente.post().uri(ORIGEM + rota)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(corpo)
                    .exchange((requisicao, response) -> {
                        String corpoResposta = new String(response.getBody().readAllBytes(), StandardCharsets.UTF_8);
                        if (!response.getStatusCode().is2xxSuccessful()) {
                            throw falhaTokenizacao(response.getStatusCode().value(), corpoResposta);
                        }
                        return corpoResposta;
                    });
            String token = texto(json.readTree(resposta == null ? "{}" : resposta), "id");
            if (!token.matches("token_[A-Za-z0-9_-]{8,200}")) {
                throw indisponivelTokenizacao();
            }
            return token;
        } catch (ResponseStatusException erro) {
            throw erro;
        } catch (Exception erro) {
            throw indisponivelTokenizacao();
        }
    }

    private ResponseStatusException falhaTokenizacao(int status, String corpo) {
        try {
            JsonNode errosCartao = json.readTree(corpo).path("errors").path("card");
            if (errosCartao.isArray()) {
                for (JsonNode mensagem : errosCartao) {
                    if (mensagem.asText().toLowerCase(java.util.Locale.ROOT).contains("card expired")) {
                        return new ResponseStatusException(HttpStatus.UNPROCESSABLE_ENTITY, "Cartão vencido.");
                    }
                }
            } else if (errosCartao.asText().toLowerCase(java.util.Locale.ROOT).contains("card expired")) {
                return new ResponseStatusException(HttpStatus.UNPROCESSABLE_ENTITY, "Cartão vencido.");
            }
        } catch (Exception ignorado) {
            // Nunca propaga o corpo bruto do provedor, pois a falha pode conter dados sensíveis.
        }
        if (status == 401 || status == 403) {
            return new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                    "Pagar.me não autorizou a tokenização; confira a chave pública e a conta configurada.");
        }
        return new ResponseStatusException(HttpStatus.UNPROCESSABLE_ENTITY,
                "Pagar.me recusou os dados do cartão (HTTP " + status + ").");
    }

    private static ResponseStatusException indisponivelTokenizacao() {
        return new ResponseStatusException(HttpStatus.BAD_GATEWAY,
                "Não foi possível tokenizar o cartão com a Pagar.me.");
    }

    public CartaoResumoDTO criar(ContaVO conta, String idCustomer, String token) {
        validarCustomer(idCustomer);
        try {
            String corpo = json.writeValueAsString(java.util.Map.of("token", token));
            String resposta = requisitar(conta, HttpMethod.POST, rotaCustomer(idCustomer) + "/cards", corpo);
            return cartao(json.readTree(resposta));
        } catch (ResponseStatusException erro) {
            throw erro;
        } catch (Exception erro) {
            throw indisponivel();
        }
    }

    public String criarCustomer(ContaVO conta, String corpo) {
        try {
            String resposta = requisitar(conta, HttpMethod.POST, "/customers", corpo);
            String customerId = texto(json.readTree(resposta), "id");
            validarCustomer(customerId);
            return customerId;
        } catch (ResponseStatusException erro) {
            throw erro;
        } catch (Exception erro) {
            throw indisponivel();
        }
    }

    public List<CartaoResumoDTO> listar(ContaVO conta, String idCustomer) {
        validarCustomer(idCustomer);
        try {
            List<CartaoResumoDTO> resultado = new ArrayList<>();
            java.util.Set<String> cursores = new java.util.HashSet<>();
            String cursor = null;
            do {
                String rota = rotaCustomer(idCustomer) + "/cards?size=100";
                if (cursor != null) {
                    rota += "&forward_cursor=" + UriUtils.encodeQueryParam(cursor, StandardCharsets.UTF_8);
                }
                JsonNode raiz = json.readTree(requisitar(conta, HttpMethod.GET, rota, null));
                JsonNode dados = raiz.isArray() ? raiz : raiz.path("data");
                if (!dados.isArray()) {
                    throw indisponivel();
                }
                for (JsonNode item : dados) {
                    resultado.add(cartao(item));
                }
                JsonNode proximoCursor = raiz.path("paging").path("forward_cursor");
                String proximo = proximoCursor.isTextual() ? proximoCursor.asText() : null;
                if (proximo != null && !proximo.isBlank() && !cursores.add(proximo)) {
                    throw indisponivel();
                }
                cursor = proximo != null && !proximo.isBlank() ? proximo : null;
            } while (cursor != null);
            return List.copyOf(resultado);
        } catch (ResponseStatusException erro) {
            throw erro;
        } catch (Exception erro) {
            throw indisponivel();
        }
    }

    public void excluir(ContaVO conta, String idCustomer, String idCartao) {
        validarCustomer(idCustomer);
        validarCartao(idCartao);
        requisitar(conta, HttpMethod.DELETE, rotaCustomer(idCustomer) + "/cards/"
                + UriUtils.encodePathSegment(idCartao, StandardCharsets.UTF_8), null);
    }

    private String requisitar(ContaVO conta, HttpMethod metodo, String rota, String corpo) {
        try {
            var requisicao = cliente.method(metodo).uri(ORIGEM + rota)
                    .headers(conta::aplicarAutenticacao).accept(MediaType.APPLICATION_JSON);
            if (corpo != null) {
                requisicao.contentType(MediaType.APPLICATION_JSON);
            }
            String resposta = corpo == null
                    ? requisicao.retrieve().body(String.class)
                    : requisicao.body(corpo).retrieve().body(String.class);
            return resposta == null ? "{}" : resposta;
        } catch (RestClientResponseException erro) {
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY,
                    "Pagar.me respondeu HTTP " + erro.getStatusCode().value() + " ao processar a carteira.");
        } catch (Exception erro) {
            throw indisponivel();
        }
    }

    private CartaoResumoDTO cartao(JsonNode jsonCartao) {
        String id = texto(jsonCartao, "id");
        String bandeira = jsonCartao.path("brand").asText("Cartão");
        String ultimosQuatro = texto(jsonCartao, "last_four_digits");
        validarCartao(id);
        if (!ultimosQuatro.matches("[0-9]{4}")) {
            throw indisponivel();
        }
        CartaoResumoDTO resumo = new CartaoResumoDTO(id, bandeira.substring(0, Math.min(40, bandeira.length())), ultimosQuatro);
        return resumo;
    }

    private static String texto(JsonNode objeto, String campo) {
        JsonNode valor = objeto.get(campo);
        return valor == null || valor.isNull() ? "" : valor.asText();
    }

    private static String rotaCustomer(String idCustomer) {
        return "/customers/" + UriUtils.encodePathSegment(idCustomer, StandardCharsets.UTF_8);
    }

    private static void validarCustomer(String idCustomer) {
        if (idCustomer == null || !CUSTOMER_ID.matcher(idCustomer).matches()) {
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Identificador da carteira Pagar.me inválido.");
        }
    }

    private static void validarCartao(String idCartao) {
        if (idCartao == null || !CARTAO_ID.matcher(idCartao).matches()) {
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Identificador de cartão Pagar.me inválido.");
        }
    }

    private static ResponseStatusException indisponivel() {
        return new ResponseStatusException(HttpStatus.BAD_GATEWAY,
                "Não foi possível concluir a operação da carteira com a Pagar.me.");
    }
}
