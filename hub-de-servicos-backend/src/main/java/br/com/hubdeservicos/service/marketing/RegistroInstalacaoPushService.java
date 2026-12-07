package br.com.hubdeservicos.service.marketing;

import br.com.hubdeservicos.entity.marketing.InstalacaoPushEntity;
import br.com.hubdeservicos.repository.marketing.InstalacaoPushRepository;
import java.time.Clock;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class RegistroInstalacaoPushService {
    private static final String ANDROID = "ANDROID";

    private final InstalacaoPushRepository instalacoes;
    private final Clock relogio;

    public RegistroInstalacaoPushService(InstalacaoPushRepository instalacoes, Clock relogio) {
        this.instalacoes = instalacoes;
        this.relogio = relogio;
    }

    @Transactional
    public void registrar(UUID idUsuario, UUID idAplicacao, String tokenRecebido) {
        String token = tokenRecebido == null ? "" : tokenRecebido.strip();
        if (token.isEmpty() || token.chars().anyMatch(Character::isISOControl)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Informe um token FCM válido.");
        }
        var agora = relogio.instant();
        var instalacao = instalacoes.buscarTokenParaAtualizar(token)
                .orElseGet(() -> new InstalacaoPushEntity(idUsuario, idAplicacao, token, ANDROID, agora));
        instalacao.registrar(idUsuario, idAplicacao, ANDROID, agora);
        instalacoes.saveAndFlush(instalacao);
    }

    @Transactional
    public void desativar(UUID idUsuario, UUID idAplicacao, String tokenRecebido) {
        String token = tokenRecebido == null ? "" : tokenRecebido.strip();
        if (token.isEmpty()) {
            return;
        }
        instalacoes.findByTokenFcmAndIdUsuarioAndIdAplicacao(token, idUsuario, idAplicacao)
                .ifPresent(instalacao -> instalacao.desativar(relogio.instant()));
    }
}
