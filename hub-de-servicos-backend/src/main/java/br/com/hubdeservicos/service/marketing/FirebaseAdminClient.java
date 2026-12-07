package br.com.hubdeservicos.service.marketing;

import com.google.auth.oauth2.GoogleCredentials;
import com.google.firebase.FirebaseApp;
import com.google.firebase.FirebaseOptions;
import com.google.firebase.messaging.FirebaseMessaging;
import java.io.IOException;
import org.springframework.stereotype.Component;

@Component
public class FirebaseAdminClient {

    public synchronized FirebaseMessaging paraProjeto(String projectId) {
        var existente = FirebaseApp.getApps().stream()
                .filter(app -> projectId.equals(app.getOptions().getProjectId()))
                .findFirst();
        if (existente.isPresent()) {
            return FirebaseMessaging.getInstance(existente.get());
        }
        try {
            var credenciais = GoogleCredentials.getApplicationDefault();
            var opcoes = FirebaseOptions.builder().setCredentials(credenciais).setProjectId(projectId).build();
            var aplicacao = FirebaseApp.initializeApp(opcoes, "hub-" + projectId);
            return FirebaseMessaging.getInstance(aplicacao);
        } catch (IOException | IllegalStateException erro) {
            throw new FirebaseIndisponivelException(erro);
        }
    }

    public static final class FirebaseIndisponivelException extends RuntimeException {
        private static final long serialVersionUID = 1L;

        FirebaseIndisponivelException(Throwable causa) {
            super("Credenciais de serviço Firebase indisponíveis.", causa);
        }
    }
}
