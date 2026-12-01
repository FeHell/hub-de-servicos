package br.com.hubdeservicos.controller.app;

import br.com.hubdeservicos.dto.cartao.CartoesTokenizacaoDTO.AdicionarDTO;
import br.com.hubdeservicos.dto.cartao.CartoesTokenizacaoDTO.CartaoResumoDTO;
import br.com.hubdeservicos.dto.cartao.CartoesTokenizacaoDTO.ConfiguracaoDTO;
import br.com.hubdeservicos.service.autenticacao.IdentidadeJwtVO;
import br.com.hubdeservicos.service.app.CartoesAppService;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping(CartoesAppController.ROTA)
public class CartoesAppController {
    public static final String ROTA = "/api/v1/app/cartoes";
    private final CartoesAppService cartoes;

    public CartoesAppController(CartoesAppService cartoes) {
        this.cartoes = cartoes;
    }

    @GetMapping("/configuracao")
    public ResponseEntity<ConfiguracaoDTO> configuracao(@AuthenticationPrincipal IdentidadeJwtVO identidade) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(cartoes.configuracao(identidade));
    }

    @GetMapping
    public ResponseEntity<List<CartaoResumoDTO>> listar(@AuthenticationPrincipal IdentidadeJwtVO identidade) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(cartoes.listar(identidade));
    }

    @PostMapping
    public ResponseEntity<List<CartaoResumoDTO>> adicionar(@AuthenticationPrincipal IdentidadeJwtVO identidade,
            @Valid @RequestBody AdicionarDTO dados) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(cartoes.adicionar(identidade, dados));
    }

    @DeleteMapping("/{idCartao}")
    public ResponseEntity<List<CartaoResumoDTO>> excluir(@AuthenticationPrincipal IdentidadeJwtVO identidade,
            @PathVariable String idCartao) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(cartoes.excluir(identidade, idCartao));
    }
}
