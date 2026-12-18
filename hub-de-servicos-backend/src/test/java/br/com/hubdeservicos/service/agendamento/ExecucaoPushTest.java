package br.com.hubdeservicos.service.agendamento;

import static br.com.hubdeservicos.entity.app.SituacaoExecucaoServico.*;
import static br.com.hubdeservicos.entity.app.TipoServicoContratado.PUSH;
import static br.com.hubdeservicos.service.configuracao.AmbienteServicosService.Ambiente.*;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;

import br.com.hubdeservicos.entity.app.ModalidadeJornada;
import br.com.hubdeservicos.entity.app.OportunidadeJornadaEntity;
import br.com.hubdeservicos.entity.app.OportunidadeTrabalhoEntity;
import br.com.hubdeservicos.entity.marketing.DisparoPushEntity;
import br.com.hubdeservicos.entity.marketing.StatusDisparoPush;
import br.com.hubdeservicos.repository.app.OportunidadeJornadaRepository;
import br.com.hubdeservicos.repository.app.OportunidadeTrabalhoRepository;
import br.com.hubdeservicos.repository.app.OportunidadeVagaRepository;
import br.com.hubdeservicos.repository.usuario.MunicipioRepository;
import br.com.hubdeservicos.service.agendamento.FilaServicosContratados.Reserva;
import br.com.hubdeservicos.service.configuracao.AmbienteServicosService;
import br.com.hubdeservicos.service.marketing.DisparosPushService;
import br.com.hubdeservicos.service.marketing.EnvioPushFirebaseService;
import br.com.hubdeservicos.service.marketing.EnvioPushFirebaseService.ContextoOportunidade;
import java.time.*;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class ExecucaoPushTest {
    private final Instant agora = Instant.parse("2026-12-17T16:00:00Z");
    private final FilaServicosContratados fila = mock(FilaServicosContratados.class);
    private final OportunidadeTrabalhoRepository oportunidades = mock(OportunidadeTrabalhoRepository.class);
    private final OportunidadeJornadaRepository jornadas = mock(OportunidadeJornadaRepository.class);
    private final EntregasOportunidade entregas = mock(EntregasOportunidade.class);
    private final DisparosPushService disparos = mock(DisparosPushService.class);
    private final AmbienteServicosService ambientes = mock(AmbienteServicosService.class);
    private final ConfiguracaoMonitor config = new ConfiguracaoMonitor(50, 5, 4,
            Duration.ofMinutes(30), Duration.ofMinutes(5));
    private final ExecucaoPush execucao = new ExecucaoPush(fila, oportunidades, mock(OportunidadeVagaRepository.class),
            jornadas, mock(MunicipioRepository.class), entregas, disparos, ambientes, config,
            Clock.fixed(agora, ZoneOffset.UTC));
    private final Reserva reserva = new Reserva(UUID.randomUUID(), UUID.randomUUID(), PUSH,
            UUID.randomUUID(), UUID.randomUUID(), agora, DEV, 1);
    private final DisparoPushEntity disparo = mock(DisparoPushEntity.class);
    private final ExecucaoPush.Trabalho trabalho = new ExecucaoPush.Trabalho(disparo,
            new ContextoOportunidade(reserva.id(), reserva.oportunidade(), DEV, agora.plusSeconds(1800)));

    @BeforeEach
    void iniciar() {
        when(ambientes.atual()).thenReturn(DEV);
        when(fila.renovar(any())).thenReturn(true);
        when(fila.pagamentoValido(any())).thenReturn(true);
        when(disparo.getId()).thenReturn(UUID.randomUUID());
        when(jornadas.findByIdOportunidadeOrderByDataInicioAscHoraInicioAscIdAsc(reserva.oportunidade()))
                .thenReturn(List.of(jornada()));
    }

    private OportunidadeJornadaEntity jornada() {
        return new OportunidadeJornadaEntity(UUID.randomUUID(), reserva.oportunidade(),
                ModalidadeJornada.DATA_ESPECIFICA, LocalDate.of(2026, 12, 17), null,
                LocalTime.of(22, 0), LocalTime.of(2, 0), "jornada", agora);
    }

    @Test
    void consideraViradaDoDiaEmSaoPaulo() {
        assertThat(ExecucaoPush.fim(jornada())).isEqualTo(Instant.parse("2026-12-18T05:00:00Z"));
    }

    @Test
    void semIbgeNaoAmpliaPublico() {
        when(oportunidades.findById(reserva.oportunidade())).thenReturn(Optional.of(
                new OportunidadeTrabalhoEntity(reserva.oportunidade(), reserva.empresa(), UUID.randomUUID(),
                        null, null, null, null, agora)));
        assertThat(execucao.preparar(reserva)).isEmpty();
        verify(fila).finalizar(reserva, FALHA, "SEM_MUNICIPIO", null);
        verifyNoInteractions(disparos);
    }

    @Test
    void prazoVencidoNaoCriaDisparo() {
        var antiga = new Reserva(reserva.id(), reserva.chave(), PUSH, reserva.oportunidade(), reserva.empresa(),
                agora.minusSeconds(1800), DEV, 1);
        assertThat(execucao.preparar(antiga)).isEmpty();
        verify(fila).finalizar(antiga, EXPIRADO, "PRAZO_ENCERRADO", null);
        verifyNoInteractions(disparos);
    }

    @Test
    void reservaPerdidaNaoBuscaOutroLote() {
        when(fila.renovar(reserva)).thenReturn(false);
        assertThat(execucao.proximoLote(reserva, trabalho)).isEmpty();
        verifyNoInteractions(entregas, disparos);
    }

    @Test
    void estornoInterrompeLoteSeguinte() {
        when(fila.pagamentoValido(reserva)).thenReturn(false);
        when(entregas.totais(disparo.getId())).thenReturn(new EntregasOportunidade.Totais(2, 1, 0, 0));
        assertThat(execucao.proximoLote(reserva, trabalho)).isEmpty();
        verify(fila).finalizar(reserva, CANCELADO, "PAGAMENTO_INATIVO", null);
        verify(entregas, never()).reservarLote(any(), any());
    }

    @Test
    void novoAmbienteImpedeEnvio() {
        when(ambientes.atual()).thenReturn(PROD);
        assertThat(execucao.proximoLote(reserva, trabalho)).isEmpty();
        verifyNoInteractions(entregas);
    }

    @Test
    void retomaMesmoDisparoSemRecriarNotificacoes() {
        when(oportunidades.findById(reserva.oportunidade())).thenReturn(Optional.of(
                new OportunidadeTrabalhoEntity(reserva.oportunidade(), reserva.empresa(), UUID.randomUUID(),
                        3550308, null, null, null, agora)));
        when(entregas.buscarDisparo(reserva.id())).thenReturn(Optional.of(disparo));
        when(entregas.totais(disparo.getId())).thenReturn(new EntregasOportunidade.Totais(5, 5, 0, 0));
        var envio = mock(EnvioPushFirebaseService.class);
        new ProcessamentoPushService(execucao, envio).processar(reserva);
        verify(entregas).recuperar(disparo.getId());
        verify(entregas, never()).preparar(any(), any());
        verifyNoInteractions(envio);
        verify(fila).finalizar(reserva, EXECUTADO, "ENVIADO", null);
    }

    @Test
    void reprogramaFalhaTemporariaRespeitandoCota() {
        when(entregas.totais(disparo.getId())).thenReturn(new EntregasOportunidade.Totais(3, 2, 1, 1));
        assertThat(execucao.proximoLote(reserva, trabalho)).isEmpty();
        verify(fila).finalizar(reserva, AGENDADO, "FALHA_TEMPORARIA", agora.plusSeconds(60));
        verifyNoInteractions(disparos);
        assertThat(config.espera(1, false)).isEqualTo(Duration.ofSeconds(30));
        assertThat(config.espera(2, false)).isEqualTo(Duration.ofMinutes(1));
        assertThat(config.espera(3, false)).isEqualTo(Duration.ofMinutes(5));
    }

    @Test
    void encerraNaQuartaTentativaComTotaisAcumulados() {
        var ultima = new Reserva(reserva.id(), reserva.chave(), PUSH, reserva.oportunidade(), reserva.empresa(),
                agora, DEV, 4);
        when(entregas.totais(disparo.getId())).thenReturn(new EntregasOportunidade.Totais(3, 2, 1, 0));
        assertThat(execucao.proximoLote(ultima, trabalho)).isEmpty();
        verify(disparos).concluir(eq(disparo.getId()), argThat(r -> r.status() == StatusDisparoPush.PARCIAL
                && r.totalAceitos() == 2 && r.totalFalhas() == 1));
        verify(fila).finalizar(ultima, EXECUTADO, "PARCIAL", null);
    }
}
