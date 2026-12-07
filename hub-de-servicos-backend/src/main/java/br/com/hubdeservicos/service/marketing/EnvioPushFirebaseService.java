package br.com.hubdeservicos.service.marketing;

import br.com.hubdeservicos.dto.marketing.ContratosMarketing.ResultadoPush;
import br.com.hubdeservicos.entity.marketing.DisparoPushEntity;
import br.com.hubdeservicos.entity.marketing.PublicoMarketing;
import br.com.hubdeservicos.entity.marketing.StatusDisparoPush;
import br.com.hubdeservicos.repository.marketing.InstalacaoPushRepository;
import br.com.hubdeservicos.service.app.AutenticacaoAppService;
import br.com.hubdeservicos.service.configuracao.ConfiguracoesExternasService;
import com.google.firebase.messaging.FirebaseMessaging;
import com.google.firebase.messaging.FirebaseMessagingException;
import com.google.firebase.messaging.MessagingErrorCode;
import com.google.firebase.messaging.MulticastMessage;
import com.google.firebase.messaging.Notification;
import java.time.Clock;
import java.util.ArrayList;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

@Service
public class EnvioPushFirebaseService {
    private static final Logger LOGGER = LoggerFactory.getLogger(EnvioPushFirebaseService.class);
    private static final int LIMITE_TOKENS_POR_LOTE = 500;
    private static final String ERRO_CONFIGURACAO = "Confira se o envio Firebase está habilitado e se as credenciais do servidor estão configuradas.";
    private static final String ERRO_ENTREGA = "O Firebase recusou um ou mais destinatários.";

    private final InstalacaoPushRepository instalacoes;
    private final ConfiguracoesExternasService configuracoes;
    private final FirebaseAdminClient firebase;
    private final Clock relogio;

    public EnvioPushFirebaseService(InstalacaoPushRepository instalacoes, ConfiguracoesExternasService configuracoes,
            FirebaseAdminClient firebase, Clock relogio) {
        this.instalacoes = instalacoes;
        this.configuracoes = configuracoes;
        this.firebase = firebase;
        this.relogio = relogio;
    }

    public ResultadoPush enviar(DisparoPushEntity disparo) {
        String papel = switch (disparo.getPublico()) {
        case TODOS -> null;
        case EMPRESAS -> "PLATAFORMA_EMPRESA";
        case TRABALHADORES -> "PLATAFORMA_TRABALHADOR";
        };
        List<String> tokens = instalacoes.listarTokensElegiveis(AutenticacaoAppService.SLUG, papel);
        if (tokens.isEmpty()) {
            return new ResultadoPush(StatusDisparoPush.SEM_DESTINATARIOS, 0, 0, 0, null);
        }

        FirebaseMessaging mensageria;
        try {
            var firebaseAndroid = configuracoes.lerFirebaseAndroid();
            mensageria = firebase.paraProjeto(firebaseAndroid.projectId());
        } catch (ResponseStatusException | FirebaseAdminClient.FirebaseIndisponivelException erro) {
            LOGGER.warn("Envio push interrompido antes do FCM. disparo={} motivo={}", disparo.getId(),
                    erro.getClass().getSimpleName());
            return new ResultadoPush(StatusDisparoPush.FALHOU, tokens.size(), 0, tokens.size(), ERRO_CONFIGURACAO);
        }

        int aceitos = 0;
        int falhas = 0;
        var tokensInvalidos = new ArrayList<String>();
        for (int inicio = 0; inicio < tokens.size(); inicio += LIMITE_TOKENS_POR_LOTE) {
            List<String> lote = tokens.subList(inicio, Math.min(inicio + LIMITE_TOKENS_POR_LOTE, tokens.size()));
            try {
                var mensagem = MulticastMessage.builder().addAllTokens(lote)
                        .setNotification(Notification.builder().setTitle(disparo.getTitulo())
                                .setBody(disparo.getConteudo()).build())
                        .putData("idMensagem", disparo.getIdMensagem().toString())
                        .putData("idDisparo", disparo.getId().toString()).build();
                var resposta = mensageria.sendEachForMulticast(mensagem);
                aceitos += resposta.getSuccessCount();
                falhas += resposta.getFailureCount();
                for (int i = 0; i < resposta.getResponses().size(); i++) {
                    var resultado = resposta.getResponses().get(i);
                    if (!resultado.isSuccessful() && resultado.getException() != null
                            && resultado.getException().getMessagingErrorCode() == MessagingErrorCode.UNREGISTERED) {
                        tokensInvalidos.add(lote.get(i));
                    }
                }
            } catch (FirebaseMessagingException erro) {
                falhas += lote.size();
                LOGGER.warn("Lote push recusado pelo Firebase. disparo={} motivo={}", disparo.getId(),
                        erro.getClass().getSimpleName());
            }
        }

        if (!tokensInvalidos.isEmpty()) {
            try {
                instalacoes.desativarTokens(tokensInvalidos, relogio.instant());
            } catch (RuntimeException erro) {
                LOGGER.warn("Não foi possível desativar tokens inválidos após o envio. disparo={} motivo={}",
                        disparo.getId(), erro.getClass().getSimpleName());
            }
        }
        StatusDisparoPush status = aceitos == 0 ? StatusDisparoPush.FALHOU
                : falhas == 0 ? StatusDisparoPush.ENVIADO : StatusDisparoPush.PARCIAL;
        return new ResultadoPush(status, tokens.size(), aceitos, falhas, falhas == 0 ? null : ERRO_ENTREGA);
    }
}
