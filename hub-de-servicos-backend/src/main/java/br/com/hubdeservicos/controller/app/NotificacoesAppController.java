package br.com.hubdeservicos.controller.app;

import br.com.hubdeservicos.dto.administracao.ContratosAdministrativos.PaginaBean;
import br.com.hubdeservicos.dto.marketing.ContratosMarketing.NotificacaoInfoBean;
import br.com.hubdeservicos.dto.marketing.ContratosMarketing.RegistrarTokenPushBean;
import br.com.hubdeservicos.service.app.AutenticacaoAppService;
import br.com.hubdeservicos.service.app.ConsultaNotificacoesAppService;
import br.com.hubdeservicos.service.autenticacao.AutenticacaoService;
import br.com.hubdeservicos.service.autenticacao.IdentidadeJwtVO;
import br.com.hubdeservicos.service.marketing.RegistroInstalacaoPushService;
import jakarta.validation.Valid;
import java.util.UUID;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@Validated
@RequestMapping(NotificacoesAppController.ROTA)
public class NotificacoesAppController {

    public static final String ROTA = "/api/v1/app/notificacoes";

    private final AutenticacaoService autenticacao;

    private final RegistroInstalacaoPushService registros;

    private final ConsultaNotificacoesAppService consulta;

    public NotificacoesAppController(AutenticacaoService autenticacao, RegistroInstalacaoPushService registros,
            ConsultaNotificacoesAppService consulta) {
        this.autenticacao = autenticacao;
        this.registros = registros;
        this.consulta = consulta;
    }

    @PutMapping("/fcm")
    public ResponseEntity<Void> registrar(@AuthenticationPrincipal IdentidadeJwtVO identidade,
            @Valid @RequestBody RegistrarTokenPushBean dados) {
        var conta = autenticacao.consultarUsuario(AutenticacaoAppService.SLUG, identidade);
        registros.registrar(conta.getId(), conta.getIdAplicacao(), dados.token());
        return resposta();
    }

    @DeleteMapping("/fcm")
    public ResponseEntity<Void> desativar(@AuthenticationPrincipal IdentidadeJwtVO identidade,
            @Valid @RequestBody RegistrarTokenPushBean dados) {
        var conta = autenticacao.consultarUsuario(AutenticacaoAppService.SLUG, identidade);
        registros.desativar(conta.getId(), conta.getIdAplicacao(), dados.token());
        return resposta();
    }

    @GetMapping
    public ResponseEntity<PaginaBean<NotificacaoInfoBean>> listar(@AuthenticationPrincipal IdentidadeJwtVO identidade,
            @RequestParam(defaultValue = "0") int pagina, @RequestParam(defaultValue = "20") int tamanho) {
        var conta = autenticacao.consultarUsuario(AutenticacaoAppService.SLUG, identidade);
        var resultado = consulta.listar(conta.getId(), conta.getIdAplicacao(), pagina, tamanho);
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(resultado);
    }

    @PutMapping("/{id}/leitura")
    public ResponseEntity<NotificacaoInfoBean> marcarLida(@AuthenticationPrincipal IdentidadeJwtVO identidade,
            @PathVariable UUID id) {
        var conta = autenticacao.consultarUsuario(AutenticacaoAppService.SLUG, identidade);
        var resultado = consulta.marcarLida(conta.getId(), conta.getIdAplicacao(), id);
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(resultado);
    }

    private static ResponseEntity<Void> resposta() {
        return ResponseEntity.noContent().cacheControl(CacheControl.noStore()).build();
    }
}
