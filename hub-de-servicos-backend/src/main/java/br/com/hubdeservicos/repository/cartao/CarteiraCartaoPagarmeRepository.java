package br.com.hubdeservicos.repository.cartao;

import br.com.hubdeservicos.entity.cartao.CarteiraCartaoPagarmeEntity;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CarteiraCartaoPagarmeRepository extends JpaRepository<CarteiraCartaoPagarmeEntity, UUID> {
    Optional<CarteiraCartaoPagarmeEntity> findByIdUsuarioAndIdAplicacaoAndAmbiente(UUID usuario, UUID aplicacao, String ambiente);
}
