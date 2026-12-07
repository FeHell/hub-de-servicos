package br.com.hubdeservicos.service.configuracao;

import static br.com.hubdeservicos.entity.configuracao.ServicoExterno.FIREBASE_ANDROID;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.ignoreStubs;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

import br.com.hubdeservicos.common.StatusCadastro;
import br.com.hubdeservicos.entity.configuracao.ConfiguracaoSistemaEntity;
import br.com.hubdeservicos.repository.configuracao.ConfiguracaoSistemaRepository;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

class ConfiguracoesFirebaseAndroidTest {
    private static final String DEV_PROJETO = "firebase.android.dev.projectId";
    private static final String DEV_ENVIO = "firebase.android.dev.enabled";
    private static final String PROD_PROJETO = "firebase.android.prod.projectId";
    private static final String PROD_ENVIO = "firebase.android.prod.enabled";
    private static final Instant AGORA = Instant.parse("2026-12-06T00:00:00Z");

    private final ConfiguracaoSistemaRepository repositorio = mock(ConfiguracaoSistemaRepository.class);
    private final ConfiguracoesExternasService servico = new ConfiguracoesExternasService(repositorio,
            mock(CriptografiaCredenciais.class), Clock.fixed(AGORA, ZoneOffset.UTC), mock(AmbienteServicosService.class));
    private final ConfiguracaoSistemaEntity devProjeto = entrada(DEV_PROJETO, "hub-teste-dev");
    private final ConfiguracaoSistemaEntity devEnvio = entrada(DEV_ENVIO, "true");
    private final ConfiguracaoSistemaEntity prodProjeto = entrada(PROD_PROJETO, "");
    private final ConfiguracaoSistemaEntity prodEnvio = entrada(PROD_ENVIO, "false");

    @BeforeEach
    void prepararConfiguracoes() {
        when(repositorio.findForUpdateByServicoOrderByChave(FIREBASE_ANDROID.name()))
                .thenReturn(List.of(devProjeto, devEnvio, prodProjeto, prodEnvio));
    }

    @Test
    void salvaProjetoEAtivacaoJuntosNoAmbienteSolicitado() {
        assertThat(servico.atualizar(FIREBASE_ANDROID,
                Map.of(PROD_PROJETO, " hub-teste-prod ", PROD_ENVIO, "true")))
                .containsExactlyInAnyOrder(prodProjeto, prodEnvio);
        verify(prodProjeto).atualizarValor("hub-teste-prod", AGORA);
        verify(prodEnvio).atualizarValor("true", AGORA);
    }

    @Test
    void rejeitaAtivacaoSemIdMesmoQueOutroAmbienteTenhaProjeto() {
        verificarRejeicao(Map.of(PROD_ENVIO, "true"));
        verificarRejeicao(Map.of(PROD_PROJETO, "https://projeto.example", PROD_ENVIO, "true"));
        verificarRejeicao(Map.of(PROD_ENVIO, "on"));
        verificarRejeicao(Map.of(DEV_PROJETO, ""));
        verifyNoMoreInteractions(ignoreStubs(devProjeto, devEnvio, prodProjeto, prodEnvio));
    }

    @Test
    void permiteDesativarELimparProjetoNaMesmaAtualizacao() {
        assertThat(servico.atualizar(FIREBASE_ANDROID, Map.of(DEV_PROJETO, "", DEV_ENVIO, "false")))
                .containsExactlyInAnyOrder(devProjeto, devEnvio);
        verify(devProjeto).atualizarValor("", AGORA);
        verify(devEnvio).atualizarValor("false", AGORA);
    }

    private void verificarRejeicao(Map<String, String> valores) {
        assertThatThrownBy(() -> servico.atualizar(FIREBASE_ANDROID, valores))
                .isInstanceOfSatisfying(ResponseStatusException.class,
                        erro -> assertThat(erro.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST));
    }

    private static ConfiguracaoSistemaEntity entrada(String chave, String valor) {
        var entrada = mock(ConfiguracaoSistemaEntity.class);
        when(entrada.getChave()).thenReturn(chave);
        when(entrada.getValor()).thenReturn(valor);
        when(entrada.getStatus()).thenReturn(StatusCadastro.ATIVO);
        when(entrada.isSensivel()).thenReturn(false);
        return entrada;
    }
}
