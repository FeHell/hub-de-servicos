package br.com.hubdeservicos.service.marketing;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import br.com.hubdeservicos.entity.marketing.MensagemMarketingEntity;
import br.com.hubdeservicos.entity.marketing.PublicoMarketing;
import br.com.hubdeservicos.repository.marketing.DisparoPushRepository;
import br.com.hubdeservicos.repository.marketing.EntregaPushRepository;
import br.com.hubdeservicos.repository.marketing.InstalacaoPushRepository;
import br.com.hubdeservicos.repository.marketing.InstalacaoPushRepository.InstalacaoElegivelProjecao;
import br.com.hubdeservicos.repository.marketing.MensagemMarketingRepository;
import br.com.hubdeservicos.repository.marketing.NotificacaoPushRepository;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class DisparosPushServiceTest {
    private static final Clock RELOGIO = Clock.fixed(Instant.parse("2026-12-07T12:00:00Z"), ZoneOffset.UTC);

    private static final UUID ID_APLICACAO = UUID.fromString("11111111-1111-4111-8111-111111111111");

    private static final UUID ID_USUARIO_A = UUID.fromString("22222222-2222-4222-8222-222222222222");

    private static final UUID ID_USUARIO_B = UUID.fromString("33333333-3333-4333-8333-333333333333");

    private final MensagemMarketingRepository mensagens = mock(MensagemMarketingRepository.class);

    private final DisparoPushRepository disparos = mock(DisparoPushRepository.class);

    private final InstalacaoPushRepository instalacoes = mock(InstalacaoPushRepository.class);

    private final NotificacaoPushRepository notificacoes = mock(NotificacaoPushRepository.class);

    private final EntregaPushRepository entregas = mock(EntregaPushRepository.class);

    private final EntregasPushService processamentoEntregas = mock(EntregasPushService.class);

    private final DisparosPushService service = new DisparosPushService(mensagens, disparos, instalacoes,
            notificacoes, entregas, processamentoEntregas, RELOGIO);

    @Test
    void criaUmaNotificacaoPorUsuarioEUmaEntregaPorInstalacao() {
        UUID idMensagem = UUID.fromString("44444444-4444-4444-8444-444444444444");
        UUID idAutor = UUID.fromString("55555555-5555-4555-8555-555555555555");
        UUID idSolicitante = UUID.fromString("66666666-6666-4666-8666-666666666666");
        var mensagem = mensagem(idMensagem, PublicoMarketing.TODOS);
        when(mensagens.buscarParaDisparo(idMensagem)).thenReturn(Optional.of(mensagem));
        var instalacoesElegiveis = List.of(instalacao(ID_USUARIO_A, "token-a1"),
                instalacao(ID_USUARIO_A, "token-a2"), instalacao(ID_USUARIO_B, "token-b1"));
        when(instalacoes.listarInstalacoesElegiveis("hub-de-servicos-app", null))
                .thenReturn(instalacoesElegiveis);
        var disparoSalvo = mock(br.com.hubdeservicos.entity.marketing.DisparoPushEntity.class);
        when(disparoSalvo.getId()).thenReturn(UUID.fromString("77777777-7777-4777-8777-777777777777"));
        when(disparos.saveAndFlush(any())).thenReturn(disparoSalvo);
        when(notificacoes.saveAndFlush(any())).thenAnswer(inv -> {
            var notificacaoSalva = mock(br.com.hubdeservicos.entity.marketing.NotificacaoPushEntity.class);
            when(notificacaoSalva.getId()).thenReturn(UUID.randomUUID());
            return notificacaoSalva;
        });
        when(entregas.saveAndFlush(any())).thenAnswer(inv -> inv.getArgument(0));

        var preparacao = service.preparar(idMensagem, idSolicitante);

        assertThat(preparacao.destinatarios()).hasSize(3);
        assertThat(preparacao.destinatarios().stream().map(d -> d.idUsuario()).distinct()).containsExactlyInAnyOrder(ID_USUARIO_A, ID_USUARIO_B);
        assertThat(preparacao.destinatarios().stream().map(d -> d.token())).containsExactly("token-a1", "token-a2",
                "token-b1");
        verify(notificacoes, times(2)).saveAndFlush(any());
        verify(entregas, times(3)).saveAndFlush(any());
    }

    @Test
    void semInstalacoesElegiveisNaoCriaNotificacoesNemEntregas() {
        UUID idMensagem = UUID.fromString("44444444-4444-4444-8444-444444444444");
        UUID idAutor = UUID.fromString("55555555-5555-4555-8555-555555555555");
        UUID idSolicitante = UUID.fromString("66666666-6666-4666-8666-666666666666");
        var mensagem = mensagem(idMensagem, PublicoMarketing.EMPRESAS);
        when(mensagens.buscarParaDisparo(idMensagem)).thenReturn(Optional.of(mensagem));
        when(instalacoes.listarInstalacoesElegiveis("hub-de-servicos-app", "PLATAFORMA_EMPRESA"))
                .thenReturn(List.of());
        when(disparos.saveAndFlush(any())).thenAnswer(inv -> inv.getArgument(0));

        var preparacao = service.preparar(idMensagem, idSolicitante);

        assertThat(preparacao.destinatarios()).isEmpty();
        verify(notificacoes, times(0)).saveAndFlush(any());
        verify(entregas, times(0)).saveAndFlush(any());
    }

    private MensagemMarketingEntity mensagem(UUID idMensagem, PublicoMarketing publico) {
        var mensagem = mock(MensagemMarketingEntity.class);
        when(mensagem.getId()).thenReturn(idMensagem);
        when(mensagem.getTitulo()).thenReturn("Titulo");
        when(mensagem.getConteudo()).thenReturn("Conteudo");
        when(mensagem.getPublico()).thenReturn(publico);
        return mensagem;
    }

    private InstalacaoElegivelProjecao instalacao(UUID idUsuario, String token) {
        var projecao = mock(InstalacaoElegivelProjecao.class);
        when(projecao.getId()).thenReturn(UUID.randomUUID());
        when(projecao.getIdUsuario()).thenReturn(idUsuario);
        when(projecao.getIdAplicacao()).thenReturn(ID_APLICACAO);
        when(projecao.getTokenFcm()).thenReturn(token);
        return projecao;
    }
}
