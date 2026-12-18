package br.com.hubdeservicos.service.agendamento;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.validation.annotation.Validated;

@Validated
@ConfigurationProperties("hub.monitor")
public record ConfiguracaoMonitor(
        @DefaultValue("50") @Min(1) @Max(1000) int limiteCiclo,
        @DefaultValue("5") @Min(1) @Max(20) int paralelismo,
        @DefaultValue("4") @Min(1) @Max(4) int maxTentativas,
        @DefaultValue("30m") Duration tolerancia,
        @DefaultValue("5m") Duration duracaoReserva) {

    public ConfiguracaoMonitor {
        if (!tolerancia.isPositive() || !duracaoReserva.isPositive()) {
            throw new IllegalArgumentException("Tolerância e duração de reserva devem ser positivas.");
        }
    }

    Duration espera(int tentativa, boolean cota) {
        return Duration.ofSeconds(switch (tentativa) {
            case 1 -> cota ? 60 : 30;
            case 2 -> 60;
            default -> 300;
        });
    }
}
