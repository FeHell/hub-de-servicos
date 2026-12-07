package br.com.hubdeservicos.repository.marketing;

import br.com.hubdeservicos.entity.marketing.MensagemMarketingEntity;
import br.com.hubdeservicos.entity.marketing.PublicoMarketing;
import jakarta.persistence.LockModeType;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface MensagemMarketingRepository extends JpaRepository<MensagemMarketingEntity, UUID> {

    @Query("""
            select m from MensagemMarketingEntity m
            where (lower(m.titulo) like concat('%', :termo, '%') escape '!'
                or lower(m.conteudo) like concat('%', :termo, '%') escape '!')
              and (:publico is null or m.publico = :publico)
            """)
    Page<MensagemMarketingEntity> pesquisar(@Param("termo") String termo,
            @Param("publico") PublicoMarketing publico, Pageable pagina);

    @Query("select m from MensagemMarketingEntity m where m.id = :id")
    Optional<MensagemMarketingEntity> buscarParaEdicao(@Param("id") UUID id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select m from MensagemMarketingEntity m where m.id = :id")
    Optional<MensagemMarketingEntity> buscarParaDisparo(@Param("id") UUID id);
}
