package br.com.hubdeservicos.controller.app;

import br.com.hubdeservicos.dto.configuracao.ContratosConfiguracao.ParametrosAnuncioBean;
import br.com.hubdeservicos.service.app.AutenticacaoAppService;
import br.com.hubdeservicos.service.autenticacao.AutenticacaoService;
import br.com.hubdeservicos.service.autenticacao.IdentidadeJwtVO;
import br.com.hubdeservicos.service.configuracao.ParametrosAnuncioService;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping(ParametrosAnuncioAppController.ROTA)
public class ParametrosAnuncioAppController {
    public static final String ROTA = "/api/v1/app/anuncios";

    private final AutenticacaoService autenticacao;
    private final ParametrosAnuncioService parametros;

    public ParametrosAnuncioAppController(AutenticacaoService autenticacao, ParametrosAnuncioService parametros) {
        this.autenticacao = autenticacao;
        this.parametros = parametros;
    }

    @GetMapping("/configuracao")
    public ResponseEntity<ParametrosAnuncioBean> consultar(@AuthenticationPrincipal IdentidadeJwtVO identidade) {
        autenticacao.consultarUsuario(AutenticacaoAppService.SLUG, identidade);
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(parametros.consultar());
    }
}
