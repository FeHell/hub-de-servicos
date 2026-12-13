package br.com.hubdeservicos.controller.administracao;

import br.com.hubdeservicos.dto.app.ContratosPerfilApp.OpcaoMunicipioBean;
import br.com.hubdeservicos.dto.configuracao.ContaRecebimentoPlataformaBean;
import br.com.hubdeservicos.service.administracao.ContaRecebimentoPlataformaService;
import br.com.hubdeservicos.service.configuracao.AmbienteServicosService.Ambiente;
import jakarta.validation.constraints.Size;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import java.util.List;

@RestController
@RequestMapping("/api/v1/admin/configuracoes/stone/contas-recebimento")
@SecurityRequirement(name = "bearer")
@Tag(name = "Configurações do sistema")
public class AdministracaoContaRecebimentoPlataformaController {
    private final ContaRecebimentoPlataformaService contas;

    public AdministracaoContaRecebimentoPlataformaController(ContaRecebimentoPlataformaService contas) {
        this.contas = contas;
    }

    @GetMapping("/{ambiente}")
    public ResponseEntity<ContaRecebimentoPlataformaBean> consultar(@PathVariable Ambiente ambiente) {
        return semCache(contas.consultar(ambiente));
    }

    @GetMapping("/municipios")
    public ResponseEntity<List<OpcaoMunicipioBean>> pesquisarMunicipios(
            @RequestParam @Size(max = 120) String nome) {
        return semCache(contas.pesquisarMunicipios(nome));
    }

    @PutMapping("/{ambiente}")
    public ResponseEntity<ContaRecebimentoPlataformaBean> salvar(@PathVariable Ambiente ambiente,
            @Valid @RequestBody ContaRecebimentoPlataformaBean.Pedido pedido) {
        return semCache(contas.salvar(ambiente, pedido.getDados()));
    }

    @PostMapping("/{ambiente}/consulta")
    public ResponseEntity<ContaRecebimentoPlataformaBean> consultarAndamento(@PathVariable Ambiente ambiente) {
        return semCache(contas.consultarAndamento(ambiente));
    }

    @DeleteMapping("/{ambiente}")
    public ResponseEntity<ContaRecebimentoPlataformaBean> excluir(@PathVariable Ambiente ambiente) {
        return semCache(contas.excluir(ambiente));
    }

    private static <T> ResponseEntity<T> semCache(T dados) {
        return ResponseEntity.status(HttpStatus.OK).cacheControl(CacheControl.noStore()).body(dados);
    }
}
