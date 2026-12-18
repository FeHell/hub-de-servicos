package br.com.hubdeservicos.service.app;

import br.com.hubdeservicos.entity.usuario.PapelUsuario;
import br.com.hubdeservicos.service.administracao.PermissoesPlataformaService;
import br.com.hubdeservicos.service.agendamento.FilaServicosContratados;
import br.com.hubdeservicos.service.autenticacao.AutenticacaoService;
import br.com.hubdeservicos.service.autenticacao.IdentidadeJwtVO;
import br.com.hubdeservicos.service.banner.ClienteImagemHcti;
import br.com.hubdeservicos.service.banner.ConteudoBanner;
import br.com.hubdeservicos.service.configuracao.AmbienteServicosService;
import java.sql.Timestamp;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class BannersHomeService {
    public record BannerBean(UUID id, String url, Instant inicio, Instant fim, String empresa,
            List<String> vagas, List<ConteudoBanner.Jornada> jornadas, boolean visualizado) {}
    public record HomeBean(Instant agora, List<BannerBean> banners) {}
    private record Periodo(UUID id, String url, Instant inicio, Instant fim, String empresa, boolean visualizado) {}

    private static final String ELEGIVEIS = FilaServicosContratados.PAGAMENTO + """
              and s.tipo_servico = 'BANNER' and s.situacao_execucao = 'EXECUTADO'
              and o.banner_url is not null and o.id_usuario <> :usuario and o.id_aplicacao = :app
              and exists (select 1 from usuario a where a.id = o.id_usuario and a.status = 'ATIVO')
            """;

    // Unir apenas períodos adjacentes. Uma janela cancelada deve interromper a exibição.
    static final String VIGENTES = """
            with periodos as (
                select o.id, o.banner_url, s.inicio_em, s.fim_em,
                    lag(s.fim_em) over (partition by o.id order by s.inicio_em) as anterior
            """ + ELEGIVEIS + """
            ), blocos as (
                select *, sum(case when anterior = inicio_em then 0 else 1 end)
                    over (partition by id order by inicio_em) as bloco from periodos
            )
            select b.id, b.banner_url, min(b.inicio_em) as inicio, max(b.fim_em) as fim, u.nome,
                exists (select 1 from notificacao_push n where n.id_oportunidade_banner = b.id
                    and n.id_usuario = :usuario and n.id_aplicacao = :app and n.visualizada_em is not null) as visualizado
            from blocos b join oportunidade_trabalho o on o.id = b.id
                join usuario u on u.id = o.id_usuario
            group by b.id, b.banner_url, b.bloco, u.nome
            having min(b.inicio_em) <= :agora and max(b.fim_em) > :agora
            order by fim, b.id
            """;

    private final AutenticacaoService autenticacao;
    private final PermissoesPlataformaService permissoes;
    private final AmbienteServicosService ambientes;
    private final NamedParameterJdbcTemplate banco;
    private final ConteudoBanner conteudo;
    private final Clock relogio;

    public BannersHomeService(AutenticacaoService autenticacao, PermissoesPlataformaService permissoes,
            AmbienteServicosService ambientes, NamedParameterJdbcTemplate banco, ConteudoBanner conteudo,
            Clock relogio) {
        this.autenticacao = autenticacao;
        this.permissoes = permissoes;
        this.ambientes = ambientes;
        this.banco = banco;
        this.conteudo = conteudo;
        this.relogio = relogio;
    }

    private UUID trabalhador(IdentidadeJwtVO identidade) {
        UUID usuario = autenticacao.consultarUsuario(AutenticacaoAppService.SLUG, identidade).getId();
        if (!permissoes.consultarPapeis(usuario).contains(PapelUsuario.TRABALHADOR)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Recurso exclusivo para trabalhadores.");
        }
        return usuario;
    }

    @Transactional(readOnly = true)
    public HomeBean consultar(IdentidadeJwtVO identidade) {
        UUID usuario = trabalhador(identidade);
        var agora = relogio.instant();
        var periodos = banco.query(VIGENTES, Map.of("usuario", usuario, "app", identidade.getIdAplicacao(),
                "agora", Timestamp.from(agora), "ambiente", ambientes.atual().name()), (rs, i) ->
                new Periodo(rs.getObject("id", UUID.class), rs.getString("banner_url"),
                        rs.getTimestamp("inicio").toInstant(), rs.getTimestamp("fim").toInstant(),
                        rs.getString("nome"), rs.getBoolean("visualizado")));
        var dados = conteudo.carregar(periodos.stream().map(Periodo::id).toList());
        var banners = periodos.stream().filter(p -> ClienteImagemHcti.valida(p.url())).map(p -> {
            var detalhes = dados.get(p.id());
            return new BannerBean(p.id(), p.url(), p.inicio(), p.fim(), p.empresa(),
                    detalhes.vagas(), detalhes.jornadas(), p.visualizado());
        }).toList();
        return new HomeBean(agora, banners);
    }

    @Transactional
    public void registrarVisualizacao(IdentidadeJwtVO identidade, UUID id) {
        var usuario = trabalhador(identidade);
        var dados = conteudo.carregar(List.of(id)).get(id);
        var vagas = dados.vagas().isEmpty() ? "Oportunidade de trabalho" : String.join(", ", dados.vagas());
        var jornada = dados.jornadas().stream().findFirst()
                .map(j -> " · " + j.datas() + " · " + j.horario()).orElse("");
        // Revalidar na mesma instrução que grava o aviso. A chave única protege duas instalações simultâneas.
        var visivel = banco.queryForObject("""
                with elegivel as (
                    select o.id
                """ + ELEGIVEIS + """
                      and o.id = :id and s.inicio_em <= :agora and s.fim_em > :agora
                    limit 1
                ), aviso as (
                    insert into notificacao_push
                        (id, id_usuario, id_aplicacao, id_oportunidade_banner, criada_em, visualizada_em, conteudo_banner)
                    select :aviso, :usuario, :app, id, :agora, :agora, :texto from elegivel
                    on conflict (id_usuario,id_aplicacao,id_oportunidade_banner)
                        where id_oportunidade_banner is not null do nothing
                )
                select exists(select 1 from elegivel)
                """, Map.of("usuario", usuario, "app", identidade.getIdAplicacao(), "ambiente", ambientes.atual().name(),
                "id", id, "aviso", UUID.randomUUID(), "texto", vagas + jornada,
                "agora", Timestamp.from(relogio.instant())), Boolean.class);
        if (!Boolean.TRUE.equals(visivel)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Banner indisponível.");
        }
    }
}
