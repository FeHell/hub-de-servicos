package br.com.hubdeservicos.dto.app;

import br.com.hubdeservicos.entity.app.ModalidadeJornada;
import br.com.hubdeservicos.entity.app.SituacaoExecucaoServico;
import br.com.hubdeservicos.entity.app.SituacaoPagamentoServico;
import br.com.hubdeservicos.entity.app.TipoServicoContratado;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.UUID;

public final class OportunidadeAppDTO {
    private OportunidadeAppDTO() {
    }

    public record OportunidadeListaBean(
            UUID id,
            Instant criadoEm,
            List<String> vagas,
            String localizacaoRotulo,
            long quantidadeServicos) {
    }

    public record OportunidadeDetalheBean(
            UUID id,
            Instant criadoEm,
            Instant atualizadoEm,
            List<VagaBean> vagas,
            LocalizacaoBean localizacao,
            List<JornadaBean> jornadas,
            List<ServicoBean> servicos) {
    }

    public record VagaBean(String rotulo, boolean personalizada) {
    }

    public record LocalizacaoBean(BigDecimal latitude, BigDecimal longitude, String rotulo) {
    }

    public record JornadaBean(
            ModalidadeJornada modalidade,
            LocalDate dataInicio,
            LocalDate dataFim,
            LocalTime horaInicio,
            LocalTime horaFim) {
    }

    public record ServicoBean(
            UUID id,
            TipoServicoContratado tipoServico,
            short sequencia,
            Instant inicioEm,
            Instant fimEm,
            long valorCentavos,
            SituacaoPagamentoServico situacaoPagamento,
            SituacaoExecucaoServico situacaoExecucao,
            PagamentoBean pagamento,
            Instant criadoEm) {
    }

    public record PagamentoBean(String forma, UUID id, String status) {
    }
}
