package br.com.hubdeservicos.repository.app;

import br.com.hubdeservicos.entity.app.PagamentoAnuncioPixEntity;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PagamentoAnuncioPixRepository extends JpaRepository<PagamentoAnuncioPixEntity, UUID> {
    Optional<PagamentoAnuncioPixEntity> findByIdUsuarioAndIdAplicacaoAndIdempotencia(
            UUID idUsuario, UUID idAplicacao, UUID idempotencia);

    Optional<PagamentoAnuncioPixEntity> findByIdAndIdUsuarioAndIdAplicacao(
            UUID id, UUID idUsuario, UUID idAplicacao);

    Optional<PagamentoAnuncioPixEntity> findFirstByIdUsuarioAndIdAplicacaoAndAmbienteAndStatusInOrderByCriadoEmDesc(
            UUID idUsuario, UUID idAplicacao, String ambiente, List<String> status);

    Optional<PagamentoAnuncioPixEntity> findFirstByIdPedidoPagarme(String idPedidoPagarme);

    Optional<PagamentoAnuncioPixEntity> findFirstByIdCobrancaPagarme(String idCobrancaPagarme);
}
