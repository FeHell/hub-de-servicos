package br.com.hubdeservicos.controller.app;

import br.com.hubdeservicos.dto.app.OportunidadeAppDTO.OportunidadeDetalheBean;
import br.com.hubdeservicos.dto.app.OportunidadeAppDTO.OportunidadeListaBean;
import br.com.hubdeservicos.service.app.OportunidadeAppService;
import br.com.hubdeservicos.service.autenticacao.IdentidadeJwtVO;
import java.util.List;
import java.util.UUID;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping(OportunidadeAppController.ROTA)
public class OportunidadeAppController {
    public static final String ROTA = "/api/v1/app/oportunidades";

    private final OportunidadeAppService oportunidades;

    public OportunidadeAppController(OportunidadeAppService oportunidades) {
        this.oportunidades = oportunidades;
    }

    @GetMapping
    public ResponseEntity<List<OportunidadeListaBean>> listar(
            @AuthenticationPrincipal IdentidadeJwtVO identidade) {
        return resposta(oportunidades.listar(identidade));
    }

    @GetMapping("/{id}")
    public ResponseEntity<OportunidadeDetalheBean> consultar(
            @AuthenticationPrincipal IdentidadeJwtVO identidade, @PathVariable UUID id) {
        return resposta(oportunidades.consultar(identidade, id));
    }

    private static <T> ResponseEntity<T> resposta(T dados) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(dados);
    }
}
