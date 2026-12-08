package br.com.hubdeservicos.repository.marketing;

import br.com.hubdeservicos.entity.marketing.EntregaPushEntity;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface EntregaPushRepository extends JpaRepository<EntregaPushEntity, UUID> {
}
