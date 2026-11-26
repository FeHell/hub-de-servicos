package br.com.hubdeservicos.dto.cartao;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

public final class CartoesTokenizacaoDTO {
    private CartoesTokenizacaoDTO() {}

    public record ConfiguracaoDTO(String ambiente, String publicKey) {}
    public record AdicionarDTO(@NotBlank @Pattern(regexp = "token_[A-Za-z0-9_-]{8,200}") String token) {}
    public record CartaoResumoDTO(String id, String bandeira, String ultimosQuatro) {}
}
