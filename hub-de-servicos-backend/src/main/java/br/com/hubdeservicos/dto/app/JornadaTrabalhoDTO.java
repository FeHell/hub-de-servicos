package br.com.hubdeservicos.dto.app;

import br.com.hubdeservicos.entity.app.ModalidadeJornada;
import jakarta.validation.constraints.NotNull;
import java.time.LocalDate;
import java.time.LocalTime;

public record JornadaTrabalhoDTO(
        @NotNull ModalidadeJornada modalidade,
        @NotNull LocalDate dataInicio,
        LocalDate dataFim,
        @NotNull LocalTime horaInicio,
        LocalTime horaFim) {
}
