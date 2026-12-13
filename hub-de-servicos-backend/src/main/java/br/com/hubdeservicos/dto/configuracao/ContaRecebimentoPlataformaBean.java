package br.com.hubdeservicos.dto.configuracao;

import br.com.hubdeservicos.dto.credenciamento.ContratosCredenciamento.DadosBean;
import br.com.hubdeservicos.dto.credenciamento.ContratosCredenciamento.ErroRecebedor;
import br.com.hubdeservicos.dto.credenciamento.ContratosCredenciamento.StatusPagarme;
import br.com.hubdeservicos.entity.configuracao.SituacaoContaRecebimento;
import br.com.hubdeservicos.service.configuracao.AmbienteServicosService.Ambiente;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import java.time.Instant;
import java.util.List;

public class ContaRecebimentoPlataformaBean {
    private Ambiente ambiente;
    private SituacaoContaRecebimento situacao;
    private StatusPagarme statusProvedor;
    private ErroRecebedor erro;
    private List<String> camposRecusados = List.of();
    private String idRecebedor;
    private Instant atualizadoEm;
    private DadosBean dados;

    public ContaRecebimentoPlataformaBean() {
    }

    public Ambiente getAmbiente() { return ambiente; }
    public void setAmbiente(Ambiente ambiente) { this.ambiente = ambiente; }
    public SituacaoContaRecebimento getSituacao() { return situacao; }
    public void setSituacao(SituacaoContaRecebimento situacao) { this.situacao = situacao; }
    public StatusPagarme getStatusProvedor() { return statusProvedor; }
    public void setStatusProvedor(StatusPagarme statusProvedor) { this.statusProvedor = statusProvedor; }
    public ErroRecebedor getErro() { return erro; }
    public void setErro(ErroRecebedor erro) { this.erro = erro; }
    public List<String> getCamposRecusados() { return camposRecusados; }
    public void setCamposRecusados(List<String> camposRecusados) { this.camposRecusados = camposRecusados; }
    public String getIdRecebedor() { return idRecebedor; }
    public void setIdRecebedor(String idRecebedor) { this.idRecebedor = idRecebedor; }
    public Instant getAtualizadoEm() { return atualizadoEm; }
    public void setAtualizadoEm(Instant atualizadoEm) { this.atualizadoEm = atualizadoEm; }
    public DadosBean getDados() { return dados; }
    public void setDados(DadosBean dados) { this.dados = dados; }

    public boolean isAprovada() {
        return statusProvedor == StatusPagarme.ACTIVE;
    }

    @Override
    public String toString() {
        return "ContaRecebimentoPlataforma[ambiente=" + ambiente + ", situacao=" + situacao
                + ", statusProvedor=" + statusProvedor + "]";
    }

    public static final class Pedido {
        @Valid
        @NotNull
        private DadosBean dados;

        public Pedido() {
        }

        public DadosBean getDados() { return dados; }
        public void setDados(DadosBean dados) { this.dados = dados; }
    }
}
