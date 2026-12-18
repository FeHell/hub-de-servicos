package br.com.hubdeservicos.service.agendamento;

import br.com.hubdeservicos.entity.marketing.DisparoPushEntity;
import br.com.hubdeservicos.repository.marketing.DisparoPushRepository;
import br.com.hubdeservicos.service.app.AutenticacaoAppService;
import br.com.hubdeservicos.service.marketing.DisparosPushService.DestinatarioPushVO;
import br.com.hubdeservicos.service.marketing.EnvioPushFirebaseService;
import java.sql.Timestamp;
import java.time.Clock;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
public class EntregasOportunidade {
    record Totais(int total, int aceitos, int transitorios, int cota) {}
    private record Instalacao(UUID usuario, UUID aplicacao, UUID id) {}

    // A mesma regra é aplicada ao formar o público e ao reservar cada lote, inclusive nas retentativas.
    private static final String ELEGIVEIS = """
            from oportunidade_trabalho o
            join aplicacao a on a.id = o.id_aplicacao and a.status = 'ATIVO'
            join instalacao_push i on i.id_aplicacao = a.id and i.ativo and i.plataforma = 'ANDROID'
            join usuario u on u.id = i.id_usuario and u.status = 'ATIVO'
            join usuario_aplicacao ua on ua.id_usuario = u.id and ua.id_aplicacao = a.id and ua.ativo
            where a.slug = ? and o.id = ? and u.id <> o.id_usuario
              and u.codigo_municipio_atual = o.codigo_municipio_ibge
              and exists (
                  select 1 from usuario_permissao_plataforma up join permissao p on p.id = up.id_permissao
                  where up.id_usuario = u.id and p.codigo = 'PLATAFORMA_TRABALHADOR' and p.status = 'ATIVO'
              )
            """;
    static final String PUBLICO = "select distinct i.id_usuario, i.id_aplicacao, i.id " + ELEGIVEIS;
    static final String LOTE = """
            with elegiveis as (
                select i.id, i.id_usuario, i.id_aplicacao, i.token_fcm
            """ + ELEGIVEIS + """
            ), lote as (
                select e.id, i.token_fcm, n.id_usuario
                  from entrega_push e join notificacao_push n on n.id = e.id_notificacao
                  join elegiveis i on i.id = e.id_instalacao and i.id_usuario = n.id_usuario
                       and i.id_aplicacao = n.id_aplicacao
                 where n.id_disparo = ? and e.status = 'PENDENTE'
                 order by e.id limit ?
            )
            update entrega_push e set status = 'ENVIANDO', atualizado_em = ?
              from lote where e.id = lote.id
            returning e.id, e.id_notificacao, e.id_instalacao, lote.id_usuario, lote.token_fcm
            """;
    private static final String TEMPORARIO = """
            erro_codigo in ('UNAVAILABLE','INTERNAL','QUOTA_EXCEEDED','CONFIGURACAO_FIREBASE','AMBIENTE_ALTERADO')
            """;
    private final JdbcTemplate banco;
    private final DisparoPushRepository disparos;
    private final Clock relogio;

    public EntregasOportunidade(JdbcTemplate banco, DisparoPushRepository disparos, Clock relogio) {
        this.banco = banco;
        this.disparos = disparos;
        this.relogio = relogio;
    }

    Optional<DisparoPushEntity> buscarDisparo(UUID servico) {
        return banco.query("""
                select d.id from disparo_push d join mensagem_marketing m on m.id = d.id_mensagem
                where m.id_servico_contratado = ?
                """, (rs, i) -> rs.getObject(1, UUID.class), servico).stream().findFirst().flatMap(disparos::findById);
    }

    void preparar(UUID oportunidade, UUID disparo) {
        var instalacoes = banco.query(PUBLICO, (rs, i) -> new Instalacao(rs.getObject(1, UUID.class),
                rs.getObject(2, UUID.class), rs.getObject(3, UUID.class)), AutenticacaoAppService.SLUG, oportunidade);
        var notificacoes = new LinkedHashMap<UUID, UUID>();
        var usuarios = new ArrayList<Object[]>();
        var entregas = new ArrayList<Object[]>();
        var agora = Timestamp.from(relogio.instant());
        for (var instalacao : instalacoes) {
            var notificacao = notificacoes.computeIfAbsent(instalacao.usuario(), usuario -> {
                var id = UUID.randomUUID();
                usuarios.add(new Object[]{id, disparo, usuario, instalacao.aplicacao(), agora});
                return id;
            });
            entregas.add(new Object[]{UUID.randomUUID(), notificacao, instalacao.id(), agora, agora});
        }
        banco.batchUpdate("""
                insert into notificacao_push (id,id_disparo,id_usuario,id_aplicacao,criada_em) values (?,?,?,?,?)
                """, usuarios);
        banco.batchUpdate("""
                insert into entrega_push (id,id_notificacao,id_instalacao,status,criado_em,atualizado_em)
                values (?,?,?,'PENDENTE',?,?)
                """, entregas);
    }

    List<DestinatarioPushVO> reservarLote(UUID oportunidade, UUID disparo) {
        return banco.query(LOTE, (rs, i) -> new DestinatarioPushVO(rs.getObject(1, UUID.class),
                rs.getObject(2, UUID.class), rs.getObject(3, UUID.class), rs.getObject(4, UUID.class),
                rs.getString(5)), AutenticacaoAppService.SLUG, oportunidade, disparo,
                EnvioPushFirebaseService.LIMITE_TOKENS_POR_LOTE, Timestamp.from(relogio.instant()));
    }

    void recuperar(UUID disparo) {
        // Uma interrupção após a chamada externa deixa o aceite desconhecido. Nunca repetir às cegas.
        encerrarPendencias(disparo, "ENVIANDO", "RESULTADO_INDETERMINADO");
        banco.update("""
                update entrega_push e set status = 'PENDENTE', erro_codigo = null, atualizado_em = ?
                  from notificacao_push n where n.id = e.id_notificacao and n.id_disparo = ?
                   and e.status = 'FALHOU' and
                """ + TEMPORARIO, Timestamp.from(relogio.instant()), disparo);
    }

    void encerrarPendencias(UUID disparo, String status, String motivo) {
        banco.update("""
                update entrega_push e set status = 'FALHOU', erro_codigo = ?, atualizado_em = ?
                  from notificacao_push n where n.id = e.id_notificacao and n.id_disparo = ? and e.status = ?
                """, motivo, Timestamp.from(relogio.instant()), disparo, status);
    }

    Totais totais(UUID disparo) {
        return banco.queryForObject("""
                select count(*), count(*) filter (where e.status = 'ACEITO'),
                       count(*) filter (where e.status = 'FALHOU' and %s),
                       count(*) filter (where erro_codigo = 'QUOTA_EXCEEDED')
                  from entrega_push e join notificacao_push n on n.id = e.id_notificacao
                 where n.id_disparo = ?
                """.formatted(TEMPORARIO), (rs, i) -> new Totais(rs.getInt(1), rs.getInt(2),
                rs.getInt(3), rs.getInt(4)), disparo);
    }
}
