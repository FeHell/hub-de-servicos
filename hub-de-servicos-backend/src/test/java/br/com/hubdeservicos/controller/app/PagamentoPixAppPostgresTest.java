package br.com.hubdeservicos.controller.app;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import br.com.hubdeservicos.entity.app.PagamentoAnuncioPixEntity;
import br.com.hubdeservicos.persistencia.ConexaoPostgresTeste;
import br.com.hubdeservicos.service.app.ClientePedidosPagarme;
import br.com.hubdeservicos.service.configuracao.AmbienteServicosService.Ambiente;
import br.com.hubdeservicos.service.configuracao.ConfiguracoesExternasService.StoneVO;
import br.com.hubdeservicos.service.credenciamento.AutenticacaoPagarme;
import br.com.hubdeservicos.service.credenciamento.AutenticacaoPagarme.ContaVO;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

@SpringBootTest(properties = "spring.liquibase.enabled=false")
@AutoConfigureMockMvc
@ActiveProfiles("local")
@EnabledIfEnvironmentVariable(named = "TESTE_APP_POSTGRES", matches = "true")
class PagamentoPixAppPostgresTest {
    private static final String PIX = "/api/v1/app/anuncios/pagamentos/pix";
    private static final String AUT = "/api/v1/app/autenticacao";
    private static final String PERFIL = "/api/v1/app/perfil";
    private static final String WEBHOOK = "/api/v1/webhooks/pagar-me/pix";
    private static final Instant AGORA = Instant.now();
    private static final ZoneId ZONA = ZoneId.of("America/Sao_Paulo");

    @Autowired
    MockMvc mvc;
    @Autowired
    ObjectMapper json;
    @Autowired
    JdbcTemplate jdbc;
    @Autowired
    br.com.hubdeservicos.service.configuracao.ParametrosAnuncioService parametros;

    @MockBean
    Clock relogio;
    @MockBean
    ClientePedidosPagarme clientePagarme;
    @MockBean
    AutenticacaoPagarme autenticacaoPagarme;

    @DynamicPropertySource
    static void configurar(DynamicPropertyRegistry propriedades) {
        ConexaoPostgresTeste.configurar(propriedades);
    }

    @BeforeEach
    void preparar() {
        when(relogio.instant()).thenReturn(AGORA);
        when(autenticacaoPagarme.selecionarConta()).thenReturn(contaPagarme());
    }

    @Test
    void geraQrCodeConsultaPollingEConfirmaPagamentoPeloWebhook() throws Exception {
        var conta = contaEmpresa();
        var idempotencia = UUID.randomUUID();
        String idPedido = novoIdPedido();
        String idCobranca = "ch_" + UUID.randomUUID().toString().replace("-", "").substring(0, 16);
        var pedido = pedido(idempotencia);
        when(clientePagarme.criarPedidoPix(any(), any(), any(), eq("32359813811"), any(), eq(3600)))
                .thenAnswer(chamada -> {
                    PagamentoAnuncioPixEntity pagamento = chamada.getArgument(1);
                    return new ClientePedidosPagarme.PedidoPixRemoto(idPedido,
                            "hub-pix-" + pagamento.getId(), "pending", idCobranca, "pending",
                            "tran_12345678", "waiting_payment", "E12345678", "00020126580014BR.GOV.BCB.PIX",
                            "https://api.pagar.me/pix/" + idPedido, AGORA.plusSeconds(3600), "");
                });

        var criado = enviar(post(PIX), conta, pedido).andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("PENDENTE"))
                .andExpect(jsonPath("$.totalCentavos").value(
                        parametros.consultar().getPrecoPushPorData().movePointRight(2).longValueExact()))
                .andExpect(jsonPath("$.qrCode").value("00020126580014BR.GOV.BCB.PIX"))
                .andExpect(jsonPath("$.qrCodeUrl").value("https://api.pagar.me/pix/" + idPedido))
                .andReturn();
        String id = json.readTree(criado.getResponse().getContentAsByteArray()).path("id").asText();
        when(clientePagarme.consultarPedidoPix(any(), eq(idPedido)))
                .thenReturn(new ClientePedidosPagarme.PedidoPixRemoto(idPedido,
                        "hub-pix-" + id, "pending", idCobranca, "pending", "tran_12345678",
                        "waiting_payment", "E12345678", "00020126580014BR.GOV.BCB.PIX",
                        "https://api.pagar.me/pix/" + idPedido, AGORA.plusSeconds(3600), ""));
        enviar(get(PIX + "/" + id), conta, null).andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("PENDENTE"));
        enviar(get(PIX + "/" + id), null, null).andExpect(status().isUnauthorized());

        when(clientePagarme.consultarPedidoPix(any(), eq(idPedido)))
                .thenReturn(new ClientePedidosPagarme.PedidoPixRemoto(idPedido,
                        "hub-pix-" + id, "paid", idCobranca, "paid", "tran_12345678", "paid",
                        "E12345678", "00020126580014BR.GOV.BCB.PIX",
                        "https://api.pagar.me/pix/" + idPedido, AGORA.plusSeconds(3600), ""));
        enviar(post(WEBHOOK), null, Map.of("id", "evt_1", "type", "order.paid",
                "data", Map.of("id", idPedido, "status", "paid"))).andExpect(status().isNoContent());
        enviar(post(WEBHOOK), null, Map.of("id", "evt_1", "type", "order.paid",
                "data", Map.of("id", idPedido, "status", "paid"))).andExpect(status().isNoContent());
        enviar(get(PIX + "/" + id), conta, null).andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("PAGO"));
        verify(clientePagarme, times(2)).consultarPedidoPix(any(), eq(idPedido));
    }

    @Test
    void limitaCobrancaAoUsuarioEmpresaERejeitaReusoComOutroConteudo() throws Exception {
        var conta = contaEmpresa();
        var outra = contaEmpresa();
        var idempotencia = UUID.randomUUID();
        String idPedido = novoIdPedido();
        when(clientePagarme.criarPedidoPix(any(), any(), any(), any(), any(), eq(3600)))
                .thenAnswer(chamada -> {
                    PagamentoAnuncioPixEntity pagamento = chamada.getArgument(1);
                    return new ClientePedidosPagarme.PedidoPixRemoto(idPedido,
                            "hub-pix-" + pagamento.getId(), "pending", "ch_12345678", "pending",
                            "tran_12345678", "waiting_payment", null, "000201", "https://pix",
                            AGORA.plusSeconds(3600), "");
                });
        var criado = enviar(post(PIX), conta, pedido(idempotencia))
                .andExpect(status().isOk()).andReturn();
        String id = json.readTree(criado.getResponse().getContentAsByteArray()).path("id").asText();
        when(clientePagarme.consultarPedidoPix(any(), eq(idPedido)))
                .thenReturn(new ClientePedidosPagarme.PedidoPixRemoto(idPedido,
                        "hub-pix-" + id, "pending", "ch_12345678", "pending",
                        "tran_12345678", "waiting_payment", null, "000201", "https://pix",
                        AGORA.plusSeconds(3600), ""));

        enviar(post(PIX), conta, pedido(idempotencia))
                .andExpect(status().isOk());
        enviar(get(PIX + "/" + id), outra, null).andExpect(status().isNotFound());
        var semPapel = conta();
        enviar(post(PIX), semPapel, pedido(UUID.randomUUID()))
                .andExpect(status().isForbidden());
    }

    private static String novoIdPedido() {
        return "or_" + UUID.randomUUID().toString().replace("-", "").substring(0, 16);
    }

    private Map<String, Object> pedido(UUID idempotencia) {
        LocalDateTime data = LocalDateTime.ofInstant(AGORA, ZONA).plusDays(2)
                .truncatedTo(ChronoUnit.HOURS);
        return Map.of("idempotencia", idempotencia, "vagas", List.of("GARCOM"),
                "vagasPersonalizadas", List.of(), "push", true,
                "datasPush", List.of(data.format(DateTimeFormatter.ISO_LOCAL_DATE_TIME)),
                "banner", false, "periodosBanner", 0,
                "jornadas", List.of(Map.of("modalidade", "DATA_ESPECIFICA",
                        "dataInicio", data.toLocalDate().plusDays(1).toString(),
                        "horaInicio", "10:00", "horaFim", "12:00")));
    }

    private ContaBean contaEmpresa() throws Exception {
        var conta = conta();
        enviar(put(PERFIL), conta, Map.of("nome", "Empresa Teste", "telefone", telefone(),
                "documentoPagador", "32359813811",
                "enderecoCobranca", Map.of("cep", "01001000", "logradouro", "Rua Teste", "numero", "123",
                        "complemento", "", "bairro", "Centro", "cidade", "São Paulo", "uf", "SP")))
                .andExpect(status().isOk());
        enviar(put(PERFIL + "/papeis/EMPRESA"), conta, Map.of("selecionado", true))
                .andExpect(status().isOk());
        enviar(put(PERFIL + "/localizacao/manual"), conta, Map.of("codigoIbge", 3550308))
                .andExpect(status().isOk());
        return conta;
    }

    private ContaBean conta() throws Exception {
        String email = UUID.randomUUID() + "@example.test";
        var dados = Map.of("email", email, "senha", "Senha-Pix-App-21!");
        var criado = corpo(enviar(post(AUT + "/cadastro"), null, dados).andExpect(status().isCreated()));
        var login = corpo(enviar(post(AUT + "/login"), null, dados).andExpect(status().isOk()));
        ContaBean conta = new ContaBean();
        conta.setId(criado.path("id").asText());
        conta.setDados(dados);
        conta.setToken(login.path("tokenAcesso").asText());
        return conta;
    }

    private ResultActions enviar(MockHttpServletRequestBuilder requisicao, ContaBean conta, Object dados)
            throws Exception {
        requisicao.with(req -> {
            req.setRemoteAddr("192.0.2." + ThreadLocalRandom.current().nextInt(1, 250));
            return req;
        });
        if (conta != null) requisicao.header("Authorization", "Bearer " + conta.getToken());
        if (dados != null) requisicao.contentType("application/json").content(json.writeValueAsBytes(dados));
        return mvc.perform(requisicao);
    }

    private JsonNode corpo(ResultActions resposta) throws Exception {
        return json.readTree(resposta.andReturn().getResponse().getContentAsByteArray());
    }

    private static String telefone() {
        return "+55349" + ThreadLocalRandom.current().nextInt(10_000_000, 100_000_000);
    }

    private static ContaVO contaPagarme() {
        try {
            StoneVO stone = new StoneVO(Ambiente.DEV, "acct_demo", "pk_test_demo",
                    "re_12345678", "sk_test_demo");
            var construtor = ContaVO.class.getDeclaredConstructor(StoneVO.class);
            construtor.setAccessible(true);
            return construtor.newInstance(stone);
        } catch (ReflectiveOperationException erro) {
            throw new AssertionError(erro);
        }
    }

    @Schema(name = "ContaPix")
    private static final class ContaBean {
        private String id;
        private Map<String, String> dados;
        private String token;

        public String getId() {
            return id;
        }

        public void setId(String id) {
            this.id = id;
        }

        public Map<String, String> getDados() {
            return dados;
        }

        public void setDados(Map<String, String> dados) {
            this.dados = dados;
        }

        public String getToken() {
            return token;
        }

        public void setToken(String token) {
            this.token = token;
        }

        @Override
        public boolean equals(Object objeto) {
            if (this == objeto) return true;
            if (!(objeto instanceof ContaBean outro)) return false;
            return Objects.equals(id, outro.id) && Objects.equals(dados, outro.dados)
                    && Objects.equals(token, outro.token);
        }

        @Override
        public int hashCode() {
            return Objects.hash(id, dados, token);
        }
    }
}
