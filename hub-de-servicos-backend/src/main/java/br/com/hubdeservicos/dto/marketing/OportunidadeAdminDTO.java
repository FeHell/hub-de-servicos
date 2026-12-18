package br.com.hubdeservicos.dto.marketing;

import br.com.hubdeservicos.entity.app.ModalidadeJornada;
import br.com.hubdeservicos.entity.app.SituacaoExecucaoServico;
import br.com.hubdeservicos.entity.app.SituacaoPagamentoServico;
import br.com.hubdeservicos.entity.app.TipoServicoContratado;
import com.fasterxml.jackson.annotation.JsonInclude;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.UUID;

public final class OportunidadeAdminDTO {
    private OportunidadeAdminDTO() {
    }

    public enum SituacaoExecucaoAgregada {
        PENDENTE,
        AGENDADO,
        PROCESSANDO,
        FALHA,
        EXPIRADO,
        EXECUTADO,
        CANCELADO,
        MISTA
    }

    public record EmpresaResumoBean(UUID id, String nome, String login, String email) {
    }

    public record OportunidadeListaBean(
            UUID id,
            Instant criadoEm,
            EmpresaResumoBean empresa,
            List<String> vagas,
            long quantidadeJornadas,
            List<ModalidadeJornada> modalidadesJornada,
            long quantidadePush,
            long quantidadeBanner,
            long valorTotalCentavos,
            SituacaoExecucaoAgregada situacaoExecucao) {
    }

    public record EmpresaDetalheBean(UUID id, String nome, String login, String email, String telefone) {
    }

    public record AplicacaoBean(UUID id, String slug, String nome) {
    }

    public record VagaBean(String rotulo, boolean personalizada) {
    }

    public record LocalizacaoBean(BigDecimal latitude, BigDecimal longitude, String rotulo) {
    }

    public record JornadaBean(
            UUID id,
            ModalidadeJornada modalidade,
            LocalDate dataInicio,
            LocalDate dataFim,
            LocalTime horaInicio,
            LocalTime horaFim,
            Instant criadoEm) {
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
            String motivoExecucao,
            Instant criadoEm,
            Instant atualizadoEm) {
    }

    public record CartaoBean(
            String idCustomerPagarme,
            String idCartaoPagarme,
            String bandeira,
            String ultimosQuatro,
            String idPedidoPagarme,
            String statusPedidoPagarme) {
    }

    public record PixBean(
            String idPedidoPagarme,
            String idCobrancaPagarme,
            String idTransacaoPagarme,
            String endToEndId,
            String statusPedidoPagarme,
            String statusCobrancaPagarme,
            Instant expiraEm,
            String qrCode,
            String qrCodeUrl,
            String ultimoEventoId) {
    }

    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record PagamentoBean(
            String forma,
            UUID id,
            String ambiente,
            String status,
            long valorCentavos,
            long precoPushCentavos,
            long precoBannerCentavos,
            String idRecebedorPlataforma,
            String mensagem,
            Instant criadoEm,
            Instant atualizadoEm,
            CartaoBean cartao,
            PixBean pix) {
    }

    public record OportunidadeDetalheBean(
            UUID id,
            Instant criadoEm,
            Instant atualizadoEm,
            EmpresaDetalheBean empresa,
            AplicacaoBean aplicacao,
            List<VagaBean> vagas,
            LocalizacaoBean localizacao,
            List<JornadaBean> jornadas,
            List<ServicoBean> servicos,
            PagamentoBean pagamento) {
    }
}
