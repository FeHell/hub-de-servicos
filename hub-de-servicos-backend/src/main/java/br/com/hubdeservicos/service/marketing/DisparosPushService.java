package br.com.hubdeservicos.service.marketing;

import br.com.hubdeservicos.dto.marketing.ContratosMarketing.ResultadoPush;
import br.com.hubdeservicos.entity.marketing.DisparoPushEntity;
import br.com.hubdeservicos.entity.marketing.EntregaPushEntity;
import br.com.hubdeservicos.entity.marketing.MensagemMarketingEntity;
import br.com.hubdeservicos.entity.marketing.NotificacaoPushEntity;
import br.com.hubdeservicos.entity.marketing.StatusDisparoPush;
import br.com.hubdeservicos.repository.marketing.DisparoPushRepository;
import br.com.hubdeservicos.repository.marketing.EntregaPushRepository;
import br.com.hubdeservicos.repository.marketing.InstalacaoPushRepository;
import br.com.hubdeservicos.repository.marketing.MensagemMarketingRepository;
import br.com.hubdeservicos.repository.marketing.NotificacaoPushRepository;
import br.com.hubdeservicos.service.app.AutenticacaoAppService;
import java.time.Clock;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class DisparosPushService {

    public record DestinatarioPushVO(UUID idEntrega, UUID idNotificacao, UUID idInstalacao, UUID idUsuario,
            String token) {
    }

    public record PreparacaoDisparoPushVO(DisparoPushEntity disparo, List<DestinatarioPushVO> destinatarios) {
    }

    private final MensagemMarketingRepository mensagens;

    private final DisparoPushRepository disparos;

    private final InstalacaoPushRepository instalacoes;

    private final NotificacaoPushRepository notificacoes;

    private final EntregaPushRepository entregas;

    private final EntregasPushService processamentoEntregas;

    private final Clock relogio;

    public DisparosPushService(MensagemMarketingRepository mensagens, DisparoPushRepository disparos,
            InstalacaoPushRepository instalacoes, NotificacaoPushRepository notificacoes,
            EntregaPushRepository entregas, EntregasPushService processamentoEntregas, Clock relogio) {
        this.mensagens = mensagens;
        this.disparos = disparos;
        this.instalacoes = instalacoes;
        this.notificacoes = notificacoes;
        this.entregas = entregas;
        this.processamentoEntregas = processamentoEntregas;
        this.relogio = relogio;
    }

    @Transactional
    public DisparoPushEntity criarParaOportunidade(UUID servico, UUID empresa, String titulo, String corpo) {
        var agora = relogio.instant();
        var mensagem = mensagens.saveAndFlush(MensagemMarketingEntity.oportunidade(
                servico, empresa, titulo, corpo, agora));
        return disparos.saveAndFlush(new DisparoPushEntity(mensagem.getId(), empresa, titulo, corpo,
                mensagem.getPublico(), agora));
    }

    @Transactional
    public PreparacaoDisparoPushVO preparar(UUID idMensagem, UUID idSolicitante) {
        var mensagem = mensagens.buscarParaDisparo(idMensagem).orElseThrow(() -> {
            ResponseStatusException erro = new ResponseStatusException(HttpStatus.NOT_FOUND,
                    "Mensagem de marketing não encontrada.");
            return erro;
        });
        if (disparos.existsByIdMensagemAndStatus(idMensagem, StatusDisparoPush.PROCESSANDO)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Já existe um disparo em andamento para esta mensagem.");
        }
        String codigoPapel = switch (mensagem.getPublico()) {
        case TODOS -> null;
        case EMPRESAS -> "PLATAFORMA_EMPRESA";
        case TRABALHADORES -> "PLATAFORMA_TRABALHADOR";
        };
        var instalacoesElegiveis = instalacoes.listarInstalacoesElegiveis(AutenticacaoAppService.SLUG, codigoPapel);
        var agora = relogio.instant();
        var disparo = new DisparoPushEntity(mensagem.getId(), idSolicitante, mensagem.getTitulo(),
                mensagem.getConteudo(), mensagem.getPublico(), agora);
        var disparoSalvo = disparos.saveAndFlush(disparo);
        var notificacoesPorUsuario = new LinkedHashMap<UUID, NotificacaoPushEntity>();
        var destinatarios = new ArrayList<DestinatarioPushVO>();
        for (var instalacao : instalacoesElegiveis) {
            UUID idUsuario = instalacao.getIdUsuario();
            var notificacao = notificacoesPorUsuario.get(idUsuario);
            if (notificacao == null) {
                var novaNotificacao = new NotificacaoPushEntity(disparoSalvo.getId(), idUsuario,
                        instalacao.getIdAplicacao(), agora);
                notificacao = notificacoes.saveAndFlush(novaNotificacao);
                notificacoesPorUsuario.put(idUsuario, notificacao);
            }
            var entrega = new EntregaPushEntity(notificacao.getId(), instalacao.getId(), agora);
            var entregaSalva = entregas.saveAndFlush(entrega);
            var destinatario = new DestinatarioPushVO(entregaSalva.getId(), notificacao.getId(), instalacao.getId(),
                    idUsuario, instalacao.getTokenFcm());
            destinatarios.add(destinatario);
        }
        var copiaDestinatarios = List.copyOf(destinatarios);
        var preparacao = new PreparacaoDisparoPushVO(disparoSalvo, copiaDestinatarios);
        return preparacao;
    }

    @Transactional
    public void marcarEntregasPendentesComoFalha(PreparacaoDisparoPushVO preparacao, String erroCodigo) {
        var idsEntregas = new ArrayList<UUID>();
        for (DestinatarioPushVO destinatario : preparacao.destinatarios()) {
            idsEntregas.add(destinatario.idEntrega());
        }
        processamentoEntregas.marcarPendentesComoFalha(idsEntregas, erroCodigo);
    }

    @Transactional
    public DisparoPushEntity concluir(UUID idDisparo, ResultadoPush resultado) {
        var disparo = disparos.findById(idDisparo).orElseThrow(() -> {
            ResponseStatusException erro = new ResponseStatusException(HttpStatus.NOT_FOUND,
                    "Disparo push não encontrado.");
            return erro;
        });
        disparo.concluir(resultado.status(), resultado.totalDestinatarios(), resultado.totalAceitos(),
                resultado.totalFalhas(), resultado.erroResumo(), relogio.instant());
        return disparo;
    }
}
