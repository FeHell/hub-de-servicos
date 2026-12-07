package br.com.hubdeservicos.service.marketing;

import br.com.hubdeservicos.dto.marketing.ContratosMarketing.ResultadoPush;
import br.com.hubdeservicos.entity.marketing.DisparoPushEntity;
import br.com.hubdeservicos.entity.marketing.MensagemMarketingEntity;
import br.com.hubdeservicos.entity.marketing.StatusDisparoPush;
import br.com.hubdeservicos.repository.marketing.DisparoPushRepository;
import br.com.hubdeservicos.repository.marketing.MensagemMarketingRepository;
import java.time.Clock;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class DisparosPushService {
    private final MensagemMarketingRepository mensagens;
    private final DisparoPushRepository disparos;
    private final Clock relogio;

    public DisparosPushService(MensagemMarketingRepository mensagens, DisparoPushRepository disparos, Clock relogio) {
        this.mensagens = mensagens;
        this.disparos = disparos;
        this.relogio = relogio;
    }

    @Transactional
    public DisparoPushEntity preparar(UUID idMensagem, UUID idSolicitante) {
        MensagemMarketingEntity mensagem = mensagens.buscarParaDisparo(idMensagem).orElseThrow(() ->
                new ResponseStatusException(HttpStatus.NOT_FOUND, "Mensagem de marketing não encontrada."));
        if (disparos.existsByIdMensagemAndStatus(idMensagem, StatusDisparoPush.PROCESSANDO)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Já existe um disparo em andamento para esta mensagem.");
        }
        var disparo = new DisparoPushEntity(mensagem.getId(), idSolicitante, mensagem.getTitulo(),
                mensagem.getConteudo(), mensagem.getPublico(), relogio.instant());
        return disparos.saveAndFlush(disparo);
    }

    @Transactional
    public DisparoPushEntity concluir(UUID idDisparo, ResultadoPush resultado) {
        var disparo = disparos.findById(idDisparo).orElseThrow(() ->
                new ResponseStatusException(HttpStatus.NOT_FOUND, "Disparo push não encontrado."));
        disparo.concluir(resultado.status(), resultado.totalDestinatarios(), resultado.totalAceitos(),
                resultado.totalFalhas(), resultado.erroResumo(), relogio.instant());
        return disparo;
    }
}
