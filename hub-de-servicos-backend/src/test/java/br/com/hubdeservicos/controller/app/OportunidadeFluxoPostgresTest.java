package br.com.hubdeservicos.controller.app;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import br.com.hubdeservicos.entity.app.PagamentoAnuncioPixEntity;
import br.com.hubdeservicos.persistencia.ConexaoPostgresTeste;
import br.com.hubdeservicos.service.administracao.AcessoAdministrativo;
import br.com.hubdeservicos.service.app.ClientePedidosPagarme;
import br.com.hubdeservicos.service.app.PagamentoAnuncioPersistencia;
import br.com.hubdeservicos.service.app.PagamentoAnuncioPixPersistencia;
import br.com.hubdeservicos.service.configuracao.AmbienteServicosService.Ambiente;
import br.com.hubdeservicos.service.configuracao.ConfiguracoesExternasService.StoneVO;
import br.com.hubdeservicos.service.credenciamento.AutenticacaoPagarme;
import br.com.hubdeservicos.service.credenciamento.AutenticacaoPagarme.ContaVO;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.math.BigDecimal;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

@SpringBootTest(properties = { "spring.liquibase.enabled=false", "spring.jpa.hibernate.ddl-auto=validate" })
@AutoConfigureMockMvc
@ActiveProfiles("local")
@EnabledIfEnvironmentVariable(named = "TESTE_APP_POSTGRES", matches = "true")
class OportunidadeFluxoPostgresTest {
    private static final String APP = "/api/v1/app";
    private static final String ADMIN = "/api/v1/admin/marketing/oportunidades";
    private static final UUID ADMIN_APP_ID = UUID.randomUUID();
    private static final String ADMIN_SLUG = "oportunidades-teste-" + ADMIN_APP_ID;
    private static final String SENHA = "Senha-Oportunidade-21!";
    private static final Instant AGORA = Instant.parse("2026-12-16T12:00:00Z");
    private static final AtomicInteger ENDERECOS = new AtomicInteger(1);

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @Autowired JdbcTemplate jdbc;
    @Autowired PasswordEncoder senhas;
    @Autowired PagamentoAnuncioPersistencia persistenciaCartao;
    @Autowired PagamentoAnuncioPixPersistencia persistenciaPix;
    @MockBean ClientePedidosPagarme clientePagarme;
    @MockBean AutenticacaoPagarme autenticacaoPagarme;

    private UUID idAplicacaoApp;
    private String tokenAdmin;
    private UUID idAdmin;
    private final List<UUID> usuarios = new ArrayList<>();
    private final List<UUID> aplicacoes = new ArrayList<>();
    private final List<UUID> permissoes = new ArrayList<>();
    private String loginAdmin;

    @DynamicPropertySource
    static void configurar(DynamicPropertyRegistry propriedades) {
        ConexaoPostgresTeste.configurar(propriedades);
        propriedades.add(AcessoAdministrativo.PROPRIEDADE_APLICACAO, ADMIN_APP_ID::toString);
    }

    @BeforeEach
    void prepararAdmin() throws Exception {
        when(autenticacaoPagarme.selecionarConta()).thenReturn(contaPagarme());
        idAplicacaoApp = jdbc.queryForObject("select id from aplicacao where slug = 'hub-de-servicos-app'", UUID.class);
        jdbc.update("insert into aplicacao (id, nome, slug, tipo, status) values (?, ?, ?, 'PUBLICO', 'ATIVO')",
                ADMIN_APP_ID, "Administração de oportunidades", ADMIN_SLUG);
        aplicacoes.add(ADMIN_APP_ID);
        UUID permissao = permissaoPlataformaAdmin();
        loginAdmin = "admin-oport-" + UUID.randomUUID().toString().substring(0, 8);
        idAdmin = UUID.randomUUID();
        jdbc.update("insert into usuario (id, login, email, senha_hash, status) values (?, ?, ?, ?, 'ATIVO')",
                idAdmin, loginAdmin, loginAdmin + "@example.test", senhas.encode(SENHA));
        usuarios.add(idAdmin);
        jdbc.update("insert into usuario_aplicacao (id_usuario, id_aplicacao) values (?, ?)", idAdmin, ADMIN_APP_ID);
        jdbc.update("insert into usuario_permissao_plataforma (id_usuario, id_permissao) values (?, ?)",
                idAdmin, permissao);
        tokenAdmin = loginAplicacao(ADMIN_SLUG, loginAdmin).path("tokenAcesso").asText();
    }

    @AfterEach
    void limparDados() {
        for (UUID usuario : usuarios) {
            jdbc.update("delete from servico_contratado where id_usuario = ?", usuario);
            jdbc.update("delete from oportunidade_jornada where id_oportunidade in "
                    + "(select id from oportunidade_trabalho where id_usuario = ?)", usuario);
            jdbc.update("delete from oportunidade_vaga where id_oportunidade in "
                    + "(select id from oportunidade_trabalho where id_usuario = ?)", usuario);
            jdbc.update("delete from oportunidade_trabalho where id_usuario = ?", usuario);
            jdbc.update("delete from pagamento_anuncio_pix where id_usuario = ?", usuario);
            jdbc.update("delete from pagamento_anuncio where id_usuario = ?", usuario);
            removerTokensESessoes("id_usuario = ?", usuario);
            jdbc.update("delete from auditoria where id_usuario = ?", usuario);
            jdbc.update("delete from usuario_perfil where id_usuario = ?", usuario);
            jdbc.update("delete from usuario_permissao_plataforma where id_usuario = ?", usuario);
            jdbc.update("delete from usuario_aplicacao where id_usuario = ?", usuario);
            jdbc.update("delete from usuario where id = ?", usuario);
        }
        for (UUID aplicacao : aplicacoes) {
            removerTokensESessoes("id_aplicacao = ?", aplicacao);
            jdbc.update("delete from auditoria where id_aplicacao = ?", aplicacao);
            jdbc.update("delete from usuario_perfil where id_aplicacao = ?", aplicacao);
            jdbc.update("delete from usuario_aplicacao where id_aplicacao = ?", aplicacao);
            jdbc.update("delete from aplicacao where id = ?", aplicacao);
        }
        permissoes.forEach(id -> jdbc.update("delete from permissao where id = ?", id));
    }

    @Test
    void confirmaCartaoMaterializaContratacaoComIdempotenciaEEndpointsDeLeitura() throws Exception {
        var empresa = criarEmpresa("Padaria Alpha");
        UUID pagamentoId = inserirPagamentoCartao(empresa.id, 2400, "PROCESSANDO",
                snapshotPushEBanner("2027-02-01T09:00"), Timestamp.from(AGORA));

        persistenciaCartao.atualizar(pagamentoId, empresa.id, idAplicacaoApp, "PENDENTE",
                null, null, "aguardando", AGORA);
        persistenciaCartao.atualizar(pagamentoId, empresa.id, idAplicacaoApp, "RECUSADO",
                null, null, "recusado", AGORA);
        assertThat(jdbc.queryForObject("select status from pagamento_anuncio where id = ?", String.class, pagamentoId))
                .isEqualTo("RECUSADO");
        assertThat(jdbc.queryForObject("select count(*) from oportunidade_trabalho where id_usuario = ?",
                Long.class, empresa.id)).isZero();

        persistenciaCartao.atualizar(pagamentoId, empresa.id, idAplicacaoApp, "PAGO",
                "or_card_123", "paid", "Pagamento aprovado.", AGORA);

        assertThat(jdbc.queryForObject("select status from pagamento_anuncio where id = ?", String.class, pagamentoId))
                .isEqualTo("PAGO");
        UUID oportunidadeId = jdbc.queryForObject(
                "select id from oportunidade_trabalho where id_usuario = ?", UUID.class, empresa.id);
        var oportunidade = jdbc.queryForMap(
                "select id_aplicacao, codigo_municipio_ibge, localizacao_latitude, localizacao_longitude, localizacao_rotulo "
                        + "from oportunidade_trabalho where id = ?", oportunidadeId);
        assertThat(oportunidade.get("id_aplicacao")).isEqualTo(idAplicacaoApp);
        assertThat(oportunidade.get("codigo_municipio_ibge")).isEqualTo(3550308);
        assertThat((BigDecimal) oportunidade.get("localizacao_latitude")).isEqualByComparingTo("-23.550520");
        assertThat((BigDecimal) oportunidade.get("localizacao_longitude")).isEqualByComparingTo("-46.633308");
        assertThat(oportunidade.get("localizacao_rotulo")).isEqualTo("Centro, São Paulo - SP");

        var vagas = jdbc.queryForList("select rotulo, personalizada, ordem from oportunidade_vaga "
                + "where id_oportunidade = ? order by ordem", oportunidadeId);
        assertThat(vagas).extracting(linha -> linha.get("rotulo")).containsExactly("GARCOM", "COZINHEIRO", "Cuidador");
        assertThat(vagas).extracting(linha -> linha.get("personalizada")).containsExactly(false, false, true);
        assertThat(vagas).extracting(linha -> ((Number) linha.get("ordem")).intValue()).containsExactly(0, 1, 2);

        var jornadas = jdbc.queryForList("select modalidade, data_inicio, data_fim, hora_inicio, hora_fim "
                + "from oportunidade_jornada where id_oportunidade = ? order by criado_em, id", oportunidadeId);
        assertThat(jornadas).hasSize(2);
        assertThat(jornadas).extracting(linha -> linha.get("modalidade"))
                .containsExactlyInAnyOrder("DATA_ESPECIFICA", "INTERVALO_DATAS");

        var servicos = jdbc.queryForList("select tipo_servico, sequencia, valor_centavos, situacao_pagamento, "
                + "situacao_execucao, inicio_em, fim_em, id_pagamento_anuncio, id_pagamento_anuncio_pix "
                + "from servico_contratado where id_oportunidade = ? order by tipo_servico, sequencia",
                oportunidadeId);
        assertThat(servicos).hasSize(4);
        assertThat(servicos).extracting(linha -> linha.get("situacao_pagamento")).containsOnly("PAGO");
        assertThat(servicos).extracting(linha -> linha.get("situacao_execucao")).containsOnly("PENDENTE");
        var banner1 = servicos.get(0);
        var banner2 = servicos.get(1);
        var push1 = servicos.get(2);
        var push2 = servicos.get(3);
        assertThat(banner1.get("tipo_servico")).isEqualTo("BANNER");
        assertThat(((Number) banner1.get("valor_centavos")).longValue()).isEqualTo(700);
        assertThat(((Timestamp) banner1.get("inicio_em")).toInstant()).isEqualTo(Instant.parse("2027-02-01T12:00:00Z"));
        assertThat(((Timestamp) banner1.get("fim_em")).toInstant()).isEqualTo(Instant.parse("2027-02-02T12:00:00Z"));
        assertThat(banner1.get("id_pagamento_anuncio")).isEqualTo(pagamentoId);
        assertThat(banner1.get("id_pagamento_anuncio_pix")).isNull();
        assertThat(banner2.get("tipo_servico")).isEqualTo("BANNER");
        assertThat(((Number) banner2.get("sequencia")).intValue()).isEqualTo(2);
        assertThat(((Timestamp) banner2.get("inicio_em")).toInstant()).isEqualTo(Instant.parse("2027-02-02T12:00:00Z"));
        assertThat(((Timestamp) banner2.get("fim_em")).toInstant()).isEqualTo(Instant.parse("2027-02-03T12:00:00Z"));
        assertThat(push1.get("tipo_servico")).isEqualTo("PUSH");
        assertThat(((Number) push1.get("valor_centavos")).longValue()).isEqualTo(500);
        assertThat(((Timestamp) push1.get("inicio_em")).toInstant()).isEqualTo(Instant.parse("2027-01-09T15:00:00Z"));
        assertThat(push1.get("fim_em")).isNull();
        assertThat(push2.get("tipo_servico")).isEqualTo("PUSH");
        assertThat(((Number) push2.get("sequencia")).intValue()).isEqualTo(2);
        assertThat(((Timestamp) push2.get("inicio_em")).toInstant()).isEqualTo(Instant.parse("2027-01-10T15:00:00Z"));

        persistenciaCartao.atualizar(pagamentoId, empresa.id, idAplicacaoApp, "PAGO",
                "or_card_123", "paid", "Pagamento aprovado.", AGORA.plusSeconds(5));
        assertThat(jdbc.queryForObject("select count(*) from oportunidade_trabalho where id_usuario = ?",
                Long.class, empresa.id)).isEqualTo(1);
        assertThat(jdbc.queryForObject("select count(*) from servico_contratado where id_oportunidade = ?",
                Long.class, oportunidadeId)).isEqualTo(4);

        chamar(get(APP + "/oportunidades"), empresa.token, null)
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.CACHE_CONTROL, "no-store"))
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].id").value(oportunidadeId.toString()))
                .andExpect(jsonPath("$[0].vagas", containsInAnyOrder("GARCOM", "COZINHEIRO", "Cuidador")))
                .andExpect(jsonPath("$[0].localizacaoRotulo").value("Centro, São Paulo - SP"))
                .andExpect(jsonPath("$[0].quantidadeServicos").value(4));
        chamar(get(APP + "/oportunidades/" + oportunidadeId), empresa.token, null)
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.CACHE_CONTROL, "no-store"))
                .andExpect(jsonPath("$.jornadas.length()").value(2))
                .andExpect(jsonPath("$.jornadas[0].modalidade").value("DATA_ESPECIFICA"))
                .andExpect(jsonPath("$.jornadas[1].modalidade").value("INTERVALO_DATAS"))
                .andExpect(jsonPath("$.servicos.length()").value(4))
                .andExpect(jsonPath("$.servicos[0].tipoServico").value("BANNER"))
                .andExpect(jsonPath("$.servicos[0].pagamento.forma").value("CARTAO"))
                .andExpect(jsonPath("$.servicos[0].pagamento.status").value("PAGO"));

        var outraEmpresa = criarEmpresa("Oficina Beta");
        chamar(get(APP + "/oportunidades"), outraEmpresa.token, null)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));
        chamar(get(APP + "/oportunidades/" + oportunidadeId), outraEmpresa.token, null)
                .andExpect(status().isNotFound());
        var semPapel = criarContaSimples();
        chamar(get(APP + "/oportunidades"), semPapel.token, null).andExpect(status().isForbidden());
        chamar(get(APP + "/oportunidades"), null, null).andExpect(status().isUnauthorized());

        chamar(get(ADMIN), tokenAdmin, null)
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.CACHE_CONTROL, "no-store"))
                .andExpect(jsonPath("$.total").value(1))
                .andExpect(jsonPath("$.pagina").value(0))
                .andExpect(jsonPath("$.itens[0].id").value(oportunidadeId.toString()))
                .andExpect(jsonPath("$.itens[0].empresa.nome").value("Padaria Alpha"))
                .andExpect(jsonPath("$.itens[0].vagas.length()").value(3))
                .andExpect(jsonPath("$.itens[0].quantidadeJornadas").value(2))
                .andExpect(jsonPath("$.itens[0].modalidadesJornada",
                        containsInAnyOrder("DATA_ESPECIFICA", "INTERVALO_DATAS")))
                .andExpect(jsonPath("$.itens[0].quantidadePush").value(2))
                .andExpect(jsonPath("$.itens[0].quantidadeBanner").value(2))
                .andExpect(jsonPath("$.itens[0].valorTotalCentavos").value(2400))
                .andExpect(jsonPath("$.itens[0].situacaoExecucao").value("PENDENTE"));
        chamar(get(ADMIN + "/" + oportunidadeId), tokenAdmin, null)
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.CACHE_CONTROL, "no-store"))
                .andExpect(jsonPath("$.empresa.nome").value("Padaria Alpha"))
                .andExpect(jsonPath("$.empresa.login").value(empresa.login))
                .andExpect(jsonPath("$.empresa.email").value(empresa.email))
                .andExpect(jsonPath("$.empresa.telefone").value(empresa.telefone))
                .andExpect(jsonPath("$.aplicacao.slug").value("hub-de-servicos-app"))
                .andExpect(jsonPath("$.vagas[0].rotulo").value("GARCOM"))
                .andExpect(jsonPath("$.vagas[2].personalizada").value(true))
                .andExpect(jsonPath("$.localizacao.rotulo").value("Centro, São Paulo - SP"))
                .andExpect(jsonPath("$.jornadas.length()").value(2))
                .andExpect(jsonPath("$.jornadas[0].id").isNotEmpty())
                .andExpect(jsonPath("$.servicos.length()").value(4))
                .andExpect(jsonPath("$.servicos[0].situacaoPagamento").value("PAGO"))
                .andExpect(jsonPath("$.servicos[0].situacaoExecucao").value("PENDENTE"))
                .andExpect(jsonPath("$.pagamento.forma").value("CARTAO"))
                .andExpect(jsonPath("$.pagamento.id").value(pagamentoId.toString()))
                .andExpect(jsonPath("$.pagamento.ambiente").value("DEV"))
                .andExpect(jsonPath("$.pagamento.status").value("PAGO"))
                .andExpect(jsonPath("$.pagamento.valorCentavos").value(2400))
                .andExpect(jsonPath("$.pagamento.precoPushCentavos").value(500))
                .andExpect(jsonPath("$.pagamento.precoBannerCentavos").value(700))
                .andExpect(jsonPath("$.pagamento.idRecebedorPlataforma").value("re_plataforma"))
                .andExpect(jsonPath("$.pagamento.cartao.idCustomerPagarme").value("cus_cliente"))
                .andExpect(jsonPath("$.pagamento.cartao.idCartaoPagarme").value("card_cartao"))
                .andExpect(jsonPath("$.pagamento.cartao.bandeira").value("visa"))
                .andExpect(jsonPath("$.pagamento.cartao.ultimosQuatro").value("4242"))
                .andExpect(jsonPath("$.pagamento.cartao.idPedidoPagarme").value("or_card_123"))
                .andExpect(jsonPath("$.pagamento.cartao.statusPedidoPagarme").value("paid"))
                .andExpect(jsonPath("$.pagamento.pix").doesNotExist())
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers
                        .content().string(not(containsString("dados_anuncio"))))
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers
                        .content().string(not(containsString("dadosAnuncio"))))
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers
                        .content().string(not(containsString("hashRequisicao"))));
        chamar(get(ADMIN + "/" + UUID.randomUUID()), tokenAdmin, null).andExpect(status().isNotFound());

        chamar(get(ADMIN), null, null).andExpect(status().isUnauthorized());
        chamar(get(ADMIN), empresa.token, null).andExpect(status().isForbidden());
        var semPermissao = criarUsuarioAdminSemPermissao();
        chamar(get(ADMIN), semPermissao, null).andExpect(status().isForbidden());
        chamar(get(ADMIN + "?criadoDe=2026-12-17&criadoAte=2026-12-16"), tokenAdmin, null)
                .andExpect(status().isBadRequest());
        chamar(get(ADMIN + "?tipoServico=INVALIDO"), tokenAdmin, null).andExpect(status().isBadRequest());
        chamar(get(ADMIN + "?tamanho=101"), tokenAdmin, null).andExpect(status().isBadRequest());
        chamar(get(ADMIN + "?pagina=-1"), tokenAdmin, null).andExpect(status().isBadRequest());
    }

    @Test
    void confirmaPixMaterializaContratacaoEExibeDadosPixNoDetalhe() throws Exception {
        var empresa = criarEmpresa("Mercado Gama");
        // A oportunidade nasce já no registro do pagamento (geração do QR Code),
        // com os serviços ainda PENDENTE; o PAGO posterior apenas os confirma.
        var entidade = new PagamentoAnuncioPixEntity(UUID.randomUUID(), empresa.id, idAplicacaoApp,
                "h".repeat(64), "DEV", 500, 500, 700, "re_plataforma",
                json.readTree(snapshotApenasPush("2027-03-01T10:00")), AGORA.plusSeconds(3600), AGORA);
        var registro = persistenciaPix.registrar(entidade, AGORA);
        assertThat(registro.criado()).isTrue();
        UUID pagamentoId = registro.pagamento().getId();
        assertThat(jdbc.queryForObject("select count(*) from oportunidade_trabalho where id_usuario = ?",
                Long.class, empresa.id)).isEqualTo(1);
        assertThat(jdbc.queryForObject("select situacao_pagamento from servico_contratado "
                + "where id_pagamento_anuncio_pix = ?", String.class, pagamentoId)).isEqualTo("PENDENTE");

        persistenciaPix.atualizarSituacao(pagamentoId, "PENDENTE", "or_pix_1", "ch_pix_1", null, null,
                "pending", "pending", "000201pix", "https://pix.example/qr", AGORA.plusSeconds(3600),
                "aguardando", null, AGORA);
        assertThat(jdbc.queryForObject("select count(*) from oportunidade_trabalho where id_usuario = ?",
                Long.class, empresa.id)).isEqualTo(1);
        assertThat(jdbc.queryForObject("select situacao_pagamento from servico_contratado "
                + "where id_pagamento_anuncio_pix = ?", String.class, pagamentoId)).isEqualTo("PENDENTE");

        persistenciaPix.atualizarSituacao(pagamentoId, "PAGO", "or_pix_1", "ch_pix_1", "tran_pix_1",
                "E12345678", "paid", "paid", "000201pix", "https://pix.example/qr", AGORA.plusSeconds(3600),
                "Pagamento PIX confirmado.", "evt_42", AGORA.plusSeconds(10));

        UUID oportunidadeId = jdbc.queryForObject(
                "select id from oportunidade_trabalho where id_usuario = ?", UUID.class, empresa.id);
        assertThat(jdbc.queryForObject("select count(*) from servico_contratado where id_oportunidade = ? "
                + "and id_pagamento_anuncio is null and id_pagamento_anuncio_pix = ? and tipo_servico = 'PUSH' "
                + "and sequencia = 1 and valor_centavos = 500", Long.class, oportunidadeId, pagamentoId))
                .isEqualTo(1);
        assertThat(jdbc.queryForObject("select situacao_pagamento from servico_contratado "
                + "where id_pagamento_anuncio_pix = ?", String.class, pagamentoId)).isEqualTo("PAGO");

        persistenciaPix.atualizarSituacao(pagamentoId, "PAGO", "or_pix_1", "ch_pix_1", "tran_pix_1",
                "E12345678", "paid", "paid", "000201pix", "https://pix.example/qr", AGORA.plusSeconds(3600),
                "Pagamento PIX confirmado.", "evt_42", AGORA.plusSeconds(20));
        assertThat(jdbc.queryForObject("select count(*) from servico_contratado where id_oportunidade = ?",
                Long.class, oportunidadeId)).isEqualTo(1);

        chamar(get(APP + "/oportunidades/" + oportunidadeId), empresa.token, null)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.servicos[0].pagamento.forma").value("PIX"))
                .andExpect(jsonPath("$.servicos[0].pagamento.status").value("PAGO"));
        chamar(get(ADMIN + "/" + oportunidadeId), tokenAdmin, null)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.pagamento.forma").value("PIX"))
                .andExpect(jsonPath("$.pagamento.pix.idPedidoPagarme").value("or_pix_1"))
                .andExpect(jsonPath("$.pagamento.pix.idCobrancaPagarme").value("ch_pix_1"))
                .andExpect(jsonPath("$.pagamento.pix.idTransacaoPagarme").value("tran_pix_1"))
                .andExpect(jsonPath("$.pagamento.pix.endToEndId").value("E12345678"))
                .andExpect(jsonPath("$.pagamento.pix.statusPedidoPagarme").value("paid"))
                .andExpect(jsonPath("$.pagamento.pix.statusCobrancaPagarme").value("paid"))
                .andExpect(jsonPath("$.pagamento.pix.qrCode").value("000201pix"))
                .andExpect(jsonPath("$.pagamento.pix.qrCodeUrl").value("https://pix.example/qr"))
                .andExpect(jsonPath("$.pagamento.pix.ultimoEventoId").value("evt_42"))
                .andExpect(jsonPath("$.pagamento.cartao").doesNotExist());
        chamar(get(ADMIN + "?tipoServico=PUSH"), tokenAdmin, null)
                .andExpect(status().isOk()).andExpect(jsonPath("$.total").value(1));
        chamar(get(ADMIN + "?tipoServico=BANNER"), tokenAdmin, null)
                .andExpect(status().isOk()).andExpect(jsonPath("$.total").value(0));
        chamar(get(ADMIN + "?modalidade=DATA_ESPECIFICA"), tokenAdmin, null)
                .andExpect(status().isOk()).andExpect(jsonPath("$.total").value(1));
        chamar(get(ADMIN + "?modalidade=INTERVALO_DATAS"), tokenAdmin, null)
                .andExpect(status().isOk()).andExpect(jsonPath("$.total").value(1));
        chamar(get(ADMIN + "?situacaoExecucao=PENDENTE"), tokenAdmin, null)
                .andExpect(status().isOk()).andExpect(jsonPath("$.total").value(1));
    }

    @Test
    void estornaPixPagoPeloAdministrativoEMarcaPagamentoEServicos() throws Exception {
        var empresa = criarEmpresa("Mercado Gama");
        UUID pagamentoId = inserirPagamentoPix(empresa.id, 500, "PENDENTE",
                snapshotApenasPush("2027-03-01T10:00"));
        persistenciaPix.atualizarSituacao(pagamentoId, "PAGO", "or_pix_1", "ch_pix_1", "tran_pix_1",
                "E12345678", "paid", "paid", "000201pix", "https://pix.example/qr", AGORA.plusSeconds(3600),
                "Pagamento PIX confirmado.", "evt_42", AGORA.plusSeconds(10));
        UUID oportunidadeId = jdbc.queryForObject(
                "select id from oportunidade_trabalho where id_usuario = ?", UUID.class, empresa.id);

        when(clientePagarme.estornarCobranca(any(), eq("ch_pix_1")))
                .thenReturn(new ClientePedidosPagarme.CobrancaPixRemota(
                        "ch_pix_1", "canceled", "tran_pix_1", "refunded", "E12345678", null, null, null));

        chamar(post(ADMIN + "/" + oportunidadeId + "/estorno"), tokenAdmin, null)
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.CACHE_CONTROL, "no-store"))
                .andExpect(jsonPath("$.pagamento.status").value("ESTORNADO"))
                .andExpect(jsonPath("$.servicos[0].situacaoPagamento").value("ESTORNADO"));
        assertThat(jdbc.queryForObject("select status from pagamento_anuncio_pix where id = ?",
                String.class, pagamentoId)).isEqualTo("ESTORNADO");
        assertThat(jdbc.queryForObject("select situacao_pagamento from servico_contratado "
                + "where id_pagamento_anuncio_pix = ?", String.class, pagamentoId)).isEqualTo("ESTORNADO");
        verify(clientePagarme, times(1)).estornarCobranca(any(), eq("ch_pix_1"));

        // Já estornado: nova tentativa é recusada sem nova chamada ao provedor.
        chamar(post(ADMIN + "/" + oportunidadeId + "/estorno"), tokenAdmin, null)
                .andExpect(status().isConflict());
        verify(clientePagarme, times(1)).estornarCobranca(any(), eq("ch_pix_1"));

        chamar(post(ADMIN + "/" + oportunidadeId + "/estorno"), empresa.token, null)
                .andExpect(status().isForbidden());
        chamar(post(ADMIN + "/" + UUID.randomUUID() + "/estorno"), tokenAdmin, null)
                .andExpect(status().isNotFound());
    }

    @Test
    void estornaCartaoPagoPeloAdministrativoConsultandoACobrancaDoPedido() throws Exception {
        var empresa = criarEmpresa("Padaria Alpha");
        UUID pagamentoId = inserirPagamentoCartao(empresa.id, 500, "PROCESSANDO",
                snapshotApenasPush("2027-04-01T10:00"), Timestamp.from(AGORA));
        persistenciaCartao.atualizar(pagamentoId, empresa.id, idAplicacaoApp, "PAGO",
                "or_card_123", "paid", "Pagamento aprovado.", AGORA);
        UUID oportunidadeId = jdbc.queryForObject(
                "select id from oportunidade_trabalho where id_usuario = ?", UUID.class, empresa.id);

        when(clientePagarme.consultarPedido(any(), eq("or_card_123")))
                .thenReturn(new ClientePedidosPagarme.PedidoRemoto(
                        "or_card_123", "paid", "ch_card_123", ""));
        when(clientePagarme.estornarCobranca(any(), eq("ch_card_123")))
                .thenReturn(new ClientePedidosPagarme.CobrancaPixRemota(
                        "ch_card_123", "canceled", "tran_card_123", "refunded", null, null, null, null));

        chamar(post(ADMIN + "/" + oportunidadeId + "/estorno"), tokenAdmin, null)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.pagamento.status").value("ESTORNADO"))
                .andExpect(jsonPath("$.servicos[0].situacaoPagamento").value("ESTORNADO"));
        assertThat(jdbc.queryForObject("select status from pagamento_anuncio where id = ?",
                String.class, pagamentoId)).isEqualTo("ESTORNADO");
        assertThat(jdbc.queryForObject("select situacao_pagamento from servico_contratado "
                + "where id_pagamento_anuncio = ?", String.class, pagamentoId)).isEqualTo("ESTORNADO");
        verify(clientePagarme, times(1)).consultarPedido(any(), eq("or_card_123"));
        verify(clientePagarme, times(1)).estornarCobranca(any(), eq("ch_card_123"));
    }

    @Test
    void naoEstornaPagamentoPendentePeloAdministrativo() throws Exception {
        var empresa = criarEmpresa("Loja Delta");
        var entidade = new PagamentoAnuncioPixEntity(UUID.randomUUID(), empresa.id, idAplicacaoApp,
                "h".repeat(64), "DEV", 500, 500, 700, "re_plataforma",
                json.readTree(snapshotApenasPush("2027-03-01T10:00")), AGORA.plusSeconds(3600), AGORA);
        var registro = persistenciaPix.registrar(entidade, AGORA);
        UUID oportunidadeId = jdbc.queryForObject(
                "select id from oportunidade_trabalho where id_usuario = ?", UUID.class, empresa.id);

        chamar(post(ADMIN + "/" + oportunidadeId + "/estorno"), tokenAdmin, null)
                .andExpect(status().isConflict());
        assertThat(jdbc.queryForObject("select status from pagamento_anuncio_pix where id = ?",
                String.class, registro.pagamento().getId())).isEqualTo("PROCESSANDO");
        verify(clientePagarme, times(0)).estornarCobranca(any(), any());
    }

    @Test
    void desfazConfirmacaoEmFalhaEIgnoraPagamentoLegadoSemJornadas() throws Exception {
        var empresa = criarEmpresa("Loja Delta");
        UUID pagamentoQueFalha = inserirPagamentoCartao(empresa.id, 9999, "PROCESSANDO",
                snapshotApenasPush("2027-04-01T10:00"), Timestamp.from(AGORA));

        assertThatThrownBy(() -> persistenciaCartao.atualizar(pagamentoQueFalha, empresa.id, idAplicacaoApp,
                "PAGO", "or_falha", "paid", "Pagamento aprovado.", AGORA))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("soma dos serviços");
        assertThat(jdbc.queryForObject("select status from pagamento_anuncio where id = ?",
                String.class, pagamentoQueFalha)).isEqualTo("PROCESSANDO");
        assertThat(jdbc.queryForObject("select count(*) from oportunidade_trabalho where id_usuario = ?",
                Long.class, empresa.id)).isZero();
        assertThat(jdbc.queryForObject("select count(*) from servico_contratado where id_pagamento_anuncio = ?",
                Long.class, pagamentoQueFalha)).isZero();

        String legado = "{\"vagas\":[\"GARCOM\"],\"vagasPersonalizadas\":[],\"push\":true,"
                + "\"datasPush\":[\"2027-04-02T10:00\"],\"banner\":false,\"periodosBanner\":0,"
                + "\"horasPorPeriodoBanner\":24,\"precoPushPorDataCentavos\":500,"
                + "\"precoBannerPorPeriodoCentavos\":700}";
        UUID pagamentoLegado = inserirPagamentoCartao(empresa.id, 500, "PROCESSANDO", legado, Timestamp.from(AGORA));
        persistenciaCartao.atualizar(pagamentoLegado, empresa.id, idAplicacaoApp, "PAGO",
                "or_legado", "paid", "Pagamento aprovado.", AGORA);
        assertThat(jdbc.queryForObject("select status from pagamento_anuncio where id = ?",
                String.class, pagamentoLegado)).isEqualTo("PAGO");
        assertThat(jdbc.queryForObject("select count(*) from oportunidade_trabalho where id_usuario = ?",
                Long.class, empresa.id)).isZero();
    }

    @Test
    void pesquisaAdministrativaFiltraOrdenaPaginaEAgregaSituacaoMista() throws Exception {
        var alpha = criarEmpresa("Padaria Alpha");
        var beta = criarEmpresa("Oficina Beta");
        UUID pagamentoAlpha = inserirPagamentoCartao(alpha.id, 1000, "PROCESSANDO",
                snapshotComVagasESemBanner(List.of("GARCOM", "COZINHEIRO")), Timestamp.from(AGORA));
        UUID pagamentoBeta = inserirPagamentoCartao(beta.id, 700, "PROCESSANDO",
                snapshotBannerComIntervalo(), Timestamp.from(AGORA));

        Instant criadoAlpha = Instant.parse("2026-12-15T02:00:00Z");
        Instant criadoBeta = Instant.parse("2026-12-16T02:00:00Z");
        persistenciaCartao.atualizar(pagamentoAlpha, alpha.id, idAplicacaoApp, "PAGO",
                "or_alpha", "paid", "ok", criadoAlpha);
        persistenciaCartao.atualizar(pagamentoBeta, beta.id, idAplicacaoApp, "PAGO",
                "or_beta", "paid", "ok", criadoBeta);
        UUID oportunidadeAlpha = jdbc.queryForObject(
                "select id from oportunidade_trabalho where id_usuario = ?", UUID.class, alpha.id);
        UUID oportunidadeBeta = jdbc.queryForObject(
                "select id from oportunidade_trabalho where id_usuario = ?", UUID.class, beta.id);

        jdbc.update("update servico_contratado set situacao_execucao = 'EXECUTADO' "
                + "where id_oportunidade = ? and sequencia = 1", oportunidadeAlpha);

        chamar(get(ADMIN), tokenAdmin, null)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.total").value(2))
                .andExpect(jsonPath("$.itens[0].id").value(oportunidadeBeta.toString()))
                .andExpect(jsonPath("$.itens[0].situacaoExecucao").value("PENDENTE"))
                .andExpect(jsonPath("$.itens[1].id").value(oportunidadeAlpha.toString()))
                .andExpect(jsonPath("$.itens[1].situacaoExecucao").value("MISTA"));
        chamar(get(ADMIN + "?tamanho=1&pagina=0"), tokenAdmin, null)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.total").value(2))
                .andExpect(jsonPath("$.tamanho").value(1))
                .andExpect(jsonPath("$.itens.length()").value(1))
                .andExpect(jsonPath("$.itens[0].id").value(oportunidadeBeta.toString()));
        chamar(get(ADMIN + "?tamanho=1&pagina=1"), tokenAdmin, null)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.itens[0].id").value(oportunidadeAlpha.toString()));

        chamar(get(ADMIN + "?empresa=alpha"), tokenAdmin, null)
                .andExpect(status().isOk()).andExpect(jsonPath("$.total").value(1))
                .andExpect(jsonPath("$.itens[0].id").value(oportunidadeAlpha.toString()));
        chamar(get(ADMIN + "?vaga=cozinheiro"), tokenAdmin, null)
                .andExpect(status().isOk()).andExpect(jsonPath("$.total").value(1))
                .andExpect(jsonPath("$.itens[0].id").value(oportunidadeAlpha.toString()));
        chamar(get(ADMIN + "?tipoServico=BANNER"), tokenAdmin, null)
                .andExpect(status().isOk()).andExpect(jsonPath("$.total").value(1))
                .andExpect(jsonPath("$.itens[0].id").value(oportunidadeBeta.toString()));
        chamar(get(ADMIN + "?situacaoExecucao=EXECUTADO"), tokenAdmin, null)
                .andExpect(status().isOk()).andExpect(jsonPath("$.total").value(1))
                .andExpect(jsonPath("$.itens[0].id").value(oportunidadeAlpha.toString()));
        chamar(get(ADMIN + "?situacaoExecucao=PENDENTE"), tokenAdmin, null)
                .andExpect(status().isOk()).andExpect(jsonPath("$.total").value(2));
        chamar(get(ADMIN + "?situacaoExecucao=CANCELADO"), tokenAdmin, null)
                .andExpect(status().isOk()).andExpect(jsonPath("$.total").value(0));
        chamar(get(ADMIN + "?modalidade=DATA_ESPECIFICA"), tokenAdmin, null)
                .andExpect(status().isOk()).andExpect(jsonPath("$.total").value(1))
                .andExpect(jsonPath("$.itens[0].id").value(oportunidadeAlpha.toString()));
        chamar(get(ADMIN + "?modalidade=INTERVALO_DATAS"), tokenAdmin, null)
                .andExpect(status().isOk()).andExpect(jsonPath("$.total").value(1))
                .andExpect(jsonPath("$.itens[0].id").value(oportunidadeBeta.toString()));
        chamar(get(ADMIN + "?criadoDe=2026-12-15&criadoAte=2026-12-15"), tokenAdmin, null)
                .andExpect(status().isOk()).andExpect(jsonPath("$.total").value(1))
                .andExpect(jsonPath("$.itens[0].id").value(oportunidadeBeta.toString()));
        chamar(get(ADMIN + "?criadoDe=2026-12-14&criadoAte=2026-12-14"), tokenAdmin, null)
                .andExpect(status().isOk()).andExpect(jsonPath("$.total").value(1))
                .andExpect(jsonPath("$.itens[0].id").value(oportunidadeAlpha.toString()));
        chamar(get(ADMIN + "?criadoDe=2026-12-17"), tokenAdmin, null)
                .andExpect(status().isOk()).andExpect(jsonPath("$.total").value(0));
    }

    private UUID inserirPagamentoCartao(UUID usuario, long valorCentavos, String status, String snapshot,
            Timestamp criadoEm) {
        UUID id = UUID.randomUUID();
        jdbc.update("""
                insert into pagamento_anuncio (id, id_usuario, id_aplicacao, idempotencia, hash_requisicao,
                    ambiente, status, valor_centavos, preco_push_centavos, preco_banner_centavos,
                    id_customer_pagarme, id_cartao_pagarme, bandeira, ultimos_quatro, id_recebedor_plataforma,
                    id_pedido_pagarme, status_pedido_pagarme, dados_anuncio, mensagem, criado_em, atualizado_em)
                values (?, ?, ?, ?, ?, 'DEV', ?, ?, 500, 700, 'cus_cliente', 'card_cartao', 'visa', '4242',
                    're_plataforma', 'or_inicial', 'processing', ?::jsonb, 'iniciado', ?, ?)
                """, id, usuario, idAplicacaoApp, id, "h".repeat(64), status, valorCentavos, snapshot,
                criadoEm, criadoEm);
        return id;
    }

    private UUID inserirPagamentoPix(UUID usuario, long valorCentavos, String status, String snapshot) {
        UUID id = UUID.randomUUID();
        jdbc.update("""
                insert into pagamento_anuncio_pix (id, id_usuario, id_aplicacao, idempotencia, hash_requisicao,
                    ambiente, status, valor_centavos, preco_push_centavos, preco_banner_centavos,
                    id_recebedor_plataforma, id_pedido_pagarme, id_cobranca_pagarme, id_transacao_pagarme,
                    end_to_end_id, status_pedido_pagarme, status_cobranca_pagarme, qr_code, qr_code_url,
                    expira_em, dados_anuncio, mensagem, ultimo_evento_id, criado_em, atualizado_em)
                values (?, ?, ?, ?, ?, 'DEV', ?, ?, 500, 700, 're_plataforma', 'or_pix_1', 'ch_pix_1',
                    null, null, 'pending', 'pending', '000201pix', 'https://pix.example/qr', ?, ?::jsonb,
                    'aguardando', null, ?, ?)
                """, id, usuario, idAplicacaoApp, id, "h".repeat(64), status, valorCentavos,
                Timestamp.from(AGORA.plusSeconds(3600)), snapshot, Timestamp.from(AGORA), Timestamp.from(AGORA));
        return id;
    }

    private String snapshotBase(boolean push, List<String> datasPush, boolean banner, int periodos,
            String inicioBanner, List<String> vagas, List<String> personalizadas) throws Exception {
        Map<String, Object> dados = new LinkedHashMap<>();
        dados.put("vagas", vagas);
        dados.put("vagasPersonalizadas", personalizadas);
        dados.put("push", push);
        dados.put("datasPush", datasPush);
        dados.put("banner", banner);
        dados.put("periodosBanner", periodos);
        if (inicioBanner != null) dados.put("inicioBanner", inicioBanner);
        List<Map<String, Object>> jornadas = new ArrayList<>();
        Map<String, Object> especifica = new LinkedHashMap<>();
        especifica.put("modalidade", "DATA_ESPECIFICA");
        especifica.put("dataInicio", "2027-01-10");
        especifica.put("dataFim", null);
        especifica.put("horaInicio", "10:00");
        especifica.put("horaFim", "12:00");
        jornadas.add(especifica);
        Map<String, Object> intervalo = new LinkedHashMap<>();
        intervalo.put("modalidade", "INTERVALO_DATAS");
        intervalo.put("dataInicio", "2027-01-11");
        intervalo.put("dataFim", "2027-01-13");
        intervalo.put("horaInicio", "18:00");
        intervalo.put("horaFim", "23:00");
        jornadas.add(intervalo);
        dados.put("jornadas", jornadas);
        dados.put("horasPorPeriodoBanner", 24);
        dados.put("precoPushPorDataCentavos", 500);
        dados.put("precoBannerPorPeriodoCentavos", 700);
        return json.writeValueAsString(dados);
    }

    private String snapshotPushEBanner(String inicioBanner) throws Exception {
        return snapshotBase(true, List.of("2027-01-10T12:00", "2027-01-09T12:00"), true, 2,
                inicioBanner, List.of("GARCOM", "COZINHEIRO"), List.of("Cuidador"));
    }

    private String snapshotApenasPush(String dataPush) throws Exception {
        return snapshotBase(true, List.of(dataPush), false, 0, null,
                List.of("GARCOM"), List.of());
    }

    private String snapshotComVagasESemBanner(List<String> vagas) throws Exception {
        var dados = (com.fasterxml.jackson.databind.node.ObjectNode) json.readTree(
                snapshotBase(true, List.of("2027-04-01T12:00", "2027-04-02T12:00"), false, 0, null,
                        vagas, List.of()));
        var especifica = dados.putArray("jornadas").addObject();
        especifica.put("modalidade", "DATA_ESPECIFICA");
        especifica.put("dataInicio", "2027-01-10");
        especifica.putNull("dataFim");
        especifica.put("horaInicio", "10:00");
        especifica.put("horaFim", "12:00");
        return json.writeValueAsString(dados);
    }

    private String snapshotBannerComIntervalo() throws Exception {
        Map<String, Object> dados = new LinkedHashMap<>();
        dados.put("vagas", List.of("ELETRICISTA"));
        dados.put("vagasPersonalizadas", List.of());
        dados.put("push", false);
        dados.put("datasPush", List.of());
        dados.put("banner", true);
        dados.put("periodosBanner", 1);
        dados.put("inicioBanner", "2027-05-01T09:00");
        List<Map<String, Object>> jornadas = new ArrayList<>();
        Map<String, Object> intervalo = new LinkedHashMap<>();
        intervalo.put("modalidade", "INTERVALO_DATAS");
        intervalo.put("dataInicio", "2027-05-02");
        intervalo.put("dataFim", "2027-05-05");
        intervalo.put("horaInicio", "08:00");
        intervalo.put("horaFim", "17:00");
        jornadas.add(intervalo);
        dados.put("jornadas", jornadas);
        dados.put("horasPorPeriodoBanner", 24);
        dados.put("precoPushPorDataCentavos", 500);
        dados.put("precoBannerPorPeriodoCentavos", 700);
        return json.writeValueAsString(dados);
    }

    private Empresa criarEmpresa(String nome) throws Exception {
        var conta = criarContaSimples();
        String telefone = telefone();
        enviar(put(APP + "/perfil"), conta.token,
                Map.of("nome", nome, "telefone", telefone)).andExpect(status().isOk());
        enviar(put(APP + "/perfil/papeis/EMPRESA"), conta.token, Map.of("selecionado", true))
                .andExpect(status().isOk());
        enviar(put(APP + "/perfil/localizacao/manual"), conta.token, Map.of("codigoIbge", 3550308))
                .andExpect(status().isOk());
        enviar(put(APP + "/perfil/localizacao-vaga"), conta.token,
                Map.of("latitude", -23.550520, "longitude", -46.633308, "rotulo", "  Centro,   São Paulo - SP "))
                .andExpect(status().isOk());
        String login = jdbc.queryForObject("select login from usuario where id = ?", String.class, conta.id);
        return new Empresa(conta.id, login, conta.email, conta.token, nome, telefone);
    }

    private String telefone() {
        return "+55349" + ThreadLocalRandom.current().nextInt(10_000_000, 100_000_000);
    }

    private Conta criarContaSimples() throws Exception {
        String email = UUID.randomUUID() + "@example.test";
        var dados = Map.of("email", email, "senha", SENHA);
        var criado = enviar(post(APP + "/autenticacao/cadastro"), null, dados).andExpect(status().isCreated());
        var resposta = corpo(criado).path("id").asText();
        var login = corpo(enviar(post(APP + "/autenticacao/login"), null, dados).andExpect(status().isOk()));
        UUID id = UUID.fromString(resposta);
        usuarios.add(id);
        return new Conta(id, email, email, login.path("tokenAcesso").asText());
    }

    private String criarUsuarioAdminSemPermissao() throws Exception {
        String login = "sem-perm-" + UUID.randomUUID().toString().substring(0, 8);
        UUID id = UUID.randomUUID();
        jdbc.update("insert into usuario (id, login, email, senha_hash, status) values (?, ?, ?, ?, 'ATIVO')",
                id, login, login + "@example.test", senhas.encode(SENHA));
        usuarios.add(id);
        jdbc.update("insert into usuario_aplicacao (id_usuario, id_aplicacao) values (?, ?)", id, ADMIN_APP_ID);
        return loginAplicacao(ADMIN_SLUG, login).path("tokenAcesso").asText();
    }

    private JsonNode loginAplicacao(String slug, String login) throws Exception {
        var resposta = enviar(post("/api/v1/aplicacoes/" + slug + "/autenticacao/login"), null,
                Map.of("login", login, "senha", SENHA)).andExpect(status().isOk());
        return corpo(resposta);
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

    private UUID permissaoPlataformaAdmin() {
        var existentes = jdbc.query("select id from permissao where codigo = ?",
                (linha, indice) -> linha.getObject("id", UUID.class), AcessoAdministrativo.PLATAFORMA_ADMINISTRAR);
        if (!existentes.isEmpty()) return existentes.getFirst();
        UUID id = UUID.randomUUID();
        jdbc.update("insert into permissao (id, codigo, status) values (?, ?, 'ATIVO')",
                id, AcessoAdministrativo.PLATAFORMA_ADMINISTRAR);
        permissoes.add(id);
        return id;
    }

    private void removerTokensESessoes(String coluna, UUID valor) {
        int removidos;
        do {
            removidos = jdbc.update("delete from tokens_atualizacao t where t.id_sessao in "
                    + "(select s.id from sessoes s where s." + coluna + ") "
                    + "and not exists (select 1 from tokens_atualizacao sucessor "
                    + "where sucessor.id_anterior = t.id)", valor);
        } while (removidos > 0);
        jdbc.update("delete from sessoes where " + coluna, valor);
    }

    private ResultActions chamar(MockHttpServletRequestBuilder requisicao, String token, Object dados)
            throws Exception {
        return enviar(requisicao, token, dados);
    }

    private ResultActions enviar(MockHttpServletRequestBuilder requisicao, String token, Object dados)
            throws Exception {
        requisicao.with(req -> {
            req.setRemoteAddr("192.0.2." + (ENDERECOS.getAndIncrement() % 250 + 1));
            return req;
        });
        if (token != null) requisicao.header(HttpHeaders.AUTHORIZATION, "Bearer " + token);
        if (dados != null) requisicao.contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsBytes(dados));
        return mvc.perform(requisicao);
    }

    private JsonNode corpo(ResultActions resposta) throws Exception {
        return json.readTree(resposta.andReturn().getResponse().getContentAsByteArray());
    }

    private record Conta(UUID id, String login, String email, String token) {
    }

    private record Empresa(UUID id, String login, String email, String token, String nome, String telefone) {
    }
}
