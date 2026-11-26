package br.com.hubdeservicos.service.app;

import br.com.hubdeservicos.dto.cartao.CartoesTokenizacaoDTO.CartaoResumoDTO;
import br.com.hubdeservicos.dto.cartao.CartoesTokenizacaoDTO.ConfiguracaoDTO;
import br.com.hubdeservicos.entity.usuario.PapelUsuario;
import br.com.hubdeservicos.entity.cartao.CartaoPagarmeEntity;
import br.com.hubdeservicos.entity.cartao.CarteiraCartaoPagarmeEntity;
import br.com.hubdeservicos.repository.cartao.CartaoPagarmeRepository;
import br.com.hubdeservicos.repository.cartao.CarteiraCartaoPagarmeRepository;
import br.com.hubdeservicos.repository.usuario.UsuarioRepository;
import br.com.hubdeservicos.service.autenticacao.IdentidadeJwtVO;
import br.com.hubdeservicos.service.credenciamento.AutenticacaoPagarme;
import br.com.hubdeservicos.service.credenciamento.AutenticacaoPagarme.ContaVO;
import br.com.hubdeservicos.service.configuracao.ConfiguracoesExternasService;
import br.com.hubdeservicos.service.administracao.PermissoesPlataformaService;
import br.com.hubdeservicos.service.autenticacao.AutenticacaoService;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.client.RestClient;
import org.springframework.web.server.ResponseStatusException;

@Service
public class CartoesAppService {
    private final UsuarioRepository usuarios;
    private final CarteiraCartaoPagarmeRepository carteiras;
    private final CartaoPagarmeRepository cartoes;
    private final ConfiguracoesExternasService configuracoes;
    private final AutenticacaoPagarme autenticacao;
    private final PermissoesPlataformaService permissoes;
    private final ObjectMapper json;
    private final AutenticacaoService appAutenticacao;
    private final RestClient cliente = RestClient.builder().build();

    public CartoesAppService(UsuarioRepository usuarios, CarteiraCartaoPagarmeRepository carteiras,
            CartaoPagarmeRepository cartoes, ConfiguracoesExternasService configuracoes,
            AutenticacaoPagarme autenticacao, PermissoesPlataformaService permissoes, ObjectMapper json,
            AutenticacaoService appAutenticacao) {
        this.usuarios = usuarios;
        this.carteiras = carteiras;
        this.cartoes = cartoes;
        this.configuracoes = configuracoes;
        this.autenticacao = autenticacao;
        this.permissoes = permissoes;
        this.json = json;
        this.appAutenticacao = appAutenticacao;
    }

    @Transactional(readOnly = true)
    public ConfiguracaoDTO configuracao(IdentidadeJwtVO identidade) {
        autorizar(identidade);
        var stone = configuracoes.lerStone();
        String publicKey = stone.getPublicKey();
        boolean chavePublicaValida = publicKey != null && (stone.getAmbiente().name().equals("DEV")
                ? publicKey.matches("pk_test_[A-Za-z0-9_-]+")
                : publicKey.matches("pk_[A-Za-z0-9_-]+") && !publicKey.startsWith("pk_test_"));
        if (!chavePublicaValida) {
            throw indisponivel();
        }
        return new ConfiguracaoDTO(stone.getAmbiente().name(), publicKey);
    }

    @Transactional(readOnly = true)
    public List<CartaoResumoDTO> listar(IdentidadeJwtVO identidade) {
        UUID usuario = autorizar(identidade);
        ContaVO conta = autenticacao.selecionarConta();
        var carteira = carteiras.findByIdUsuarioAndIdAplicacaoAndAmbiente(usuario,
                identidade.getIdAplicacao(), conta.getAmbiente().name());
        return carteira.map(item -> cartoes.findByIdCarteiraOrderByCriadoEm(item.getId()).stream()
                .map(cartao -> new CartaoResumoDTO(cartao.getIdCartaoPagarme(), cartao.getBandeira(),
                        cartao.getUltimosQuatro())).toList()).orElseGet(List::of);
    }

    @Transactional
    public List<CartaoResumoDTO> adicionar(IdentidadeJwtVO identidade, String token) {
        UUID usuario = autorizar(identidade);
        if (token == null || !token.matches("token_[A-Za-z0-9_-]{8,200}")) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Token de cartão inválido.");
        }
        usuarios.bloquearPorId(usuario).orElseThrow();
        ContaVO conta = autenticacao.selecionarConta();
        var carteira = localizarOuCriarCarteira(identidade, usuario, conta);
        JsonNode card = criarCartao(conta, carteira.getIdCustomerPagarme(), token);
        String idCartao = texto(card, "id");
        String quatro = texto(card, "last_four_digits");
        String bandeira = card.path("brand").asText("Cartão");
        if (idCartao.isBlank() || !quatro.matches("[0-9]{4}")) {
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "O provedor não confirmou o cartão.");
        }
        if (!cartoes.existsByIdCarteiraAndIdCartaoPagarme(carteira.getId(), idCartao)) {
            var cartao = new CartaoPagarmeEntity(UUID.randomUUID(), carteira.getId(), idCartao,
                    bandeira.substring(0, Math.min(40, bandeira.length())), quatro);
            cartoes.save(cartao);
        }
        return listar(identidade);
    }

    private CarteiraCartaoPagarmeEntity localizarOuCriarCarteira(IdentidadeJwtVO identidade, UUID usuario, ContaVO conta) {
        var atual = carteiras.findByIdUsuarioAndIdAplicacaoAndAmbiente(usuario,
                identidade.getIdAplicacao(), conta.getAmbiente().name());
        if (atual.isPresent()) return atual.get();
        String referencia = identidade.getIdAplicacao() + ":" + usuario + ":" + conta.getAmbiente();
        String codigo;
        try {
            byte[] resumo = java.security.MessageDigest.getInstance("SHA-256").digest(referencia.getBytes(java.nio.charset.StandardCharsets.UTF_8));
            codigo = "hub-" + java.util.HexFormat.of().formatHex(resumo, 0, 20);
        } catch (java.security.NoSuchAlgorithmException erro) {
            throw new IllegalStateException("SHA-256 indisponível.", erro);
        }
        JsonNode customer = chamar(conta, "POST", "customers", "{\"name\":\"Conta Empresa Hub\",\"code\":\"" + codigo + "\"}");
        String customerId = texto(customer, "id");
        if (customerId.isBlank()) throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "O provedor não confirmou a carteira.");
        var carteira = new CarteiraCartaoPagarmeEntity(UUID.randomUUID(), usuario,
                identidade.getIdAplicacao(), conta.getAmbiente().name(), customerId);
        return carteiras.save(carteira);
    }

    private JsonNode criarCartao(ContaVO conta, String customer, String token) {
        return chamar(conta, "POST", "customers/" + customer + "/cards", "{\"token\":\"" + token + "\"}");
    }

    private JsonNode chamar(ContaVO conta, String metodo, String caminho, String corpo) {
        // A chave pública/secreta seleciona sandbox ou produção no mesmo endpoint da V5.
        String origem = "https://api.pagar.me/core/v5/";
        try {
            String resposta = cliente.method(org.springframework.http.HttpMethod.valueOf(metodo)).uri(origem + caminho)
                    .headers(conta::aplicarAutenticacao).contentType(MediaType.APPLICATION_JSON).body(corpo)
                    .retrieve().body(String.class);
            return json.readTree(resposta == null ? "{}" : resposta);
        } catch (Exception erro) {
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Não foi possível concluir a operação com a operadora.");
        }
    }

    private static String texto(JsonNode json, String campo) {
        JsonNode valor = json.get(campo);
        return valor == null || valor.isNull() ? "" : valor.asText();
    }

    private UUID autorizar(IdentidadeJwtVO identidade) {
        if (identidade == null) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Apenas contas Empresa podem gerenciar cartões.");
        }
        UUID usuario = appAutenticacao.consultarUsuario(AutenticacaoAppService.SLUG, identidade).getId();
        if (!permissoes.consultarPapeis(usuario).contains(PapelUsuario.EMPRESA)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Apenas contas Empresa podem gerenciar cartões.");
        }
        return usuario;
    }

    private static ResponseStatusException indisponivel() {
        return new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Chave pública Pagar.me indisponível.");
    }
}
