package br.com.hubdeservicos.repository.app;

import br.com.hubdeservicos.entity.app.OportunidadeVagaEntity;
import java.util.Collection;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface OportunidadeVagaRepository extends JpaRepository<OportunidadeVagaEntity, UUID> {
    List<OportunidadeVagaEntity> findByIdOportunidadeOrderByOrdemAsc(UUID idOportunidade);

    @Query("""
            select v from OportunidadeVagaEntity v
            where v.idOportunidade in :ids
            order by v.idOportunidade, v.ordem
            """)
    List<OportunidadeVagaEntity> findByIdOportunidadeInOrdenadas(@Param("ids") Collection<UUID> ids);
}
