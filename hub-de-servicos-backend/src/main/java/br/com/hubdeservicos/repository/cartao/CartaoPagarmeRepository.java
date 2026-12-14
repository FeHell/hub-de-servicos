package br.com.hubdeservicos.repository.cartao;

import br.com.hubdeservicos.entity.cartao.CartaoPagarmeEntity;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CartaoPagarmeRepository extends JpaRepository<CartaoPagarmeEntity, UUID> {
    List<CartaoPagarmeEntity> findByIdCarteiraOrderByCriadoEm(UUID carteira);
    boolean existsByIdCarteiraAndIdCartaoPagarme(UUID carteira, String cartao);
    java.util.Optional<CartaoPagarmeEntity> findByIdCarteiraAndIdCartaoPagarme(UUID carteira, String cartao);
    long deleteByIdCarteiraAndIdCartaoPagarme(UUID carteira, String cartao);
}
