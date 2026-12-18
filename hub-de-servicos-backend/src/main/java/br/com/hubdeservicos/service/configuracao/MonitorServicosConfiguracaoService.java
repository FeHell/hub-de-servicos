package br.com.hubdeservicos.service.configuracao;

import br.com.hubdeservicos.common.StatusCadastro;
import br.com.hubdeservicos.dto.configuracao.ContratosConfiguracao.MonitorServicosBean;
import br.com.hubdeservicos.entity.configuracao.ConfiguracaoSistemaEntity;
import br.com.hubdeservicos.repository.configuracao.ConfiguracaoSistemaRepository;
import java.time.Clock;
import java.util.Optional;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

/**
 * Ativação persistida do monitor de serviços contratados, controlada no painel
 * administrativo (mesmo padrão do {@code DEV_MODE}). O monitor consulta este
 * valor a cada ciclo; configuração ausente ou inválida significa desligado.
 */
@Service
@Transactional(readOnly = true)
public class MonitorServicosConfiguracaoService {
    public static final String CHAVE = "MONITOR_SERVICOS_ATIVO";

    private final ConfiguracaoSistemaRepository configuracoes;
    private final Clock relogio;

    public MonitorServicosConfiguracaoService(ConfiguracaoSistemaRepository configuracoes, Clock relogio) {
        this.configuracoes = configuracoes;
        this.relogio = relogio;
    }

    public boolean ativo() {
        return Boolean.parseBoolean(configuracoes.buscarValor(CHAVE, StatusCadastro.ATIVO).orElse(""));
    }

    public MonitorServicosBean consultar() {
        String valor = configuracoes.buscarValor(CHAVE, StatusCadastro.ATIVO)
                .orElseThrow(() -> indisponivel());
        if (!"true".equals(valor) && !"false".equals(valor)) {
            throw indisponivel();
        }
        var bean = new MonitorServicosBean();
        bean.setAtivo(Boolean.parseBoolean(valor));
        return bean;
    }

    @Transactional
    public Optional<ConfiguracaoSistemaEntity> alterar(boolean ativo) {
        var entrada = configuracoes.findForUpdateByChave(CHAVE)
                .filter(item -> item.getStatus() == StatusCadastro.ATIVO)
                .orElseThrow(() -> indisponivel());
        String valor = Boolean.toString(ativo);
        if (valor.equals(entrada.getValor())) {
            return Optional.empty();
        }
        entrada.atualizarValor(valor, relogio.instant());
        return Optional.of(entrada);
    }

    private static ResponseStatusException indisponivel() {
        return new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                "Configuração do monitor de serviços indisponível.");
    }
}
