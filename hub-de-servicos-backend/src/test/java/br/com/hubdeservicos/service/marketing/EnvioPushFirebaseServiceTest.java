package br.com.hubdeservicos.service.marketing;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import br.com.hubdeservicos.entity.marketing.DisparoPushEntity;
import br.com.hubdeservicos.entity.marketing.PublicoMarketing;
import br.com.hubdeservicos.entity.marketing.StatusDisparoPush;
import br.com.hubdeservicos.repository.marketing.InstalacaoPushRepository;
import br.com.hubdeservicos.service.configuracao.ConfiguracoesExternasService;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.springframework.web.server.ResponseStatusException;

class EnvioPushFirebaseServiceTest {
    private static final Clock RELOGIO = Clock.fixed(Instant.parse("2026-12-06T12:00:00Z"), ZoneOffset.UTC);

    private final InstalacaoPushRepository instalacoes = mock(InstalacaoPushRepository.class);
    private final ConfiguracoesExternasService configuracoes = mock(ConfiguracoesExternasService.class);
    private final FirebaseAdminClient firebase = mock(FirebaseAdminClient.class);
    private final EnvioPushFirebaseService service = new EnvioPushFirebaseService(instalacoes, configuracoes,
            firebase, RELOGIO);

    @ParameterizedTest
    @EnumSource(PublicoMarketing.class)
    void consultaOsTokensDoPublicoSelecionado(PublicoMarketing publico) {
        var disparo = disparo(publico);
        String codigoPapel = switch (publico) {
        case TODOS -> null;
        case EMPRESAS -> "PLATAFORMA_EMPRESA";
        case TRABALHADORES -> "PLATAFORMA_TRABALHADOR";
        };
        when(instalacoes.listarTokensElegiveis("hub-de-servicos-app", codigoPapel)).thenReturn(List.of());

        var resultado = service.enviar(disparo);

        assertThat(resultado.status()).isEqualTo(StatusDisparoPush.SEM_DESTINATARIOS);
        assertThat(resultado.totalDestinatarios()).isZero();
        verify(instalacoes).listarTokensElegiveis("hub-de-servicos-app", codigoPapel);
        verifyNoInteractions(configuracoes, firebase);
    }

    @Test
    void naoExpoeTokensQuandoOEnvioFirebaseEstaDesativado() {
        var disparo = disparo(PublicoMarketing.TODOS);
        String token = "token-privado-de-teste";
        when(instalacoes.listarTokensElegiveis("hub-de-servicos-app", null)).thenReturn(List.of(token));
        when(configuracoes.lerFirebaseAndroid())
                .thenThrow(new ResponseStatusException(org.springframework.http.HttpStatus.SERVICE_UNAVAILABLE));

        var resultado = service.enviar(disparo);

        assertThat(resultado.status()).isEqualTo(StatusDisparoPush.FALHOU);
        assertThat(resultado.totalDestinatarios()).isEqualTo(1);
        assertThat(resultado.erroResumo()).doesNotContain(token);
        verifyNoInteractions(firebase);
    }

    private static DisparoPushEntity disparo(PublicoMarketing publico) {
        var disparo = mock(DisparoPushEntity.class);
        when(disparo.getId()).thenReturn(UUID.fromString("22222222-2222-4222-8222-222222222222"));
        when(disparo.getIdMensagem()).thenReturn(UUID.fromString("11111111-1111-4111-8111-111111111111"));
        when(disparo.getPublico()).thenReturn(publico);
        return disparo;
    }
}
