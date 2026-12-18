package br.com.hubdeservicos.service.agendamento;

import static br.com.hubdeservicos.entity.app.SituacaoExecucaoServico.*;

import br.com.hubdeservicos.dto.marketing.ContratosMarketing.ResultadoPush;
import br.com.hubdeservicos.entity.app.OportunidadeJornadaEntity;
import br.com.hubdeservicos.entity.app.OportunidadeVagaEntity;
import br.com.hubdeservicos.entity.app.SituacaoExecucaoServico;
import br.com.hubdeservicos.entity.marketing.DisparoPushEntity;
import br.com.hubdeservicos.entity.marketing.StatusDisparoPush;
import br.com.hubdeservicos.repository.app.OportunidadeJornadaRepository;
import br.com.hubdeservicos.repository.app.OportunidadeTrabalhoRepository;
import br.com.hubdeservicos.repository.app.OportunidadeVagaRepository;
import br.com.hubdeservicos.repository.usuario.MunicipioRepository;
import br.com.hubdeservicos.service.agendamento.FilaServicosContratados.Reserva;
import br.com.hubdeservicos.service.app.JornadaTrabalhoValidador;
import br.com.hubdeservicos.service.configuracao.AmbienteServicosService;
import br.com.hubdeservicos.service.marketing.DisparosPushService;
import br.com.hubdeservicos.service.marketing.DisparosPushService.PreparacaoDisparoPushVO;
import br.com.hubdeservicos.service.marketing.EnvioPushFirebaseService.ContextoOportunidade;
import java.time.Clock;
import java.time.Instant;
import java.time.format.DateTimeFormatter;
import java.util.Optional;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ExecucaoPush {
    record Trabalho(DisparoPushEntity disparo, ContextoOportunidade contexto) {}

    private final FilaServicosContratados fila;
    private final OportunidadeTrabalhoRepository oportunidades;
    private final OportunidadeVagaRepository vagas;
    private final OportunidadeJornadaRepository jornadas;
    private final MunicipioRepository municipios;
    private final EntregasOportunidade entregas;
    private final DisparosPushService disparos;
    private final AmbienteServicosService ambientes;
    private final ConfiguracaoMonitor config;
    private final Clock relogio;

    public ExecucaoPush(FilaServicosContratados fila, OportunidadeTrabalhoRepository oportunidades,
            OportunidadeVagaRepository vagas, OportunidadeJornadaRepository jornadas, MunicipioRepository municipios,
            EntregasOportunidade entregas, DisparosPushService disparos, AmbienteServicosService ambientes,
            ConfiguracaoMonitor config, Clock relogio) {
        this.fila = fila;
        this.oportunidades = oportunidades;
        this.vagas = vagas;
        this.jornadas = jornadas;
        this.municipios = municipios;
        this.entregas = entregas;
        this.disparos = disparos;
        this.ambientes = ambientes;
        this.config = config;
        this.relogio = relogio;
    }

    @Transactional
    public Optional<Trabalho> preparar(Reserva reserva) {
        if (!fila.renovar(reserva)) return Optional.empty();
        var anterior = entregas.buscarDisparo(reserva.id());
        var horarios = jornadas.findByIdOportunidadeOrderByDataInicioAscHoraInicioAscIdAsc(reserva.oportunidade());
        var agora = relogio.instant();
        var ultimoFim = horarios.stream().map(ExecucaoPush::fim).max(Instant::compareTo).orElse(agora);
        var limite = reserva.inicio().plus(config.tolerancia());
        var validade = ultimoFim.isBefore(limite) ? ultimoFim : limite;
        if (!podeEnviar(reserva, anterior.orElse(null), validade)) return Optional.empty();
        var oportunidade = oportunidades.findById(reserva.oportunidade()).orElseThrow();
        if (oportunidade.getCodigoMunicipioIbge() == null) {
            encerrar(reserva, anterior.orElse(null), FALHA, "SEM_MUNICIPIO");
            return Optional.empty();
        }
        var contexto = new ContextoOportunidade(reserva.id(), reserva.oportunidade(), reserva.ambiente(), validade);
        if (anterior.isPresent()) {
            entregas.recuperar(anterior.get().getId());
            return Optional.of(new Trabalho(anterior.get(), contexto));
        }

        var cidade = municipios.findById(oportunidade.getCodigoMunicipioIbge()).orElseThrow();
        var funcoes = vagas.findByIdOportunidadeOrderByOrdemAsc(reserva.oportunidade()).stream()
                .map(OportunidadeVagaEntity::getRotulo).limit(3).collect(Collectors.joining(", "));
        var jornada = horarios.stream().filter(j -> fim(j).isAfter(agora)).findFirst().orElseThrow();
        var formato = DateTimeFormatter.ofPattern("dd/MM");
        var periodo = jornada.getDataInicio().format(formato)
                + (jornada.getDataFim() == null ? "" : " a " + jornada.getDataFim().format(formato));
        String titulo = "Oportunidade em " + cidade.getNome() + " - " + cidade.getUf();
        String corpo = (funcoes.isEmpty() ? "Vaga de trabalho" : funcoes) + " · " + periodo
                + " às " + jornada.getHoraInicio().format(DateTimeFormatter.ofPattern("HH:mm"));
        var disparo = disparos.criarParaOportunidade(reserva.id(), reserva.empresa(), titulo, corpo);
        entregas.preparar(reserva.oportunidade(), disparo.getId());
        return Optional.of(new Trabalho(disparo, contexto));
    }

    static Instant fim(OportunidadeJornadaEntity jornada) {
        var data = jornada.getDataFim() == null ? jornada.getDataInicio() : jornada.getDataFim();
        var zona = JornadaTrabalhoValidador.ZONA_PLATAFORMA;
        if (jornada.getHoraFim() == null) return data.plusDays(1).atStartOfDay(zona).toInstant();
        if (jornada.getHoraFim().isBefore(jornada.getHoraInicio())) data = data.plusDays(1);
        return data.atTime(jornada.getHoraFim()).atZone(zona).toInstant();
    }

    @Transactional
    public void interromper(Reserva reserva) {
        if (!fila.renovar(reserva)) return;
        if (reserva.tentativa() >= config.maxTentativas()) {
            encerrar(reserva, entregas.buscarDisparo(reserva.id()).orElse(null), FALHA, "ERRO_PROCESSAMENTO");
        } else {
            fila.falhaInterna(reserva);
        }
    }

    @Transactional
    public Optional<PreparacaoDisparoPushVO> proximoLote(Reserva reserva, Trabalho trabalho) {
        if (!fila.renovar(reserva)) return Optional.empty();
        var disparo = trabalho.disparo();
        var validade = trabalho.contexto().validade();
        if (!podeEnviar(reserva, disparo, validade)) return Optional.empty();
        var lote = entregas.reservarLote(reserva.oportunidade(), disparo.getId());
        if (!lote.isEmpty()) return Optional.of(new PreparacaoDisparoPushVO(disparo, lote));

        entregas.encerrarPendencias(disparo.getId(), "PENDENTE", "VINCULO_INATIVO");
        var totais = entregas.totais(disparo.getId());
        if (totais.transitorios() > 0 && reserva.tentativa() < config.maxTentativas()) {
            var proxima = relogio.instant().plus(config.espera(reserva.tentativa(), totais.cota() > 0));
            if (proxima.isBefore(validade)) {
                fila.finalizar(reserva, AGENDADO, "FALHA_TEMPORARIA", proxima);
                return Optional.empty();
            }
        }
        concluir(reserva, disparo, totais, null, null);
        return Optional.empty();
    }

    private boolean podeEnviar(Reserva reserva, DisparoPushEntity disparo, Instant validade) {
        if (!fila.pagamentoValido(reserva)) {
            encerrar(reserva, disparo, CANCELADO, "PAGAMENTO_INATIVO");
        } else if (!relogio.instant().isBefore(validade)) {
            encerrar(reserva, disparo, EXPIRADO, "PRAZO_ENCERRADO");
        } else if (reserva.tentativa() > config.maxTentativas()) {
            encerrar(reserva, disparo, FALHA, "TENTATIVAS_ESGOTADAS");
        } else if (ambientes.atual() != reserva.ambiente()) {
            fila.finalizar(reserva, AGENDADO, "AMBIENTE_ALTERADO", relogio.instant().plusSeconds(30));
        } else {
            return true;
        }
        return false;
    }

    private void encerrar(Reserva reserva, DisparoPushEntity disparo, SituacaoExecucaoServico estado, String motivo) {
        if (disparo == null) {
            fila.finalizar(reserva, estado, motivo, null);
            return;
        }
        entregas.encerrarPendencias(disparo.getId(), "ENVIANDO", "RESULTADO_INDETERMINADO");
        entregas.encerrarPendencias(disparo.getId(), "PENDENTE", motivo);
        concluir(reserva, disparo, entregas.totais(disparo.getId()), estado, motivo);
    }

    private void concluir(Reserva reserva, DisparoPushEntity disparo, EntregasOportunidade.Totais totais,
            SituacaoExecucaoServico estado, String motivo) {
        int falhas = totais.total() - totais.aceitos();
        StatusDisparoPush resultado;
        if (totais.total() == 0) resultado = StatusDisparoPush.SEM_DESTINATARIOS;
        else if (totais.aceitos() == 0) resultado = StatusDisparoPush.FALHOU;
        else resultado = falhas == 0 ? StatusDisparoPush.ENVIADO : StatusDisparoPush.PARCIAL;
        if (estado == null) estado = totais.aceitos() > 0 ? EXECUTADO : FALHA;
        if (motivo == null) motivo = resultado.name();
        disparos.concluir(disparo.getId(), new ResultadoPush(resultado, totais.total(), totais.aceitos(),
                falhas, falhas == 0 ? null : motivo));
        fila.finalizar(reserva, estado, motivo, null);
    }
}
