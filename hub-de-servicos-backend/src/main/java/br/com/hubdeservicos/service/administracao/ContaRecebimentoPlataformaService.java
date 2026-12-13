package br.com.hubdeservicos.service.administracao;

import br.com.hubdeservicos.dto.configuracao.ContaRecebimentoPlataformaBean;
import br.com.hubdeservicos.dto.app.ContratosPerfilApp.OpcaoMunicipioBean;
import br.com.hubdeservicos.dto.credenciamento.ContratosCredenciamento.CompletudeBean;
import br.com.hubdeservicos.dto.credenciamento.ContratosCredenciamento.DadosBean;
import br.com.hubdeservicos.dto.credenciamento.ContratosCredenciamento.ErroRecebedor;
import br.com.hubdeservicos.dto.credenciamento.ContratosCredenciamento.StatusPagarme;
import br.com.hubdeservicos.dto.credenciamento.PagarmeRecebedorBean.UnidadeMonetaria;
import br.com.hubdeservicos.entity.credenciamento.TentativaRecebedorEntity.Operacao;
import br.com.hubdeservicos.service.configuracao.AmbienteServicosService.Ambiente;
import br.com.hubdeservicos.service.credenciamento.AutenticacaoPagarme;
import br.com.hubdeservicos.service.credenciamento.ClienteRecebedorPagarme;
import br.com.hubdeservicos.service.credenciamento.ClienteRecebedorPagarme.ResultadoBean;
import br.com.hubdeservicos.service.credenciamento.MapeadorPagarme;
import br.com.hubdeservicos.service.credenciamento.ValidacaoCredenciamento;
import br.com.hubdeservicos.service.app.PerfilAppService;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.web.ErrorResponseException;
import org.springframework.web.server.ResponseStatusException;

@Service
@PreAuthorize("@acessoAdministrativo.plataforma(authentication)")
public class ContaRecebimentoPlataformaService {
    private final ContaRecebimentoPlataformaPersistencia persistencia;
    private final AutenticacaoPagarme autenticacao;
    private final ClienteRecebedorPagarme cliente;
    private final MapeadorPagarme mapeador;
    private final ValidacaoCredenciamento validacao;
    private final RegistroAdministrativo auditoria;
    private final ObjectMapper json;
    private final PerfilAppService perfil;

    public ContaRecebimentoPlataformaService(ContaRecebimentoPlataformaPersistencia persistencia,
            AutenticacaoPagarme autenticacao, ClienteRecebedorPagarme cliente, MapeadorPagarme mapeador,
            ValidacaoCredenciamento validacao, RegistroAdministrativo auditoria, ObjectMapper json,
            PerfilAppService perfil) {
        this.persistencia = persistencia;
        this.autenticacao = autenticacao;
        this.cliente = cliente;
        this.mapeador = mapeador;
        this.validacao = validacao;
        this.auditoria = auditoria;
        this.json = json;
        this.perfil = perfil;
    }

    public ContaRecebimentoPlataformaBean consultar(Ambiente ambiente) {
        return persistencia.consultar(ambiente);
    }

    public List<OpcaoMunicipioBean> pesquisarMunicipios(String nome) {
        return perfil.pesquisarMunicipios(nome);
    }

    public ContaRecebimentoPlataformaBean salvar(Ambiente ambiente, DadosBean dados) {
        validar(dados);
        var conta = autenticacao.selecionarConta(ambiente);
        var anterior = persistencia.snapshot(ambiente);
        String idExistente = anterior.entidade().getIdRecebedor();
        if (idExistente != null) {
            if (anterior.entidade().getStatusProvedor() != StatusPagarme.ACTIVE) {
                throw new ResponseStatusException(HttpStatus.CONFLICT,
                        "A Pagar.me permite alterar os dados bancários depois da aprovação. Consulte a situação antes de editar.");
            }
            if (!mesmaIdentificacao(anterior.dados(), dados)) {
                throw new ResponseStatusException(HttpStatus.CONFLICT,
                        "A Pagar.me não permite alterar os dados cadastrais já aprovados por esta operação. Para trocar o titular, desvincule a conta e cadastre outra.");
            }
        }

        var inicio = persistencia.iniciar(ambiente, dados);
        var payload = mapeador.preparar(dados, UnidadeMonetaria.CENTAVOS, inicio.idRegistro(), inicio.codigo());
        ResultadoBean resultado = inicio.idRecebedor() == null
                ? cliente.criar(conta, payload, inicio.tentativa())
                : cliente.alterar(conta, inicio.idRecebedor(), payload, Operacao.ATUALIZACAO_BANCARIA,
                        inicio.tentativa());
        var resposta = persistencia.finalizar(ambiente, inicio.tentativa(), resultado.getId(), resultado.getStatus(),
                resultado.getErro(), juntarCampos(resultado.getCampos()),
                resultado.getErro() == ErroRecebedor.RESPOSTA_INDETERMINADA);
        auditoria.registrar("ALTERAR_CONTA_RECEBIMENTO_PLATAFORMA", "stone_conta_recebimento_plataforma", null,
                inicio.idRegistro());
        return resposta;
    }

    public ContaRecebimentoPlataformaBean consultarAndamento(Ambiente ambiente) {
        var snapshot = persistencia.snapshot(ambiente);
        var entidade = snapshot.entidade();
        if (entidade.getIdRecebedor() == null && entidade.getTentativa() == null) {
            return persistencia.consultar(ambiente);
        }
        var conta = autenticacao.selecionarConta(ambiente);
        var resultado = cliente.consultar(conta, entidade.codigoPagarme(), entidade.getIdRecebedor());
        if (resultado.getId() == null) {
            return persistencia.consultar(ambiente);
        }
        ContaRecebimentoPlataformaBean resposta;
        if (entidade.getIdRecebedor() == null) {
            resposta = persistencia.finalizar(ambiente, entidade.getTentativa(), resultado.getId(),
                    resultado.getStatus(), null, null, false);
            auditoria.registrar("CONFIRMAR_CONTA_RECEBIMENTO_PLATAFORMA", "stone_conta_recebimento_plataforma",
                    null, entidade.getIdRegistro());
        } else {
            resposta = persistencia.atualizarStatus(ambiente, resultado.getId(), resultado.getStatus());
        }
        return resposta;
    }

    public ContaRecebimentoPlataformaBean excluir(Ambiente ambiente) {
        var snapshot = persistencia.snapshot(ambiente);
        var resposta = persistencia.excluir(ambiente);
        auditoria.registrar("DESVINCULAR_CONTA_RECEBIMENTO_PLATAFORMA", "stone_conta_recebimento_plataforma",
                null, snapshot.entidade().getIdRegistro());
        return resposta;
    }

    private void validar(DadosBean dados) {
        CompletudeBean completude = validacao.avaliar(dados);
        if (!completude.getApto()) {
            var problema = ProblemDetail.forStatusAndDetail(HttpStatus.UNPROCESSABLE_ENTITY,
                    "Resolva as pendências do cadastro da conta de recebimentos.");
            problema.setProperty("completude", completude);
            throw new ErrorResponseException(HttpStatus.UNPROCESSABLE_ENTITY, problema, null);
        }
    }

    private boolean mesmaIdentificacao(DadosBean atual, DadosBean novo) {
        if (atual == null || novo == null) {
            return false;
        }
        ObjectNode primeiro = json.valueToTree(atual);
        ObjectNode segundo = json.valueToTree(novo);
        primeiro.remove("contaBancaria");
        segundo.remove("contaBancaria");
        return equivalentes(primeiro, segundo);
    }

    private static boolean equivalentes(JsonNode primeiro, JsonNode segundo) {
        if (primeiro.isNumber() && segundo.isNumber()) {
            return primeiro.decimalValue().compareTo(segundo.decimalValue()) == 0;
        }
        if (primeiro.isObject() && segundo.isObject()) {
            if (primeiro.size() != segundo.size()) {
                return false;
            }
            var campos = primeiro.fieldNames();
            while (campos.hasNext()) {
                String campo = campos.next();
                if (!segundo.has(campo) || !equivalentes(primeiro.get(campo), segundo.get(campo))) {
                    return false;
                }
            }
            return true;
        }
        if (primeiro.isArray() && segundo.isArray()) {
            if (primeiro.size() != segundo.size()) {
                return false;
            }
            for (int indice = 0; indice < primeiro.size(); indice++) {
                if (!equivalentes(primeiro.get(indice), segundo.get(indice))) {
                    return false;
                }
            }
            return true;
        }
        return primeiro.equals(segundo);
    }

    private static String juntarCampos(List<String> campos) {
        return campos == null || campos.isEmpty() ? null : String.join(",", campos);
    }

}
