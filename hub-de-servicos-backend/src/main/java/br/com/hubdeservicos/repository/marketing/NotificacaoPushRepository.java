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

    @Query(value = """
            select n from NotificacaoPushEntity n
            where n.idUsuario = :idUsuario
              and n.idAplicacao = :idAplicacao
              and exists (
                    select 1 from EntregaPushEntity e
                    where e.idNotificacao = n.id
                      and e.status = br.com.hubdeservicos.entity.marketing.StatusEntregaPush.ACEITO
              )
            """, countQuery = """
            select count(n) from NotificacaoPushEntity n
            where n.idUsuario = :idUsuario
              and n.idAplicacao = :idAplicacao
              and exists (
                    select 1 from EntregaPushEntity e
                    where e.idNotificacao = n.id
                      and e.status = br.com.hubdeservicos.entity.marketing.StatusEntregaPush.ACEITO
              )
            """)
    Page<NotificacaoPushEntity> listarCaixaDeEntrada(@Param("idUsuario") UUID idUsuario,
            @Param("idAplicacao") UUID idAplicacao, Pageable pagina);

    @Query("""
            select n from NotificacaoPushEntity n
            where n.id = :id
              and n.idUsuario = :idUsuario
              and n.idAplicacao = :idAplicacao
              and exists (
                    select 1 from EntregaPushEntity e
                    where e.idNotificacao = n.id
                      and e.status = br.com.hubdeservicos.entity.marketing.StatusEntregaPush.ACEITO
              )
            """)
    Optional<NotificacaoPushEntity> buscarVisivel(@Param("id") UUID id, @Param("idUsuario") UUID idUsuario,
            @Param("idAplicacao") UUID idAplicacao);
}
