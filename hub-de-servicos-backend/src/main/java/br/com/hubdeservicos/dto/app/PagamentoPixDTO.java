package br.com.hubdeservicos.dto.app;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;
import java.util.UUID;

public final class PagamentoPixDTO {
    private PagamentoPixDTO() {
    }

    public record Pedido(
            @NotNull UUID idempotencia,
            @NotNull @Size(max = 100) Set<@NotBlank @Size(max = 40) String> vagas,
            @NotNull @Size(max = 100) List<@NotBlank @Size(max = 40) String> vagasPersonalizadas,
            @NotNull Boolean push,
            @NotNull @Size(max = 365) List<@NotNull LocalDateTime> datasPush,
            @NotNull Boolean banner,
            @NotNull Integer periodosBanner,
            LocalDateTime inicioBanner,
            @NotNull @Size(min = 1, max = 31) List<@NotNull @Valid JornadaTrabalhoDTO> jornadas) {
        @Override
        public String toString() {
            return "PedidoPix[idempotencia=" + idempotencia + "]";
        }
    }

    public record Resposta(UUID id, String status, long totalCentavos, String moeda,
            String qrCode, String qrCodeUrl, Instant expiraEm, String mensagem, Instant atualizadoEm) {
    }
}
