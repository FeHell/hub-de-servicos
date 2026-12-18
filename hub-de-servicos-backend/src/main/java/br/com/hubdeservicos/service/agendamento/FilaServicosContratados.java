package br.com.hubdeservicos.service.agendamento;

import br.com.hubdeservicos.entity.app.SituacaoExecucaoServico;
import br.com.hubdeservicos.entity.app.TipoServicoContratado;
import br.com.hubdeservicos.service.configuracao.AmbienteServicosService.Ambiente;
import java.sql.Timestamp;
import java.time.Clock;
import java.time.Instant;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@EnableConfigurationProperties(ConfiguracaoMonitor.class)
public class FilaServicosContratados {
    private static final Logger LOG = LoggerFactory.getLogger(FilaServicosContratados.class);

    public record Reserva(UUID id, UUID chave, TipoServicoContratado tipo, UUID oportunidade,
            UUID empresa, Instant inicio, Ambiente ambiente, int tentativa) {}

    public static final String PAGAMENTO = """
            from servico_contratado s
            join oportunidade_trabalho o on o.id = s.id_oportunidade
            left join pagamento_anuncio c on c.id = s.id_pagamento_anuncio
            left join pagamento_anuncio_pix p on p.id = s.id_pagamento_anuncio_pix
            where s.situacao_pagamento = 'PAGO'
              and coalesce(c.status, p.status) = 'PAGO'
              and coalesce(c.ambiente, p.ambiente) = :ambiente
              and coalesce(c.id_usuario, p.id_usuario) = s.id_usuario
              and coalesce(c.id_aplicacao, p.id_aplicacao) = o.id_aplicacao
            """;

    static final String RESERVAR = """
            with candidato as (
                select s.id
            """ + PAGAMENTO + """
                and s.tipo_servico in (:tipos)
                and ((s.tipo_servico = 'PUSH' and s.inicio_em <= :agora)
                  or (s.tipo_servico = 'BANNER' and o.banner_url is null
                    and s.sequencia = (select min(b.sequencia) from servico_contratado b
                        where b.id_oportunidade = s.id_oportunidade and b.tipo_servico = 'BANNER'
                          and b.situacao_pagamento = 'PAGO' and b.situacao_execucao <> 'CANCELADO')))
                and s.situacao_execucao in ('PENDENTE','AGENDADO','PROCESSANDO')
                and (s.proxima_tentativa_em is null or s.proxima_tentativa_em <= :agora)
                and (s.reserva_ate is null or s.reserva_ate <= :agora)
                order by s.inicio_em, s.id limit 1 for update of s skip locked
            )
            update servico_contratado s
               set situacao_execucao = 'PROCESSANDO', id_reserva = :chave, reserva_ate = :ate,
                   tentativas = s.tentativas + 1, proxima_tentativa_em = null, atualizado_em = :agora
              from candidato where s.id = candidato.id
            returning s.id, s.tipo_servico, s.id_oportunidade, s.id_usuario, s.inicio_em, s.tentativas
            """;

    private final NamedParameterJdbcTemplate banco;
    private final ConfiguracaoMonitor config;
    private final Clock relogio;

    public FilaServicosContratados(NamedParameterJdbcTemplate banco, ConfiguracaoMonitor config, Clock relogio) {
        this.banco = banco;
        this.config = config;
        this.relogio = relogio;
    }

    @Transactional
    public Optional<Reserva> reservar(Set<TipoServicoContratado> tipos, Ambiente ambiente) {
        var agora = relogio.instant();
        var chave = UUID.randomUUID();
        return banco.query(RESERVAR, Map.of("tipos", tipos.stream().map(Enum::name).toList(),
                "ambiente", ambiente.name(), "agora", Timestamp.from(agora), "chave", chave,
                "ate", Timestamp.from(agora.plus(config.duracaoReserva()))), (rs, i) ->
                new Reserva(rs.getObject("id", UUID.class), chave,
                        TipoServicoContratado.valueOf(rs.getString("tipo_servico")),
                        rs.getObject("id_oportunidade", UUID.class), rs.getObject("id_usuario", UUID.class),
                        rs.getTimestamp("inicio_em").toInstant(), ambiente, rs.getInt("tentativas")))
                .stream().findFirst();
    }

    /** A transação do lote mantém o bloqueio apenas durante a leitura e a gravação locais. */
    @Transactional
    public boolean renovar(Reserva reserva) {
        var agora = relogio.instant();
        return banco.update("""
                update servico_contratado set reserva_ate = :ate
                where id = :id and id_reserva = :chave and situacao_execucao = 'PROCESSANDO'
                  and reserva_ate > :agora
                """, Map.of("id", reserva.id(), "chave", reserva.chave(), "agora", Timestamp.from(agora),
                "ate", Timestamp.from(agora.plus(config.duracaoReserva())))) == 1;
    }

    public boolean pagamentoValido(Reserva reserva) {
        return Boolean.TRUE.equals(banco.queryForObject("select exists(select 1 " + PAGAMENTO +
                " and s.id = :id)", Map.of("ambiente", reserva.ambiente().name(), "id", reserva.id()), Boolean.class));
    }

    @Transactional
    public void finalizar(Reserva reserva, SituacaoExecucaoServico situacao, String motivo, Instant proxima) {
        var parametros = new MapSqlParameterSource()
                .addValue("id", reserva.id()).addValue("chave", reserva.chave())
                .addValue("situacao", situacao.name()).addValue("motivo", motivo)
                .addValue("proxima", proxima == null ? null : Timestamp.from(proxima))
                .addValue("agora", Timestamp.from(relogio.instant()));
        int gravados = banco.update("""
                update servico_contratado
                   set situacao_execucao = :situacao, motivo_execucao = :motivo, proxima_tentativa_em = :proxima,
                       id_reserva = null, reserva_ate = null, atualizado_em = :agora
                 where id = :id and id_reserva = :chave and situacao_execucao = 'PROCESSANDO'
                """, parametros);
        if (gravados == 1) {
            LOG.info("Monitor de serviços. servico={} tipo={} ambiente={} tentativa={} situacao={} motivo={} proxima={}",
                    reserva.id(), reserva.tipo(), reserva.ambiente(), reserva.tentativa(), situacao, motivo, proxima);
        }
    }

    @Transactional
    public void falhaInterna(Reserva reserva) {
        boolean repetir = reserva.tentativa() < config.maxTentativas();
        finalizar(reserva, repetir ? SituacaoExecucaoServico.AGENDADO : SituacaoExecucaoServico.FALHA,
                "ERRO_PROCESSAMENTO", repetir ? relogio.instant().plus(config.espera(reserva.tentativa(), false)) : null);
    }
}
