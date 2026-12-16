package br.com.hubdeservicos.controller.webhook;

import br.com.hubdeservicos.service.app.PagamentoPixService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping(PagarmeWebhookController.ROTA)
public class PagarmeWebhookController {
    public static final String ROTA = "/api/v1/webhooks/pagar-me";

    private final PagamentoPixService pagamentos;

    public PagarmeWebhookController(PagamentoPixService pagamentos) {
        this.pagamentos = pagamentos;
    }

    @PostMapping("/pix")
    public ResponseEntity<Void> pix(@RequestBody(required = false) String corpo) {
        pagamentos.processarWebhook(corpo);
        return ResponseEntity.noContent().build();
    }
}
