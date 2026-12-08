package br.com.hubdeservicos.service.marketing;

import com.google.auth.oauth2.GoogleCredentials;
import com.google.auth.oauth2.ServiceAccountCredentials;
import com.google.firebase.FirebaseApp;
import com.google.firebase.FirebaseOptions;
import com.google.firebase.messaging.FirebaseMessaging;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.List;
import java.util.Optional;
import org.springframework.stereotype.Component;

@Component
public class FirebaseAdminClient {

    public synchronized FirebaseMessaging paraProjeto(String projectId, String serviceAccountJson) {
        String idCredencial = idCredencial(serviceAccountJson);
        String nomeAplicacao = "hub-" + projectId + "-" + idCredencial;
        List<FirebaseApp> aplicacoes = FirebaseApp.getApps();
        Optional<FirebaseApp> existente = aplicacoes.stream().filter(app -> nomeAplicacao.equals(app.getName()))
                .findFirst();
        if (existente.isPresent()) {
            return FirebaseMessaging.getInstance(existente.get());
        }
        try {
            var credenciais = carregarCredenciais(projectId, serviceAccountJson);
            var opcoes = FirebaseOptions.builder().setCredentials(credenciais).setProjectId(projectId).build();
            aplicacoes.stream()
                    .filter(app -> app.getName().equals("hub-" + projectId)
                            || (app.getName().startsWith("hub-" + projectId + "-")
                                    && !app.getName().equals(nomeAplicacao)))
                    .forEach(FirebaseApp::delete);
            var aplicacao = FirebaseApp.initializeApp(opcoes, nomeAplicacao);
            return FirebaseMessaging.getInstance(aplicacao);
        } catch (IOException | IllegalStateException erro) {
            throw new FirebaseIndisponivelException(erro);
        }
    }

    private static GoogleCredentials carregarCredenciais(String projectId, String serviceAccountJson)
            throws IOException {
        if (serviceAccountJson == null || serviceAccountJson.isBlank()) {
            return GoogleCredentials.getApplicationDefault();
        }
        byte[] dados = serviceAccountJson.getBytes(StandardCharsets.UTF_8);
        var credenciais = GoogleCredentials.fromStream(new ByteArrayInputStream(dados));
        if (!(credenciais instanceof ServiceAccountCredentials conta) || !projectId.equals(conta.getProjectId())) {
            throw new IOException("A conta de serviço não corresponde ao projeto Firebase configurado.");
        }
        return credenciais;
    }

    private static String idCredencial(String serviceAccountJson) {
        String valor = serviceAccountJson == null || serviceAccountJson.isBlank() ? "ADC" : serviceAccountJson;
        try {
            byte[] resumo = MessageDigest.getInstance("SHA-256").digest(valor.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(resumo, 0, 8);
        } catch (NoSuchAlgorithmException erro) {
            throw new IllegalStateException("Algoritmo de resumo da credencial indisponível.", erro);
        }
    }

    public static final class FirebaseIndisponivelException extends RuntimeException {
        private static final long serialVersionUID = 1L;

        FirebaseIndisponivelException(Throwable causa) {
            super("Credenciais de serviço Firebase indisponíveis.", causa);
        }
    }
}
