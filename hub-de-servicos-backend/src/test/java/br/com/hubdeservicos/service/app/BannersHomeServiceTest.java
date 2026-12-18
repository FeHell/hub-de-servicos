package br.com.hubdeservicos.service.app;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import br.com.hubdeservicos.dto.autenticacao.UsuarioAutenticadoBean;
import br.com.hubdeservicos.entity.usuario.PapelUsuario;
import br.com.hubdeservicos.service.administracao.PermissoesPlataformaService;
import br.com.hubdeservicos.service.autenticacao.AutenticacaoService;
import br.com.hubdeservicos.service.autenticacao.IdentidadeJwtVO;
import br.com.hubdeservicos.service.banner.ConteudoBanner;
import br.com.hubdeservicos.service.configuracao.AmbienteServicosService;
import java.time.Clock;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.web.server.ResponseStatusException;

class BannersHomeServiceTest {
    private final AutenticacaoService autenticacao = mock(AutenticacaoService.class);
    private final PermissoesPlataformaService permissoes = mock(PermissoesPlataformaService.class);
    private final AmbienteServicosService ambientes = mock(AmbienteServicosService.class);
    private final NamedParameterJdbcTemplate banco = mock(NamedParameterJdbcTemplate.class);
    private final ConteudoBanner conteudo = mock(ConteudoBanner.class);
    private final IdentidadeJwtVO identidade = mock(IdentidadeJwtVO.class);
    private final UUID usuario = UUID.randomUUID();
    private final BannersHomeService home = new BannersHomeService(autenticacao, permissoes, ambientes,
            banco, conteudo, Clock.systemUTC());

    @BeforeEach
    void configurar() {
        var cadastro = mock(UsuarioAutenticadoBean.class);
        when(cadastro.getId()).thenReturn(usuario);
        when(identidade.getIdAplicacao()).thenReturn(UUID.randomUUID());
        when(autenticacao.consultarUsuario(AutenticacaoAppService.SLUG, identidade)).thenReturn(cadastro);
        when(ambientes.atual()).thenReturn(AmbienteServicosService.Ambiente.DEV);
    }

    @Test
    void exigePapelTrabalhador() {
        when(permissoes.consultarPapeis(usuario)).thenReturn(List.of(PapelUsuario.EMPRESA));
        assertThatThrownBy(() -> home.consultar(identidade)).isInstanceOf(ResponseStatusException.class);
        verifyNoInteractions(banco, conteudo);
    }

    @Test
    void visualizacaoExigeTrabalhadorERevalidaVigencia() {
        var id = UUID.randomUUID();
        when(permissoes.consultarPapeis(usuario)).thenReturn(List.of(PapelUsuario.EMPRESA));
        assertThatThrownBy(() -> home.registrarVisualizacao(identidade, id)).isInstanceOf(ResponseStatusException.class);
        verifyNoInteractions(banco, conteudo);
        when(permissoes.consultarPapeis(usuario)).thenReturn(List.of(PapelUsuario.TRABALHADOR));
        when(conteudo.carregar(List.of(id))).thenReturn(java.util.Map.of(id, new ConteudoBanner.Dados(
                List.of("Garçom"), List.of(new ConteudoBanner.Jornada("19/12/2026", "09:00")))));
        when(banco.queryForObject(contains("on conflict"), argThat((java.util.Map<String, ?> parametros) ->
                parametros.get("usuario").equals(usuario) && parametros.get("id").equals(id)
                && parametros.get("texto").equals("Garçom · 19/12/2026 · 09:00")), eq(Boolean.class)))
                .thenReturn(true, false);
        home.registrarVisualizacao(identidade, id);
        assertThatThrownBy(() -> home.registrarVisualizacao(identidade, id))
                .isInstanceOfSatisfying(ResponseStatusException.class, e -> assertThat(e.getStatusCode().value()).isEqualTo(404));
    }

    @Test
    void perfilDuploPodeConsultarSemMunicipioComListaVazia() {
        when(permissoes.consultarPapeis(usuario)).thenReturn(List.of(PapelUsuario.EMPRESA, PapelUsuario.TRABALHADOR));
        var resposta = home.consultar(identidade);
        assertThat(resposta.banners()).isEmpty();
        assertThat(resposta.agora()).isNotNull();
        verify(banco).query(eq(BannersHomeService.VIGENTES), argThat((java.util.Map<String, ?> params) ->
                params.get("usuario").equals(usuario) && params.get("app").equals(identidade.getIdAplicacao())
                        && params.get("ambiente").equals("DEV")), any(RowMapper.class));
    }
}
