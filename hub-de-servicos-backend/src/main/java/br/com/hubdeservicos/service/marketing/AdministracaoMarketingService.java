package br.com.hubdeservicos.service.marketing;

import static br.com.hubdeservicos.dto.marketing.ContratosMarketing.*;

import br.com.hubdeservicos.dto.administracao.ContratosAdministrativos.PaginaBean;
import br.com.hubdeservicos.entity.marketing.DisparoPushEntity;
import br.com.hubdeservicos.entity.marketing.MensagemMarketingEntity;
import br.com.hubdeservicos.entity.marketing.PublicoMarketing;
import br.com.hubdeservicos.entity.marketing.StatusDisparoPush;
import br.com.hubdeservicos.repository.marketing.DisparoPushRepository;
import br.com.hubdeservicos.repository.marketing.MensagemMarketingRepository;
import java.time.Clock;
import java.util.Locale;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
@PreAuthorize("@acessoAdministrativo.plataforma(authentication)")
public class AdministracaoMarketingService {
    private static final Logger LOGGER = LoggerFactory.getLogger(AdministracaoMarketingService.class);

    private final MensagemMarketingRepository mensagens;
    private final DisparoPushRepository disparos;
    private final DisparosPushService processamentoDisparos;
    private final EnvioPushFirebaseService envioPush;
    private final Clock relogio;

    public AdministracaoMarketingService(MensagemMarketingRepository mensagens, DisparoPushRepository disparos,
            DisparosPushService processamentoDisparos, EnvioPushFirebaseService envioPush, Clock relogio) {
        this.mensagens = mensagens;
        this.disparos = disparos;
        this.processamentoDisparos = processamentoDisparos;
        this.envioPush = envioPush;
        this.relogio = relogio;
    }

    @Transactional(readOnly = true)
    public PaginaBean<MensagemInfoBean> pesquisar(String texto, PublicoMarketing publico, int pagina, int tamanho) {
        var requisicao = PaginaBean.requisicao(pagina, tamanho,
                Sort.by(Sort.Direction.DESC, "atualizadoEm").and(Sort.by("id")));
        String termo = normalizarTermo(texto);
        return PaginaBean.de(mensagens.pesquisar(termo, publico, requisicao)
                .map(mensagem -> MensagemInfoBean.de(mensagem,
                        disparos.findFirstByIdMensagemOrderBySolicitadoEmDesc(mensagem.getId()).orElse(null))));
    }

    @Transactional(readOnly = true)
    public MensagemInfoBean consultar(UUID id) {
        var mensagem = mensagens.findById(id).orElseThrow(() ->
                new ResponseStatusException(HttpStatus.NOT_FOUND, "Mensagem de marketing não encontrada."));
        return info(mensagem);
    }

    @Transactional
    public MensagemInfoBean criar(UUID idAutor, AtualizarMensagemBean dados) {
        var mensagem = new MensagemMarketingEntity(limpar(dados.titulo()), limpar(dados.conteudo()), dados.publico(),
                idAutor, relogio.instant());
        return info(mensagens.saveAndFlush(mensagem));
    }

    @Transactional
    public MensagemInfoBean atualizar(UUID id, AtualizarMensagemBean dados) {
        var mensagem = mensagens.findById(id).orElseThrow(() ->
                new ResponseStatusException(HttpStatus.NOT_FOUND, "Mensagem de marketing não encontrada."));
        mensagem.atualizar(limpar(dados.titulo()), limpar(dados.conteudo()), dados.publico(), relogio.instant());
        return info(mensagem);
    }

    @Transactional(readOnly = true)
    public PaginaBean<DisparoInfoBean> historico(UUID idMensagem, int pagina, int tamanho) {
        if (!mensagens.existsById(idMensagem)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Mensagem de marketing não encontrada.");
        }
        var requisicao = PaginaBean.requisicao(pagina, tamanho, Sort.by(Sort.Direction.DESC, "solicitadoEm"));
        return PaginaBean.de(disparos.findByIdMensagemOrderBySolicitadoEmDesc(idMensagem, requisicao)
                .map(DisparoInfoBean::de));
    }

    public DisparoInfoBean disparar(UUID idMensagem, UUID idSolicitante) {
        var preparacao = processamentoDisparos.preparar(idMensagem, idSolicitante);
        DisparoPushEntity disparo = preparacao.disparo();
        ResultadoPush resultado;
        try {
            resultado = envioPush.enviar(preparacao);
        } catch (RuntimeException erro) {
            LOGGER.error("Falha interna ao processar disparo push. disparo={} motivo={}", disparo.getId(),
                    erro.getClass().getSimpleName());
            marcarEntregasPendentesComoFalha(preparacao);
            resultado = new ResultadoPush(StatusDisparoPush.FALHOU, 0, 0, 0,
                    "O backend não concluiu o disparo. Consulte os logs operacionais.");
        }
        return DisparoInfoBean.de(processamentoDisparos.concluir(disparo.getId(), resultado));
    }

    private void marcarEntregasPendentesComoFalha(DisparosPushService.PreparacaoDisparoPushVO preparacao) {
        try {
            processamentoDisparos.marcarEntregasPendentesComoFalha(preparacao, "ERRO_INTERNO");
        } catch (RuntimeException erroMarcar) {
            LOGGER.error("Não foi possível marcar entregas pendentes como falha. disparo={} motivo={}",
                    preparacao.disparo().getId(), erroMarcar.getClass().getSimpleName());
        }
    }

    private MensagemInfoBean info(MensagemMarketingEntity mensagem) {
        return MensagemInfoBean.de(mensagem,
                disparos.findFirstByIdMensagemOrderBySolicitadoEmDesc(mensagem.getId()).orElse(null));
    }

    private static String limpar(String valor) {
        return valor == null ? "" : valor.strip();
    }

    private static String normalizarTermo(String texto) {
        if (texto == null || texto.isBlank()) {
            return "";
        }
        return texto.strip().toLowerCase(Locale.ROOT).replace("!", "!!").replace("%", "!%").replace("_", "!_");
    }

}
