package br.com.hubdeservicos.service.marketing;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import br.com.hubdeservicos.entity.marketing.DisparoPushEntity;
import br.com.hubdeservicos.entity.marketing.PublicoMarketing;
import br.com.hubdeservicos.entity.marketing.StatusDisparoPush;
import br.com.hubdeservicos.repository.marketing.InstalacaoPushRepository;
import br.com.hubdeservicos.service.configuracao.ConfiguracoesExternasService;
import br.com.hubdeservicos.service.marketing.DisparosPushService.DestinatarioPushVO;
import br.com.hubdeservicos.service.marketing.DisparosPushService.PreparacaoDisparoPushVO;
import com.google.firebase.messaging.BatchResponse;
import com.google.firebase.messaging.FirebaseMessaging;
import com.google.firebase.messaging.FirebaseMessagingException;
import com.google.firebase.messaging.MessagingErrorCode;
import com.google.firebase.messaging.MulticastMessage;
import com.google.firebase.messaging.SendResponse;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;

class EnvioPushFirebaseServiceTest {
    private static final Clock RELOGIO = Clock.fixed(Instant.parse("2026-12-06T12:00:00Z"), ZoneOffset.UTC);

    private static final UUID ID_DISPARO = UUID.fromString("22222222-2222-4222-8222-222222222222");

    private static final UUID ID_MENSAGEM = UUID.fromString("11111111-1111-4111-8111-111111111111");

    private final InstalacaoPushRepository instalacoes = mock(InstalacaoPushRepository.class);

    private final ConfiguracoesExternasService configuracoes = mock(ConfiguracoesExternasService.class);

    private final FirebaseAdminClient firebase = mock(FirebaseAdminClient.class);

    private final EntregasPushService entregas = mock(EntregasPushService.class);

    private final EnvioPushFirebaseService service = new EnvioPushFirebaseService(instalacoes, configuracoes,
            firebase, entregas, RELOGIO);

    @Test
    void semDestinatariosNaoConsultaFirebaseNemEntregas() {
        var preparacao = preparacao(List.of());

        var resultado = service.enviar(preparacao);

        assertThat(resultado.status()).isEqualTo(StatusDisparoPush.SEM_DESTINATARIOS);
        assertThat(resultado.totalDestinatarios()).isZero();
        verifyNoInteractions(configuracoes, firebase, entregas, instalacoes);
    }

    @Test
    void naoExpoeTokensQuandoOEnvioFirebaseEstaDesativado() {
        String token = "token-privado-de-teste";
        UUID idEntrega = UUID.fromString("33333333-3333-4333-8333-333333333333");
        var destinatario = destinatario(idEntrega, token);
        var preparacao = preparacao(List.of(destinatario));
        when(configuracoes.lerFirebaseAndroid())
                .thenThrow(new ResponseStatusException(org.springframework.http.HttpStatus.SERVICE_UNAVAILABLE));

        var resultado = service.enviar(preparacao);

        assertThat(resultado.status()).isEqualTo(StatusDisparoPush.FALHOU);
        assertThat(resultado.totalDestinatarios()).isEqualTo(1);
        assertThat(resultado.erroResumo()).doesNotContain(token);
        verify(entregas).marcarPendentesComoFalha(List.of(idEntrega), "CONFIGURACAO_FIREBASE");
        verifyNoInteractions(firebase);
    }

    @Test
    void registraAceiteEFalhaPorEntregaEDesativaTokenNaoRegistrado() throws Exception {
        UUID idEntregaAceita = UUID.fromString("33333333-3333-4333-8333-333333333333");
        UUID idEntregaFalha = UUID.fromString("44444444-4444-4444-8444-444444444444");
        var destinatarioAceito = destinatario(idEntregaAceita, "token-aceito");
        var destinatarioFalha = destinatario(idEntregaFalha, "token-invalido");
        var preparacao = preparacao(List.of(destinatarioAceito, destinatarioFalha));
        var ambiente = br.com.hubdeservicos.service.configuracao.AmbienteServicosService.Ambiente.DEV;
        var projeto = new ConfiguracoesExternasService.FirebaseAndroidVO(ambiente, "projeto-teste", null);
        when(configuracoes.lerFirebaseAndroid()).thenReturn(projeto);
        var mensageria = mock(FirebaseMessaging.class);
        when(firebase.paraProjeto("projeto-teste", null)).thenReturn(mensageria);
        var respostaAceita = mock(SendResponse.class);
        when(respostaAceita.isSuccessful()).thenReturn(true);
        when(respostaAceita.getMessageId()).thenReturn("projects/projeto/messages/1");
        var excecao = mock(FirebaseMessagingException.class);
        when(excecao.getMessagingErrorCode()).thenReturn(MessagingErrorCode.UNREGISTERED);
        var respostaFalha = mock(SendResponse.class);
        when(respostaFalha.isSuccessful()).thenReturn(false);
        when(respostaFalha.getException()).thenReturn(excecao);
        var lote = mock(BatchResponse.class);
        when(lote.getResponses()).thenReturn(List.of(respostaAceita, respostaFalha));
        when(lote.getSuccessCount()).thenReturn(1);
        when(lote.getFailureCount()).thenReturn(1);
        when(mensageria.sendEachForMulticast(any(MulticastMessage.class))).thenReturn(lote);

        var resultado = service.enviar(preparacao);

        assertThat(resultado.status()).isEqualTo(StatusDisparoPush.PARCIAL);
        assertThat(resultado.totalDestinatarios()).isEqualTo(2);
        assertThat(resultado.totalAceitos()).isEqualTo(1);
        assertThat(resultado.totalFalhas()).isEqualTo(1);
        verify(entregas).registrarAceite(idEntregaAceita, "projects/projeto/messages/1");
        verify(entregas).registrarFalha(idEntregaFalha, "UNREGISTERED");
        verify(instalacoes).desativarTokens(List.of("token-invalido"), Instant.parse("2026-12-06T12:00:00Z"));
    }

    private PreparacaoDisparoPushVO preparacao(List<DestinatarioPushVO> destinatarios) {
        var disparo = disparo();
        var preparacao = new PreparacaoDisparoPushVO(disparo, destinatarios);
        return preparacao;
    }

    private DestinatarioPushVO destinatario(UUID idEntrega, String token) {
        UUID idNotificacao = UUID.fromString("55555555-5555-4555-8555-555555555555");
        UUID idInstalacao = UUID.fromString("66666666-6666-4666-8666-666666666666");
        UUID idUsuario = UUID.fromString("77777777-7777-4777-8777-777777777777");
        var destinatario = new DestinatarioPushVO(idEntrega, idNotificacao, idInstalacao, idUsuario, token);
        return destinatario;
    }

    private DisparoPushEntity disparo() {
        var disparo = mock(DisparoPushEntity.class);
        when(disparo.getId()).thenReturn(ID_DISPARO);
        when(disparo.getIdMensagem()).thenReturn(ID_MENSAGEM);
        when(disparo.getPublico()).thenReturn(PublicoMarketing.TODOS);
        when(disparo.getTitulo()).thenReturn("Titulo de teste");
        when(disparo.getConteudo()).thenReturn("Conteudo de teste");
        return disparo;
    }
}
