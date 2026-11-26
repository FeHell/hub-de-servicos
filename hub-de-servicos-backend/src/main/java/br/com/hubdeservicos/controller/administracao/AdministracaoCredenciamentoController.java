package br.com.hubdeservicos.controller.administracao;

import br.com.hubdeservicos.dto.administracao.ContratosAdministrativos.PaginaBean;
import br.com.hubdeservicos.dto.credenciamento.ContratosCredenciamento.CredenciamentoBean;
import br.com.hubdeservicos.dto.credenciamento.ContratosCredenciamento.CredenciamentoResumoBean;
import br.com.hubdeservicos.dto.credenciamento.ContratosCredenciamento.DadosBean;
import br.com.hubdeservicos.dto.credenciamento.ContratosCredenciamento.ConfirmacaoAlteracao;
import br.com.hubdeservicos.dto.credenciamento.ContratosCredenciamento.RecebedorBean;
import br.com.hubdeservicos.dto.credenciamento.ContratosCredenciamento.SubmissaoAdministrativaBean;
import br.com.hubdeservicos.dto.credenciamento.PagarmeRecebedorBean.UnidadeMonetaria;
import br.com.hubdeservicos.service.credenciamento.CredenciamentoService;
import br.com.hubdeservicos.service.credenciamento.CredenciamentoService.PreviaBean;
import br.com.hubdeservicos.service.credenciamento.DiagnosticoRecebedorService;
import br.com.hubdeservicos.service.credenciamento.DiagnosticoRecebedorService.ResumoBean;
import br.com.hubdeservicos.service.credenciamento.RecebedorStoneService;
import br.com.hubdeservicos.service.autenticacao.IdentidadeJwtVO;
import java.util.UUID;
import jakarta.validation.Valid;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/admin/credenciamentos")
public class AdministracaoCredenciamentoController {
    private final CredenciamentoService credenciamentos;
    private final DiagnosticoRecebedorService diagnosticos;
    private final RecebedorStoneService recebedores;

    public AdministracaoCredenciamentoController(CredenciamentoService credenciamentos,
            DiagnosticoRecebedorService diagnosticos, RecebedorStoneService recebedores) {
        this.credenciamentos = credenciamentos;
        this.diagnosticos = diagnosticos;
        this.recebedores = recebedores;
    }

    @GetMapping
    public ResponseEntity<PaginaBean<CredenciamentoResumoBean>> listar(
            @RequestParam(defaultValue = "0") int pagina, @RequestParam(defaultValue = "20") int tamanho,
            @RequestParam(defaultValue = "") String nome, @RequestParam(defaultValue = "") String telefone) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .body(credenciamentos.listarAdministrativo(pagina, tamanho, nome, telefone));
    }

    @GetMapping("/{id}")
    public ResponseEntity<CredenciamentoBean> consultar(@PathVariable UUID id) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(credenciamentos.consultarAdministrativo(id));
    }

    @PutMapping("/{id}")
    public ResponseEntity<CredenciamentoBean> atualizar(@AuthenticationPrincipal IdentidadeJwtVO operador,
            @PathVariable UUID id, @Valid @RequestBody DadosBean dados,
            @RequestHeader(name = "X-Versao-Credenciamento", required = false) Long versao,
            @RequestHeader(name = "X-Confirmar-Alteracao-Credenciamento", required = false) ConfirmacaoAlteracao confirmar) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .body(credenciamentos.atualizarAdministrativo(operador, id, dados, versao, confirmar));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> excluir(@AuthenticationPrincipal IdentidadeJwtVO operador, @PathVariable UUID id,
            @RequestHeader(name = "X-Versao-Credenciamento", required = false) Long versao) {
        credenciamentos.excluirAdministrativo(operador, id, versao);
        return ResponseEntity.status(HttpStatus.NO_CONTENT).cacheControl(CacheControl.noStore()).build();
    }

    @PostMapping("/{id}/submissao")
    public ResponseEntity<RecebedorBean> submeter(@AuthenticationPrincipal IdentidadeJwtVO operador,
            @PathVariable UUID id, @Valid @RequestBody SubmissaoAdministrativaBean pedido,
            @RequestHeader(name = "X-Versao-Credenciamento", required = false) Long versao) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .body(recebedores.enviarAdministrativo(operador, id, pedido.getAmbiente(), versao,
                        pedido.getTentativa()));
    }

    @GetMapping("/{id}/payload")
    public ResponseEntity<PreviaBean> preparar(@PathVariable UUID id, @RequestParam UnidadeMonetaria unidadeMonetaria) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .body(credenciamentos.preparar(id, unidadeMonetaria));
    }

    @GetMapping("/tentativas/{tentativa}/diagnostico")
    public ResponseEntity<ResumoBean> diagnostico(@PathVariable UUID tentativa) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(diagnosticos.consultar(tentativa));
    }
}
