package br.com.hubdeservicos.entity.app;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.Objects;
import java.util.UUID;

@Entity
@Table(name = "oportunidade_jornada")
public class OportunidadeJornadaEntity {
    @Id
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Column(name = "id_oportunidade", nullable = false)
    private UUID idOportunidade;

    @Enumerated(EnumType.STRING)
    @Column(name = "modalidade", nullable = false, length = 20)
    private ModalidadeJornada modalidade;

    @Column(name = "data_inicio", nullable = false)
    private LocalDate dataInicio;

    @Column(name = "data_fim")
    private LocalDate dataFim;

    @Column(name = "hora_inicio", nullable = false)
    private LocalTime horaInicio;

    @Column(name = "hora_fim")
    private LocalTime horaFim;

    @JdbcTypeCode(SqlTypes.CHAR)
    @Column(name = "chave_jornada", nullable = false, length = 64)
    private String chaveJornada;

    @Column(name = "criado_em", nullable = false)
    private Instant criadoEm;

    protected OportunidadeJornadaEntity() {
    }

    public OportunidadeJornadaEntity(UUID id, UUID idOportunidade, ModalidadeJornada modalidade,
            LocalDate dataInicio, LocalDate dataFim, LocalTime horaInicio, LocalTime horaFim,
            String chaveJornada, Instant criadoEm) {
        this.id = Objects.requireNonNull(id);
        this.idOportunidade = Objects.requireNonNull(idOportunidade);
        this.modalidade = Objects.requireNonNull(modalidade);
        this.dataInicio = Objects.requireNonNull(dataInicio);
        this.dataFim = dataFim;
        this.horaInicio = Objects.requireNonNull(horaInicio);
        this.horaFim = horaFim;
        this.chaveJornada = Objects.requireNonNull(chaveJornada);
        this.criadoEm = Objects.requireNonNull(criadoEm);
    }

    public UUID getId() { return id; }
    public UUID getIdOportunidade() { return idOportunidade; }
    public ModalidadeJornada getModalidade() { return modalidade; }
    public LocalDate getDataInicio() { return dataInicio; }
    public LocalDate getDataFim() { return dataFim; }
    public LocalTime getHoraInicio() { return horaInicio; }
    public LocalTime getHoraFim() { return horaFim; }
    public String getChaveJornada() { return chaveJornada; }
    public Instant getCriadoEm() { return criadoEm; }
}
