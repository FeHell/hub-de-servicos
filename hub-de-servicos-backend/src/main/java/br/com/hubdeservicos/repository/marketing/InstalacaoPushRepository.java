package br.com.hubdeservicos.repository.marketing;

import br.com.hubdeservicos.entity.marketing.InstalacaoPushEntity;
import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;

public interface InstalacaoPushRepository extends JpaRepository<InstalacaoPushEntity, UUID> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select i from InstalacaoPushEntity i where i.tokenFcm = :token")
    Optional<InstalacaoPushEntity> buscarTokenParaAtualizar(@Param("token") String token);

    Optional<InstalacaoPushEntity> findByTokenFcmAndIdUsuarioAndIdAplicacao(String tokenFcm, UUID idUsuario,
            UUID idAplicacao);

    List<InstalacaoPushEntity> findByTokenFcmIn(List<String> tokens);

    @Modifying
    @Transactional
    @Query("update InstalacaoPushEntity i set i.ativo = false, i.atualizadoEm = :agora where i.tokenFcm in :tokens")
    int desativarTokens(@Param("tokens") List<String> tokens, @Param("agora") java.time.Instant agora);

    @Query(value = """
            select i.id as id, i.id_usuario as idUsuario, i.id_aplicacao as idAplicacao,
                   i.token_fcm as tokenFcm
            from instalacao_push i
            join usuario u on u.id = i.id_usuario
            join usuario_aplicacao ua on ua.id_usuario = i.id_usuario and ua.id_aplicacao = i.id_aplicacao
            join aplicacao a on a.id = i.id_aplicacao
            where i.ativo = true
              and u.status = 'ATIVO'
              and ua.ativo = true
              and a.status = 'ATIVO'
              and a.slug = :slugAplicacao
              and (:codigoPapel is null or exists (
                    select 1
                    from usuario_permissao_plataforma up
                    join permissao p on p.id = up.id_permissao
                    where up.id_usuario = i.id_usuario
                      and p.codigo = :codigoPapel
                      and p.status = 'ATIVO'
              ))
            order by i.token_fcm, i.id
            """, nativeQuery = true)
    List<InstalacaoElegivelProjecao> listarInstalacoesElegiveis(@Param("slugAplicacao") String slugAplicacao,
            @Param("codigoPapel") String codigoPapel);

    interface InstalacaoElegivelProjecao {

        UUID getId();

        UUID getIdUsuario();

        UUID getIdAplicacao();

        String getTokenFcm();
    }
}
