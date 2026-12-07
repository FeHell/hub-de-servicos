package br.com.hubdeservicos.controller.app;

import br.com.hubdeservicos.dto.marketing.ContratosMarketing.RegistrarTokenPushBean;
import br.com.hubdeservicos.service.app.AutenticacaoAppService;
import br.com.hubdeservicos.service.autenticacao.AutenticacaoService;
import br.com.hubdeservicos.service.autenticacao.IdentidadeJwtVO;
import br.com.hubdeservicos.service.marketing.RegistroInstalacaoPushService;
import jakarta.validation.Valid;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping(NotificacoesAppController.ROTA)
public class NotificacoesAppController {
    public static final String ROTA = "/api/v1/app/notificacoes/fcm";

    private final AutenticacaoService autenticacao;
    private final RegistroInstalacaoPushService registros;

    public NotificacoesAppController(AutenticacaoService autenticacao, RegistroInstalacaoPushService registros) {
        this.autenticacao = autenticacao;
        this.registros = registros;
    }

    @PutMapping
    public ResponseEntity<Void> registrar(@AuthenticationPrincipal IdentidadeJwtVO identidade,
            @Valid @RequestBody RegistrarTokenPushBean dados) {
        var conta = autenticacao.consultarUsuario(AutenticacaoAppService.SLUG, identidade);
        registros.registrar(conta.getId(), conta.getIdAplicacao(), dados.token());
        return resposta();
    }

    @DeleteMapping
    public ResponseEntity<Void> desativar(@AuthenticationPrincipal IdentidadeJwtVO identidade,
            @Valid @RequestBody RegistrarTokenPushBean dados) {
        var conta = autenticacao.consultarUsuario(AutenticacaoAppService.SLUG, identidade);
        registros.desativar(conta.getId(), conta.getIdAplicacao(), dados.token());
        return resposta();
    }

    private static ResponseEntity<Void> resposta() {
        return ResponseEntity.noContent().cacheControl(CacheControl.noStore()).build();
    }
}
