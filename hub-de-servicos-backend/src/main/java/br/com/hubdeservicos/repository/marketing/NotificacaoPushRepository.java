package br.com.hubdeservicos.repository.marketing;

import br.com.hubdeservicos.entity.marketing.NotificacaoPushEntity;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface NotificacaoPushRepository extends JpaRepository<NotificacaoPushEntity, UUID> {

    // Avisos de banner têm histórico próprio. Apenas um push aceito pelo FCM entra na gaveta.
    String VISIVEL = """
            from NotificacaoPushEntity n
            where n.idUsuario = :idUsuario and n.idAplicacao = :idAplicacao
              and (
                (n.idDisparo is not null and exists (
                    select 1 from EntregaPushEntity e
                    where e.idNotificacao = n.id
                      and e.status = br.com.hubdeservicos.entity.marketing.StatusEntregaPush.ACEITO
                ))
                or (n.idOportunidadeBanner is not null and exists (
                    select 1 from ServicoContratadoEntity s
                    left join PagamentoAnuncioEntity c on c.id = s.idPagamentoAnuncio
                    left join PagamentoAnuncioPixEntity p on p.id = s.idPagamentoAnuncioPix
                    where s.idOportunidade = n.idOportunidadeBanner
                      and s.tipoServico = br.com.hubdeservicos.entity.app.TipoServicoContratado.BANNER
                      and coalesce(c.ambiente,p.ambiente) = :ambiente
                ))
              )
            """;

    @Query(value = "select n " + VISIVEL, countQuery = "select count(n) " + VISIVEL)
    Page<NotificacaoPushEntity> listarCaixaDeEntrada(@Param("idUsuario") UUID idUsuario,
            @Param("idAplicacao") UUID idAplicacao, @Param("ambiente") String ambiente, Pageable pagina);

    @Query("select n " + VISIVEL + " and n.id = :id")
    Optional<NotificacaoPushEntity> buscarVisivel(@Param("id") UUID id, @Param("idUsuario") UUID idUsuario,
            @Param("idAplicacao") UUID idAplicacao, @Param("ambiente") String ambiente);
}
