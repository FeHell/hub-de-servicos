package br.com.hubdeservicos.entity.marketing;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

@Entity
@Table(name = "notificacao_push")
public class NotificacaoPushEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Column(name = "id_disparo", updatable = false)
    private UUID idDisparo;

    @Column(name = "id_oportunidade_banner", updatable = false)
    private UUID idOportunidadeBanner;

    @Column(name = "visualizada_em", updatable = false)
    private Instant visualizadaEm;

    @Column(name = "conteudo_banner", columnDefinition = "text", updatable = false)
    private String conteudoBanner;

    @Column(name = "id_usuario", nullable = false, updatable = false)
    private UUID idUsuario;

    @Column(name = "id_aplicacao", nullable = false, updatable = false)
    private UUID idAplicacao;

    @Column(name = "criada_em", nullable = false, updatable = false)
    private Instant criadaEm;

    @Column(name = "lida_em")
    private Instant lidaEm;

    protected NotificacaoPushEntity() {
    }

    public NotificacaoPushEntity(UUID idDisparo, UUID idUsuario, UUID idAplicacao, Instant agora) {
        this.idDisparo = Objects.requireNonNull(idDisparo, "idDisparo");
        this.idUsuario = Objects.requireNonNull(idUsuario, "idUsuario");
        this.idAplicacao = Objects.requireNonNull(idAplicacao, "idAplicacao");
        this.criadaEm = Objects.requireNonNull(agora, "agora");
    }

    public UUID getId() {
        return id;
    }

    public UUID getIdDisparo() {
        return idDisparo;
    }

    public UUID getIdOportunidadeBanner() { return idOportunidadeBanner; }
    public Instant getVisualizadaEm() { return visualizadaEm; }
    public String getConteudoBanner() { return conteudoBanner; }

    public UUID getIdUsuario() {
        return idUsuario;
    }

    public UUID getIdAplicacao() {
        return idAplicacao;
    }

    public Instant getCriadaEm() {
        return criadaEm;
    }

    public Instant getLidaEm() {
        return lidaEm;
    }

    public void marcarLida(Instant agora) {
        if (this.lidaEm == null) {
            this.lidaEm = Objects.requireNonNull(agora, "agora");
        }
    }
}
