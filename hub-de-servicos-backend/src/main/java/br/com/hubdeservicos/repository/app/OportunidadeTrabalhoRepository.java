package br.com.hubdeservicos.repository.app;

import br.com.hubdeservicos.entity.app.ModalidadeJornada;
import br.com.hubdeservicos.entity.app.OportunidadeTrabalhoEntity;
import br.com.hubdeservicos.entity.app.SituacaoExecucaoServico;
import br.com.hubdeservicos.entity.app.TipoServicoContratado;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface OportunidadeTrabalhoRepository extends JpaRepository<OportunidadeTrabalhoEntity, UUID> {
    Optional<OportunidadeTrabalhoEntity> findByIdAndIdUsuarioAndIdAplicacao(
            UUID id, UUID idUsuario, UUID idAplicacao);

    List<OportunidadeTrabalhoEntity> findByIdUsuarioAndIdAplicacaoOrderByCriadoEmDescIdAsc(
            UUID idUsuario, UUID idAplicacao);

    @Query("""
            select o from OportunidadeTrabalhoEntity o
            where (:empresa = '' or exists (
                select 1 from UsuarioEntity u
                where u.id = o.idUsuario
                  and (lower(coalesce(u.nome, '')) like concat('%', :empresa, '%') escape '!'
                    or lower(u.login) like concat('%', :empresa, '%') escape '!'
                    or lower(u.email) like concat('%', :empresa, '%') escape '!')
            ))
              and (:vaga = '' or exists (
                select 1 from OportunidadeVagaEntity v
                where v.idOportunidade = o.id
                  and lower(v.rotulo) like concat('%', :vaga, '%') escape '!'
            ))
              and (:tipoServico = '' or exists (
                select 1 from ServicoContratadoEntity s
                where s.idOportunidade = o.id and cast(s.tipoServico as string) = :tipoServico
            ))
              and (:situacaoExecucao = '' or exists (
                select 1 from ServicoContratadoEntity s
                where s.idOportunidade = o.id
                  and cast(s.situacaoExecucao as string) = :situacaoExecucao
            ))
              and (:modalidade = '' or exists (
                select 1 from OportunidadeJornadaEntity j
                where j.idOportunidade = o.id and cast(j.modalidade as string) = :modalidade
            ))
              and o.criadoEm >= :criadoDe and o.criadoEm <= :criadoAteFim
            """)
    Page<OportunidadeTrabalhoEntity> pesquisar(@Param("empresa") String empresa, @Param("vaga") String vaga,
            @Param("tipoServico") String tipoServico,
            @Param("situacaoExecucao") String situacaoExecucao,
            @Param("modalidade") String modalidade,
            @Param("criadoDe") Instant criadoDe, @Param("criadoAteFim") Instant criadoAteFim,
            Pageable pagina);
}
