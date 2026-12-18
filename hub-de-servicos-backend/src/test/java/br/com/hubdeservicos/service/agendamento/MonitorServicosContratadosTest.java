package br.com.hubdeservicos.service.agendamento;

import static br.com.hubdeservicos.entity.app.TipoServicoContratado.PUSH;
import static br.com.hubdeservicos.service.configuracao.AmbienteServicosService.Ambiente.DEV;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;

import br.com.hubdeservicos.service.agendamento.FilaServicosContratados.Reserva;
import br.com.hubdeservicos.service.configuracao.AmbienteServicosService;
import br.com.hubdeservicos.service.configuracao.MonitorServicosConfiguracaoService;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.test.context.support.TestPropertySourceUtils;

class MonitorServicosContratadosTest {
    private final AmbienteServicosService ambientes = mock(AmbienteServicosService.class);
    private final MonitorServicosConfiguracaoService ativacao = mock(MonitorServicosConfiguracaoService.class);
    private final FilaServicosContratados fila = mock(FilaServicosContratados.class);
    private final ProcessadorServicoContratado processador = mock(ProcessadorServicoContratado.class);
    private final ConfiguracaoMonitor config = new ConfiguracaoMonitor(7, 2, 4,
            Duration.ofMinutes(30), Duration.ofMinutes(5));

    private Reserva reserva() {
        return new Reserva(UUID.randomUUID(), UUID.randomUUID(), PUSH, UUID.randomUUID(), UUID.randomUUID(),
                Instant.now(), DEV, 1);
    }

    @Test
    void iniciaSozinhoEEncontraNovoServicoDepoisDeUmCicloVazio() throws Exception {
        var recebido = new CountDownLatch(1);
        var push = reserva();
        when(ativacao.ativo()).thenReturn(true);
        when(ambientes.atual()).thenReturn(DEV);
        when(processador.tipo()).thenReturn(PUSH);
        var chamadas = new AtomicInteger();
        when(fila.reservar(Set.of(PUSH), DEV)).thenAnswer(i ->
                chamadas.incrementAndGet() == 3 ? Optional.of(push) : Optional.empty());
        doAnswer(i -> { recebido.countDown(); return null; }).when(processador).processar(push);
        try (var contexto = new AnnotationConfigApplicationContext()) {
            TestPropertySourceUtils.addInlinedPropertiesToEnvironment(contexto,
                    "hub.monitor.intervalo-ms=30", "hub.monitor.paralelismo=2");
            contexto.registerBean(MonitorServicosConfiguracaoService.class, () -> ativacao);
            contexto.registerBean(AmbienteServicosService.class, () -> ambientes);
            contexto.registerBean(FilaServicosContratados.class, () -> fila);
            contexto.registerBean(ProcessadorServicoContratado.class, () -> processador);
            contexto.register(MonitorServicosContratados.class);
            contexto.refresh();
            assertThat(recebido.await(5, TimeUnit.SECONDS)).isTrue();
        }
        verify(processador).processar(push);
    }

    @Test
    void naoMonitoraQuandoConfiguracaoPersistidaEstaDesligada() {
        when(ativacao.ativo()).thenReturn(false);
        when(processador.tipo()).thenReturn(PUSH);
        var monitor = new MonitorServicosContratados(config, fila, ativacao, ambientes, List.of(processador));
        try {
            monitor.monitorar();
        } finally {
            monitor.encerrar();
        }
        verify(ambientes, never()).atual();
        verify(fila, never()).reservar(any(), any());
        verify(processador, never()).processar(any());
    }

    @Test
    void limitaServicosEConcorrenciaEIsolaFalha() {
        when(ativacao.ativo()).thenReturn(true);
        when(ambientes.atual()).thenReturn(DEV);
        when(processador.tipo()).thenReturn(PUSH);
        when(fila.reservar(Set.of(PUSH), DEV)).thenAnswer(i -> Optional.of(reserva()));
        var simultaneos = new CountDownLatch(2);
        var ativos = new AtomicInteger();
        var pico = new AtomicInteger();
        var total = new AtomicInteger();
        doAnswer(i -> {
            pico.accumulateAndGet(ativos.incrementAndGet(), Math::max);
            simultaneos.countDown();
            assertThat(simultaneos.await(3, TimeUnit.SECONDS)).isTrue();
            ativos.decrementAndGet();
            if (total.incrementAndGet() == 1) throw new IllegalStateException();
            return null;
        }).when(processador).processar(any());
        var monitor = new MonitorServicosContratados(config, fila, ativacao, ambientes, List.of(processador));
        try {
            monitor.monitorar();
        } finally {
            monitor.encerrar();
        }
        assertThat(total.get()).isEqualTo(7);
        assertThat(pico.get()).isEqualTo(2);
        verify(fila).falhaInterna(any());
    }
}
