package br.com.hubdeservicos.controller.administracao;

import br.com.hubdeservicos.dto.administracao.ContratosAdministrativos.PaginaBean;
import br.com.hubdeservicos.dto.marketing.OportunidadeAdminDTO.OportunidadeDetalheBean;
import br.com.hubdeservicos.dto.marketing.OportunidadeAdminDTO.OportunidadeListaBean;
import br.com.hubdeservicos.entity.app.ModalidadeJornada;
import br.com.hubdeservicos.entity.app.SituacaoExecucaoServico;
import br.com.hubdeservicos.entity.app.TipoServicoContratado;
import br.com.hubdeservicos.service.marketing.AdministracaoOportunidadeService;
import br.com.hubdeservicos.service.agendamento.ExecucaoBanner;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;
import java.util.UUID;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@Validated
@RequestMapping(AdministracaoOportunidadeController.ROTA)
@SecurityRequirement(name = "bearer")
@Tag(name = "Marketing e notificações push")
public class AdministracaoOportunidadeController {
    public static final String ROTA = "/api/v1/admin/marketing/oportunidades";

    private final AdministracaoOportunidadeService oportunidades;
    private final ExecucaoBanner banners;

    public AdministracaoOportunidadeController(AdministracaoOportunidadeService oportunidades, ExecucaoBanner banners) {
        this.oportunidades = oportunidades;
        this.banners = banners;
    }

    @PostMapping("/{id}/banner/reprocessar")
    public ResponseEntity<Void> reprocessarBanner(@PathVariable UUID id) {
        banners.reprocessar(id);
        return ResponseEntity.noContent().cacheControl(CacheControl.noStore()).build();
    }

    @GetMapping
    public ResponseEntity<PaginaBean<OportunidadeListaBean>> pesquisar(
            @RequestParam(defaultValue = "") @Size(max = 160) String empresa,
            @RequestParam(defaultValue = "") @Size(max = 160) String vaga,
            @RequestParam(required = false) TipoServicoContratado tipoServico,
            @RequestParam(required = false) SituacaoExecucaoServico situacaoExecucao,
            @RequestParam(required = false) ModalidadeJornada modalidade,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate criadoDe,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate criadoAte,
            @RequestParam(defaultValue = "0") int pagina,
            @RequestParam(defaultValue = "20") int tamanho) {
        return semCache(oportunidades.pesquisar(empresa, vaga, tipoServico, situacaoExecucao,
                modalidade, criadoDe, criadoAte, pagina, tamanho));
    }

    @GetMapping("/{id}")
    public ResponseEntity<OportunidadeDetalheBean> consultar(@PathVariable UUID id) {
        return semCache(oportunidades.consultar(id));
    }

    @PostMapping("/{id}/estorno")
    public ResponseEntity<OportunidadeDetalheBean> estornar(@PathVariable UUID id) {
        return semCache(oportunidades.estornar(id));
    }

    private static <T> ResponseEntity<T> semCache(T dados) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(dados);
    }
}
