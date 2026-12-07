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
@Table(name = "disparo_push")
public class DisparoPushEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Column(name = "id_mensagem", nullable = false, updatable = false)
    private UUID idMensagem;

    @Column(name = "id_solicitante", nullable = false, updatable = false)
    private UUID idSolicitante;

    @Column(name = "titulo", nullable = false, length = 120, updatable = false)
    private String titulo;

    @Column(name = "conteudo", nullable = false, columnDefinition = "text", updatable = false)
    private String conteudo;

    @Enumerated(EnumType.STRING)
    @Column(name = "publico", nullable = false, length = 30, updatable = false)
    private PublicoMarketing publico;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 30)
    private StatusDisparoPush status;

    @Column(name = "solicitado_em", nullable = false, updatable = false)
    private Instant solicitadoEm;

    @Column(name = "concluido_em")
    private Instant concluidoEm;

    @Column(name = "total_destinatarios", nullable = false)
    private int totalDestinatarios;

    @Column(name = "total_aceitos", nullable = false)
    private int totalAceitos;

    @Column(name = "total_falhas", nullable = false)
    private int totalFalhas;

    @Column(name = "erro_resumo", columnDefinition = "text")
    private String erroResumo;

    protected DisparoPushEntity() {
    }

    public DisparoPushEntity(UUID idMensagem, UUID idSolicitante, String titulo, String conteudo,
            PublicoMarketing publico, Instant agora) {
        this.idMensagem = Objects.requireNonNull(idMensagem, "idMensagem");
        this.idSolicitante = Objects.requireNonNull(idSolicitante, "idSolicitante");
        this.titulo = Objects.requireNonNull(titulo, "titulo");
        this.conteudo = Objects.requireNonNull(conteudo, "conteudo");
        this.publico = Objects.requireNonNull(publico, "publico");
        this.status = StatusDisparoPush.PROCESSANDO;
        this.solicitadoEm = Objects.requireNonNull(agora, "agora");
    }

    public UUID getId() {
        return id;
    }

    public UUID getIdMensagem() {
        return idMensagem;
    }

    public UUID getIdSolicitante() {
        return idSolicitante;
    }

    public String getTitulo() {
        return titulo;
    }

    public String getConteudo() {
        return conteudo;
    }

    public PublicoMarketing getPublico() {
        return publico;
    }

    public StatusDisparoPush getStatus() {
        return status;
    }

    public Instant getSolicitadoEm() {
        return solicitadoEm;
    }

    public Instant getConcluidoEm() {
        return concluidoEm;
    }

    public int getTotalDestinatarios() {
        return totalDestinatarios;
    }

    public int getTotalAceitos() {
        return totalAceitos;
    }

    public int getTotalFalhas() {
        return totalFalhas;
    }

    public String getErroResumo() {
        return erroResumo;
    }

    public void concluir(StatusDisparoPush status, int totalDestinatarios, int totalAceitos, int totalFalhas,
            String erroResumo, Instant agora) {
        this.status = Objects.requireNonNull(status, "status");
        this.totalDestinatarios = totalDestinatarios;
        this.totalAceitos = totalAceitos;
        this.totalFalhas = totalFalhas;
        this.erroResumo = erroResumo;
        this.concluidoEm = Objects.requireNonNull(agora, "agora");
    }
}
