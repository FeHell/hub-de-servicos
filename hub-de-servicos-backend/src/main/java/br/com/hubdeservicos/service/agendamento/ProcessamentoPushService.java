package br.com.hubdeservicos.service.agendamento;

import br.com.hubdeservicos.entity.app.TipoServicoContratado;
import br.com.hubdeservicos.service.agendamento.FilaServicosContratados.Reserva;
import br.com.hubdeservicos.service.marketing.EnvioPushFirebaseService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

@Service
public class ProcessamentoPushService implements ProcessadorServicoContratado {
    private static final Logger LOG = LoggerFactory.getLogger(ProcessamentoPushService.class);
    private final ExecucaoPush execucao;
    private final EnvioPushFirebaseService envio;

    public ProcessamentoPushService(ExecucaoPush execucao, EnvioPushFirebaseService envio) {
        this.execucao = execucao;
        this.envio = envio;
    }

    @Override
    public TipoServicoContratado tipo() {
        return TipoServicoContratado.PUSH;
    }

    @Override
    public void processar(Reserva reserva) {
        try {
            enviarLotes(reserva);
        } catch (RuntimeException erro) {
            LOG.error("Processamento de push interrompido. servico={} tentativa={} causa={}",
                    reserva.id(), reserva.tentativa(), erro.getClass().getSimpleName());
            execucao.interromper(reserva);
        }
    }

    private void enviarLotes(Reserva reserva) {
        var trabalho = execucao.preparar(reserva);
        if (trabalho.isEmpty()) return;
        var push = trabalho.get();
        int numero = 0;
        while (true) {
            var lote = execucao.proximoLote(reserva, push);
            if (lote.isEmpty()) return;
            LOG.info("Push de oportunidade. servico={} disparo={} tentativa={} lote={} dispositivos={}",
                    reserva.id(), push.disparo().getId(), reserva.tentativa(), ++numero, lote.get().destinatarios().size());
            // Cada lote já está reservado e confirmado no banco. Não manter transação aberta durante o FCM.
            envio.enviar(lote.get(), push.contexto());
        }
    }
}
