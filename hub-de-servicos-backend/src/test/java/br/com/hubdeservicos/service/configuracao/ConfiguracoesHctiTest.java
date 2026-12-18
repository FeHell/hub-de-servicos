package br.com.hubdeservicos.service.configuracao;

import static br.com.hubdeservicos.entity.configuracao.ServicoExterno.HTML_CSS_TO_IMAGE;
import static br.com.hubdeservicos.service.configuracao.AmbienteServicosService.Ambiente.DEV;
import static br.com.hubdeservicos.service.configuracao.AmbienteServicosService.Ambiente.PROD;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import br.com.hubdeservicos.common.StatusCadastro;
import br.com.hubdeservicos.entity.configuracao.ConfiguracaoSistemaEntity;
import br.com.hubdeservicos.repository.configuracao.ConfiguracaoSistemaRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.Clock;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.BeanUtils;
import org.springframework.http.HttpStatus;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.server.ResponseStatusException;

class ConfiguracoesHctiTest {
    private final AmbienteServicosService ambientes = mock(AmbienteServicosService.class);
    private final ConfiguracaoSistemaRepository repo = mock(ConfiguracaoSistemaRepository.class);
    private final CriptografiaCredenciais criptografia = new CriptografiaCredenciais(
            Base64.getEncoder().encodeToString(new byte[32]));
    private final ConfiguracoesExternasService servico = new ConfiguracoesExternasService(repo, criptografia,
            Clock.systemUTC(), ambientes);
    private final List<ConfiguracaoSistemaEntity> entradas = new ArrayList<>();

    @BeforeEach
    void preparar() {
        for (String ambiente : List.of("dev", "prod")) {
            for (String campo : List.of("enabled", "apiId", "apiKey", "creditLimit")) {
                var entrada = BeanUtils.instantiateClass(ConfiguracaoSistemaEntity.class);
                ReflectionTestUtils.setField(entrada, "chave", "hcti." + ambiente + "." + campo);
                ReflectionTestUtils.setField(entrada, "status", StatusCadastro.ATIVO);
                ReflectionTestUtils.setField(entrada, "sensivel", campo.equals("apiKey"));
                ReflectionTestUtils.setField(entrada, "valor", campo.equals("enabled") ? "false" : "");
                entradas.add(entrada);
            }
        }
        when(repo.findForUpdateByServicoOrderByChave(HTML_CSS_TO_IMAGE.name())).thenReturn(entradas);
        when(repo.findByServicoOrderByChave(HTML_CSS_TO_IMAGE.name())).thenReturn(entradas);
    }

    @Test
    void cifraPreservaESubstituiSegredoSemRetornarNaConsulta() throws Exception {
        var alteradas = servico.atualizar(HTML_CSS_TO_IMAGE, Map.of("hcti.dev.enabled", "true",
                "hcti.dev.apiId", "id-dev", "hcti.dev.apiKey", "segredo-dev", "hcti.dev.creditLimit", "50"));
        assertThat(alteradas).hasSize(4);
        var cifrada = entradas.get(2).getValor();
        assertThat(cifrada).startsWith("v1:").doesNotContain("segredo-dev");
        var json = new ObjectMapper();
        var resposta = json.writeValueAsString(servico.consultar(HTML_CSS_TO_IMAGE));
        assertThat(resposta).doesNotContain("segredo-dev", cifrada).contains("id-dev");
        assertThat(servico.atualizar(HTML_CSS_TO_IMAGE, Map.of("hcti.dev.apiKey", "  "))).isEmpty();
        var dev = servico.lerHcti(DEV);
        assertThat(dev.cota()).isEqualTo(50);
        assertThat(dev.apiKey()).isEqualTo("segredo-dev");
        assertThat(json.writeValueAsString(dev)).doesNotContain("segredo-dev");
        assertThat(dev.toString()).doesNotContain("segredo-dev");
        servico.atualizar(HTML_CSS_TO_IMAGE, Map.of("hcti.dev.apiKey", "substituida", "hcti.dev.creditLimit", ""));
        assertThat(servico.lerHcti(DEV).apiKey()).isEqualTo("substituida");
        assertThat(servico.lerHcti(DEV).cota()).isNull();
        verifyNoInteractions(ambientes);
    }

    @Test
    void segueDevModeSemFallbackECredencialNaoPodeSerCopiadaEntreAmbientes() {
        servico.atualizar(HTML_CSS_TO_IMAGE, Map.of("hcti.dev.enabled", "true",
                "hcti.dev.apiId", "id-dev", "hcti.dev.apiKey", "segredo-dev"));
        when(ambientes.atual()).thenReturn(DEV, PROD);
        assertThat(servico.lerHcti().apiId()).isEqualTo("id-dev");
        assertThatThrownBy(servico::lerHcti).isInstanceOfSatisfying(ResponseStatusException.class,
                erro -> assertThat(erro.getStatusCode()).isEqualTo(HttpStatus.CONFLICT));
        servico.atualizar(HTML_CSS_TO_IMAGE, Map.of("hcti.prod.enabled", "true",
                "hcti.prod.apiId", "id-prod", "hcti.prod.apiKey", "segredo-prod"));
        assertThat(servico.lerHcti().apiKey()).isEqualTo("segredo-prod");
        ReflectionTestUtils.setField(entradas.get(6), "valor", entradas.get(2).getValor());
        assertThatThrownBy(() -> servico.lerHcti(PROD)).isInstanceOfSatisfying(ResponseStatusException.class,
                erro -> assertThat(erro.getStatusCode()).isEqualTo(HttpStatus.SERVICE_UNAVAILABLE));
    }

    @ParameterizedTest
    @CsvSource({"enabled,sim", "enabled,true", "apiId,teste:id", "apiKey,com espaco", "creditLimit,0",
            "creditLimit,-1", "creditLimit,1.2", "creditLimit,1000000000", "outro,teste"})
    void validaAntesDeGravar(String campo, String valor) {
        assertThatThrownBy(() -> servico.atualizar(HTML_CSS_TO_IMAGE, Map.of("hcti.dev." + campo, valor)))
                .isInstanceOfSatisfying(ResponseStatusException.class,
                        erro -> assertThat(erro.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST));
    }
}
