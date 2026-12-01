package br.com.hubdeservicos.entity.cartao;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "cartao_pagarme")
public class CartaoPagarmeEntity {
    @Id
    @Column(name = "id", nullable = false)
    private UUID id;
    @Column(name = "id_carteira", nullable = false)
    private UUID idCarteira;
    @Column(name = "id_cartao_pagarme", nullable = false, length = 80)
    private String idCartaoPagarme;
    @Column(name = "bandeira", nullable = false, length = 40)
    private String bandeira;
    @Column(name = "ultimos_quatro", nullable = false, length = 4)
    private String ultimosQuatro;
    @Column(name = "criado_em", nullable = false)
    private Instant criadoEm;

    protected CartaoPagarmeEntity() {}

    public CartaoPagarmeEntity(UUID id, UUID idCarteira, String idCartaoPagarme, String bandeira,
            String ultimosQuatro) {
        this.id = id;
        this.idCarteira = idCarteira;
        this.idCartaoPagarme = idCartaoPagarme;
        this.bandeira = bandeira;
        this.ultimosQuatro = ultimosQuatro;
        this.criadoEm = Instant.now();
    }

    public String getIdCartaoPagarme() { return idCartaoPagarme; }
    public String getBandeira() { return bandeira; }
    public String getUltimosQuatro() { return ultimosQuatro; }
    public UUID getIdCarteira() { return idCarteira; }
}
