package br.com.hubdeservicos.entity.app;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.util.Objects;
import java.util.UUID;

@Entity
@Table(name = "oportunidade_vaga")
public class OportunidadeVagaEntity {
    @Id
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Column(name = "id_oportunidade", nullable = false)
    private UUID idOportunidade;

    @Column(name = "rotulo", nullable = false, length = 40)
    private String rotulo;

    @Column(name = "personalizada", nullable = false)
    private boolean personalizada;

    @Column(name = "ordem", nullable = false)
    private short ordem;

    protected OportunidadeVagaEntity() {
    }

    public OportunidadeVagaEntity(UUID id, UUID idOportunidade, String rotulo, boolean personalizada, short ordem) {
        this.id = Objects.requireNonNull(id);
        this.idOportunidade = Objects.requireNonNull(idOportunidade);
        this.rotulo = Objects.requireNonNull(rotulo);
        this.personalizada = personalizada;
        this.ordem = ordem;
    }

    public UUID getId() { return id; }
    public UUID getIdOportunidade() { return idOportunidade; }
    public String getRotulo() { return rotulo; }
    public boolean isPersonalizada() { return personalizada; }
    public short getOrdem() { return ordem; }
}
