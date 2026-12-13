package br.com.hubdeservicos.repository.configuracao;

import br.com.hubdeservicos.entity.configuracao.ContaRecebimentoPlataformaEntity;
import br.com.hubdeservicos.service.configuracao.AmbienteServicosService.Ambiente;
import jakarta.persistence.LockModeType;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

public interface ContaRecebimentoPlataformaRepository
        extends JpaRepository<ContaRecebimentoPlataformaEntity, Ambiente> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select c from ContaRecebimentoPlataformaEntity c where c.ambiente = :ambiente")
    Optional<ContaRecebimentoPlataformaEntity> findForUpdate(Ambiente ambiente);
}
