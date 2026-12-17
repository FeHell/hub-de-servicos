package br.com.hubdeservicos.dto.app;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import jakarta.validation.Valid;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;
import java.util.UUID;

public final class PagamentoAnuncioDTO {
    private PagamentoAnuncioDTO() {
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
            @NotNull @Size(min = 1, max = 31) List<@NotNull @Valid JornadaTrabalhoDTO> jornadas,
            @NotBlank @Pattern(regexp = "card_[A-Za-z0-9_-]{1,74}") String cartaoId) {
    }

    public record EnderecoCobranca(
            @NotBlank @Pattern(regexp = "[0-9]{8}") String cep,
            @NotBlank @Size(max = 100) String logradouro,
            @NotBlank @Size(max = 20) String numero,
            @Size(max = 128) String complemento,
            @NotBlank @Size(max = 80) String bairro,
            @NotBlank @Size(max = 64) String cidade,
            @NotBlank @Pattern(regexp = "[A-Z]{2}") String uf) {
    }

    public record Resposta(UUID id, String status, long totalCentavos, String moeda,
            String bandeira, String ultimosQuatro, String mensagem, Instant atualizadoEm) {
    }
}
