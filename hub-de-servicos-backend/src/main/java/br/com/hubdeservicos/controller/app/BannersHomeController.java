package br.com.hubdeservicos.controller.app;

import br.com.hubdeservicos.service.app.BannersHomeService;
import br.com.hubdeservicos.service.autenticacao.IdentidadeJwtVO;
import java.util.UUID;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class BannersHomeController {
    public static final String ROTA = "/api/v1/app/home/banners";
    private final BannersHomeService banners;

    public BannersHomeController(BannersHomeService banners) {
        this.banners = banners;
    }

    @GetMapping(ROTA)
    public ResponseEntity<BannersHomeService.HomeBean> consultar(@AuthenticationPrincipal IdentidadeJwtVO identidade) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(banners.consultar(identidade));
    }

    @PutMapping(ROTA + "/{id}/visualizacao")
    public ResponseEntity<Void> visualizar(@AuthenticationPrincipal IdentidadeJwtVO identidade, @PathVariable UUID id) {
        banners.registrarVisualizacao(identidade, id);
        return ResponseEntity.noContent().cacheControl(CacheControl.noStore()).build();
    }
}
