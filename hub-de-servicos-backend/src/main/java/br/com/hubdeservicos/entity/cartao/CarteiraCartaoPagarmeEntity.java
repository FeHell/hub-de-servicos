package br.com.hubdeservicos.entity.cartao;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "carteira_cartao_pagarme")
public class CarteiraCartaoPagarmeEntity {
    @Id
    @Column(name = "id", nullable = false)
    private UUID id;
    @Column(name = "id_usuario", nullable = false)
    private UUID idUsuario;
    @Column(name = "id_aplicacao", nullable = false)
    private UUID idAplicacao;
    @Column(name = "ambiente", nullable = false, length = 8)
    private String ambiente;
    @Column(name = "id_customer_pagarme", nullable = false, length = 80)
    private String idCustomerPagarme;
    @Column(name = "criado_em", nullable = false)
    private Instant criadoEm;

    protected CarteiraCartaoPagarmeEntity() {}

    public CarteiraCartaoPagarmeEntity(UUID id, UUID idUsuario, UUID idAplicacao, String ambiente, String idCustomerPagarme) {
        this.id = id;
        this.idUsuario = idUsuario;
        this.idAplicacao = idAplicacao;
        this.ambiente = ambiente;
        this.idCustomerPagarme = idCustomerPagarme;
        this.criadoEm = Instant.now();
    }

    public UUID getId() { return id; }
    public String getIdCustomerPagarme() { return idCustomerPagarme; }
}
