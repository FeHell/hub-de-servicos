package br.com.hubdeservicos.service.app;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import br.com.hubdeservicos.dto.app.JornadaTrabalhoDTO;
import br.com.hubdeservicos.entity.app.ModalidadeJornada;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

class JornadaTrabalhoValidadorTest {
    // 09:34 em America/Sao_Paulo (UTC-3), com segundos e frações ignorados no limite.
    private static final Clock RELOGIO = Clock.fixed(Instant.parse("2026-12-16T12:34:56.789Z"), ZoneOffset.UTC);
    private static final LocalDate HOJE = LocalDate.of(2026, 12, 16);
    private final JornadaTrabalhoValidador validador = new JornadaTrabalhoValidador(RELOGIO);

    @Test
    void aceitaDataEspecificaComTerminoOpcionalEDuracaoNoturna() {
        var semFim = new JornadaTrabalhoDTO(ModalidadeJornada.DATA_ESPECIFICA, HOJE, null,
                LocalTime.of(9, 34), null);
        var noturna = new JornadaTrabalhoDTO(ModalidadeJornada.DATA_ESPECIFICA, HOJE.plusDays(1), null,
                LocalTime.of(22, 0), LocalTime.of(2, 0));
        var intervalo = new JornadaTrabalhoDTO(ModalidadeJornada.INTERVALO_DATAS, HOJE.plusDays(2),
                HOJE.plusDays(4), LocalTime.of(18, 0), LocalTime.of(23, 0));

        assertThat(validador.validar(List.of(intervalo, semFim, noturna)))
                .containsExactly(semFim, noturna, intervalo);
    }

    @Test
    void rejeitaJornadaVaziaOuNula() {
        assertaRejeicao(() -> validador.validar(List.of()), "ao menos uma jornada");
        var listaComNulo = new ArrayList<JornadaTrabalhoDTO>();
        listaComNulo.add(null);
        assertaRejeicao(() -> validador.validar(listaComNulo), "modalidade, data de início e horário de início");
    }

    @Test
    void rejeitaCamposAusentesEObrigatoriosDaModalidade() {
        assertaRejeicao(() -> validador.validar(List.of(new JornadaTrabalhoDTO(
                ModalidadeJornada.DATA_ESPECIFICA, HOJE, null, null, null))), "modalidade, data");
        assertaRejeicao(() -> validador.validar(List.of(new JornadaTrabalhoDTO(
                ModalidadeJornada.DATA_ESPECIFICA, HOJE.plusDays(1), null, null, null))),
                "modalidade, data de início e horário de início");
        assertaRejeicao(() -> validador.validar(List.of(new JornadaTrabalhoDTO(
                ModalidadeJornada.DATA_ESPECIFICA, HOJE.plusDays(1), HOJE.plusDays(1),
                LocalTime.of(10, 0), LocalTime.of(12, 0)))), "não pode informar data de término");
        assertaRejeicao(() -> validador.validar(List.of(new JornadaTrabalhoDTO(
                ModalidadeJornada.INTERVALO_DATAS, HOJE.plusDays(1), null,
                LocalTime.of(10, 0), LocalTime.of(12, 0)))), "data e horário de término");
        assertaRejeicao(() -> validador.validar(List.of(new JornadaTrabalhoDTO(
                ModalidadeJornada.INTERVALO_DATAS, HOJE.plusDays(1), HOJE.plusDays(2),
                LocalTime.of(10, 0), null))), "data e horário de término");
    }

    @Test
    void rejeitaIntervaloComDataFimAnteriorEHorariosIguais() {
        assertaRejeicao(() -> validador.validar(List.of(new JornadaTrabalhoDTO(
                ModalidadeJornada.INTERVALO_DATAS, HOJE.plusDays(2), HOJE.plusDays(1),
                LocalTime.of(10, 0), LocalTime.of(12, 0)))), "igual ou posterior");
        assertaRejeicao(() -> validador.validar(List.of(new JornadaTrabalhoDTO(
                ModalidadeJornada.DATA_ESPECIFICA, HOJE.plusDays(1), null,
                LocalTime.of(10, 0), LocalTime.of(10, 0)))), "diferente do horário de início");
        assertaRejeicao(() -> validador.validar(List.of(new JornadaTrabalhoDTO(
                ModalidadeJornada.INTERVALO_DATAS, HOJE.plusDays(1), HOJE.plusDays(2),
                LocalTime.of(22, 0), LocalTime.of(22, 0)))), "diferente do horário de início");
    }

    @Test
    void usaAmericaSaoPauloTruncadoAoMinutoParaBloquearPassado() {
        var mesmoMinuto = new JornadaTrabalhoDTO(ModalidadeJornada.DATA_ESPECIFICA, HOJE, null,
                LocalTime.of(9, 34), null);
        var minutoAnterior = new JornadaTrabalhoDTO(ModalidadeJornada.DATA_ESPECIFICA, HOJE, null,
                LocalTime.of(9, 33), null);
        var intervaloPassado = new JornadaTrabalhoDTO(ModalidadeJornada.INTERVALO_DATAS, HOJE,
                HOJE.plusDays(1), LocalTime.of(9, 33), LocalTime.of(12, 0));

        assertThat(validador.validar(List.of(mesmoMinuto))).containsExactly(mesmoMinuto);
        assertaRejeicao(() -> validador.validar(List.of(minutoAnterior)), "não pode iniciar no passado");
        assertaRejeicao(() -> validador.validar(List.of(intervaloPassado)), "não pode iniciar no passado");
    }

    @Test
    void rejeitaDuplicataExataEPermiteSobreposicaoParcial() {
        var jornada = new JornadaTrabalhoDTO(ModalidadeJornada.DATA_ESPECIFICA, HOJE.plusDays(1), null,
                LocalTime.of(10, 0), LocalTime.of(12, 0));
        var sobreposta = new JornadaTrabalhoDTO(ModalidadeJornada.DATA_ESPECIFICA, HOJE.plusDays(1), null,
                LocalTime.of(11, 0), LocalTime.of(13, 0));

        assertThat(validador.validar(List.of(jornada, sobreposta))).containsExactly(jornada, sobreposta);
        assertaRejeicao(() -> validador.validar(List.of(jornada, jornada)), "Já existe uma jornada");
    }

    @Test
    void limitaEm31Jornadas() {
        List<JornadaTrabalhoDTO> trintaEUm = new ArrayList<>();
        for (int indice = 0; indice < 31; indice++) {
            trintaEUm.add(new JornadaTrabalhoDTO(ModalidadeJornada.DATA_ESPECIFICA,
                    HOJE.plusDays(1 + indice), null, LocalTime.of(10, 0), null));
        }
        List<JornadaTrabalhoDTO> trintaEDois = new ArrayList<>(trintaEUm);
        trintaEDois.add(new JornadaTrabalhoDTO(ModalidadeJornada.DATA_ESPECIFICA,
                HOJE.plusDays(32), null, LocalTime.of(10, 0), null));

        assertThat(validador.validar(trintaEUm)).hasSize(31);
        assertaRejeicao(() -> validador.validar(trintaEDois), "no máximo 31");
    }

    @Test
    void jsonCanonicoOrdenaERoundTripPreservaCampos() throws Exception {
        var json = new ObjectMapper();
        var intervalo = new JornadaTrabalhoDTO(ModalidadeJornada.INTERVALO_DATAS, HOJE.plusDays(2),
                HOJE.plusDays(4), LocalTime.of(18, 0), LocalTime.of(2, 0));
        var especifica = new JornadaTrabalhoDTO(ModalidadeJornada.DATA_ESPECIFICA, HOJE.plusDays(1), null,
                LocalTime.of(10, 0), null);

        var canonico = JornadaTrabalhoValidador.jsonCanonico(json, List.of(intervalo, especifica));

        assertThat(canonico.get(0).path("modalidade").asText()).isEqualTo("DATA_ESPECIFICA");
        assertThat(canonico.get(0).path("dataFim").isNull()).isTrue();
        assertThat(canonico.get(0).path("horaFim").isNull()).isTrue();
        assertThat(canonico.get(1).path("modalidade").asText()).isEqualTo("INTERVALO_DATAS");
        assertThat(JornadaTrabalhoValidador.deJson(canonico)).containsExactly(especifica, intervalo);
        assertThat(JornadaTrabalhoValidador.chaveCanonica(especifica)).hasSize(64)
                .isNotEqualTo(JornadaTrabalhoValidador.chaveCanonica(intervalo));
    }

    private static void assertaRejeicao(org.assertj.core.api.ThrowableAssert.ThrowingCallable chamada,
            String trechoMensagem) {
        assertThatThrownBy(chamada).isInstanceOfSatisfying(ResponseStatusException.class, erro -> {
            assertThat(erro.getStatusCode()).isEqualTo(HttpStatus.UNPROCESSABLE_ENTITY);
            assertThat(erro.getReason()).contains(trechoMensagem);
        });
    }
}
