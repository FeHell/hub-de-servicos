package br.com.hubdeservicos.service.agendamento;

import static br.com.hubdeservicos.entity.app.SituacaoExecucaoServico.*;
import static br.com.hubdeservicos.service.configuracao.AmbienteServicosService.Ambiente.DEV;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import br.com.hubdeservicos.entity.app.TipoServicoContratado;
import br.com.hubdeservicos.service.agendamento.FilaServicosContratados.Reserva;
import br.com.hubdeservicos.service.banner.*;
import br.com.hubdeservicos.service.configuracao.AmbienteServicosService;
import br.com.hubdeservicos.service.configuracao.ConfiguracoesExternasService;
import java.time.*;
import java.util.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.web.server.ResponseStatusException;

class ExecucaoBannerTest {
    private final Instant agora = Instant.parse("2026-12-18T12:00:00Z");
    private final Reserva reserva = new Reserva(UUID.randomUUID(), UUID.randomUUID(), TipoServicoContratado.BANNER,
            UUID.randomUUID(), UUID.randomUUID(), agora.plusSeconds(600), DEV, 1);
    private final FilaServicosContratados fila = mock(FilaServicosContratados.class);
    private final NamedParameterJdbcTemplate banco = mock(NamedParameterJdbcTemplate.class);
    private final ClienteImagemHcti cliente = mock(ClienteImagemHcti.class);
    private final AmbienteServicosService ambiente = mock(AmbienteServicosService.class);
    private final ConfiguracoesExternasService externas = mock(ConfiguracoesExternasService.class);
    private final ConteudoBanner conteudo = mock(ConteudoBanner.class);
    private final ConfiguracaoMonitor config = new ConfiguracaoMonitor(20, 2, 4, Duration.ofMinutes(30), Duration.ofMinutes(5));
    private final ExecucaoBanner execucao = new ExecucaoBanner(banco, fila, config, ambiente, externas,
            conteudo, new ArteBanner(), Clock.fixed(agora, ZoneOffset.UTC));
    private final ProcessamentoBannerService processador = new ProcessamentoBannerService(execucao, cliente);

    @BeforeEach
    void preparar() {
        when(fila.renovar(reserva)).thenReturn(true);
        when(fila.pagamentoValido(reserva)).thenReturn(true);
        when(ambiente.atual()).thenReturn(DEV);
        when(banco.queryForObject(anyString(), anyMap(), eq(Boolean.class))).thenReturn(true);
        when(banco.update(contains("banner_solicitado_em = :agora"), anyMap())).thenReturn(1);
        var dados = new ConteudoBanner.Dados(List.of("Cozinheira"),
                List.of(new ConteudoBanner.Jornada("24/01/2027", "14:00")));
        when(conteudo.carregar(anySet())).thenReturn(Map.of(reserva.oportunidade(), dados));
        when(externas.lerHcti(DEV)).thenReturn(new ConfiguracoesExternasService.HctiVO(DEV, "id", "chave", null));
    }

    @Test
    void preparaAntesDaExibicaoEGravaUmaUnicaImagem() {
        when(cliente.gerar(any(), any())).thenReturn("https://hcti.io/v1/image/banner.png");
        processador.processar(reserva);
        verify(banco).update(contains("set banner_url = :url"), anyMap());
        verify(fila).finalizar(reserva, EXECUTADO, "BANNER_PRONTO", null);
        verify(cliente).gerar(any(), any());
    }

    @Test
    void naoRepeteSolicitacaoSeARespostaSePerdeu() {
        when(banco.update(contains("banner_solicitado_em = :agora"), anyMap())).thenReturn(0);
        processador.processar(reserva);
        verifyNoInteractions(cliente);
        verify(fila).finalizar(reserva, FALHA, "HCTI_RESULTADO_INCERTO", null);
    }

    @Test
    void naoGeraDepoisDeEstornoPerdaDeReservaOuFim() {
        when(fila.renovar(reserva)).thenReturn(false, true, true);
        when(fila.pagamentoValido(reserva)).thenReturn(false, true);
        when(banco.queryForObject(anyString(), anyMap(), eq(Boolean.class))).thenReturn(false);
        for (int i = 0; i < 3; i++) processador.processar(reserva);
        verifyNoInteractions(cliente);
        verify(fila).finalizar(reserva, EXPIRADO, "PERIODO_ENCERRADO", null);
    }

    @Test
    void cotaReagendaSemCobrar() {
        when(cliente.gerar(any(), any())).thenThrow(new ClienteImagemHcti.Falha("HCTI_HTTP_429"));
        processador.processar(reserva);
        verify(fila).finalizar(reserva, AGENDADO, "HCTI_HTTP_429", agora.plusSeconds(60));
        verify(banco).update(contains("set banner_solicitado_em = null"), anyMap());
    }

    @Test
    void falhaPermiteReagendarSomenteUmaVez() {
        when(cliente.gerar(any(), any())).thenThrow(new ClienteImagemHcti.Falha("HCTI_HTTP_403"));
        processador.processar(reserva);
        verify(fila).finalizar(reserva, FALHA, "HCTI_HTTP_403", null);
        when(banco.queryForList(anyString(), anyMap(), eq(UUID.class))).thenReturn(List.of(reserva.id()), List.of());
        execucao.reprocessar(reserva.oportunidade());
        assertThatThrownBy(() -> execucao.reprocessar(reserva.oportunidade())).isInstanceOf(ResponseStatusException.class);
        verify(banco).update(contains("set situacao_execucao = 'AGENDADO'"), anyMap());
        verify(cliente).gerar(any(), any());
    }
}
