package br.com.hubdeservicos.service.app;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import br.com.hubdeservicos.entity.marketing.DisparoPushEntity;
import br.com.hubdeservicos.entity.marketing.NotificacaoPushEntity;
import br.com.hubdeservicos.entity.marketing.PublicoMarketing;
import br.com.hubdeservicos.repository.marketing.DisparoPushRepository;
import br.com.hubdeservicos.repository.marketing.NotificacaoPushRepository;
import br.com.hubdeservicos.service.configuracao.AmbienteServicosService;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

class ConsultaNotificacoesAppServiceTest {
    private static final UUID ID_USUARIO = UUID.fromString("11111111-1111-4111-8111-111111111111");

    private static final UUID ID_APLICACAO = UUID.fromString("22222222-2222-4222-8222-222222222222");

    private static final UUID ID_DISPARO = UUID.fromString("33333333-3333-4333-8333-333333333333");

    private static final Instant CRIADA_EM = Instant.parse("2026-12-07T12:00:00Z");

    private final NotificacaoPushRepository notificacoes = mock(NotificacaoPushRepository.class);

    private final DisparoPushRepository disparos = mock(DisparoPushRepository.class);

    private final Clock relogio = mock(Clock.class);

    private final AmbienteServicosService ambientes = mock(AmbienteServicosService.class);

    @org.junit.jupiter.api.BeforeEach
    void modoDev() {
        when(ambientes.atual()).thenReturn(AmbienteServicosService.Ambiente.DEV);
    }

    private final ConsultaNotificacoesAppService service = new ConsultaNotificacoesAppService(notificacoes, disparos,
            relogio, ambientes);

    @Test
    void listaTrazTituloEConteudoDoRetratoDoDisparo() {
        var notificacao = notificacao();
        var disparo = disparo();
        when(notificacoes.listarCaixaDeEntrada(eq(ID_USUARIO), eq(ID_APLICACAO), eq("DEV"), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(notificacao)));
        when(disparos.findById(ID_DISPARO)).thenReturn(Optional.of(disparo));

        var resultado = service.listar(ID_USUARIO, ID_APLICACAO, 0, 20);

        assertThat(resultado.getTotal()).isEqualTo(1);
        var item = resultado.getItens().get(0);
        assertThat(item.getIdDisparo()).isEqualTo(ID_DISPARO);
        assertThat(item.getTitulo()).isEqualTo("Titulo enviado");
        assertThat(item.getConteudo()).isEqualTo("Conteudo enviado");
        assertThat(item.getCriadaEm()).isEqualTo(CRIADA_EM);
        assertThat(item.getLidaEm()).isNull();
    }

    @Test
    void avisoDeBannerNaoDependeDeDisparoNemMarcaLeituraNaExibicao() {
        var aviso = mock(NotificacaoPushEntity.class);
        var oportunidade = UUID.randomUUID();
        when(aviso.getIdOportunidadeBanner()).thenReturn(oportunidade);
        when(aviso.getVisualizadaEm()).thenReturn(CRIADA_EM);
        when(aviso.getConteudoBanner()).thenReturn("Garçom · 19/12/2026 · 09:00");
        when(notificacoes.listarCaixaDeEntrada(eq(ID_USUARIO), eq(ID_APLICACAO), eq("DEV"), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(aviso)));
        var item = service.listar(ID_USUARIO, ID_APLICACAO, 0, 20).getItens().getFirst();
        assertThat(item.getIdDisparo()).isNull();
        assertThat(item.getIdOportunidadeBanner()).isEqualTo(oportunidade);
        assertThat(item.getVisualizadaEm()).isEqualTo(CRIADA_EM);
        assertThat(item.getLidaEm()).isNull();
        assertThat(item.getConteudo()).contains("Garçom");
        org.mockito.Mockito.verifyNoInteractions(disparos);
    }

    @Test
    void marcarLidaEIdempotentePreservandoPrimeiroInstante() {
        var notificacao = notificacao();
        var disparo = disparo();
        UUID idNotificacao = UUID.fromString("44444444-4444-4444-8444-444444444444");
        Instant primeiraLeitura = Instant.parse("2026-12-07T13:00:00Z");
        Instant segundaLeitura = Instant.parse("2026-12-07T14:00:00Z");
        when(notificacoes.buscarVisivel(idNotificacao, ID_USUARIO, ID_APLICACAO, "DEV"))
                .thenReturn(Optional.of(notificacao));
        when(disparos.findById(ID_DISPARO)).thenReturn(Optional.of(disparo));
        when(relogio.instant()).thenReturn(primeiraLeitura, segundaLeitura);

        var primeira = service.marcarLida(ID_USUARIO, ID_APLICACAO, idNotificacao);
        var segunda = service.marcarLida(ID_USUARIO, ID_APLICACAO, idNotificacao);

        assertThat(primeira.getLidaEm()).isEqualTo(primeiraLeitura);
        assertThat(segunda.getLidaEm()).isEqualTo(primeiraLeitura);
    }

    @Test
    void marcarLidaDeOutroUsuarioRetorna404() {
        UUID idNotificacao = UUID.fromString("44444444-4444-4444-8444-444444444444");
        when(notificacoes.buscarVisivel(idNotificacao, ID_USUARIO, ID_APLICACAO, "DEV")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.marcarLida(ID_USUARIO, ID_APLICACAO, idNotificacao))
                .isInstanceOfSatisfying(ResponseStatusException.class,
                        erro -> assertThat(erro.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND));
    }

    private NotificacaoPushEntity notificacao() {
        var notificacao = new NotificacaoPushEntity(ID_DISPARO, ID_USUARIO, ID_APLICACAO, CRIADA_EM);
        return notificacao;
    }

    private DisparoPushEntity disparo() {
        UUID idSolicitante = UUID.fromString("55555555-5555-4555-8555-555555555555");
        var disparo = new DisparoPushEntity(ID_DISPARO, idSolicitante, "Titulo enviado", "Conteudo enviado",
                PublicoMarketing.TODOS, CRIADA_EM);
        return disparo;
    }
}
