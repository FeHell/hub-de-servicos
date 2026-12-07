package br.com.hubdeservicos.controller.administracao;

import static br.com.hubdeservicos.dto.marketing.ContratosMarketing.*;

import br.com.hubdeservicos.dto.administracao.ContratosAdministrativos.PaginaBean;
import br.com.hubdeservicos.entity.marketing.PublicoMarketing;
import br.com.hubdeservicos.service.autenticacao.IdentidadeJwtVO;
import br.com.hubdeservicos.service.marketing.AdministracaoMarketingService;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Size;
import java.util.UUID;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@Validated
@RequestMapping("/api/v1/admin/marketing/mensagens")
@SecurityRequirement(name = "bearer")
@Tag(name = "Marketing e notificações push")
public class AdministracaoMarketingController {
    private final AdministracaoMarketingService marketing;

    public AdministracaoMarketingController(AdministracaoMarketingService marketing) {
        this.marketing = marketing;
    }

    @GetMapping
    public ResponseEntity<PaginaBean<MensagemInfoBean>> pesquisar(
            @RequestParam(defaultValue = "") @Size(max = 160) String texto,
            @RequestParam(required = false) PublicoMarketing publico,
            @RequestParam(defaultValue = "0") int pagina,
            @RequestParam(defaultValue = "20") int tamanho) {
        return semCache(marketing.pesquisar(texto, publico, pagina, tamanho));
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ResponseEntity<MensagemInfoBean> criar(@AuthenticationPrincipal IdentidadeJwtVO identidade,
            @Valid @RequestBody AtualizarMensagemBean dados) {
        return ResponseEntity.status(HttpStatus.CREATED).cacheControl(CacheControl.noStore())
                .body(marketing.criar(identidade.getIdUsuario(), dados));
    }

    @GetMapping("/{id}")
    public ResponseEntity<MensagemInfoBean> consultar(@PathVariable UUID id) {
        return semCache(marketing.consultar(id));
    }

    @PutMapping("/{id}")
    public ResponseEntity<MensagemInfoBean> atualizar(@PathVariable UUID id,
            @Valid @RequestBody AtualizarMensagemBean dados) {
        return semCache(marketing.atualizar(id, dados));
    }

    @GetMapping("/{id}/disparos")
    public ResponseEntity<PaginaBean<DisparoInfoBean>> historico(@PathVariable UUID id,
            @RequestParam(defaultValue = "0") int pagina, @RequestParam(defaultValue = "10") int tamanho) {
        return semCache(marketing.historico(id, pagina, tamanho));
    }

    @PostMapping("/{id}/disparos")
    public ResponseEntity<DisparoInfoBean> disparar(@PathVariable UUID id,
            @AuthenticationPrincipal IdentidadeJwtVO identidade) {
        return semCache(marketing.disparar(id, identidade.getIdUsuario()));
    }

    private static <T> ResponseEntity<T> semCache(T dados) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(dados);
    }
}
