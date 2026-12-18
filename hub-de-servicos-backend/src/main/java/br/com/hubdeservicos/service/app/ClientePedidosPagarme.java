package br.com.hubdeservicos.service.app;

import br.com.hubdeservicos.entity.app.PagamentoAnuncioEntity;
import br.com.hubdeservicos.entity.app.PagamentoAnuncioPixEntity;
import br.com.hubdeservicos.entity.usuario.UsuarioEntity;
import br.com.hubdeservicos.dto.app.PagamentoAnuncioDTO.EnderecoCobranca;
import br.com.hubdeservicos.service.credenciamento.AutenticacaoPagarme.ContaVO;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.net.http.HttpClient;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.util.UriUtils;

@Component
public class ClientePedidosPagarme {
    private static final String ORIGEM = ClienteCartoesPagarme.ORIGEM;
    private static final int LIMITE_DIAGNOSTICO = 240;
    private static final Pattern NUMERO_SENSIVEL = Pattern.compile("(?<!\\d)(?:\\d[ .-]?){9,19}(?!\\d)");
    private static final Pattern EMAIL = Pattern.compile("[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}");
    private static final Pattern IDENTIFICADOR_PAGARME = Pattern.compile("(?i)\\b(?:cus|card|token|or)_[A-Za-z0-9_-]{8,}\\b");
    private static final Pattern CHAVE_PAGARME = Pattern.compile("(?i)\\b(?:sk|pk)_(?:test_)?[A-Za-z0-9_-]+\\b");
    private static final Pattern CARTAO_ID = Pattern.compile("card_[A-Za-z0-9_-]{1,74}");
    private static final Pattern QR_CODE_PATH = Pattern.compile(
            "/core/(?:v1|v5)/transactions/(tran_[A-Za-z0-9_-]{8,74})/qrcode(?:\\.png)?");
    private static final int LIMITE_IMAGEM_QR_BYTES = 1_000_000;
    private final RestClient cliente;
    private final ObjectMapper json;

    @Autowired
    public ClientePedidosPagarme(ObjectMapper json) {
        this(criarCliente(), json);
    }

    private static RestClient criarCliente() {
        HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(3))
                .followRedirects(HttpClient.Redirect.NEVER).build();
        var factory = new JdkClientHttpRequestFactory(http);
        factory.setReadTimeout(Duration.ofSeconds(30));
        return RestClient.builder().requestFactory(factory).build();
    }

    ClientePedidosPagarme(RestClient cliente, ObjectMapper json) {
        this.cliente = cliente;
        this.json = json;
    }

    public void atualizarDadosCustomer(ContaVO conta, String idCustomer, String idCartao, UsuarioEntity usuario) {
        validarCustomer(idCustomer);
        if (idCartao == null || !CARTAO_ID.matcher(idCartao).matches()) {
            throw new FalhaPagarme(422, "O cartão selecionado não pode completar os dados do cliente.");
        }
        String nome = usuario.getNome() == null ? "" : usuario.getNome().strip();
        String email = usuario.getEmail() == null ? "" : usuario.getEmail().strip();
        String telefone = usuario.getTelefone() == null ? "" : usuario.getTelefone().replaceAll("[^0-9]", "");
        if (nome.isBlank() || nome.length() > 64 || email.isBlank() || email.length() > 64
                || !telefone.matches("55[1-9][0-9](?:[2-5][0-9]{7}|9[0-9]{8})")) {
            throw new FalhaPagarme(422, "O perfil precisa ter nome, e-mail e telefone válidos para o pagamento.");
        }
        JsonNode atual = parse(requisitar(conta, HttpMethod.GET, rotaCustomer(idCustomer), null, null));
        ObjectNode corpo = json.createObjectNode();
        for (String campo : List.of("code", "document", "document_type", "type", "gender", "address",
                "birthdate", "metadata")) {
            JsonNode valor = atual.get(campo);
            if (valor != null && !valor.isNull()) corpo.set(campo, valor.deepCopy());
        }
        String documento = texto(atual, "document").strip();
        String tipoDocumento = texto(atual, "document_type").strip();
        String tipoCliente = texto(atual, "type").strip();
        if (documento.isBlank()) {
            documento = documentoTitularCartao(conta, idCustomer, idCartao);
        }
        String documentoNumerico = documento.replaceAll("[^0-9]", "");
        if (documentoNumerico.matches("[0-9]{11}")) {
            documento = documentoNumerico;
            if (tipoDocumento.isBlank()) tipoDocumento = "CPF";
            if (tipoCliente.isBlank()) tipoCliente = "individual";
        } else if (documentoNumerico.matches("[0-9]{14}")) {
            documento = documentoNumerico;
            if (tipoDocumento.isBlank()) tipoDocumento = "CNPJ";
            if (tipoCliente.isBlank()) tipoCliente = "company";
        } else if (tipoDocumento.isBlank() || tipoCliente.isBlank()) {
            throw new FalhaPagarme(422,
                    "Não foi possível completar o documento do cliente para o pagamento.");
        }
        corpo.put("document", documento);
        corpo.put("document_type", tipoDocumento);
        corpo.put("type", tipoCliente);
        corpo.put("name", nome);
        corpo.put("email", email);
        JsonNode telefonesAtuais = atual.path("phones");
        ObjectNode telefones = telefonesAtuais.isObject()
                ? (ObjectNode) telefonesAtuais.deepCopy() : json.createObjectNode();
        String numero = telefone.substring(4);
        telefones.set("mobile_phone", json.createObjectNode().put("country_code", "55")
                .put("area_code", telefone.substring(2, 4)).put("number", numero));
        corpo.set("phones", telefones);
        requisitar(conta, HttpMethod.PUT, rotaCustomer(idCustomer), corpo.toString(), null);
    }

    private String documentoTitularCartao(ContaVO conta, String idCustomer, String idCartao) {
        Set<String> cursores = new HashSet<>();
        String cursor = null;
        do {
            String rota = rotaCustomer(idCustomer) + "/cards?size=100";
            if (cursor != null) {
                rota += "&forward_cursor=" + UriUtils.encodeQueryParam(cursor, StandardCharsets.UTF_8);
            }
            JsonNode raiz = parse(requisitar(conta, HttpMethod.GET, rota, null, null));
            JsonNode cartoes = raiz.isArray() ? raiz : raiz.path("data");
            if (!cartoes.isArray()) {
                throw new FalhaPagarme(502, "Pagar.me não retornou os cartões da carteira.");
            }
            for (JsonNode cartao : cartoes) {
                if (!idCartao.equals(texto(cartao, "id"))) continue;
                String documento = texto(cartao, "holder_document").replaceAll("[^0-9]", "");
                if (documento.matches("[0-9]{11}|[0-9]{14}")) return documento;
                throw new FalhaPagarme(422,
                        "O cartão selecionado não tem documento do titular válido para o pagamento.");
            }
            JsonNode proximoCursor = raiz.path("paging").path("forward_cursor");
            String proximo = proximoCursor.isTextual() ? proximoCursor.asText() : null;
            if (proximo == null || proximo.isBlank()) break;
            if (!cursores.add(proximo)) {
                throw new FalhaPagarme(502, "Não foi possível percorrer os cartões da carteira Pagar.me.");
            }
            cursor = proximo;
        } while (true);
        throw new FalhaPagarme(422,
                "O cartão selecionado não foi encontrado na carteira Pagar.me para completar o cliente.");
    }

    private JsonNode buscarCartao(ContaVO conta, String idCustomer, String idCartao) {
        Set<String> cursores = new HashSet<>();
        String cursor = null;
        do {
            String rota = rotaCustomer(idCustomer) + "/cards?size=100";
            if (cursor != null) {
                rota += "&forward_cursor=" + UriUtils.encodeQueryParam(cursor, StandardCharsets.UTF_8);
            }
            JsonNode raiz = parse(requisitar(conta, HttpMethod.GET, rota, null, null));
            JsonNode cartoes = raiz.isArray() ? raiz : raiz.path("data");
            if (!cartoes.isArray()) {
                throw new FalhaPagarme(502, "Pagar.me não retornou os cartões da carteira.");
            }
            for (JsonNode cartao : cartoes) {
                if (idCartao.equals(texto(cartao, "id"))) return cartao.deepCopy();
            }
            JsonNode proximoCursor = raiz.path("paging").path("forward_cursor");
            String proximo = proximoCursor.isTextual() ? proximoCursor.asText() : null;
            if (proximo == null || proximo.isBlank()) break;
            if (!cursores.add(proximo)) {
                throw new FalhaPagarme(502, "Não foi possível percorrer os cartões da carteira Pagar.me.");
            }
            cursor = proximo;
        } while (true);
        throw new FalhaPagarme(422, "O cartão selecionado não foi encontrado na carteira Pagar.me.");
    }

    public PedidoRemoto criarPedido(ContaVO conta, PagamentoAnuncioEntity pagamento) {
        return pedido(requisitar(conta, HttpMethod.POST, "/orders", corpoPedido(pagamento),
                pagamento.getIdempotencia().toString()));
    }

    public PedidoRemoto consultarPedido(ContaVO conta, String idPedido) {
        if (idPedido == null || !idPedido.matches("or_[A-Za-z0-9_-]{8,74}")) {
            throw new FalhaPagarme(502, "Identificador do pedido Pagar.me inválido.");
        }
        return pedido(requisitar(conta, HttpMethod.GET, "/orders/"
                + UriUtils.encodePathSegment(idPedido, StandardCharsets.UTF_8), null, null));
    }

    public PedidoPixRemoto criarPedidoPix(ContaVO conta, PagamentoAnuncioPixEntity pagamento,
            UsuarioEntity usuario, String documento, EnderecoCobranca endereco, int expiracaoSegundos) {
        return pedidoPix(requisitar(conta, HttpMethod.POST, "/orders",
                corpoPedidoPix(pagamento, usuario, documento, endereco, expiracaoSegundos),
                pagamento.getIdempotencia().toString()));
    }

    public PedidoPixRemoto consultarPedidoPix(ContaVO conta, String idPedido) {
        if (idPedido == null || !idPedido.matches("or_[A-Za-z0-9_-]{8,74}")) {
            throw new FalhaPagarme(502, "Identificador do pedido PIX Pagar.me inválido.");
        }
        return pedidoPix(requisitar(conta, HttpMethod.GET, "/orders/"
                + UriUtils.encodePathSegment(idPedido, StandardCharsets.UTF_8), null, null));
    }

    /**
     * Estorna a cobrança no provedor (Pagar.me Core v5 "Cancelar cobrança").
     * Sem informar {@code amount}, o provedor considera o valor total da cobrança;
     * a resposta traz {@code status: "canceled"} e a transação em
     * {@code refunded} (cartão) ou {@code pending_refund}.
     */
    public CobrancaPixRemota estornarCobranca(ContaVO conta, String idCobranca) {
        if (idCobranca == null || !idCobranca.matches("ch_[A-Za-z0-9_-]{8,74}")) {
            throw new FalhaPagarme(422, "Identificador da cobrança inválido para estorno.");
        }
        String resposta = requisitar(conta, HttpMethod.DELETE, "/charges/"
                + UriUtils.encodePathSegment(idCobranca, StandardCharsets.UTF_8), null, null);
        var cobranca = tentarInterpretarCobrancaPix(resposta);
        if (cobranca == null) {
            throw new FalhaPagarme(502, "Pagar.me não retornou o estado da cobrança após o estorno.");
        }
        return cobranca;
    }

    public CobrancaPixRemota cancelarCobrancaPix(ContaVO conta, String idCobranca) {
        if (idCobranca == null || !idCobranca.matches("ch_[A-Za-z0-9_-]{8,74}")) {
            throw new FalhaPagarme(422, "Identificador da cobrança PIX inválido.");
        }
        String resposta = requisitar(conta, HttpMethod.DELETE, "/charges/"
                + UriUtils.encodePathSegment(idCobranca, StandardCharsets.UTF_8), null, null);
        return tentarInterpretarCobrancaPix(resposta);
    }

    public CobrancaPixRemota consultarCobrancaPix(ContaVO conta, String idCobranca) {
        if (idCobranca == null || !idCobranca.matches("ch_[A-Za-z0-9_-]{8,74}")) {
            throw new FalhaPagarme(422, "Identificador da cobrança PIX inválido.");
        }
        return cobrancaPix(requisitar(conta, HttpMethod.GET, "/charges/"
                + UriUtils.encodePathSegment(idCobranca, StandardCharsets.UTF_8), null, null));
    }

    public ImagemQrPix carregarImagemQrPix(ContaVO conta, String urlQrCode, String idTransacao) {
        if (idTransacao == null || !idTransacao.matches("tran_[A-Za-z0-9_-]{8,74}")) {
            throw new FalhaPagarme(422, "A transação PIX não tem identificador válido para carregar o QR Code.");
        }
        List<URI> candidatas = new ArrayList<>();
        if (urlQrCode != null && !urlQrCode.isBlank()) {
            try {
                candidatas.add(validarUrlQrPix(URI.create(urlQrCode), idTransacao));
            } catch (IllegalArgumentException ignorado) {
                // O caminho armazenado pode ser legado; abaixo tentamos os endpoints oficiais pelo ID seguro.
            }
        }
        candidatas.add(URI.create(ORIGEM + "/transactions/" + idTransacao + "/qrcode"));
        candidatas.add(URI.create("https://api.pagar.me/core/v1/transactions/" + idTransacao + "/qrcode.png"));

        FalhaPagarme ultimaFalha = null;
        for (URI candidata : candidatas.stream().distinct().toList()) {
            try {
                return buscarImagemQr(conta, candidata, idTransacao);
            } catch (FalhaPagarme erro) {
                ultimaFalha = erro;
                if (erro.getStatusHttp() != 404 && erro.getStatusHttp() != 405) throw erro;
            }
        }
        if (ultimaFalha != null) throw ultimaFalha;
        throw new FalhaPagarme(502, "Pagar.me não retornou a imagem do QR Code PIX.");
    }

    private ImagemQrPix buscarImagemQr(ContaVO conta, URI inicial, String idTransacao) {
        URI uri = validarUrlQrPix(inicial, idTransacao);
        for (int redirecionamentos = 0; redirecionamentos <= 3; redirecionamentos++) {
            QrResposta resposta;
            try {
                resposta = cliente.get().uri(uri)
                        .headers(conta::aplicarAutenticacao)
                        .accept(MediaType.IMAGE_PNG, MediaType.IMAGE_JPEG,
                                MediaType.parseMediaType("image/webp"))
                        .exchange((requisicao, retorno) -> {
                            int status = retorno.getStatusCode().value();
                            if (retorno.getStatusCode().is3xxRedirection()) {
                                return new QrResposta(status, retorno.getHeaders().getLocation(),
                                        retorno.getHeaders().getContentType(), new byte[0]);
                            }
                            long tamanho = retorno.getHeaders().getContentLength();
                            if (tamanho > LIMITE_IMAGEM_QR_BYTES) {
                                throw new FalhaPagarme(502, "A imagem de QR Code excedeu o limite permitido.");
                            }
                            byte[] bytes = retorno.getBody().readNBytes(LIMITE_IMAGEM_QR_BYTES + 1);
                            if (bytes.length > LIMITE_IMAGEM_QR_BYTES) {
                                throw new FalhaPagarme(502, "A imagem de QR Code excedeu o limite permitido.");
                            }
                            return new QrResposta(status, null, retorno.getHeaders().getContentType(), bytes);
                        });
            } catch (FalhaPagarme erro) {
                throw erro;
            } catch (Exception erro) {
                throw new FalhaPagarme(0, "Falha ao carregar a imagem do QR Code PIX.", null,
                        "A conexão com Pagar.me não recebeu uma imagem confirmável.", null, erro);
            }
            if (resposta.status() >= 200 && resposta.status() < 300) {
                MediaType tipo = resposta.tipo();
                if (tipo == null || !"image".equalsIgnoreCase(tipo.getType())
                        || resposta.bytes().length == 0) {
                    throw new FalhaPagarme(502, "Pagar.me não retornou uma imagem válida do QR Code PIX.");
                }
                return new ImagemQrPix(resposta.bytes(), tipo);
            }
            if (resposta.status() >= 300 && resposta.status() < 400 && resposta.localizacao() != null) {
                if (redirecionamentos == 3) {
                    throw new FalhaPagarme(502, "A URL da imagem do QR Code excedeu o limite de redirecionamentos.");
                }
                try {
                    uri = validarUrlQrPix(uri.resolve(resposta.localizacao()), idTransacao);
                } catch (IllegalArgumentException erro) {
                    throw new FalhaPagarme(502,
                            "Pagar.me redirecionou a imagem do QR Code para um endereço não permitido.");
                }
                continue;
            }
            throw new FalhaPagarme(resposta.status(), "Pagar.me recusou o carregamento da imagem do QR Code PIX.");
        }
        throw new FalhaPagarme(502, "Não foi possível carregar a imagem do QR Code PIX.");
    }

    private static URI validarUrlQrPix(URI uri, String idTransacao) {
        if (!"https".equalsIgnoreCase(uri.getScheme()) || !"api.pagar.me".equalsIgnoreCase(uri.getHost())
                || (uri.getPort() != -1 && uri.getPort() != 443) || uri.getRawUserInfo() != null
                || uri.getRawFragment() != null || (uri.getRawQuery() != null
                        && !"payment_method=pix".equals(uri.getRawQuery()))) {
            throw new IllegalArgumentException("URL de QR Code PIX fora do domínio permitido.");
        }
        var correspondencia = QR_CODE_PATH.matcher(uri.getPath());
        if (!correspondencia.matches() || !idTransacao.equals(correspondencia.group(1))) {
            throw new IllegalArgumentException("Caminho de QR Code PIX inválido.");
        }
        return uri;
    }

    public record ImagemQrPix(byte[] bytes, MediaType tipo) {
    }

    private record QrResposta(int status, URI localizacao, MediaType tipo, byte[] bytes) {
    }

    public void atualizarEnderecoCobranca(ContaVO conta, String idCustomer, String idCartao,
            EnderecoCobranca endereco) {
        validarCustomer(idCustomer);
        if (idCartao == null || !CARTAO_ID.matcher(idCartao).matches() || endereco == null) {
            throw new FalhaPagarme(422, "Informe o cartão e o endereço de cobrança.");
        }
        JsonNode cartao = buscarCartao(conta, idCustomer, idCartao);
        if (mesmoEndereco(cartao.path("billing_address"), endereco)) return;
        int mes = cartao.path("exp_month").asInt(0);
        int ano = cartao.path("exp_year").asInt(0);
        if (mes < 1 || mes > 12 || ano < 1) {
            throw new FalhaPagarme(422, "Não foi possível atualizar os dados de cobrança deste cartão.");
        }
        String nomeTitular = texto(cartao, "holder_name").strip();
        if (nomeTitular.isBlank() || nomeTitular.length() > 64) {
            throw new FalhaPagarme(422, "O cartão não tem um nome de titular válido para atualizar a cobrança.");
        }

        ObjectNode corpoEndereco = json.createObjectNode();
        corpoEndereco.put("line_1", endereco.numero().strip() + ", " + endereco.logradouro().strip()
                + ", " + endereco.bairro().strip());
        if (endereco.complemento() != null && !endereco.complemento().isBlank()) {
            corpoEndereco.put("line_2", endereco.complemento().strip());
        }
        corpoEndereco.put("zip_code", endereco.cep());
        corpoEndereco.put("city", endereco.cidade().strip());
        corpoEndereco.put("state", endereco.uf());
        corpoEndereco.put("country", "BR");
        JsonNode criado = parse(requisitar(conta, HttpMethod.POST,
                rotaCustomer(idCustomer) + "/addresses", corpoEndereco.toString(), null));
        String idEndereco = texto(criado, "id");
        if (!idEndereco.matches("addr_[A-Za-z0-9_-]{1,74}")) {
            throw new FalhaPagarme(502, "Pagar.me não retornou o endereço de cobrança.");
        }

        ObjectNode corpoCartao = json.createObjectNode();
        corpoCartao.put("holder_name", nomeTitular);
        corpoCartao.put("exp_month", mes);
        corpoCartao.put("exp_year", ano);
        corpoCartao.put("billing_address_id", idEndereco);
        requisitar(conta, HttpMethod.PUT, rotaCustomer(idCustomer) + "/cards/"
                + UriUtils.encodePathSegment(idCartao, StandardCharsets.UTF_8), corpoCartao.toString(), null);
    }

    private static boolean mesmoEndereco(JsonNode atual, EnderecoCobranca esperado) {
        if (!atual.isObject()) return false;
        return texto(atual, "line_1").strip().equalsIgnoreCase(esperado.numero().strip() + ", "
                + esperado.logradouro().strip() + ", " + esperado.bairro().strip())
                && texto(atual, "zip_code").replaceAll("[^0-9]", "").equals(esperado.cep())
                && texto(atual, "city").strip().equalsIgnoreCase(esperado.cidade().strip())
                && texto(atual, "state").strip().equalsIgnoreCase(esperado.uf())
                && texto(atual, "country").strip().equalsIgnoreCase("BR")
                && texto(atual, "line_2").strip().equalsIgnoreCase(
                        esperado.complemento() == null ? "" : esperado.complemento().strip());
    }

    private String corpoPedido(PagamentoAnuncioEntity pagamento) {
        Map<String, Object> cartao = new LinkedHashMap<>();
        cartao.put("card_id", pagamento.getIdCartaoPagarme());
        cartao.put("installments", 1);
        cartao.put("operation_type", "auth_and_capture");
        cartao.put("statement_descriptor", "CONECTA CHEFF");

        Map<String, Object> opcoesSplit = Map.of("charge_processing_fee", true,
                "charge_remainder_fee", true, "liable", true);
        Map<String, Object> regraSplit = new LinkedHashMap<>();
        regraSplit.put("amount", 100);
        regraSplit.put("type", "percentage");
        regraSplit.put("recipient_id", pagamento.getIdRecebedorPlataforma());
        regraSplit.put("options", opcoesSplit);

        Map<String, Object> pagamentoCartao = new LinkedHashMap<>();
        pagamentoCartao.put("payment_method", "credit_card");
        pagamentoCartao.put("credit_card", cartao);
        pagamentoCartao.put("split", List.of(regraSplit));

        Map<String, Object> item = Map.of("amount", Math.toIntExact(pagamento.getValorCentavos()),
                "description", "Divulgação no Conecta Cheff", "quantity", 1,
                "code", pagamento.getId().toString());
        Map<String, Object> pedido = new LinkedHashMap<>();
        pedido.put("code", "hub-anuncio-" + pagamento.getId());
        pedido.put("customer_id", pagamento.getIdCustomerPagarme());
        pedido.put("items", List.of(item));
        pedido.put("payments", List.of(pagamentoCartao));
        pedido.put("closed", true);
        pedido.put("metadata", Map.of("origem", "ANUNCIO_APP", "pagamento_id", pagamento.getId().toString()));
        try {
            return json.writeValueAsString(pedido);
        } catch (Exception erro) {
            throw new FalhaPagarme(500, "Não foi possível preparar o pedido de pagamento.");
        }
    }

    private String corpoPedidoPix(PagamentoAnuncioPixEntity pagamento, UsuarioEntity usuario,
            String documento, EnderecoCobranca endereco, int expiracaoSegundos) {
        String nome = usuario.getNome() == null ? "" : usuario.getNome().strip();
        String email = usuario.getEmail() == null ? "" : usuario.getEmail().strip();
        String telefone = usuario.getTelefone() == null ? "" : usuario.getTelefone().replaceAll("[^0-9]", "");
        String documentoNumerico = documento == null ? "" : documento.replaceAll("[^0-9]", "");
        if (nome.isBlank() || nome.length() > 64 || email.isBlank() || email.length() > 64
                || !email.contains("@") || !telefone.matches("55[1-9][0-9](?:[2-5][0-9]{7}|9[0-9]{8})")) {
            throw new FalhaPagarme(422, "O perfil precisa ter nome, e-mail e telefone válidos para o PIX.");
        }
        if (!documentoNumerico.matches("[0-9]{11}|[0-9]{14}")) {
            throw new FalhaPagarme(422, "Informe um CPF ou CNPJ válido para o pagador do PIX.");
        }
        if (endereco == null || endereco.cep() == null || !endereco.cep().matches("[0-9]{8}")
                || endereco.logradouro() == null || endereco.logradouro().isBlank()
                || endereco.numero() == null || endereco.numero().isBlank()
                || endereco.bairro() == null || endereco.bairro().isBlank()
                || endereco.cidade() == null || endereco.cidade().isBlank()
                || endereco.uf() == null || !endereco.uf().matches("[A-Z]{2}")) {
            throw new FalhaPagarme(422, "Complete o endereço de cobrança em Meu Cadastro antes de pagar com PIX.");
        }
        boolean pessoaFisica = documentoNumerico.length() == 11;

        Map<String, Object> cliente = new LinkedHashMap<>();
        cliente.put("name", nome);
        cliente.put("email", email);
        cliente.put("document", documentoNumerico);
        cliente.put("document_type", pessoaFisica ? "CPF" : "CNPJ");
        cliente.put("type", pessoaFisica ? "individual" : "company");
        Map<String, Object> enderecoCliente = new LinkedHashMap<>();
        enderecoCliente.put("line_1", endereco.numero().strip() + ", " + endereco.logradouro().strip()
                + ", " + endereco.bairro().strip());
        if (endereco.complemento() != null && !endereco.complemento().isBlank()) {
            enderecoCliente.put("line_2", endereco.complemento().strip());
        }
        enderecoCliente.put("zip_code", endereco.cep());
        enderecoCliente.put("city", endereco.cidade().strip());
        enderecoCliente.put("state", endereco.uf());
        enderecoCliente.put("country", "BR");
        cliente.put("address", enderecoCliente);
        String numero = telefone.substring(4);
        cliente.put("phones", Map.of("mobile_phone", Map.of("country_code", "55",
                "area_code", telefone.substring(2, 4), "number", numero)));

        Map<String, Object> opcoesSplit = Map.of("charge_processing_fee", true,
                "charge_remainder_fee", true, "liable", true);
        Map<String, Object> regraSplit = new LinkedHashMap<>();
        regraSplit.put("amount", 100);
        regraSplit.put("type", "percentage");
        regraSplit.put("recipient_id", pagamento.getIdRecebedorPlataforma());
        regraSplit.put("options", opcoesSplit);

        Map<String, Object> pix = new LinkedHashMap<>();
        pix.put("expires_in", Math.max(60, expiracaoSegundos));
        pix.put("additional_information", List.of(Map.of(
                "name", "Pedido", "value", "Divulgação no Conecta Cheff")));

        Map<String, Object> pagamentoPix = new LinkedHashMap<>();
        pagamentoPix.put("payment_method", "pix");
        pagamentoPix.put("pix", pix);
        pagamentoPix.put("split", List.of(regraSplit));

        Map<String, Object> item = Map.of("amount", Math.toIntExact(pagamento.getValorCentavos()),
                "description", "Divulgação no Conecta Cheff", "quantity", 1,
                "code", pagamento.getId().toString());
        Map<String, Object> pedido = new LinkedHashMap<>();
        pedido.put("code", "hub-pix-" + pagamento.getId());
        pedido.put("customer", cliente);
        pedido.put("items", List.of(item));
        pedido.put("payments", List.of(pagamentoPix));
        pedido.put("closed", true);
        pedido.put("metadata", Map.of("origem", "ANUNCIO_PIX", "pagamento_id", pagamento.getId().toString()));
        try {
            return json.writeValueAsString(pedido);
        } catch (Exception erro) {
            throw new FalhaPagarme(500, "Não foi possível preparar o pedido PIX.");
        }
    }

    private PedidoRemoto pedido(String corpo) {
        try {
            JsonNode resposta = json.readTree(corpo == null ? "{}" : corpo);
            String id = texto(resposta, "id");
            String status = texto(resposta, "status");
            if (!id.matches("or_[A-Za-z0-9_-]{8,74}") || status.isBlank()) {
                throw new FalhaPagarme(502, "Pagar.me não retornou o status do pedido.");
            }
            String idCobranca = "";
            JsonNode cobrancas = resposta.path("charges");
            if (cobrancas.isArray() && !cobrancas.isEmpty()) {
                idCobranca = texto(cobrancas.get(0), "id");
            }
            return new PedidoRemoto(id, status, idCobranca, detalheProvedor(resposta, true).texto());
        } catch (FalhaPagarme erro) {
            throw erro;
        } catch (Exception erro) {
            throw new FalhaPagarme(502, "Não foi possível interpretar o resultado do pagamento.");
        }
    }

    private PedidoPixRemoto pedidoPix(String corpo) {
        try {
            JsonNode resposta = json.readTree(corpo == null ? "{}" : corpo);
            String id = texto(resposta, "id");
            String status = texto(resposta, "status");
            String codigo = texto(resposta, "code");
            if (!id.matches("or_[A-Za-z0-9_-]{8,74}") || status.isBlank()) {
                throw new FalhaPagarme(502, "Pagar.me não retornou o status do pedido PIX.");
            }
            String idCobranca = "";
            String statusCobranca = "";
            String idTransacao = "";
            String statusTransacao = "";
            String endToEndId = "";
            String qrCode = "";
            String qrCodeUrl = "";
            Instant expiraEm = null;
            JsonNode cobrancas = resposta.path("charges");
            if (cobrancas.isArray() && !cobrancas.isEmpty()) {
                JsonNode cobranca = cobrancas.get(0);
                idCobranca = texto(cobranca, "id");
                statusCobranca = texto(cobranca, "status");
                JsonNode transacao = cobranca.path("last_transaction");
                idTransacao = texto(transacao, "id");
                statusTransacao = texto(transacao, "status");
                endToEndId = texto(transacao, "end_to_end_id");
                qrCode = texto(transacao, "qr_code");
                qrCodeUrl = texto(transacao, "qr_code_url");
                String expiracao = texto(transacao, "expires_at");
                if (!expiracao.isBlank()) {
                    try {
                        expiraEm = Instant.parse(expiracao);
                    } catch (java.time.format.DateTimeParseException ignorado) {
                        expiraEm = null;
                    }
                }
            }
            return new PedidoPixRemoto(id, codigo, status, idCobranca, statusCobranca,
                    idTransacao, statusTransacao, endToEndId, qrCode, qrCodeUrl, expiraEm,
                    detalheProvedor(resposta, true).texto());
        } catch (FalhaPagarme erro) {
            throw erro;
        } catch (Exception erro) {
            throw new FalhaPagarme(502, "Não foi possível interpretar o resultado do PIX.");
        }
    }

    private CobrancaPixRemota cobrancaPix(String corpo) {
        try {
            JsonNode resposta = json.readTree(corpo == null ? "{}" : corpo);
            String id = texto(resposta, "id");
            String status = texto(resposta, "status");
            if (!id.matches("ch_[A-Za-z0-9_-]{8,74}") || status.isBlank()) {
                throw new FalhaPagarme(502, "Pagar.me não retornou o estado da cobrança PIX.");
            }
            JsonNode transacao = resposta.path("last_transaction");
            String idTransacao = texto(transacao, "id");
            String statusTransacao = texto(transacao, "status");
            String endToEndId = texto(transacao, "end_to_end_id");
            String qrCode = texto(transacao, "qr_code");
            String qrCodeUrl = texto(transacao, "qr_code_url");
            Instant expiraEm = null;
            String expiracao = texto(transacao, "expires_at");
            if (!expiracao.isBlank()) {
                try {
                    expiraEm = Instant.parse(expiracao);
                } catch (java.time.format.DateTimeParseException ignorado) {
                    expiraEm = null;
                }
            }
            return new CobrancaPixRemota(id, status, idTransacao, statusTransacao,
                    endToEndId, qrCode, qrCodeUrl, expiraEm);
        } catch (FalhaPagarme erro) {
            throw erro;
        } catch (Exception erro) {
            throw new FalhaPagarme(502, "Não foi possível interpretar o estado da cobrança PIX.");
        }
    }

    private CobrancaPixRemota tentarInterpretarCobrancaPix(String corpo) {
        try {
            JsonNode resposta = json.readTree(corpo == null ? "{}" : corpo);
            String id = texto(resposta, "id");
            String status = texto(resposta, "status");
            if (!id.matches("ch_[A-Za-z0-9_-]{8,74}") || status.isBlank()) return null;
            return cobrancaPix(corpo);
        } catch (Exception ignorado) {
            return null;
        }
    }

    private String requisitar(ContaVO conta, HttpMethod metodo, String rota, String corpo, String idempotencia) {
        try {
            var requisicao = cliente.method(metodo).uri(ORIGEM + rota)
                    .headers(conta::aplicarAutenticacao).accept(MediaType.APPLICATION_JSON);
            if (idempotencia != null) requisicao.header("Idempotency-Key", idempotencia);
            if (corpo != null) requisicao.contentType(MediaType.APPLICATION_JSON);
            if (corpo == null) {
                return requisicao.exchange((request, response) -> lerResposta(response));
            }
            return requisicao.body(corpo).exchange((request, response) -> lerResposta(response));
        } catch (FalhaPagarme erro) {
            throw erro.comOperacao(metodo.name() + " " + rota);
        } catch (Exception erro) {
            throw new FalhaPagarme(0, "Falha de comunicação com Pagar.me.", null,
                    "A conexão não recebeu uma resposta confirmável.", null, erro)
                    .comOperacao(metodo.name() + " " + rota);
        }
    }

    private String lerResposta(org.springframework.http.client.ClientHttpResponse response)
            throws java.io.IOException {
        byte[] bytes = response.getBody().readAllBytes();
        if (!response.getStatusCode().is2xxSuccessful()) {
            String corpo = new String(bytes, StandardCharsets.UTF_8);
            JsonNode raiz;
            try {
                raiz = json.readTree(corpo);
            } catch (Exception erro) {
                raiz = json.createObjectNode();
            }
            DiagnosticoProvedor diagnostico = detalheProvedor(raiz, false);
            if (diagnostico.texto().isBlank()) {
                diagnostico = new DiagnosticoProvedor(diagnostico.codigo(),
                        "O provedor não incluiu uma descrição legível para o erro.");
            }
            throw new FalhaPagarme(response.getStatusCode().value(), "Resposta HTTP de erro do Pagar.me.",
                    diagnostico.codigo(), diagnostico.texto(), null, null);
        }
        return new String(bytes, StandardCharsets.UTF_8);
    }

    private DiagnosticoProvedor detalheProvedor(JsonNode raiz, boolean incluirTransacao) {
        String codigo = primeiroTexto(raiz, "code", "error_code", "type");
        List<String> mensagens = new ArrayList<>();
        adicionarTexto(mensagens, raiz.path("message"));
        adicionarTexto(mensagens, raiz.path("detail"));
        coletarErros(raiz.path("errors"), mensagens);
        if (incluirTransacao) {
            JsonNode charges = raiz.path("charges");
            if (charges.isArray()) {
                for (JsonNode charge : charges) {
                    JsonNode transacao = charge.path("last_transaction");
                    adicionarTexto(mensagens, transacao.path("acquirer_message"));
                    adicionarTexto(mensagens, transacao.path("gateway_response").path("code"));
                    coletarErros(transacao.path("gateway_response").path("errors"), mensagens);
                    if (mensagens.size() >= 4) break;
                }
            }
        }
        String texto = mensagens.stream().map(ClientePedidosPagarme::sanitizar)
                .filter(valor -> !valor.isBlank()).distinct().limit(3)
                .collect(java.util.stream.Collectors.joining("; "));
        return new DiagnosticoProvedor(sanitizarCodigo(codigo), limitar(texto));
    }

    private static void coletarErros(JsonNode erros, List<String> destino) {
        if (erros == null || erros.isMissingNode() || erros.isNull() || destino.size() >= 4) return;
        if (erros.isArray()) {
            for (JsonNode erro : erros) {
                if (erro.isObject()) {
                    adicionarTexto(destino, erro.path("message"));
                    adicionarTexto(destino, erro.path("detail"));
                    if (destino.size() < 4) coletarErros(erro.path("errors"), destino);
                } else adicionarTexto(destino, erro);
                if (destino.size() >= 4) break;
            }
        } else if (erros.isObject()) {
            erros.fields().forEachRemaining(entrada -> {
                if (destino.size() < 4) coletarErros(entrada.getValue(), destino);
            });
        } else adicionarTexto(destino, erros);
    }

    private static void adicionarTexto(List<String> destino, JsonNode valor) {
        if (valor != null && valor.isTextual() && !valor.asText().isBlank() && destino.size() < 4) {
            destino.add(valor.asText());
        }
    }

    private static String primeiroTexto(JsonNode objeto, String... campos) {
        for (String campo : campos) {
            JsonNode valor = objeto.path(campo);
            if (valor.isTextual() && !valor.asText().isBlank()) return valor.asText();
        }
        return "";
    }

    private static String sanitizarCodigo(String valor) {
        if (valor == null) return "";
        String limpo = valor.replaceAll("[^A-Za-z0-9_.-]", "");
        return limpo.substring(0, Math.min(limpo.length(), 60));
    }

    private static String sanitizar(String valor) {
        if (valor == null) return "";
        String limpo = valor.replaceAll("[\\r\\n\\t]+", " ").replaceAll("\\s{2,}", " ").trim();
        limpo = CHAVE_PAGARME.matcher(limpo).replaceAll("[chave removida]");
        limpo = IDENTIFICADOR_PAGARME.matcher(limpo).replaceAll("[identificador removido]");
        limpo = EMAIL.matcher(limpo).replaceAll("[e-mail removido]");
        limpo = NUMERO_SENSIVEL.matcher(limpo).replaceAll("[número removido]");
        limpo = limpo.replaceAll("(?i)(cvv|cvc|security[_ ]code)\\s*[:=]\\s*['\\\"]?\\d{3,4}", "$1=[removido]");
        return limitar(limpo);
    }

    private static String limitar(String valor) {
        if (valor == null || valor.isBlank()) return "";
        String limpo = valor.trim();
        return limpo.length() <= LIMITE_DIAGNOSTICO ? limpo : limpo.substring(0, LIMITE_DIAGNOSTICO);
    }

    private JsonNode parse(String corpo) {
        try {
            return json.readTree(corpo == null ? "{}" : corpo);
        } catch (Exception erro) {
            throw new FalhaPagarme(502, "Não foi possível ler os dados da carteira Pagar.me.");
        }
    }

    private static String texto(JsonNode objeto, String campo) {
        JsonNode valor = objeto.get(campo);
        return valor == null || valor.isNull() ? "" : valor.asText();
    }

    private static String rotaCustomer(String idCustomer) {
        return "/customers/" + UriUtils.encodePathSegment(idCustomer, StandardCharsets.UTF_8);
    }

    private static void validarCustomer(String idCustomer) {
        if (idCustomer == null || !idCustomer.matches("cus_[A-Za-z0-9_-]{1,76}")) {
            throw new FalhaPagarme(502, "Identificador da carteira Pagar.me inválido.");
        }
    }

    public record PedidoRemoto(String id, String status, String idCobranca, String diagnostico) {
    }

    public record PedidoPixRemoto(String id, String codigo, String status, String idCobranca,
            String statusCobranca, String idTransacao, String statusTransacao, String endToEndId,
            String qrCode, String qrCodeUrl, Instant expiraEm, String diagnostico) {
    }

    public record CobrancaPixRemota(String id, String status, String idTransacao, String statusTransacao,
            String endToEndId, String qrCode, String qrCodeUrl, Instant expiraEm) {
    }

    private record DiagnosticoProvedor(String codigo, String texto) {
    }

    public static final class FalhaPagarme extends RuntimeException {
        private final int statusHttp;
        private final String codigo;
        private final String diagnostico;
        private String operacao;

        public FalhaPagarme(int statusHttp, String mensagem) {
            this(statusHttp, mensagem, null, mensagem, null, null);
        }

        private FalhaPagarme(int statusHttp, String mensagem, String codigo, String diagnostico,
                String operacao, Throwable causa) {
            super(mensagem, causa);
            this.statusHttp = statusHttp;
            this.codigo = codigo;
            this.diagnostico = limitar(diagnostico);
            this.operacao = operacao;
        }

        private FalhaPagarme comOperacao(String valor) {
            if (operacao == null) operacao = valor;
            return this;
        }

        public int getStatusHttp() {
            return statusHttp;
        }

        public String getCodigo() {
            return codigo;
        }

        public String getOperacao() {
            return operacao;
        }

        public String getDiagnosticoSeguro() {
            StringBuilder resposta = new StringBuilder(statusHttp > 0
                    ? "Pagar.me respondeu HTTP " + statusHttp + "."
                    : "Não foi possível confirmar a resposta do Pagar.me.");
            if (codigo != null && !codigo.isBlank()) resposta.append(" Código: ").append(codigo).append(".");
            if (diagnostico != null && !diagnostico.isBlank()) resposta.append(" Detalhe: ").append(diagnostico);
            else if (statusHttp == 0 && getCause() != null) {
                resposta.append(" Causa técnica: ").append(getCause().getClass().getSimpleName()).append(".");
            }
            return limitar(sanitizar(resposta.toString()));
        }
    }
}
