package br.com.hubdeservicos.repository.marketing;

import br.com.hubdeservicos.entity.marketing.DisparoPushEntity;
import br.com.hubdeservicos.entity.marketing.StatusDisparoPush;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface DisparoPushRepository extends JpaRepository<DisparoPushEntity, UUID> {

    boolean existsByIdMensagemAndStatus(UUID idMensagem, StatusDisparoPush status);

    Page<DisparoPushEntity> findByIdMensagemOrderBySolicitadoEmDesc(UUID idMensagem, Pageable pagina);

    java.util.Optional<DisparoPushEntity> findFirstByIdMensagemOrderBySolicitadoEmDesc(UUID idMensagem);
}
