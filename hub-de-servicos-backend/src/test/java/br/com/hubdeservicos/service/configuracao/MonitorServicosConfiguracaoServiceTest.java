package br.com.hubdeservicos.service.configuracao;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import br.com.hubdeservicos.common.StatusCadastro;
import br.com.hubdeservicos.entity.configuracao.ConfiguracaoSistemaEntity;
import br.com.hubdeservicos.repository.configuracao.ConfiguracaoSistemaRepository;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

@ExtendWith(MockitoExtension.class)
class MonitorServicosConfiguracaoServiceTest {
    private static final Instant AGORA = Instant.parse("2026-12-17T22:00:00Z");

    @Mock private ConfiguracaoSistemaRepository configuracoes;

    private final Clock relogio = Clock.fixed(AGORA, ZoneOffset.UTC);
    private MonitorServicosConfiguracaoService servico;

    @org.junit.jupiter.api.BeforeEach
    void preparar() {
        servico = new MonitorServicosConfiguracaoService(configuracoes, relogio);
    }

    @Test
    void ativoLeValorPersistidoEDesligaQuandoAusenteOuInvalido() {
        when(configuracoes.buscarValor(MonitorServicosConfiguracaoService.CHAVE, StatusCadastro.ATIVO))
                .thenReturn(Optional.of("true"));
        assertThat(servico.ativo()).isTrue();

        when(configuracoes.buscarValor(MonitorServicosConfiguracaoService.CHAVE, StatusCadastro.ATIVO))
                .thenReturn(Optional.of("false"));
        assertThat(servico.ativo()).isFalse();

        when(configuracoes.buscarValor(MonitorServicosConfiguracaoService.CHAVE, StatusCadastro.ATIVO))
                .thenReturn(Optional.empty());
        assertThat(servico.ativo()).isFalse();

        when(configuracoes.buscarValor(MonitorServicosConfiguracaoService.CHAVE, StatusCadastro.ATIVO))
                .thenReturn(Optional.of("sim"));
        assertThat(servico.ativo()).isFalse();
    }

    @Test
    void consultarExigeValorValidoPersistido() {
        when(configuracoes.buscarValor(MonitorServicosConfiguracaoService.CHAVE, StatusCadastro.ATIVO))
                .thenReturn(Optional.of("true"));
        assertThat(servico.consultar().getAtivo()).isTrue();

        when(configuracoes.buscarValor(MonitorServicosConfiguracaoService.CHAVE, StatusCadastro.ATIVO))
                .thenReturn(Optional.empty());
        assertThatThrownBy(() -> servico.consultar())
                .isInstanceOf(ResponseStatusException.class)
                .extracting(excecao -> ((ResponseStatusException) excecao).getStatusCode())
                .isEqualTo(HttpStatus.SERVICE_UNAVAILABLE);
    }

    @Test
    void alterarGravaSomenteQuandoValorMuda() {
        var entrada = mock(ConfiguracaoSistemaEntity.class);
        when(entrada.getStatus()).thenReturn(StatusCadastro.ATIVO);
        when(entrada.getValor()).thenReturn("false");
        when(configuracoes.findForUpdateByChave(MonitorServicosConfiguracaoService.CHAVE))
                .thenReturn(Optional.of(entrada));

        var alterada = servico.alterar(true);

        assertThat(alterada).containsSame(entrada);
        verify(entrada).atualizarValor(eq("true"), eq(AGORA));
    }
}
