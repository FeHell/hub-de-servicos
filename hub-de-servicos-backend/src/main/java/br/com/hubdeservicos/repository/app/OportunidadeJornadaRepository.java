package br.com.hubdeservicos.repository.app;

import br.com.hubdeservicos.entity.app.OportunidadeJornadaEntity;
import java.util.Collection;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface OportunidadeJornadaRepository extends JpaRepository<OportunidadeJornadaEntity, UUID> {
    List<OportunidadeJornadaEntity> findByIdOportunidadeOrderByDataInicioAscHoraInicioAscIdAsc(UUID idOportunidade);

    @Query("""
            select j from OportunidadeJornadaEntity j
            where j.idOportunidade in :ids
            order by j.idOportunidade, j.dataInicio, j.horaInicio, j.modalidade, j.id
            """)
    List<OportunidadeJornadaEntity> findByIdOportunidadeInOrdenadas(@Param("ids") Collection<UUID> ids);
}
