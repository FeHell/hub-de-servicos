package br.com.hubdeservicos.dto.marketing;

import br.com.hubdeservicos.entity.marketing.DisparoPushEntity;
import br.com.hubdeservicos.entity.marketing.MensagemMarketingEntity;
import br.com.hubdeservicos.entity.marketing.NotificacaoPushEntity;
import br.com.hubdeservicos.entity.marketing.PublicoMarketing;
import br.com.hubdeservicos.entity.marketing.StatusDisparoPush;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.Objects;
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

    public static final class NotificacaoInfoBean {
        private UUID id;

        private UUID idDisparo;

        private UUID idOportunidadeBanner;
        private Instant visualizadaEm;

        public UUID getIdOportunidadeBanner() { return idOportunidadeBanner; }
        public Instant getVisualizadaEm() { return visualizadaEm; }

        private String titulo;

        private String conteudo;

        private Instant criadaEm;

        private Instant lidaEm;

        public NotificacaoInfoBean() {
        }

        public UUID getId() {
            return id;
        }

        public void setId(UUID id) {
            this.id = id;
        }

        public UUID getIdDisparo() {
            return idDisparo;
        }

        public void setIdDisparo(UUID idDisparo) {
            this.idDisparo = idDisparo;
        }

        public String getTitulo() {
            return titulo;
        }

        public void setTitulo(String titulo) {
            this.titulo = titulo;
        }

        public String getConteudo() {
            return conteudo;
        }

        public void setConteudo(String conteudo) {
            this.conteudo = conteudo;
        }

        public Instant getCriadaEm() {
            return criadaEm;
        }

        public void setCriadaEm(Instant criadaEm) {
            this.criadaEm = criadaEm;
        }

        public Instant getLidaEm() {
            return lidaEm;
        }

        public void setLidaEm(Instant lidaEm) {
            this.lidaEm = lidaEm;
        }

        @Override
        public boolean equals(Object objeto) {
            if (this == objeto) {
                return true;
            }
            if (!(objeto instanceof NotificacaoInfoBean outro)) {
                return false;
            }
            return Objects.equals(id, outro.id) && Objects.equals(idDisparo, outro.idDisparo)
                    && Objects.equals(idOportunidadeBanner, outro.idOportunidadeBanner)
                    && Objects.equals(visualizadaEm, outro.visualizadaEm)
                    && Objects.equals(titulo, outro.titulo) && Objects.equals(conteudo, outro.conteudo)
                    && Objects.equals(criadaEm, outro.criadaEm) && Objects.equals(lidaEm, outro.lidaEm);
        }

        @Override
        public int hashCode() {
            int resultado = 0;
            resultado = 31 * resultado + Objects.hashCode(id);
            resultado = 31 * resultado + Objects.hashCode(idDisparo);
            resultado = 31 * resultado + Objects.hashCode(idOportunidadeBanner);
            resultado = 31 * resultado + Objects.hashCode(visualizadaEm);
            resultado = 31 * resultado + Objects.hashCode(titulo);
            resultado = 31 * resultado + Objects.hashCode(conteudo);
            resultado = 31 * resultado + Objects.hashCode(criadaEm);
            resultado = 31 * resultado + Objects.hashCode(lidaEm);
            return resultado;
        }

        @Override
        public String toString() {
            return "NotificacaoInfo[" + "id=" + id + ", idDisparo=" + idDisparo + ", titulo=" + titulo
                    + ", conteudo=" + conteudo + ", criadaEm=" + criadaEm + ", lidaEm=" + lidaEm + "]";
        }

        public static NotificacaoInfoBean deBanner(NotificacaoPushEntity notificacao) {
            var aviso = new NotificacaoInfoBean();
            aviso.id = notificacao.getId();
            aviso.idOportunidadeBanner = notificacao.getIdOportunidadeBanner();
            aviso.visualizadaEm = notificacao.getVisualizadaEm();
            aviso.titulo = "Vagas em destaque";
            aviso.conteudo = notificacao.getConteudoBanner();
            aviso.criadaEm = notificacao.getCriadaEm();
            aviso.lidaEm = notificacao.getLidaEm();
            return aviso;
        }

        public static NotificacaoInfoBean de(NotificacaoPushEntity notificacao, DisparoPushEntity disparo) {
            NotificacaoInfoBean notificacaoInfoPreparado = new NotificacaoInfoBean();
            notificacaoInfoPreparado.setId(notificacao.getId());
            notificacaoInfoPreparado.setIdDisparo(notificacao.getIdDisparo());
            notificacaoInfoPreparado.setTitulo(disparo.getTitulo());
            notificacaoInfoPreparado.setConteudo(disparo.getConteudo());
            notificacaoInfoPreparado.setCriadaEm(notificacao.getCriadaEm());
            notificacaoInfoPreparado.setLidaEm(notificacao.getLidaEm());
            return notificacaoInfoPreparado;
        }
    }
}
