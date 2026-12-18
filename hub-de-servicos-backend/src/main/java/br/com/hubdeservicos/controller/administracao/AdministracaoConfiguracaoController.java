package br.com.hubdeservicos.controller.administracao;

import java.util.List;

import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import br.com.hubdeservicos.dto.configuracao.ContratosConfiguracao.AtualizarServicoBean;
import br.com.hubdeservicos.dto.configuracao.ContratosConfiguracao.ModoDesenvolvimentoBean;
import br.com.hubdeservicos.dto.configuracao.ContratosConfiguracao.MonitorServicosBean;
import br.com.hubdeservicos.dto.configuracao.ContratosConfiguracao.ServicoInfoBean;
import br.com.hubdeservicos.dto.configuracao.ContratosConfiguracao.ParametrosAnuncioBean;
import br.com.hubdeservicos.entity.configuracao.ServicoExterno;
import br.com.hubdeservicos.dto.configuracao.CreditosHctiBean;
import br.com.hubdeservicos.service.configuracao.AmbienteServicosService.Ambiente;
import br.com.hubdeservicos.service.administracao.AdministracaoConfiguracaoService;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/v1/admin/configuracoes")
@SecurityRequirement(name = "bearer")
@Tag(name = "Configurações do sistema")
public class AdministracaoConfiguracaoController {

    private final AdministracaoConfiguracaoService administracao;

    public AdministracaoConfiguracaoController(AdministracaoConfiguracaoService administracao) {
        this.administracao = administracao;
    }

    @GetMapping("/dev-mode")
    public ResponseEntity<ModoDesenvolvimentoBean> consultarModoDesenvolvimento() {
        return semCache(administracao.consultarModoDesenvolvimento());
    }

    @PutMapping("/dev-mode")
    public ResponseEntity<ModoDesenvolvimentoBean> alterarModoDesenvolvimento(
            @Valid @RequestBody ModoDesenvolvimentoBean dados) {
        return semCache(administracao.alterarModoDesenvolvimento(dados.getDevMode()));
    }

    @GetMapping("/monitor-servicos")
    public ResponseEntity<MonitorServicosBean> consultarMonitorServicos() {
        return semCache(administracao.consultarMonitorServicos());
    }

    @PutMapping("/monitor-servicos")
    public ResponseEntity<MonitorServicosBean> alterarMonitorServicos(
            @Valid @RequestBody MonitorServicosBean dados) {
        return semCache(administracao.alterarMonitorServicos(dados.getAtivo()));
    }

    @GetMapping("/servicos")
    public ResponseEntity<List<ServicoInfoBean>> listarServicos() {
        return semCache(administracao.listarServicos());
    }

    @GetMapping("/servicos/{servico}")
    public ResponseEntity<ServicoInfoBean> consultarServico(@PathVariable ServicoExterno servico) {
        return semCache(administracao.consultarServico(servico));
    }

    @PutMapping("/servicos/{servico}")
    public ResponseEntity<ServicoInfoBean> atualizarServico(@PathVariable ServicoExterno servico,
            @Valid @RequestBody AtualizarServicoBean dados) {
        return semCache(administracao.atualizarServico(servico, dados.getValores()));
    }

    @GetMapping("/servicos/HTML_CSS_TO_IMAGE/{ambiente}/creditos")
    public ResponseEntity<CreditosHctiBean> consultarCreditosHcti(@PathVariable Ambiente ambiente) {
        return semCache(administracao.consultarCreditosHcti(ambiente));
    }

    @GetMapping("/anuncios")
    public ResponseEntity<ParametrosAnuncioBean> consultarParametrosAnuncio() {
        return semCache(administracao.consultarParametrosAnuncio());
    }

    @PutMapping("/anuncios")
    public ResponseEntity<ParametrosAnuncioBean> atualizarParametrosAnuncio(
            @Valid @RequestBody ParametrosAnuncioBean dados) {
        return semCache(administracao.atualizarParametrosAnuncio(dados));
    }

    private static <T> ResponseEntity<T> semCache(T dados) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(dados);
    }
}
