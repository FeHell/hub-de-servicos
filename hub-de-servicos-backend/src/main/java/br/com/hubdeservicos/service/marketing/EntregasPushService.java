package br.com.hubdeservicos.service.marketing;

import br.com.hubdeservicos.entity.marketing.StatusEntregaPush;
import br.com.hubdeservicos.entity.marketing.EntregaPushEntity;
import br.com.hubdeservicos.repository.marketing.EntregaPushRepository;
import java.time.Clock;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class EntregasPushService {

    private final EntregaPushRepository entregas;

    private final Clock relogio;

    public EntregasPushService(EntregaPushRepository entregas, Clock relogio) {
        this.entregas = entregas;
        this.relogio = relogio;
    }

    @Transactional
    public void registrarAceite(UUID idEntrega, String provedorMensagemId) {
        var entrega = entregas.findById(idEntrega).orElse(null);
        if (aguardaResultado(entrega)) {
            var agora = relogio.instant();
            entrega.registrarAceite(provedorMensagemId, agora);
        }
    }

    @Transactional
    public void registrarFalha(UUID idEntrega, String erroCodigo) {
        var entrega = entregas.findById(idEntrega).orElse(null);
        if (aguardaResultado(entrega)) {
            var agora = relogio.instant();
            entrega.registrarFalha(erroCodigo, agora);
        }
    }

    @Transactional
    public void marcarPendentesComoFalha(List<UUID> idsEntregas, String erroCodigo) {
        var agora = relogio.instant();
        for (UUID idEntrega : idsEntregas) {
            var entrega = entregas.findById(idEntrega).orElse(null);
            if (aguardaResultado(entrega)) {
                entrega.registrarFalha(erroCodigo, agora);
            }
        }
    }

    private static boolean aguardaResultado(EntregaPushEntity entrega) {
        return entrega != null && (entrega.getStatus() == StatusEntregaPush.PENDENTE
                || entrega.getStatus() == StatusEntregaPush.ENVIANDO);
    }
}
