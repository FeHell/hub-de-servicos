package br.com.hubdeservicos.service.agendamento;

import br.com.hubdeservicos.entity.app.TipoServicoContratado;
import br.com.hubdeservicos.service.agendamento.FilaServicosContratados.Reserva;
import br.com.hubdeservicos.service.banner.ClienteImagemHcti;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

@Service
public class ProcessamentoBannerService implements ProcessadorServicoContratado {
    private final ExecucaoBanner execucao;
    private final ClienteImagemHcti cliente;

    public ProcessamentoBannerService(ExecucaoBanner execucao, ClienteImagemHcti cliente) {
        this.execucao = execucao;
        this.cliente = cliente;
    }

    @Override
    public TipoServicoContratado tipo() {
        return TipoServicoContratado.BANNER;
    }

    @Override
    public void processar(Reserva reserva) {
        try {
            var trabalho = execucao.preparar(reserva);
            if (trabalho.isEmpty()) return;
            var dados = trabalho.get();
            // A reserva e a marca de envio já foram confirmadas no banco.
            String url = cliente.gerar(dados.conta(), dados.arte());
            execucao.finalizar(reserva, "BANNER_PRONTO", url);
        } catch (ClienteImagemHcti.Falha erro) {
            execucao.finalizar(reserva, erro.getMessage(), null);
        } catch (ResponseStatusException erro) {
            execucao.finalizar(reserva, "HCTI_CONFIGURACAO", null);
        }
    }
}
