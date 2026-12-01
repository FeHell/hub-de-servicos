package br.com.hubdeservicos.dto.cartao;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import jakarta.validation.Valid;
import com.fasterxml.jackson.annotation.JsonProperty;

public final class CartoesTokenizacaoDTO {
    private CartoesTokenizacaoDTO() {}

    public record ConfiguracaoDTO(String ambiente, String publicKey) {}
    public record AdicionarDTO(@NotBlank @Pattern(regexp = "card") String type,
            @NotNull @Valid CartaoParaTokenizarDTO card) {
        @Override public String toString() { return "AdicionarDTO[type=card, card=[REDACTED]]"; }
    }

    public record CartaoParaTokenizarDTO(
            @JsonProperty("number") @NotBlank @Pattern(regexp = "[0-9]{13,19}") String number,
            @JsonProperty("holder_name") @NotBlank @Size(max = 64) String holderName,
            @JsonProperty("holder_document") @NotBlank @Pattern(regexp = "(?:[0-9]{11}|[0-9]{14})") String holderDocument,
            @JsonProperty("exp_month") @NotBlank @Pattern(regexp = "(?:0?[1-9]|1[0-2])") String expMonth,
            @JsonProperty("exp_year") @NotBlank @Pattern(regexp = "(?:[0-9]{2}|[0-9]{4})") String expYear,
            @JsonProperty("cvv") @NotBlank @Pattern(regexp = "[0-9]{3,4}") String cvv,
            @JsonProperty("label") @Size(max = 64) String label) {
        @Override public String toString() { return "CartaoParaTokenizarDTO[card data redacted]"; }
    }
    public record CartaoResumoDTO(String id, String bandeira, String ultimosQuatro) {}
}
