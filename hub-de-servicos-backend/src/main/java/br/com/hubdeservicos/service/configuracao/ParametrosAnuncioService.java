package br.com.hubdeservicos.service.configuracao;

import br.com.hubdeservicos.common.StatusCadastro;
import br.com.hubdeservicos.dto.configuracao.ContratosConfiguracao.ParametrosAnuncioBean;
import br.com.hubdeservicos.entity.configuracao.ConfiguracaoSistemaEntity;
import br.com.hubdeservicos.repository.configuracao.ConfiguracaoSistemaRepository;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
@Transactional(readOnly = true)
public class ParametrosAnuncioService {
    public static final String SERVICO = "ANUNCIO";
    private static final String PRECO_PUSH = "anuncio.push.precoPorData";
    private static final String PRECO_BANNER = "anuncio.banner.precoPorPeriodo";
    private static final String HORAS_BANNER = "anuncio.banner.horasPorPeriodo";
    private static final String MAXIMO_PERIODOS = "anuncio.banner.maximoPeriodos";
    private static final Set<String> CHAVES = Set.of(PRECO_PUSH, PRECO_BANNER, HORAS_BANNER, MAXIMO_PERIODOS);

    private final ConfiguracaoSistemaRepository repositorio;
    private final Clock relogio;

    public ParametrosAnuncioService(ConfiguracaoSistemaRepository repositorio, Clock relogio) {
        this.repositorio = repositorio;
        this.relogio = relogio;
    }

    public ParametrosAnuncioBean consultar() {
        Map<String, ConfiguracaoSistemaEntity> entradas = repositorio.findByServicoOrderByChave(SERVICO).stream()
                .filter(e -> CHAVES.contains(e.getChave()))
                .collect(Collectors.toMap(ConfiguracaoSistemaEntity::getChave, Function.identity()));
        validarDisponibilidade(entradas);
        try {
            return new ParametrosAnuncioBean(
                    new BigDecimal(entradas.get(PRECO_PUSH).getValor()),
                    new BigDecimal(entradas.get(PRECO_BANNER).getValor()),
                    Integer.valueOf(entradas.get(HORAS_BANNER).getValor()),
                    Integer.valueOf(entradas.get(MAXIMO_PERIODOS).getValor()));
        } catch (NumberFormatException erro) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                    "Os parâmetros de divulgação estão indisponíveis.");
        }
    }

    @Transactional
    public Set<ConfiguracaoSistemaEntity> atualizar(ParametrosAnuncioBean dados) {
        Map<String, ConfiguracaoSistemaEntity> entradas = repositorio
                .findForUpdateByServicoOrderByChave(SERVICO).stream()
                .filter(e -> CHAVES.contains(e.getChave()))
                .collect(Collectors.toMap(ConfiguracaoSistemaEntity::getChave, Function.identity()));
        validarDisponibilidade(entradas);

        Map<String, String> valores = Map.of(
                PRECO_PUSH, dados.getPrecoPushPorData().setScale(2, RoundingMode.UNNECESSARY).toPlainString(),
                PRECO_BANNER, dados.getPrecoBannerPorPeriodo().setScale(2, RoundingMode.UNNECESSARY).toPlainString(),
                HORAS_BANNER, dados.getHorasPorPeriodoBanner().toString(),
                MAXIMO_PERIODOS, dados.getMaximoPeriodosBanner().toString());
        var alteradas = new LinkedHashSet<ConfiguracaoSistemaEntity>();
        valores.forEach((chave, valor) -> {
            var entrada = entradas.get(chave);
            if (!valor.equals(entrada.getValor())) {
                entrada.atualizarValor(valor, relogio.instant());
                alteradas.add(entrada);
            }
        });
        return alteradas;
    }

    private static void validarDisponibilidade(Map<String, ConfiguracaoSistemaEntity> entradas) {
        if (!entradas.keySet().containsAll(CHAVES)
                || CHAVES.stream().map(entradas::get).anyMatch(e -> e.getStatus() != StatusCadastro.ATIVO
                        || e.isSensivel())) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                    "Os parâmetros de divulgação estão indisponíveis.");
        }
    }
}
