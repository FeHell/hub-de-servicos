package br.com.hubdeservicos.service.agendamento;

import br.com.hubdeservicos.entity.app.TipoServicoContratado;
import br.com.hubdeservicos.service.configuracao.AmbienteServicosService;
import br.com.hubdeservicos.service.configuracao.MonitorServicosConfiguracaoService;
import jakarta.annotation.PreDestroy;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Profile;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
@EnableScheduling
@Profile("!bootstrap-admin")
public class MonitorServicosContratados {
    private static final Logger LOG = LoggerFactory.getLogger(MonitorServicosContratados.class);
    private final ConfiguracaoMonitor config;
    private final FilaServicosContratados fila;
    private final MonitorServicosConfiguracaoService ativacao;
    private final AmbienteServicosService ambientes;
    private final Map<TipoServicoContratado, ProcessadorServicoContratado> processadores;
    private final ExecutorService executor;

    public MonitorServicosContratados(ConfiguracaoMonitor config, FilaServicosContratados fila,
            MonitorServicosConfiguracaoService ativacao, AmbienteServicosService ambientes,
            List<ProcessadorServicoContratado> processadores) {
        this.config = config;
        this.fila = fila;
        this.ativacao = ativacao;
        this.ambientes = ambientes;
        this.processadores = processadores.stream().collect(Collectors.toUnmodifiableMap(
                ProcessadorServicoContratado::tipo, Function.identity()));
        this.executor = Executors.newFixedThreadPool(config.paralelismo(),
                Thread.ofPlatform().name("monitor-servicos-", 1).factory());
        LOG.info("Monitor de serviços criado. tipos={} limiteCiclo={} paralelismo={} tolerancia={} "
                        + "ativacao=consultada-na-configuracao-persistida-a-cada-ciclo",
                this.processadores.keySet(), config.limiteCiclo(), config.paralelismo(), config.tolerancia());
    }

    @Scheduled(fixedDelayString = "${hub.monitor.intervalo-ms:10000}",
            initialDelayString = "${hub.monitor.atraso-inicial-ms:0}")
    public void monitorar() {
        if (!ativacao.ativo()) return;
        var ambiente = ambientes.atual();
        var vagas = new AtomicInteger(config.limiteCiclo());
        // Cada executor reserva apenas o que já pode iniciar. O ciclo seguinte espera os trabalhadores terminarem.
        var tarefas = IntStream.range(0, Math.min(config.limiteCiclo(), config.paralelismo()))
                .mapToObj(i -> CompletableFuture.runAsync(() -> {
                    while (!executor.isShutdown() && vagas.getAndDecrement() > 0) {
                        var proximo = fila.reservar(processadores.keySet(), ambiente);
                        if (proximo.isEmpty()) break;
                        var reserva = proximo.get();
                        try {
                            processadores.get(reserva.tipo()).processar(reserva);
                        } catch (RuntimeException erro) {
                            LOG.error("Falha no monitor. servico={} tentativa={} causa={}", reserva.id(),
                                    reserva.tentativa(), erro.getClass().getSimpleName());
                            fila.falhaInterna(reserva);
                        }
                    }
                }, executor)).toArray(CompletableFuture[]::new);
        CompletableFuture.allOf(tarefas).join();
    }

    @PreDestroy
    void encerrar() {
        executor.shutdown();
    }
}
