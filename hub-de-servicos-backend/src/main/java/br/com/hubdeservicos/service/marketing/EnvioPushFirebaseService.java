package br.com.hubdeservicos.service.marketing;

import br.com.hubdeservicos.dto.marketing.ContratosMarketing.ResultadoPush;
import br.com.hubdeservicos.entity.marketing.StatusDisparoPush;
import br.com.hubdeservicos.repository.marketing.InstalacaoPushRepository;
import br.com.hubdeservicos.service.configuracao.ConfiguracoesExternasService;
import br.com.hubdeservicos.service.configuracao.AmbienteServicosService.Ambiente;
import br.com.hubdeservicos.service.marketing.DisparosPushService.DestinatarioPushVO;
import br.com.hubdeservicos.service.marketing.DisparosPushService.PreparacaoDisparoPushVO;
import com.google.firebase.messaging.AndroidConfig;
import com.google.firebase.messaging.FirebaseMessaging;
import com.google.firebase.messaging.FirebaseMessagingException;
import com.google.firebase.messaging.MessagingErrorCode;
import com.google.firebase.messaging.MulticastMessage;
import com.google.firebase.messaging.Notification;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

@Service
public class EnvioPushFirebaseService {
    private static final Logger LOGGER = LoggerFactory.getLogger(EnvioPushFirebaseService.class);

    public static final int LIMITE_TOKENS_POR_LOTE = 500;

    public record ContextoOportunidade(UUID idServico, UUID idOportunidade, Ambiente ambiente, Instant validade) {}

    private static final String ERRO_CONFIGURACAO = "Confira se o envio Firebase está habilitado e se as credenciais do servidor estão configuradas.";

    private static final String ERRO_ENTREGA = "O Firebase recusou um ou mais destinatários.";

    private static final String ERRO_CODIGO_CONFIGURACAO = "CONFIGURACAO_FIREBASE";

    private static final String ERRO_CODIGO_ENVIO = "ERRO_ENVIO";

    private final InstalacaoPushRepository instalacoes;

    private final ConfiguracoesExternasService configuracoes;

    private final FirebaseAdminClient firebase;

    private final EntregasPushService entregas;

    private final Clock relogio;

    public EnvioPushFirebaseService(InstalacaoPushRepository instalacoes, ConfiguracoesExternasService configuracoes,
            FirebaseAdminClient firebase, EntregasPushService entregas, Clock relogio) {
        this.instalacoes = instalacoes;
        this.configuracoes = configuracoes;
        this.firebase = firebase;
        this.entregas = entregas;
        this.relogio = relogio;
    }

    public ResultadoPush enviar(PreparacaoDisparoPushVO preparacao) {
        return enviar(preparacao, null);
    }

    public ResultadoPush enviar(PreparacaoDisparoPushVO preparacao, ContextoOportunidade oportunidade) {
        var disparo = preparacao.disparo();
        var destinatarios = preparacao.destinatarios();
        LOGGER.info("Disparo push iniciado. disparo={} mensagem={} publico={}",
                disparo.getId(), disparo.getIdMensagem(), disparo.getPublico());
        LOGGER.info("Destinatários do disparo push selecionados. disparo={} quantidade={}",
                disparo.getId(), destinatarios.size());
        if (destinatarios.isEmpty()) {
            LOGGER.info("Disparo push sem destinatários. disparo={} mensagem={} publico={} status={}",
                    disparo.getId(), disparo.getIdMensagem(), disparo.getPublico(), StatusDisparoPush.SEM_DESTINATARIOS);
            var resultadoSemDestinatarios = new ResultadoPush(StatusDisparoPush.SEM_DESTINATARIOS, 0, 0, 0, null);
            return resultadoSemDestinatarios;
        }

        FirebaseMessaging mensageria;
        try {
            var firebaseAndroid = configuracoes.lerFirebaseAndroid();
            if (oportunidade != null && firebaseAndroid.ambiente() != oportunidade.ambiente()) {
                marcarPendentesComoFalha(destinatarios, "AMBIENTE_ALTERADO");
                return new ResultadoPush(StatusDisparoPush.FALHOU, destinatarios.size(), 0,
                        destinatarios.size(), "Ambiente global alterado antes do envio.");
            }
            mensageria = firebase.paraProjeto(firebaseAndroid.projectId(), firebaseAndroid.serviceAccountJson());
        } catch (ResponseStatusException | FirebaseAdminClient.FirebaseIndisponivelException erro) {
            Throwable causa = causaRaiz(erro);
            LOGGER.warn("Disparo push interrompido antes do FCM. disparo={} mensagem={} publico={} destinatarios={} status={} motivo={} causa={} detalhe={}",
                    disparo.getId(), disparo.getIdMensagem(), disparo.getPublico(), destinatarios.size(),
                    StatusDisparoPush.FALHOU, erro.getClass().getSimpleName(), causa.getClass().getSimpleName(),
                    causa.getMessage(), erro);
            marcarPendentesComoFalha(destinatarios, ERRO_CODIGO_CONFIGURACAO);
            var resultadoConfiguracao = new ResultadoPush(StatusDisparoPush.FALHOU, destinatarios.size(), 0,
                    destinatarios.size(), ERRO_CONFIGURACAO);
            return resultadoConfiguracao;
        }

        int aceitos = 0;
        int falhas = 0;
        int totalLotes = (destinatarios.size() + LIMITE_TOKENS_POR_LOTE - 1) / LIMITE_TOKENS_POR_LOTE;
        var tokensInvalidos = new ArrayList<String>();
        for (int inicio = 0; inicio < destinatarios.size(); inicio += LIMITE_TOKENS_POR_LOTE) {
            int fim = Math.min(inicio + LIMITE_TOKENS_POR_LOTE, destinatarios.size());
            List<DestinatarioPushVO> lote = destinatarios.subList(inicio, fim);
            int numeroLote = inicio / LIMITE_TOKENS_POR_LOTE + 1;
            LOGGER.info("Disparo push enviando lote. disparo={} mensagem={} publico={} lote={}/{} destinatariosLote={} destinatariosTotal={}",
                    disparo.getId(), disparo.getIdMensagem(), disparo.getPublico(), numeroLote, totalLotes,
                    lote.size(), destinatarios.size());
            try {
                var tokensLote = new ArrayList<String>();
                for (DestinatarioPushVO destinatario : lote) {
                    tokensLote.add(destinatario.token());
                }
                var mensagem = MulticastMessage.builder().addAllTokens(tokensLote)
                        .setNotification(Notification.builder().setTitle(disparo.getTitulo())
                                .setBody(disparo.getConteudo()).build())
                        .putData("idMensagem", disparo.getIdMensagem().toString())
                        .putData("idDisparo", disparo.getId().toString());
                if (oportunidade != null) {
                    long ttl = Duration.between(relogio.instant(), oportunidade.validade()).toMillis();
                    if (ttl <= 0) {
                        marcarPendentesComoFalha(lote, "EXPIRADO");
                        falhas += lote.size();
                        continue;
                    }
                    mensagem.putData("idOportunidade", oportunidade.idOportunidade().toString())
                            .putData("idServico", oportunidade.idServico().toString())
                            .setAndroidConfig(AndroidConfig.builder()
                                    .setTtl(Math.min(ttl, Duration.ofDays(28).toMillis())).build());
                }
                var resposta = mensageria.sendEachForMulticast(mensagem.build());
                int aceitosLote = resposta.getSuccessCount();
                int falhasLote = resposta.getFailureCount();
                aceitos += aceitosLote;
                falhas += falhasLote;
                LOGGER.info("Disparo push lote concluído. disparo={} mensagem={} publico={} lote={}/{} destinatariosLote={} aceitos={} falhas={}",
                        disparo.getId(), disparo.getIdMensagem(), disparo.getPublico(), numeroLote, totalLotes,
                        lote.size(), aceitosLote, falhasLote);
                registrarResultadosLote(lote, resposta, tokensInvalidos);
            } catch (FirebaseMessagingException erro) {
                falhas += lote.size();
                String erroCodigo = codigoErro(erro);
                for (DestinatarioPushVO destinatario : lote) {
                    entregas.registrarFalha(destinatario.idEntrega(), erroCodigo);
                }
                Throwable causa = causaRaiz(erro);
                LOGGER.warn("Disparo push lote falhou no FCM. disparo={} mensagem={} publico={} lote={}/{} destinatariosLote={} motivo={} causa={} detalhe={}",
                        disparo.getId(), disparo.getIdMensagem(), disparo.getPublico(), numeroLote, totalLotes,
                        lote.size(), erro.getClass().getSimpleName(), causa.getClass().getSimpleName(),
                        causa.getMessage(), erro);
            }
        }

        if (!tokensInvalidos.isEmpty()) {
            try {
                instalacoes.desativarTokens(tokensInvalidos, relogio.instant());
            } catch (RuntimeException erro) {
                LOGGER.warn("Não foi possível desativar tokens inválidos após o envio. disparo={} quantidade={} motivo={}",
                        disparo.getId(), tokensInvalidos.size(), erro.getClass().getSimpleName());
            }
        }
        StatusDisparoPush status = aceitos == 0 ? StatusDisparoPush.FALHOU
                : falhas == 0 ? StatusDisparoPush.ENVIADO : StatusDisparoPush.PARCIAL;
        LOGGER.info("Disparo push concluído. disparo={} mensagem={} publico={} status={} destinatarios={} aceitos={} falhas={} tokensInvalidos={}",
                disparo.getId(), disparo.getIdMensagem(), disparo.getPublico(), status, destinatarios.size(), aceitos,
                falhas, tokensInvalidos.size());
        var resultado = new ResultadoPush(status, destinatarios.size(), aceitos, falhas,
                falhas == 0 ? null : ERRO_ENTREGA);
        return resultado;
    }

    private void registrarResultadosLote(List<DestinatarioPushVO> lote,
            com.google.firebase.messaging.BatchResponse resposta, List<String> tokensInvalidos) {
        for (int i = 0; i < resposta.getResponses().size(); i++) {
            var destinatario = lote.get(i);
            var resultado = resposta.getResponses().get(i);
            if (resultado.isSuccessful()) {
                entregas.registrarAceite(destinatario.idEntrega(), resultado.getMessageId());
            } else {
                String erroCodigo = codigoErro(resultado);
                entregas.registrarFalha(destinatario.idEntrega(), erroCodigo);
                if (MessagingErrorCode.UNREGISTERED.name().equals(erroCodigo)) {
                    tokensInvalidos.add(destinatario.token());
                }
            }
        }
    }

    private void marcarPendentesComoFalha(List<DestinatarioPushVO> destinatarios, String erroCodigo) {
        var idsEntregas = new ArrayList<java.util.UUID>();
        for (var destinatario : destinatarios) {
            idsEntregas.add(destinatario.idEntrega());
        }
        entregas.marcarPendentesComoFalha(idsEntregas, erroCodigo);
    }

    private static String codigoErro(FirebaseMessagingException erro) {
        MessagingErrorCode codigo = erro.getMessagingErrorCode();
        if (codigo != null) {
            return codigo.name();
        }
        return erro.getClass().getSimpleName();
    }

    private static String codigoErro(com.google.firebase.messaging.SendResponse resultado) {
        var excecao = resultado.getException();
        if (excecao == null) {
            return ERRO_CODIGO_ENVIO;
        }
        return codigoErro(excecao);
    }

    private static Throwable causaRaiz(Throwable erro) {
        Throwable causa = erro;
        while (causa.getCause() != null && causa.getCause() != causa) {
            causa = causa.getCause();
        }
        return causa;
    }
}
