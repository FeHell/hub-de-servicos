package br.com.hubdeservicos.repository.app;

import br.com.hubdeservicos.entity.app.PagamentoAnuncioEntity;
import java.util.Optional;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PagamentoAnuncioRepository extends JpaRepository<PagamentoAnuncioEntity, UUID> {
    Optional<PagamentoAnuncioEntity> findByIdUsuarioAndIdAplicacaoAndIdempotencia(
            UUID idUsuario, UUID idAplicacao, UUID idempotencia);

    Optional<PagamentoAnuncioEntity> findByIdAndIdUsuarioAndIdAplicacao(
            UUID id, UUID idUsuario, UUID idAplicacao);

    Optional<PagamentoAnuncioEntity> findFirstByIdUsuarioAndIdAplicacaoAndStatusInOrderByCriadoEmDesc(
            UUID idUsuario, UUID idAplicacao, List<String> status);
}
