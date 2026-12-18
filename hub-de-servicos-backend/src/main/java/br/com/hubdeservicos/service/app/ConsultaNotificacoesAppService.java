package br.com.hubdeservicos.service.app;

import br.com.hubdeservicos.dto.administracao.ContratosAdministrativos.PaginaBean;
import br.com.hubdeservicos.dto.marketing.ContratosMarketing.NotificacaoInfoBean;
import br.com.hubdeservicos.entity.marketing.NotificacaoPushEntity;
import br.com.hubdeservicos.repository.marketing.DisparoPushRepository;
import br.com.hubdeservicos.repository.marketing.NotificacaoPushRepository;
import br.com.hubdeservicos.service.configuracao.AmbienteServicosService;
import java.time.Clock;
import java.util.UUID;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class ConsultaNotificacoesAppService {

    private final NotificacaoPushRepository notificacoes;

    private final DisparoPushRepository disparos;

    private final Clock relogio;
    private final AmbienteServicosService ambientes;

    public ConsultaNotificacoesAppService(NotificacaoPushRepository notificacoes,
            DisparoPushRepository disparos, Clock relogio, AmbienteServicosService ambientes) {
        this.notificacoes = notificacoes;
        this.disparos = disparos;
        this.relogio = relogio;
        this.ambientes = ambientes;
    }

    @Transactional(readOnly = true)
    public PaginaBean<NotificacaoInfoBean> listar(UUID idUsuario, UUID idAplicacao, int pagina, int tamanho) {
        var requisicao = PaginaBean.requisicao(pagina, tamanho,
                Sort.by(Sort.Direction.DESC, "criadaEm").and(Sort.by("id")));
        var paginaNotificacoes = notificacoes.listarCaixaDeEntrada(idUsuario, idAplicacao, ambientes.atual().name(), requisicao);
        var paginaInfo = paginaNotificacoes.map(this::info);
        var resultado = PaginaBean.de(paginaInfo);
        return resultado;
    }

    @Transactional
    public NotificacaoInfoBean marcarLida(UUID idUsuario, UUID idAplicacao, UUID idNotificacao) {
        var notificacao = notificacoes.buscarVisivel(idNotificacao, idUsuario, idAplicacao, ambientes.atual().name()).orElseThrow(() -> {
            ResponseStatusException erro = new ResponseStatusException(HttpStatus.NOT_FOUND,
                    "Notificação não encontrada.");
            return erro;
        });
        notificacao.marcarLida(relogio.instant());
        var resultado = info(notificacao);
        return resultado;
    }

    private NotificacaoInfoBean info(NotificacaoPushEntity notificacao) {
        if (notificacao.getIdOportunidadeBanner() != null) return NotificacaoInfoBean.deBanner(notificacao);
        var disparo = disparos.findById(notificacao.getIdDisparo()).orElseThrow(() -> {
            IllegalStateException erro = new IllegalStateException("Disparo da notificação não encontrado.");
            return erro;
        });
        var resultado = NotificacaoInfoBean.de(notificacao, disparo);
        return resultado;
    }
}
