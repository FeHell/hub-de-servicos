package br.com.hubdeservicos.entity.app;

import com.fasterxml.jackson.databind.JsonNode;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
@Table(name = "pagamento_anuncio_pix")
public class PagamentoAnuncioPixEntity {
    @Id
    @Column(name = "id", nullable = false)
    private UUID id;

    @Column(name = "id_usuario", nullable = false)
    private UUID idUsuario;

    @Column(name = "id_aplicacao", nullable = false)
    private UUID idAplicacao;

    @Column(name = "idempotencia", nullable = false)
    private UUID idempotencia;

    @Column(name = "hash_requisicao", nullable = false, length = 64)
    private String hashRequisicao;

    @Column(name = "ambiente", nullable = false, length = 8)
    private String ambiente;

    @Column(name = "status", nullable = false, length = 24)
    private String status;

    @Column(name = "valor_centavos", nullable = false)
    private long valorCentavos;

    @Column(name = "preco_push_centavos", nullable = false)
    private long precoPushCentavos;

    @Column(name = "preco_banner_centavos", nullable = false)
    private long precoBannerCentavos;

    @Column(name = "id_recebedor_plataforma", nullable = false, length = 80)
    private String idRecebedorPlataforma;

    @Column(name = "id_pedido_pagarme", length = 80)
    private String idPedidoPagarme;

    @Column(name = "id_cobranca_pagarme", length = 80)
    private String idCobrancaPagarme;

    @Column(name = "id_transacao_pagarme", length = 80)
    private String idTransacaoPagarme;

    @Column(name = "end_to_end_id", length = 64)
    private String endToEndId;

    @Column(name = "status_pedido_pagarme", length = 40)
    private String statusPedidoPagarme;

    @Column(name = "status_cobranca_pagarme", length = 40)
    private String statusCobrancaPagarme;

    @Column(name = "qr_code", columnDefinition = "text")
    private String qrCode;

    @Column(name = "qr_code_url", columnDefinition = "text")
    private String qrCodeUrl;

    @Column(name = "expira_em")
    private Instant expiraEm;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "dados_anuncio", nullable = false, columnDefinition = "jsonb")
    private JsonNode dadosAnuncio;

    @Column(name = "mensagem", length = 200)
    private String mensagem;

    @Column(name = "ultimo_evento_id", length = 80)
    private String ultimoEventoId;

    @Column(name = "criado_em", nullable = false)
    private Instant criadoEm;

    @Column(name = "atualizado_em", nullable = false)
    private Instant atualizadoEm;

    protected PagamentoAnuncioPixEntity() {
    }

    public PagamentoAnuncioPixEntity(UUID id, UUID idUsuario, UUID idAplicacao, String hashRequisicao,
            String ambiente, long valorCentavos, long precoPushCentavos, long precoBannerCentavos,
            String idRecebedorPlataforma, JsonNode dadosAnuncio, Instant expiraEm, Instant agora) {
        this.id = Objects.requireNonNull(id);
        this.idUsuario = Objects.requireNonNull(idUsuario);
        this.idAplicacao = Objects.requireNonNull(idAplicacao);
        this.idempotencia = id;
        this.hashRequisicao = Objects.requireNonNull(hashRequisicao);
        this.ambiente = Objects.requireNonNull(ambiente);
        this.status = "PROCESSANDO";
        this.valorCentavos = valorCentavos;
        this.precoPushCentavos = precoPushCentavos;
        this.precoBannerCentavos = precoBannerCentavos;
        this.idRecebedorPlataforma = Objects.requireNonNull(idRecebedorPlataforma);
        this.dadosAnuncio = Objects.requireNonNull(dadosAnuncio);
        this.expiraEm = expiraEm;
        this.criadoEm = Objects.requireNonNull(agora);
        this.atualizadoEm = agora;
    }

    public void registrarPix(String idPedido, String idCobranca, String idTransacao,
            String statusPedido, String statusCobranca, String qrCode, String qrCodeUrl,
            Instant expiraEm, String statusLocal, String mensagem, Instant agora) {
        this.idPedidoPagarme = idPedido;
        this.idCobrancaPagarme = idCobranca;
        this.idTransacaoPagarme = idTransacao;
        this.statusPedidoPagarme = statusPedido;
        this.statusCobrancaPagarme = statusCobranca;
        this.qrCode = qrCode;
        this.qrCodeUrl = qrCodeUrl;
        if (expiraEm != null) this.expiraEm = expiraEm;
        this.status = Objects.requireNonNull(statusLocal);
        this.mensagem = mensagem;
        this.atualizadoEm = Objects.requireNonNull(agora);
    }

    public void atualizarSituacao(String statusLocal, String idPedido, String idCobranca,
            String idTransacao, String endToEndId, String statusPedido, String statusCobranca,
            String qrCode, String qrCodeUrl, Instant expiraEm, String mensagem,
            String eventoId, Instant agora) {
        this.status = Objects.requireNonNull(statusLocal);
        if (idPedido != null && !idPedido.isBlank()) this.idPedidoPagarme = idPedido;
        if (idCobranca != null && !idCobranca.isBlank()) this.idCobrancaPagarme = idCobranca;
        if (idTransacao != null && !idTransacao.isBlank()) this.idTransacaoPagarme = idTransacao;
        if (endToEndId != null && !endToEndId.isBlank()) this.endToEndId = endToEndId;
        if (statusPedido != null && !statusPedido.isBlank()) this.statusPedidoPagarme = statusPedido;
        if (statusCobranca != null && !statusCobranca.isBlank()) this.statusCobrancaPagarme = statusCobranca;
        if (qrCode != null && !qrCode.isBlank()) this.qrCode = qrCode;
        if (qrCodeUrl != null && !qrCodeUrl.isBlank()) this.qrCodeUrl = qrCodeUrl;
        if (expiraEm != null) this.expiraEm = expiraEm;
        if (eventoId != null && !eventoId.isBlank()) this.ultimoEventoId = eventoId;
        this.mensagem = mensagem;
        this.atualizadoEm = Objects.requireNonNull(agora);
    }

    public void expirar(String mensagem, Instant agora) {
        this.status = "EXPIRADO";
        this.mensagem = mensagem;
        this.atualizadoEm = Objects.requireNonNull(agora);
    }

    public boolean aberto() {
        return "PROCESSANDO".equals(status) || "PENDENTE".equals(status)
                || "INDETERMINADO".equals(status);
    }

    public boolean expirado(Instant agora) {
        return expiraEm != null && !agora.isBefore(expiraEm);
    }

    public UUID getId() { return id; }
    public UUID getIdUsuario() { return idUsuario; }
    public UUID getIdAplicacao() { return idAplicacao; }
    public UUID getIdempotencia() { return idempotencia; }
    public String getHashRequisicao() { return hashRequisicao; }
    public String getAmbiente() { return ambiente; }
    public String getStatus() { return status; }
    public long getValorCentavos() { return valorCentavos; }
    public long getPrecoPushCentavos() { return precoPushCentavos; }
    public long getPrecoBannerCentavos() { return precoBannerCentavos; }
    public String getIdRecebedorPlataforma() { return idRecebedorPlataforma; }
    public String getIdPedidoPagarme() { return idPedidoPagarme; }
    public String getIdCobrancaPagarme() { return idCobrancaPagarme; }
    public String getIdTransacaoPagarme() { return idTransacaoPagarme; }
    public String getEndToEndId() { return endToEndId; }
    public String getStatusPedidoPagarme() { return statusPedidoPagarme; }
    public String getStatusCobrancaPagarme() { return statusCobrancaPagarme; }
    public String getQrCode() { return qrCode; }
    public String getQrCodeUrl() { return qrCodeUrl; }
    public Instant getExpiraEm() { return expiraEm; }
    public JsonNode getDadosAnuncio() { return dadosAnuncio; }
    public String getMensagem() { return mensagem; }
    public String getUltimoEventoId() { return ultimoEventoId; }
    public Instant getCriadoEm() { return criadoEm; }
    public Instant getAtualizadoEm() { return atualizadoEm; }
}
