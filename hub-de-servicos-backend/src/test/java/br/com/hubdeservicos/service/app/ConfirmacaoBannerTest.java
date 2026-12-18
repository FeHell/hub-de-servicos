package br.com.hubdeservicos.service.app;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;

import br.com.hubdeservicos.entity.app.*;
import br.com.hubdeservicos.repository.app.*;
import br.com.hubdeservicos.repository.usuario.UsuarioRepository;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class ConfirmacaoBannerTest {
    private final UUID id = UUID.randomUUID();
    private final UUID empresa = UUID.randomUUID();
    private final UUID app = UUID.randomUUID();
    private final Instant agora = Instant.parse("2026-12-18T12:00:00Z");
    private final ServicoContratadoRepository servicos = mock(ServicoContratadoRepository.class);
    private final ContratacaoOportunidadeService contratacoes = new ContratacaoOportunidadeService(
            mock(UsuarioRepository.class), mock(OportunidadeTrabalhoRepository.class),
            mock(OportunidadeVagaRepository.class), mock(OportunidadeJornadaRepository.class), servicos);

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void confirmaUmaVezMesmoAoReceberNovaConfirmacaoEDepoisEstorna(boolean pix) {
        var banner = new ServicoContratadoEntity(UUID.randomUUID(), UUID.randomUUID(), empresa,
                TipoServicoContratado.BANNER, (short) 1, pix ? null : id, pix ? id : null, 500,
                SituacaoPagamentoServico.PENDENTE, agora, agora.plusSeconds(3600), agora);
        var itens = List.of(banner);
        var cartoes = mock(PagamentoAnuncioRepository.class);
        var cobrancas = mock(PagamentoAnuncioPixRepository.class);
        var usuarios = mock(UsuarioRepository.class);
        var cartao = mock(PagamentoAnuncioEntity.class);
        var pagamentoPix = mock(PagamentoAnuncioPixEntity.class);
        when(cartao.getId()).thenReturn(id);
        when(pagamentoPix.getId()).thenReturn(id);
        when(cartoes.findByIdAndIdUsuarioAndIdAplicacao(id, empresa, app)).thenReturn(Optional.of(cartao));
        when(cobrancas.findById(id)).thenReturn(Optional.of(pagamentoPix));
        when(servicos.existsByIdPagamentoAnuncio(id)).thenReturn(!pix);
        when(servicos.existsByIdPagamentoAnuncioPix(id)).thenReturn(pix);
        when(servicos.findByIdPagamentoAnuncioOrderByTipoServicoAscSequenciaAsc(id)).thenReturn(itens);
        when(servicos.findByIdPagamentoAnuncioPixOrderByTipoServicoAscSequenciaAsc(id)).thenReturn(itens);
        var viaPix = new PagamentoAnuncioPixPersistencia(cobrancas, cartoes, usuarios, contratacoes);
        var viaCartao = new PagamentoAnuncioPersistencia(cartoes, usuarios, contratacoes);
        for (var status : List.of("PENDENTE", "RECUSADO", "EXPIRADO", "PAGO", "PAGO", "ESTORNADO")) {
            if (pix) {
                viaPix.atualizarSituacao(id, status, null, null, null, null, null, null, null, null, null, null, null, agora);
            } else {
                viaCartao.atualizar(id, empresa, app, status, null, null, null, agora);
            }
            var esperado = switch (status) {
                case "PAGO" -> SituacaoPagamentoServico.PAGO;
                case "ESTORNADO" -> SituacaoPagamentoServico.ESTORNADO;
                default -> SituacaoPagamentoServico.PENDENTE;
            };
            assertThat(banner.getSituacaoPagamento()).isEqualTo(esperado);
        }
        verify(servicos, times(2)).saveAllAndFlush(itens);
    }
}
