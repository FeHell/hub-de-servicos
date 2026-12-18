package br.com.hubdeservicos.entity.app;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;
import org.hibernate.annotations.DynamicUpdate;

@Entity
@DynamicUpdate
@Table(name = "servico_contratado")
public class ServicoContratadoEntity {
    @Id
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Column(name = "id_oportunidade", nullable = false)
    private UUID idOportunidade;

    @Column(name = "id_usuario", nullable = false)
    private UUID idUsuario;

    @Enumerated(EnumType.STRING)
    @Column(name = "tipo_servico", nullable = false, length = 20)
    private TipoServicoContratado tipoServico;

    @Column(name = "sequencia", nullable = false)
    private short sequencia;

    @Column(name = "id_pagamento_anuncio")
    private UUID idPagamentoAnuncio;

    @Column(name = "id_pagamento_anuncio_pix")
    private UUID idPagamentoAnuncioPix;

    @Column(name = "valor_centavos", nullable = false)
    private long valorCentavos;

    @Enumerated(EnumType.STRING)
    @Column(name = "situacao_pagamento", nullable = false, length = 24)
    private SituacaoPagamentoServico situacaoPagamento;

    @Enumerated(EnumType.STRING)
    @Column(name = "situacao_execucao", nullable = false, length = 20)
    private SituacaoExecucaoServico situacaoExecucao;

    @Column(name = "inicio_em", nullable = false)
    private Instant inicioEm;

    @Column(name = "fim_em")
    private Instant fimEm;

    @Column(name = "criado_em", nullable = false)
    private Instant criadoEm;

    @Column(name = "atualizado_em", nullable = false)
    private Instant atualizadoEm;

    @Column(name = "motivo_execucao", length = 120, insertable = false, updatable = false)
    private String motivoExecucao;

    public String getMotivoExecucao() { return motivoExecucao; }

    protected ServicoContratadoEntity() {
    }

    public ServicoContratadoEntity(UUID id, UUID idOportunidade, UUID idUsuario,
            TipoServicoContratado tipoServico, short sequencia, UUID idPagamentoAnuncio,
            UUID idPagamentoAnuncioPix, long valorCentavos, Instant inicioEm, Instant fimEm, Instant agora) {
        this(id, idOportunidade, idUsuario, tipoServico, sequencia, idPagamentoAnuncio,
                idPagamentoAnuncioPix, valorCentavos, SituacaoPagamentoServico.PAGO, inicioEm, fimEm, agora);
    }

    public ServicoContratadoEntity(UUID id, UUID idOportunidade, UUID idUsuario,
            TipoServicoContratado tipoServico, short sequencia, UUID idPagamentoAnuncio,
            UUID idPagamentoAnuncioPix, long valorCentavos, SituacaoPagamentoServico situacaoPagamento,
            Instant inicioEm, Instant fimEm, Instant agora) {
        this.id = Objects.requireNonNull(id);
        this.idOportunidade = Objects.requireNonNull(idOportunidade);
        this.idUsuario = Objects.requireNonNull(idUsuario);
        this.tipoServico = Objects.requireNonNull(tipoServico);
        this.sequencia = sequencia;
        this.idPagamentoAnuncio = idPagamentoAnuncio;
        this.idPagamentoAnuncioPix = idPagamentoAnuncioPix;
        this.valorCentavos = valorCentavos;
        this.situacaoPagamento = Objects.requireNonNull(situacaoPagamento);
        this.situacaoExecucao = SituacaoExecucaoServico.PENDENTE;
        this.inicioEm = Objects.requireNonNull(inicioEm);
        this.fimEm = fimEm;
        this.criadoEm = Objects.requireNonNull(agora);
        this.atualizadoEm = agora;
    }

    /** Atualiza a situação do pagamento de forma idempotente. */
    public void atualizarSituacaoPagamento(SituacaoPagamentoServico novaSituacao, Instant agora) {
        Objects.requireNonNull(novaSituacao);
        Objects.requireNonNull(agora);
        if (this.situacaoPagamento == novaSituacao) return;
        this.situacaoPagamento = novaSituacao;
        this.atualizadoEm = agora;
    }

    public UUID getId() { return id; }
    public UUID getIdOportunidade() { return idOportunidade; }
    public UUID getIdUsuario() { return idUsuario; }
    public TipoServicoContratado getTipoServico() { return tipoServico; }
    public short getSequencia() { return sequencia; }
    public UUID getIdPagamentoAnuncio() { return idPagamentoAnuncio; }
    public UUID getIdPagamentoAnuncioPix() { return idPagamentoAnuncioPix; }
    public long getValorCentavos() { return valorCentavos; }
    public SituacaoPagamentoServico getSituacaoPagamento() { return situacaoPagamento; }
    public SituacaoExecucaoServico getSituacaoExecucao() { return situacaoExecucao; }
    public Instant getInicioEm() { return inicioEm; }
    public Instant getFimEm() { return fimEm; }
    public Instant getCriadoEm() { return criadoEm; }
    public Instant getAtualizadoEm() { return atualizadoEm; }
}
