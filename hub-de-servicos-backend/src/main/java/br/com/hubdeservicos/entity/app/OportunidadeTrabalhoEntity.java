package br.com.hubdeservicos.entity.app;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

@Entity
@Table(name = "oportunidade_trabalho")
public class OportunidadeTrabalhoEntity {
    @Id
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Column(name = "id_usuario", nullable = false)
    private UUID idUsuario;

    @Column(name = "id_aplicacao", nullable = false)
    private UUID idAplicacao;

    @Column(name = "codigo_municipio_ibge", updatable = false)
    private Integer codigoMunicipioIbge;

    @Column(name = "localizacao_latitude", precision = 9, scale = 6)
    private BigDecimal localizacaoLatitude;

    @Column(name = "localizacao_longitude", precision = 9, scale = 6)
    private BigDecimal localizacaoLongitude;

    @Column(name = "localizacao_rotulo", length = 200)
    private String localizacaoRotulo;

    @Column(name = "criado_em", nullable = false)
    private Instant criadoEm;

    @Column(name = "atualizado_em", nullable = false)
    private Instant atualizadoEm;

    protected OportunidadeTrabalhoEntity() {
    }

    public OportunidadeTrabalhoEntity(UUID id, UUID idUsuario, UUID idAplicacao,
            Integer codigoMunicipioIbge, BigDecimal localizacaoLatitude, BigDecimal localizacaoLongitude, String localizacaoRotulo,
            Instant agora) {
        this.id = Objects.requireNonNull(id);
        this.idUsuario = Objects.requireNonNull(idUsuario);
        this.idAplicacao = Objects.requireNonNull(idAplicacao);
        this.codigoMunicipioIbge = codigoMunicipioIbge;
        this.localizacaoLatitude = localizacaoLatitude;
        this.localizacaoLongitude = localizacaoLongitude;
        this.localizacaoRotulo = localizacaoRotulo;
        this.criadoEm = Objects.requireNonNull(agora);
        this.atualizadoEm = agora;
    }

    public UUID getId() { return id; }
    public UUID getIdUsuario() { return idUsuario; }
    public UUID getIdAplicacao() { return idAplicacao; }
    public Integer getCodigoMunicipioIbge() { return codigoMunicipioIbge; }
    public BigDecimal getLocalizacaoLatitude() { return localizacaoLatitude; }
    public BigDecimal getLocalizacaoLongitude() { return localizacaoLongitude; }
    public String getLocalizacaoRotulo() { return localizacaoRotulo; }
    public Instant getCriadoEm() { return criadoEm; }
    public Instant getAtualizadoEm() { return atualizadoEm; }
}
