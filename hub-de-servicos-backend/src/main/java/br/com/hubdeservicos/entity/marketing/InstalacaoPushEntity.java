package br.com.hubdeservicos.entity.marketing;

import com.fasterxml.jackson.annotation.JsonIgnore;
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
@Table(name = "instalacao_push")
public class InstalacaoPushEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Column(name = "id_usuario", nullable = false, updatable = false)
    private UUID idUsuario;

    @Column(name = "id_aplicacao", nullable = false, updatable = false)
    private UUID idAplicacao;

    @JsonIgnore
    @Column(name = "token_fcm", nullable = false, unique = true, length = 2048)
    private String tokenFcm;

    @Column(name = "plataforma", nullable = false, length = 20)
    private String plataforma;

    @Column(name = "ativo", nullable = false)
    private boolean ativo;

    @Column(name = "criado_em", nullable = false)
    private Instant criadoEm;

    @Column(name = "atualizado_em", nullable = false)
    private Instant atualizadoEm;

    protected InstalacaoPushEntity() {
    }

    public InstalacaoPushEntity(UUID idUsuario, UUID idAplicacao, String tokenFcm, String plataforma, Instant agora) {
        this.idUsuario = Objects.requireNonNull(idUsuario, "idUsuario");
        this.idAplicacao = Objects.requireNonNull(idAplicacao, "idAplicacao");
        this.tokenFcm = Objects.requireNonNull(tokenFcm, "tokenFcm");
        this.plataforma = Objects.requireNonNull(plataforma, "plataforma");
        this.ativo = true;
        this.criadoEm = Objects.requireNonNull(agora, "agora");
        this.atualizadoEm = agora;
    }

    public UUID getId() {
        return id;
    }

    public UUID getIdUsuario() {
        return idUsuario;
    }

    public UUID getIdAplicacao() {
        return idAplicacao;
    }

    @JsonIgnore
    public String getTokenFcm() {
        return tokenFcm;
    }

    public boolean isAtivo() {
        return ativo;
    }

    public void registrar(UUID idUsuario, UUID idAplicacao, String plataforma, Instant agora) {
        this.idUsuario = Objects.requireNonNull(idUsuario);
        this.idAplicacao = Objects.requireNonNull(idAplicacao);
        this.plataforma = Objects.requireNonNull(plataforma);
        this.ativo = true;
        this.atualizadoEm = Objects.requireNonNull(agora);
    }

    public void desativar(Instant agora) {
        this.ativo = false;
        this.atualizadoEm = Objects.requireNonNull(agora);
    }
}
