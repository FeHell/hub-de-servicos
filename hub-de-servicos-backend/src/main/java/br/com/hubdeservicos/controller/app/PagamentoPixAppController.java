package br.com.hubdeservicos.controller.app;

import br.com.hubdeservicos.dto.app.PagamentoPixDTO.Pedido;
import br.com.hubdeservicos.dto.app.PagamentoPixDTO.Resposta;
import br.com.hubdeservicos.service.app.PagamentoPixService;
import br.com.hubdeservicos.service.autenticacao.IdentidadeJwtVO;
import jakarta.validation.Valid;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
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
@RequestMapping(PagamentoPixAppController.ROTA)
public class PagamentoPixAppController {
    public static final String ROTA = "/api/v1/app/anuncios/pagamentos/pix";
    private static final Logger LOG = LoggerFactory.getLogger(PagamentoPixAppController.class);

    private final PagamentoPixService pagamentos;

    public PagamentoPixAppController(PagamentoPixService pagamentos) {
        this.pagamentos = pagamentos;
    }

    @PostMapping
    public ResponseEntity<Resposta> gerar(@AuthenticationPrincipal IdentidadeJwtVO identidade,
            @Valid @RequestBody Pedido pedido) {
        UUID referencia = pedido == null ? null : pedido.idempotencia();
        try {
            LOG.info("Recebida solicitação de cobrança PIX. referencia={}", referencia);
            return resposta(pagamentos.gerar(identidade, pedido));
        } catch (ResponseStatusException erro) {
            LOG.warn("Solicitação de cobrança PIX recusada pelo backend. referencia={} http={} detalhe={}",
                    referencia, erro.getStatusCode().value(), erro.getReason());
            throw erro;
        } catch (RuntimeException erro) {
            LOG.error("Erro não tratado ao gerar cobrança PIX. referencia={}", referencia, erro);
            throw erro;
        }
    }

    @GetMapping("/{id}")
    public ResponseEntity<Resposta> consultar(@AuthenticationPrincipal IdentidadeJwtVO identidade,
            @PathVariable UUID id) {
        try {
            return resposta(pagamentos.consultar(identidade, id));
        } catch (ResponseStatusException erro) {
            LOG.warn("Consulta de cobrança PIX recusada pelo backend. referencia={} http={} detalhe={}",
                    id, erro.getStatusCode().value(), erro.getReason());
            throw erro;
        } catch (RuntimeException erro) {
            LOG.error("Erro não tratado ao consultar cobrança PIX. referencia={}", id, erro);
            throw erro;
        }
    }

    @GetMapping(value = "/{id}/qrcode", produces = {
            MediaType.IMAGE_PNG_VALUE, MediaType.IMAGE_JPEG_VALUE, "image/webp" })
    public ResponseEntity<byte[]> carregarQrCode(@AuthenticationPrincipal IdentidadeJwtVO identidade,
            @PathVariable UUID id) {
        try {
            var imagem = pagamentos.carregarImagemQrPix(identidade, id);
            return ResponseEntity.ok().contentType(imagem.tipo()).cacheControl(CacheControl.noStore())
                    .header("X-Content-Type-Options", "nosniff").body(imagem.bytes());
        } catch (ResponseStatusException erro) {
            LOG.warn("Carregamento de QR Code PIX recusado pelo backend. referencia={} http={} detalhe={}",
                    id, erro.getStatusCode().value(), erro.getReason());
            throw erro;
        } catch (RuntimeException erro) {
            LOG.error("Erro não tratado ao carregar QR Code PIX. referencia={}", id, erro);
            throw erro;
        }
    }

    @PostMapping("/{id}/cancelar")
    public ResponseEntity<Resposta> cancelar(@AuthenticationPrincipal IdentidadeJwtVO identidade,
            @PathVariable UUID id) {
        try {
            return resposta(pagamentos.cancelar(identidade, id));
        } catch (ResponseStatusException erro) {
            LOG.warn("Cancelamento de cobrança PIX recusado pelo backend. referencia={} http={} detalhe={}",
                    id, erro.getStatusCode().value(), erro.getReason());
            throw erro;
        } catch (RuntimeException erro) {
            LOG.error("Erro não tratado ao cancelar cobrança PIX. referencia={}", id, erro);
            throw erro;
        }
    }

    private static ResponseEntity<Resposta> resposta(Resposta dados) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(dados);
    }
}
