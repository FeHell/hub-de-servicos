package br.com.hubdeservicos.service.agendamento;

import static br.com.hubdeservicos.entity.app.SituacaoExecucaoServico.*;

import br.com.hubdeservicos.service.agendamento.FilaServicosContratados.Reserva;
import br.com.hubdeservicos.service.banner.ArteBanner;
import br.com.hubdeservicos.service.banner.ConteudoBanner;
import br.com.hubdeservicos.service.configuracao.AmbienteServicosService;
import br.com.hubdeservicos.service.configuracao.ConfiguracoesExternasService;
import br.com.hubdeservicos.service.configuracao.ConfiguracoesExternasService.HctiVO;
import java.sql.Timestamp;
import java.time.Clock;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
@Transactional
public class ExecucaoBanner {
    private static final Logger LOG = LoggerFactory.getLogger(ExecucaoBanner.class);
    private final NamedParameterJdbcTemplate banco;
    private final FilaServicosContratados fila;
    private final ConfiguracaoMonitor config;
    private final AmbienteServicosService ambientes;
    private final ConfiguracoesExternasService externas;
    private final ConteudoBanner conteudo;
    private final ArteBanner layout;
    private final Clock relogio;

    public ExecucaoBanner(NamedParameterJdbcTemplate banco, FilaServicosContratados fila, ConfiguracaoMonitor config,
            AmbienteServicosService ambientes, ConfiguracoesExternasService externas, ConteudoBanner conteudo,
            ArteBanner layout, Clock relogio) {
        this.banco = banco;
        this.fila = fila;
        this.config = config;
        this.ambientes = ambientes;
        this.externas = externas;
        this.conteudo = conteudo;
        this.layout = layout;
        this.relogio = relogio;
    }

    public record Trabalho(HctiVO conta, ArteBanner.Arte arte) {}

    // Somente o primeiro período não cancelado representa a geração de toda a oportunidade.
    public Optional<Trabalho> preparar(Reserva reserva) {
        if (!fila.renovar(reserva)) return Optional.empty();
        if (ambientes.atual() != reserva.ambiente() || !fila.pagamentoValido(reserva)) {
            fila.finalizar(reserva, AGENDADO, "AGUARDANDO_PAGAMENTO_OU_AMBIENTE", null);
            return Optional.empty();
        }
        var parametros = Map.of("id", reserva.oportunidade(), "agora", Timestamp.from(relogio.instant()));
        boolean vigenteOuFuturo = Boolean.TRUE.equals(banco.queryForObject("""
                select exists(select 1 from servico_contratado where id_oportunidade = :id
                    and tipo_servico = 'BANNER' and situacao_pagamento = 'PAGO'
                    and situacao_execucao <> 'CANCELADO' and fim_em > :agora)
                """, parametros, Boolean.class));
        if (!vigenteOuFuturo) {
            concluir(reserva, "PERIODO_ENCERRADO", null);
            return Optional.empty();
        }
        var dados = conteudo.carregar(Set.of(reserva.oportunidade())).get(reserva.oportunidade());
        if (dados.jornadas().isEmpty()) {
            concluir(reserva, "SEM_JORNADAS", null);
            return Optional.empty();
        }
        String empresa = banco.queryForObject("select nome from usuario where id = :empresa",
                Map.of("empresa", reserva.empresa()), String.class);
        var arte = layout.montar(empresa, dados);
        var conta = externas.lerHcti(reserva.ambiente());
        int inicio = banco.update("""
                update oportunidade_trabalho set banner_solicitado_em = :agora
                 where id = :id and banner_solicitado_em is null and banner_url is null
                """, parametros);
        if (inicio == 0) {
            concluir(reserva, "HCTI_RESULTADO_INCERTO", null);
            return Optional.empty();
        }
        var trabalho = new Trabalho(conta, arte);
        return Optional.of(trabalho);
    }

    public void finalizar(Reserva reserva, String motivo, String url) {
        if (!fila.renovar(reserva)) return;
        concluir(reserva, motivo, url);
    }

    private void concluir(Reserva reserva, String motivo, String url) {
        var agora = relogio.instant();
        if (url != null) {
            banco.update("""
                    update oportunidade_trabalho set banner_url = :url
                    where id = :id and banner_url is null
                    """, Map.of("url", url, "id", reserva.oportunidade()));
        }
        boolean repetir = "HCTI_HTTP_429".equals(motivo) && reserva.tentativa() < config.maxTentativas();
        if (repetir) {
            banco.update("update oportunidade_trabalho set banner_solicitado_em = null where id = :id and banner_url is null",
                    Map.of("id", reserva.oportunidade()));
            fila.finalizar(reserva, AGENDADO, motivo, agora.plus(config.espera(reserva.tentativa(), true)));
            return;
        }
        var situacao = url != null ? EXECUTADO : "PERIODO_ENCERRADO".equals(motivo) ? EXPIRADO : FALHA;
        fila.finalizar(reserva, situacao, motivo, null);
        banco.update("""
                update servico_contratado set situacao_execucao = :situacao, motivo_execucao = :motivo,
                    atualizado_em = :agora, proxima_tentativa_em = null
                where id_oportunidade = :id and tipo_servico = 'BANNER' and situacao_pagamento = 'PAGO'
                  and situacao_execucao in ('PENDENTE','AGENDADO')
                """, Map.of("id", reserva.oportunidade(), "agora", Timestamp.from(agora),
                "situacao", situacao.name(), "motivo", motivo));
        if (situacao == FALHA) {
            LOG.warn("Falha na geração do banner. oportunidade={} servico={} tentativa={} motivo={}",
                    reserva.oportunidade(), reserva.id(), reserva.tentativa(), motivo);
        }
    }

    @PreAuthorize("@acessoAdministrativo.plataforma(authentication)")
    public void reprocessar(UUID id) {
        var parametros = Map.of("id", id, "ambiente", ambientes.atual().name(), "agora", Timestamp.from(relogio.instant()));
        var falhas = banco.queryForList("select s.id " + FilaServicosContratados.PAGAMENTO + """
                and o.id = :id and o.banner_url is null and s.tipo_servico = 'BANNER'
                and s.situacao_execucao = 'FALHA' and s.fim_em > :agora
                order by s.sequencia for update of s
                """, parametros, UUID.class);
        if (falhas.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Confira o ambiente, o pagamento, a vigência e a situação da geração.");
        }
        banco.update("update oportunidade_trabalho set banner_solicitado_em = null where id = :id and banner_url is null",
                parametros);
        banco.update("""
                update servico_contratado set situacao_execucao = 'AGENDADO', motivo_execucao = null,
                    tentativas = 0, proxima_tentativa_em = null, atualizado_em = :agora
                where id_oportunidade = :id and tipo_servico = 'BANNER' and situacao_pagamento = 'PAGO'
                    and situacao_execucao = 'FALHA'
                """, parametros);
        LOG.info("Reprocessamento administrativo do banner agendado. oportunidade={}", id);
    }
}
