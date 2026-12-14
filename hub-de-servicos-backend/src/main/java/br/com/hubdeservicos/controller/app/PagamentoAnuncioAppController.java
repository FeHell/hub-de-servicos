package br.com.hubdeservicos.controller.app;

import br.com.hubdeservicos.dto.app.PagamentoAnuncioDTO.Pedido;
import br.com.hubdeservicos.dto.app.PagamentoAnuncioDTO.Resposta;
import br.com.hubdeservicos.service.app.PagamentoAnuncioService;
import br.com.hubdeservicos.service.autenticacao.IdentidadeJwtVO;
import jakarta.validation.Valid;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping(PagamentoAnuncioAppController.ROTA)
public class PagamentoAnuncioAppController {
    public static final String ROTA = "/api/v1/app/anuncios/pagamentos";
    private static final Logger LOG = LoggerFactory.getLogger(PagamentoAnuncioAppController.class);

    private final PagamentoAnuncioService pagamentos;

    public PagamentoAnuncioAppController(PagamentoAnuncioService pagamentos) {
        this.pagamentos = pagamentos;
    }

    @PostMapping
    public ResponseEntity<Resposta> pagar(@AuthenticationPrincipal IdentidadeJwtVO identidade,
            @Valid @RequestBody Pedido pedido) {
        UUID referencia = pedido == null ? null : pedido.idempotencia();
        try {
            LOG.info("Recebida solicitação de pagamento de divulgação. referencia={}", referencia);
            return resposta(pagamentos.pagar(identidade, pedido));
        } catch (ResponseStatusException erro) {
            HttpStatusCode status = erro.getStatusCode();
            LOG.warn("Solicitação de pagamento recusada pelo backend. referencia={} http={} detalhe={}",
                    referencia, status.value(), erro.getReason(), erro);
            throw erro;
        } catch (RuntimeException erro) {
            LOG.error("Erro não tratado ao processar pagamento de divulgação. referencia={}", referencia, erro);
            throw erro;
        }
    }

    @GetMapping("/{id}")
    public ResponseEntity<Resposta> consultar(@AuthenticationPrincipal IdentidadeJwtVO identidade,
            @PathVariable UUID id) {
        try {
            return resposta(pagamentos.consultar(identidade, id));
        } catch (ResponseStatusException erro) {
            LOG.warn("Consulta de pagamento recusada pelo backend. referencia={} http={} detalhe={}",
                    id, erro.getStatusCode().value(), erro.getReason(), erro);
            throw erro;
        } catch (RuntimeException erro) {
            LOG.error("Erro não tratado ao consultar pagamento de divulgação. referencia={}", id, erro);
            throw erro;
        }
    }

    private static ResponseEntity<Resposta> resposta(Resposta dados) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(dados);
    }
}
