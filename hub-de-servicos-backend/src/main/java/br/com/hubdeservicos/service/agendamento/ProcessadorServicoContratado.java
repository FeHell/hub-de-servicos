package br.com.hubdeservicos.service.agendamento;

import br.com.hubdeservicos.entity.app.TipoServicoContratado;
import br.com.hubdeservicos.service.agendamento.FilaServicosContratados.Reserva;

public interface ProcessadorServicoContratado {
    TipoServicoContratado tipo();
    void processar(Reserva reserva);
}
