package br.com.hubdeservicos.dto.marketing;

import br.com.hubdeservicos.entity.marketing.DisparoPushEntity;
import br.com.hubdeservicos.entity.marketing.MensagemMarketingEntity;
import br.com.hubdeservicos.entity.marketing.PublicoMarketing;
import br.com.hubdeservicos.entity.marketing.StatusDisparoPush;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.UUID;

public final class ContratosMarketing {
    private ContratosMarketing() {
    }

    public record AtualizarMensagemBean(
            @NotBlank @Size(max = 120) String titulo,
            @NotBlank @Size(max = 500) String conteudo,
            @NotNull PublicoMarketing publico) {
    }

    public record RegistrarTokenPushBean(@NotBlank @Size(max = 2048) String token) {
    }

    public record MensagemInfoBean(UUID id, String titulo, String conteudo, PublicoMarketing publico, UUID idAutor,
            Instant criadoEm, Instant atualizadoEm, Instant ultimoDisparoEm, StatusDisparoPush ultimoStatusDisparo,
            int totalUltimoDisparo, int aceitosUltimoDisparo, int falhasUltimoDisparo) {
        public static MensagemInfoBean de(MensagemMarketingEntity mensagem, DisparoPushEntity ultimoDisparo) {
            return new MensagemInfoBean(mensagem.getId(), mensagem.getTitulo(), mensagem.getConteudo(),
                    mensagem.getPublico(), mensagem.getIdAutor(), mensagem.getCriadoEm(), mensagem.getAtualizadoEm(),
                    ultimoDisparo == null ? null : ultimoDisparo.getSolicitadoEm(),
                    ultimoDisparo == null ? null : ultimoDisparo.getStatus(),
                    ultimoDisparo == null ? 0 : ultimoDisparo.getTotalDestinatarios(),
                    ultimoDisparo == null ? 0 : ultimoDisparo.getTotalAceitos(),
                    ultimoDisparo == null ? 0 : ultimoDisparo.getTotalFalhas());
        }
    }

    public record DisparoInfoBean(UUID id, UUID idMensagem, String titulo, String conteudo, PublicoMarketing publico,
            StatusDisparoPush status, Instant solicitadoEm, Instant concluidoEm, int totalDestinatarios,
            int totalAceitos, int totalFalhas, String erroResumo) {
        public static DisparoInfoBean de(DisparoPushEntity disparo) {
            return new DisparoInfoBean(disparo.getId(), disparo.getIdMensagem(), disparo.getTitulo(),
                    disparo.getConteudo(), disparo.getPublico(), disparo.getStatus(), disparo.getSolicitadoEm(),
                    disparo.getConcluidoEm(), disparo.getTotalDestinatarios(), disparo.getTotalAceitos(),
                    disparo.getTotalFalhas(), disparo.getErroResumo());
        }
    }

    public record ResultadoPush(StatusDisparoPush status, int totalDestinatarios, int totalAceitos, int totalFalhas,
            String erroResumo) {
    }
}
