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
import org.hibernate.annotations.SQLRestriction;

@Entity
@Table(name = "mensagem_marketing")
// Campanhas manuais não podem editar ou redisparar uma oportunidade para todos os trabalhadores.
@SQLRestriction("id_servico_contratado is null")
public class MensagemMarketingEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Column(name = "id_servico_contratado", updatable = false, unique = true)
    private UUID idServicoContratado;

    @Column(name = "titulo", nullable = false, length = 120)
    private String titulo;

    @Column(name = "conteudo", nullable = false, columnDefinition = "text")
    private String conteudo;

    @Enumerated(EnumType.STRING)
    @Column(name = "publico", nullable = false, length = 30)
    private PublicoMarketing publico;

    @Column(name = "id_autor", nullable = false, updatable = false)
    private UUID idAutor;

    @Column(name = "criado_em", nullable = false, updatable = false)
    private Instant criadoEm;

    @Column(name = "atualizado_em", nullable = false)
    private Instant atualizadoEm;

    protected MensagemMarketingEntity() {
    }

    public MensagemMarketingEntity(String titulo, String conteudo, PublicoMarketing publico, UUID idAutor,
            Instant agora) {
        this.titulo = Objects.requireNonNull(titulo, "titulo");
        this.conteudo = Objects.requireNonNull(conteudo, "conteudo");
        this.publico = Objects.requireNonNull(publico, "publico");
        this.idAutor = Objects.requireNonNull(idAutor, "idAutor");
        this.criadoEm = Objects.requireNonNull(agora, "agora");
        this.atualizadoEm = agora;
    }

    public static MensagemMarketingEntity oportunidade(UUID idServico, UUID empresa, String titulo,
            String conteudo, Instant agora) {
        var mensagem = new MensagemMarketingEntity(titulo, conteudo, PublicoMarketing.TRABALHADORES, empresa, agora);
        mensagem.idServicoContratado = Objects.requireNonNull(idServico);
        return mensagem;
    }

    public UUID getId() {
        return id;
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

    public UUID getIdAutor() {
        return idAutor;
    }

    public Instant getCriadoEm() {
        return criadoEm;
    }

    public Instant getAtualizadoEm() {
        return atualizadoEm;
    }

    public void atualizar(String titulo, String conteudo, PublicoMarketing publico, Instant agora) {
        this.titulo = Objects.requireNonNull(titulo, "titulo");
        this.conteudo = Objects.requireNonNull(conteudo, "conteudo");
        this.publico = Objects.requireNonNull(publico, "publico");
        this.atualizadoEm = Objects.requireNonNull(agora, "agora");
    }
}
