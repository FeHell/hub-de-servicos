package br.com.hubdeservicos.service.banner;

import br.com.hubdeservicos.entity.app.OportunidadeJornadaEntity;
import br.com.hubdeservicos.entity.app.OportunidadeVagaEntity;
import br.com.hubdeservicos.repository.app.OportunidadeJornadaRepository;
import br.com.hubdeservicos.repository.app.OportunidadeVagaRepository;
import java.time.format.DateTimeFormatter;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;

@Service
public class ConteudoBanner {
    private static final DateTimeFormatter DATA = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final DateTimeFormatter HORA = DateTimeFormatter.ofPattern("HH:mm");
    private final OportunidadeVagaRepository vagas;
    private final OportunidadeJornadaRepository jornadas;

    public ConteudoBanner(OportunidadeVagaRepository vagas, OportunidadeJornadaRepository jornadas) {
        this.vagas = vagas;
        this.jornadas = jornadas;
    }

    public record Jornada(String datas, String horario) {}
    public record Dados(List<String> vagas, List<Jornada> jornadas) {}

    public Map<UUID, Dados> carregar(Collection<UUID> ids) {
        if (ids.isEmpty()) return Map.of();
        var funcoes = vagas.findByIdOportunidadeInOrdenadas(ids).stream().collect(Collectors.groupingBy(
                OportunidadeVagaEntity::getIdOportunidade, Collectors.mapping(OportunidadeVagaEntity::getRotulo,
                        Collectors.toList())));
        var turnos = jornadas.findByIdOportunidadeInOrdenadas(ids).stream().collect(Collectors.groupingBy(
                OportunidadeJornadaEntity::getIdOportunidade, Collectors.mapping(ConteudoBanner::formatar,
                        Collectors.toList())));
        return ids.stream().collect(Collectors.toMap(id -> id, id ->
                new Dados(funcoes.getOrDefault(id, List.of()), turnos.getOrDefault(id, List.of()))));
    }

    static Jornada formatar(OportunidadeJornadaEntity jornada) {
        String datas = DATA.format(jornada.getDataInicio());
        if (jornada.getDataFim() != null) datas += " a " + DATA.format(jornada.getDataFim());
        String horario = HORA.format(jornada.getHoraInicio());
        if (jornada.getHoraFim() != null) {
            horario += " às " + HORA.format(jornada.getHoraFim());
            if (jornada.getHoraFim().isBefore(jornada.getHoraInicio())) horario += " (+1 dia)";
        }
        var resultado = new Jornada(datas, horario);
        return resultado;
    }
}
