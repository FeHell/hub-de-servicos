package br.com.hubdeservicos.repository.app;

import br.com.hubdeservicos.entity.app.ServicoContratadoEntity;
import br.com.hubdeservicos.entity.app.SituacaoExecucaoServico;
import br.com.hubdeservicos.entity.app.TipoServicoContratado;
import java.util.Collection;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ServicoContratadoRepository extends JpaRepository<ServicoContratadoEntity, UUID> {
    boolean existsByIdPagamentoAnuncio(UUID idPagamentoAnuncio);

    boolean existsByIdPagamentoAnuncioPix(UUID idPagamentoAnuncioPix);

    List<ServicoContratadoEntity> findByIdPagamentoAnuncioOrderByTipoServicoAscSequenciaAsc(UUID idPagamentoAnuncio);

    List<ServicoContratadoEntity> findByIdPagamentoAnuncioPixOrderByTipoServicoAscSequenciaAsc(
            UUID idPagamentoAnuncioPix);

    List<ServicoContratadoEntity> findByIdOportunidadeOrderByTipoServicoAscSequenciaAsc(UUID idOportunidade);

    @Query("""
            select s.idOportunidade as idOportunidade, count(s) as quantidade
            from ServicoContratadoEntity s
            where s.idOportunidade in :ids
            group by s.idOportunidade
            """)
    List<ContagemServicos> contarPorOportunidades(@Param("ids") Collection<UUID> ids);

    @Query("""
            select s.idOportunidade as idOportunidade, s.tipoServico as tipoServico,
              s.situacaoExecucao as situacaoExecucao, count(s) as quantidade,
              coalesce(sum(s.valorCentavos), 0) as valorCentavos
            from ServicoContratadoEntity s
            where s.idOportunidade in :ids
            group by s.idOportunidade, s.tipoServico, s.situacaoExecucao
            """)
    List<ResumoServico> resumirPorOportunidades(@Param("ids") Collection<UUID> ids);

    interface ContagemServicos {
        UUID getIdOportunidade();

        long getQuantidade();
    }

    interface ResumoServico {
        UUID getIdOportunidade();

        TipoServicoContratado getTipoServico();

        SituacaoExecucaoServico getSituacaoExecucao();

        long getQuantidade();

        long getValorCentavos();
    }
}
