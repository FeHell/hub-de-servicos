package br.com.hubdeservicos.entity.configuracao;

import br.com.hubdeservicos.dto.credenciamento.ContratosCredenciamento.ErroRecebedor;
import br.com.hubdeservicos.dto.credenciamento.ContratosCredenciamento.StatusPagarme;
import br.com.hubdeservicos.service.configuracao.AmbienteServicosService.Ambiente;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "stone_conta_recebimento_plataforma")
public class ContaRecebimentoPlataformaEntity {
    @Id
    @Enumerated(EnumType.STRING)
    @Column(name = "ambiente", nullable = false, length = 4)
    private Ambiente ambiente;

    @Column(name = "id_registro", nullable = false, unique = true)
    private UUID idRegistro;

    @Column(name = "dados_protegidos", columnDefinition = "text")
    private String dadosProtegidos;

    @Column(name = "id_recebedor", length = 128)
    private String idRecebedor;

    @Enumerated(EnumType.STRING)
    @Column(name = "situacao", nullable = false, length = 24)
    private SituacaoContaRecebimento situacao;

    @Enumerated(EnumType.STRING)
    @Column(name = "status_provedor", length = 20)
    private StatusPagarme statusProvedor;

    @Enumerated(EnumType.STRING)
    @Column(name = "erro_sanitizado", length = 40)
    private ErroRecebedor erro;

    @Column(name = "campos_recusados", length = 1000)
    private String camposRecusados;

    @Column(name = "tentativa_ref")
    private UUID tentativa;

    @Column(name = "data_criacao", nullable = false)
    private Instant criadoEm;

    @Column(name = "data_atualizacao", nullable = false)
    private Instant atualizadoEm;

    @Column(name = "excluido_em")
    private Instant excluidoEm;

    protected ContaRecebimentoPlataformaEntity() {
    }

    public void iniciar(UUID registro, String dados, UUID referencia, Instant agora) {
        if (situacao == SituacaoContaRecebimento.EXCLUIDO) {
            idRegistro = registro;
            criadoEm = agora;
            idRecebedor = null;
            statusProvedor = null;
            tentativa = null;
            excluidoEm = null;
        }
        dadosProtegidos = dados;
        tentativa = referencia;
        situacao = SituacaoContaRecebimento.EM_ANALISE;
        erro = null;
        camposRecusados = null;
        atualizadoEm = agora;
    }

    public void confirmar(String id, StatusPagarme status, Instant agora) {
        idRecebedor = id;
        statusProvedor = status;
        situacao = SituacaoContaRecebimento.CRIADO;
        erro = null;
        camposRecusados = null;
        atualizadoEm = agora;
    }

    public void atualizarStatus(StatusPagarme status, Instant agora) {
        statusProvedor = status;
        situacao = SituacaoContaRecebimento.CRIADO;
        atualizadoEm = agora;
    }

    public void registrarFalha(ErroRecebedor motivo, String campos, boolean indeterminado, Instant agora) {
        situacao = indeterminado ? SituacaoContaRecebimento.INDETERMINADO : SituacaoContaRecebimento.FALHA;
        erro = motivo;
        camposRecusados = campos == null || campos.isBlank() ? null : campos;
        atualizadoEm = agora;
    }

    public void excluir(Instant agora) {
        dadosProtegidos = null;
        idRecebedor = null;
        statusProvedor = null;
        tentativa = null;
        erro = null;
        camposRecusados = null;
        situacao = SituacaoContaRecebimento.EXCLUIDO;
        excluidoEm = agora;
        atualizadoEm = agora;
    }

    public Ambiente getAmbiente() { return ambiente; }
    public UUID getIdRegistro() { return idRegistro; }
    public String getDadosProtegidos() { return dadosProtegidos; }
    public String getIdRecebedor() { return idRecebedor; }
    public SituacaoContaRecebimento getSituacao() { return situacao; }
    public StatusPagarme getStatusProvedor() { return statusProvedor; }
    public ErroRecebedor getErro() { return erro; }
    public String getCamposRecusados() { return camposRecusados; }
    public UUID getTentativa() { return tentativa; }
    public Instant getCriadoEm() { return criadoEm; }
    public Instant getAtualizadoEm() { return atualizadoEm; }
    public Instant getExcluidoEm() { return excluidoEm; }

    public String codigoPagarme() {
        return "hub-" + ambiente.name().toLowerCase(java.util.Locale.ROOT) + "-" + idRegistro;
    }
}
