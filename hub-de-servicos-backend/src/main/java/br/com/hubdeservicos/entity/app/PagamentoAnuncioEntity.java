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
@Table(name = "pagamento_anuncio")
public class PagamentoAnuncioEntity {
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

    @Column(name = "id_customer_pagarme", nullable = false, length = 80)
    private String idCustomerPagarme;

    @Column(name = "id_cartao_pagarme", nullable = false, length = 80)
    private String idCartaoPagarme;

    @Column(name = "bandeira", nullable = false, length = 40)
    private String bandeira;

    @Column(name = "ultimos_quatro", nullable = false, length = 4)
    private String ultimosQuatro;

    @Column(name = "id_recebedor_plataforma", nullable = false, length = 80)
    private String idRecebedorPlataforma;

    @Column(name = "id_pedido_pagarme", length = 80)
    private String idPedidoPagarme;

    @Column(name = "status_pedido_pagarme", length = 40)
    private String statusPedidoPagarme;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "dados_anuncio", nullable = false, columnDefinition = "jsonb")
    private JsonNode dadosAnuncio;

    @Column(name = "mensagem", length = 200)
    private String mensagem;

    @Column(name = "criado_em", nullable = false)
    private Instant criadoEm;

    @Column(name = "atualizado_em", nullable = false)
    private Instant atualizadoEm;

    protected PagamentoAnuncioEntity() {
    }

    public PagamentoAnuncioEntity(UUID id, UUID idUsuario, UUID idAplicacao, String hashRequisicao,
            String ambiente, long valorCentavos, long precoPushCentavos, long precoBannerCentavos,
            String idCustomerPagarme, String idCartaoPagarme, String bandeira, String ultimosQuatro,
            String idRecebedorPlataforma, JsonNode dadosAnuncio, Instant agora) {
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
        this.idCustomerPagarme = Objects.requireNonNull(idCustomerPagarme);
        this.idCartaoPagarme = Objects.requireNonNull(idCartaoPagarme);
        this.bandeira = Objects.requireNonNull(bandeira);
        this.ultimosQuatro = Objects.requireNonNull(ultimosQuatro);
        this.idRecebedorPlataforma = Objects.requireNonNull(idRecebedorPlataforma);
        this.dadosAnuncio = Objects.requireNonNull(dadosAnuncio);
        this.criadoEm = Objects.requireNonNull(agora);
        this.atualizadoEm = agora;
    }

    public void atualizarResultado(String status, String idPedidoPagarme, String statusPedidoPagarme,
            String mensagem, Instant agora) {
        this.status = Objects.requireNonNull(status);
        if (idPedidoPagarme != null && !idPedidoPagarme.isBlank()) {
            this.idPedidoPagarme = idPedidoPagarme;
        }
        this.statusPedidoPagarme = statusPedidoPagarme;
        this.mensagem = mensagem;
        this.atualizadoEm = Objects.requireNonNull(agora);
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
    public String getIdCustomerPagarme() { return idCustomerPagarme; }
    public String getIdCartaoPagarme() { return idCartaoPagarme; }
    public String getBandeira() { return bandeira; }
    public String getUltimosQuatro() { return ultimosQuatro; }
    public String getIdRecebedorPlataforma() { return idRecebedorPlataforma; }
    public String getIdPedidoPagarme() { return idPedidoPagarme; }
    public String getStatusPedidoPagarme() { return statusPedidoPagarme; }
    public JsonNode getDadosAnuncio() { return dadosAnuncio; }
    public String getMensagem() { return mensagem; }
    public Instant getCriadoEm() { return criadoEm; }
    public Instant getAtualizadoEm() { return atualizadoEm; }
}
