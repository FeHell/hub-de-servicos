package br.com.hubdeservicos.service.administracao;

import br.com.hubdeservicos.common.StatusCadastro;
import br.com.hubdeservicos.dto.configuracao.ContratosConfiguracao.ServicoInfoBean;
import br.com.hubdeservicos.dto.configuracao.ContratosConfiguracao.ModoDesenvolvimentoBean;
import br.com.hubdeservicos.dto.configuracao.ContratosConfiguracao.MonitorServicosBean;
import br.com.hubdeservicos.dto.configuracao.ContratosConfiguracao.ParametrosAnuncioBean;
import br.com.hubdeservicos.dto.configuracao.CreditosHctiBean;
import br.com.hubdeservicos.service.configuracao.ClienteUsoHcti;
import br.com.hubdeservicos.entity.configuracao.ConfiguracaoSistemaEntity;
import br.com.hubdeservicos.service.configuracao.AmbienteServicosService;
import br.com.hubdeservicos.service.configuracao.MonitorServicosConfiguracaoService;
import br.com.hubdeservicos.service.configuracao.ParametrosAnuncioService;
import static br.com.hubdeservicos.service.configuracao.AmbienteServicosService.DEV_MODE;
import br.com.hubdeservicos.entity.configuracao.ServicoExterno;
import br.com.hubdeservicos.service.configuracao.ConfiguracoesExternasService;
import br.com.hubdeservicos.repository.configuracao.ConfiguracaoSistemaRepository;

import java.time.Clock;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;


@Service
@PreAuthorize("@acessoAdministrativo.plataforma(authentication)")
@Transactional(readOnly = true)
public class AdministracaoConfiguracaoService {

    private final ConfiguracaoSistemaRepository configuracoes;
    private final RegistroAdministrativo registro;
    private final Clock relogio;
    private final ConfiguracoesExternasService externas;
    private final ParametrosAnuncioService parametrosAnuncio;
    private final ClienteUsoHcti hcti;
    private final MonitorServicosConfiguracaoService monitorServicos;

    public AdministracaoConfiguracaoService(ConfiguracaoSistemaRepository configuracoes,
            RegistroAdministrativo registro, Clock relogio, ConfiguracoesExternasService externas,
            ParametrosAnuncioService parametrosAnuncio, ClienteUsoHcti hcti,
            MonitorServicosConfiguracaoService monitorServicos) {
        this.configuracoes = configuracoes;
        this.registro = registro;
        this.relogio = relogio;
        this.externas = externas;
        this.parametrosAnuncio = parametrosAnuncio;
        this.hcti = hcti;
        this.monitorServicos = monitorServicos;
    }

    public ModoDesenvolvimentoBean consultarModoDesenvolvimento() {
        String valor = configuracoes.buscarValor(DEV_MODE, StatusCadastro.ATIVO).orElse("");
        ModoDesenvolvimentoBean modoDesenvolvimentoPreparado = new ModoDesenvolvimentoBean();
        modoDesenvolvimentoPreparado
                .setDevMode(AmbienteServicosService.interpretar(valor) == AmbienteServicosService.Ambiente.DEV);
        return modoDesenvolvimentoPreparado;
    }

    @Transactional
    public ModoDesenvolvimentoBean alterarModoDesenvolvimento(boolean dev) {
        var entrada = configuracoes.findForUpdateByChave(DEV_MODE)
                .filter(item -> item.getStatus() == StatusCadastro.ATIVO).orElseThrow(() -> {
                    var responseStatusExceptionPreparado = new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                            "DEV_MODE indisponível.");
                    return responseStatusExceptionPreparado;
                });
        String valor = Boolean.toString(dev);
        if (!valor.equals(entrada.getValor())) {
            entrada.atualizarValor(valor, relogio.instant());
            registro.registrarAlteracaoServico(entrada.getId(), "SISTEMA", DEV_MODE);
        }
        ModoDesenvolvimentoBean modoDesenvolvimentoPreparado2 = new ModoDesenvolvimentoBean();
        modoDesenvolvimentoPreparado2.setDevMode(dev);
        return modoDesenvolvimentoPreparado2;
    }

    public MonitorServicosBean consultarMonitorServicos() {
        return monitorServicos.consultar();
    }

    @Transactional
    public MonitorServicosBean alterarMonitorServicos(boolean ativo) {
        monitorServicos.alterar(ativo).ifPresent(entrada ->
                registro.registrarAlteracaoServico(entrada.getId(), "SISTEMA",
                        MonitorServicosConfiguracaoService.CHAVE));
        return monitorServicos.consultar();
    }

    public List<ServicoInfoBean> listarServicos() {
        return Arrays.stream(ServicoExterno.values()).map(externas::consultar).toList();
    }

    public ServicoInfoBean consultarServico(ServicoExterno servico) {
        return externas.consultar(servico);
    }

    @Transactional
    public ServicoInfoBean atualizarServico(ServicoExterno servico, Map<String, String> valores) {
        for (var alterada : externas.atualizar(servico, valores)) {
            registro.registrarAlteracaoServico(alterada.getId(), servico.name(), alterada.getChave());
        }
        return externas.consultar(servico);
    }

    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    public CreditosHctiBean consultarCreditosHcti(AmbienteServicosService.Ambiente ambiente) {
        var configuracao = externas.lerHcti(ambiente);
        return hcti.consultar(configuracao);
    }

    public ParametrosAnuncioBean consultarParametrosAnuncio() {
        return parametrosAnuncio.consultar();
    }

    @Transactional
    public ParametrosAnuncioBean atualizarParametrosAnuncio(ParametrosAnuncioBean dados) {
        Set<ConfiguracaoSistemaEntity> alteradas = parametrosAnuncio.atualizar(dados);
        for (var alterada : alteradas) {
            registro.registrarAlteracaoServico(alterada.getId(), ParametrosAnuncioService.SERVICO,
                    alterada.getChave());
        }
        return parametrosAnuncio.consultar();
    }

}
