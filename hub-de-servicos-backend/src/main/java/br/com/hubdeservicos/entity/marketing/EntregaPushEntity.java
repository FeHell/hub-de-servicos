package br.com.hubdeservicos.entity.marketing;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

@Entity
@Table(name = "entrega_push")
public class EntregaPushEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Column(name = "id_notificacao", nullable = false, updatable = false)
    private UUID idNotificacao;

    @Column(name = "id_instalacao", nullable = false, updatable = false)
    private UUID idInstalacao;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 30)
    private StatusEntregaPush status;

    @Column(name = "provedor_mensagem_id", length = 255)
    private String provedorMensagemId;

    @Column(name = "erro_codigo", length = 120)
    private String erroCodigo;

    @Column(name = "criado_em", nullable = false, updatable = false)
    private Instant criadoEm;

    @Column(name = "atualizado_em", nullable = false)
    private Instant atualizadoEm;

    protected EntregaPushEntity() {
    }

    public EntregaPushEntity(UUID idNotificacao, UUID idInstalacao, Instant agora) {
        this.idNotificacao = Objects.requireNonNull(idNotificacao, "idNotificacao");
        this.idInstalacao = Objects.requireNonNull(idInstalacao, "idInstalacao");
        this.criadoEm = Objects.requireNonNull(agora, "agora");
        this.atualizadoEm = agora;
        this.status = StatusEntregaPush.PENDENTE;
    }

    public UUID getId() {
        return id;
    }

    public UUID getIdNotificacao() {
        return idNotificacao;
    }

    public UUID getIdInstalacao() {
        return idInstalacao;
    }

    public StatusEntregaPush getStatus() {
        return status;
    }

    public String getProvedorMensagemId() {
        return provedorMensagemId;
    }

    public String getErroCodigo() {
        return erroCodigo;
    }

    public Instant getCriadoEm() {
        return criadoEm;
    }

    public Instant getAtualizadoEm() {
        return atualizadoEm;
    }

    public void registrarAceite(String provedorMensagemId, Instant agora) {
        this.status = StatusEntregaPush.ACEITO;
        this.provedorMensagemId = provedorMensagemId;
        this.erroCodigo = null;
        this.atualizadoEm = Objects.requireNonNull(agora, "agora");
    }

    public void registrarFalha(String erroCodigo, Instant agora) {
        this.status = StatusEntregaPush.FALHOU;
        this.provedorMensagemId = null;
        this.erroCodigo = Objects.requireNonNull(erroCodigo, "erroCodigo");
        this.atualizadoEm = Objects.requireNonNull(agora, "agora");
    }
}
