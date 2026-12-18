package br.com.hubdeservicos.service.configuracao;

import static br.com.hubdeservicos.service.configuracao.AmbienteServicosService.Ambiente.DEV;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withException;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import br.com.hubdeservicos.service.configuracao.ConfiguracoesExternasService.HctiVO;
import java.net.SocketTimeoutException;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.test.web.client.ResponseActions;
import org.springframework.web.client.RestClient;
import org.springframework.web.server.ResponseStatusException;

class ClienteUsoHctiTest {
    private static final Instant AGORA = Instant.parse("2026-12-17T12:00:00Z");
    private static final HctiVO CONTA = new HctiVO(DEV, "teste", "segredo", 50);
    private MockRestServiceServer servidor;
    private ClienteUsoHcti cliente;

    @BeforeEach
    void preparar() {
        var builder = RestClient.builder();
        servidor = MockRestServiceServer.bindTo(builder).build();
        cliente = new ClienteUsoHcti(builder.build(), Clock.fixed(AGORA, ZoneOffset.UTC));
    }

    private ResponseActions consulta() {
        return servidor.expect(requestTo("https://hcti.io/v1/usage"))
                .andExpect(method(HttpMethod.GET))
                .andExpect(header(HttpHeaders.AUTHORIZATION, "Basic dGVzdGU6c2VncmVkbw=="));
    }

    @Test
    void consultaUmaVezSomenteOCicloAtualSemSomarSeries() {
        consulta().andRespond(withSuccess("""
                {"data":{"month":{"2026-12-01T00:00:00Z":300}},"per_billing_period":[
                    {"start":"2026-11-12T00:00:00Z","end":"2026-12-12T00:00:00Z","total_images":32},
                    {"start":"2026-12-12T00:00:00Z","end":"2027-01-12T00:00:00Z","total_images":12},
                    {"start":"2027-01-12T00:00:00Z","end":null,"total_images":0}]}
                """, MediaType.APPLICATION_JSON));
        var resumo = cliente.consultar(CONTA);
        assertThat(resumo.getInicio()).isEqualTo(Instant.parse("2026-12-12T00:00:00Z"));
        assertThat(resumo.getFim()).isEqualTo(Instant.parse("2027-01-12T00:00:00Z"));
        assertThat(resumo.getConsumidos()).isEqualTo(12L);
        assertThat(resumo.getCota()).isEqualTo(50);
        assertThat(resumo.getDisponiveis()).isEqualTo(38L);
        servidor.verify();
    }

    @ParameterizedTest
    @CsvSource({"0,50,50", "0,,", "75,50,0", "25,,"})
    void respeitaCicloAbertoCotaAusenteEExcedente(long total, Integer limite, Long saldo) {
        consulta().andRespond(withSuccess("""
                {"per_billing_period":[{"start":"2026-12-17T12:00:00Z","end":null,"total_images":%d}]}
                """.formatted(total), MediaType.APPLICATION_JSON));
        var conta = new HctiVO(DEV, "teste", "segredo", limite);
        var resumo = cliente.consultar(conta);
        assertThat(resumo.getConsumidos()).isEqualTo(total);
        assertThat(resumo.getDisponiveis()).isEqualTo(saldo);
        assertThat(resumo.getFim()).isNull();
    }

    @Test
    void naoReciclaPeriodoVencidoNemPresumeZero() {
        consulta().andRespond(withSuccess("""
                {"per_billing_period":[{"start":"2026-11-17T12:00:00Z","end":"2026-12-17T12:00:00Z","total_images":5}]}
                """, MediaType.APPLICATION_JSON));
        var resumo = cliente.consultar(CONTA);
        assertThat(resumo.getConsumidos()).isNull();
        assertThat(resumo.getDisponiveis()).isNull();
    }

    @ParameterizedTest
    @ValueSource(strings = {"{}", "invalido", """
            {"per_billing_period":[{"start":"2026-12-01T00:00:00Z","end":null,"total_images":-1}]}
            """, """
            {"per_billing_period":[{"start":"invalido","end":null,"total_images":7}]}
            """})
    void recusaRespostasInvalidas(String dados) {
        consulta().andRespond(withSuccess(dados, MediaType.APPLICATION_JSON));
        verificarErro(HttpStatus.BAD_GATEWAY, "dados de consumo inválidos");
    }

    @ParameterizedTest
    @CsvSource({"401,Credenciais", "403,usage:read", "429,Limite", "500,atender", "302,atender"})
    void naoPropagaCorpoNemDesconectaAdministrador(int status, String mensagem) {
        consulta().andRespond(withStatus(HttpStatus.valueOf(status)).body("segredo"));
        verificarErro(HttpStatus.BAD_GATEWAY, mensagem);
    }

    @Test
    void sinalizaFalhaDeConexao() {
        var falha = new SocketTimeoutException("segredo");
        consulta().andRespond(withException(falha));
        verificarErro(HttpStatus.SERVICE_UNAVAILABLE, "conectar");
    }

    private void verificarErro(HttpStatus status, String mensagem) {
        assertThatThrownBy(() -> cliente.consultar(CONTA)).isInstanceOfSatisfying(ResponseStatusException.class, erro -> {
            assertThat(erro.getStatusCode()).isEqualTo(status);
            assertThat(erro.getReason()).contains(mensagem).doesNotContain("segredo");
            assertThat(erro.getCause()).isNull();
        });
        servidor.verify();
    }
}
