package br.com.hubdeservicos.service.app;

import br.com.hubdeservicos.dto.app.JornadaTrabalhoDTO;
import br.com.hubdeservicos.entity.app.ModalidadeJornada;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.HexFormat;
import java.util.List;
import java.util.Set;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

@Component
public class JornadaTrabalhoValidador {
    public static final ZoneId ZONA_PLATAFORMA = ZoneId.of("America/Sao_Paulo");
    public static final int MAXIMO_JORNADAS = 31;
    private static final Comparator<JornadaTrabalhoDTO> ORDEM_CANONICA = Comparator
            .comparing((JornadaTrabalhoDTO jornada) -> jornada.modalidade().name())
            .thenComparing(JornadaTrabalhoDTO::dataInicio)
            .thenComparing(JornadaTrabalhoDTO::dataFim, Comparator.nullsFirst(Comparator.naturalOrder()))
            .thenComparing(JornadaTrabalhoDTO::horaInicio)
            .thenComparing(JornadaTrabalhoDTO::horaFim, Comparator.nullsFirst(Comparator.naturalOrder()));

    private final Clock relogio;

    public JornadaTrabalhoValidador(Clock relogio) {
        this.relogio = relogio;
    }

    public List<JornadaTrabalhoDTO> validar(List<JornadaTrabalhoDTO> jornadas) {
        if (jornadas == null || jornadas.isEmpty()) {
            throw erro("Informe ao menos uma jornada de trabalho.");
        }
        if (jornadas.size() > MAXIMO_JORNADAS) {
            throw erro("Informe no máximo " + MAXIMO_JORNADAS + " jornadas de trabalho.");
        }
        LocalDateTime inicioPermitido = LocalDateTime.ofInstant(relogio.instant(), ZONA_PLATAFORMA)
                .truncatedTo(ChronoUnit.MINUTES);
        Set<String> chaves = new HashSet<>();
        List<JornadaTrabalhoDTO> validadas = new ArrayList<>();
        for (JornadaTrabalhoDTO jornada : jornadas) {
            validarCampos(jornada);
            if (LocalDateTime.of(jornada.dataInicio(), jornada.horaInicio()).isBefore(inicioPermitido)) {
                throw erro("A jornada de trabalho não pode iniciar no passado.");
            }
            String chave = chaveCanonica(jornada);
            if (!chaves.add(chave)) {
                throw erro("Já existe uma jornada de trabalho com esses dados.");
            }
            validadas.add(jornada);
        }
        validadas.sort(ORDEM_CANONICA);
        return validadas;
    }

    private static void validarCampos(JornadaTrabalhoDTO jornada) {
        if (jornada == null || jornada.modalidade() == null || jornada.dataInicio() == null
                || jornada.horaInicio() == null) {
            throw erro("Informe modalidade, data de início e horário de início da jornada.");
        }
        if (jornada.modalidade() == ModalidadeJornada.DATA_ESPECIFICA) {
            if (jornada.dataFim() != null) {
                throw erro("A jornada com data específica não pode informar data de término.");
            }
        } else {
            if (jornada.dataFim() == null || jornada.horaFim() == null) {
                throw erro("Informe data e horário de término do intervalo da jornada.");
            }
            if (jornada.dataFim().isBefore(jornada.dataInicio())) {
                throw erro("A data de término da jornada deve ser igual ou posterior à data de início.");
            }
        }
        if (jornada.horaFim() != null && jornada.horaFim().equals(jornada.horaInicio())) {
            throw erro("O horário de término da jornada deve ser diferente do horário de início.");
        }
    }

    public static String chaveCanonica(JornadaTrabalhoDTO jornada) {
        String texto = jornada.modalidade().name() + "|" + jornada.dataInicio() + "|"
                + (jornada.dataFim() == null ? "" : jornada.dataFim()) + "|" + jornada.horaInicio() + "|"
                + (jornada.horaFim() == null ? "" : jornada.horaFim());
        try {
            byte[] bytes = MessageDigest.getInstance("SHA-256").digest(texto.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(bytes);
        } catch (Exception erro) {
            throw new IllegalStateException("Não foi possível calcular a chave da jornada.", erro);
        }
    }

    public static ArrayNode jsonCanonico(ObjectMapper json, List<JornadaTrabalhoDTO> jornadas) {
        List<JornadaTrabalhoDTO> ordenadas = new ArrayList<>(jornadas);
        ordenadas.sort(ORDEM_CANONICA);
        ArrayNode array = json.createArrayNode();
        for (JornadaTrabalhoDTO jornada : ordenadas) {
            ObjectNode item = array.addObject();
            item.put("modalidade", jornada.modalidade().name());
            item.put("dataInicio", jornada.dataInicio().toString());
            item.put("dataFim", jornada.dataFim() == null ? null : jornada.dataFim().toString());
            item.put("horaInicio", jornada.horaInicio().toString());
            item.put("horaFim", jornada.horaFim() == null ? null : jornada.horaFim().toString());
        }
        return array;
    }

    public static List<JornadaTrabalhoDTO> deJson(com.fasterxml.jackson.databind.JsonNode array) {
        if (array == null || !array.isArray()) {
            return List.of();
        }
        List<JornadaTrabalhoDTO> jornadas = new ArrayList<>();
        for (com.fasterxml.jackson.databind.JsonNode item : array) {
            if (!item.isObject()) {
                throw new IllegalStateException("Jornada persistida em formato inválido.");
            }
            jornadas.add(new JornadaTrabalhoDTO(
                    ModalidadeJornada.valueOf(item.path("modalidade").asText()),
                    java.time.LocalDate.parse(item.path("dataInicio").asText()),
                    item.path("dataFim").isMissingNode() || item.path("dataFim").isNull()
                            ? null : java.time.LocalDate.parse(item.path("dataFim").asText()),
                    java.time.LocalTime.parse(item.path("horaInicio").asText()),
                    item.path("horaFim").isMissingNode() || item.path("horaFim").isNull()
                            ? null : java.time.LocalTime.parse(item.path("horaFim").asText())));
        }
        return jornadas;
    }

    private static ResponseStatusException erro(String mensagem) {
        return new ResponseStatusException(HttpStatus.UNPROCESSABLE_ENTITY, mensagem);
    }
}
