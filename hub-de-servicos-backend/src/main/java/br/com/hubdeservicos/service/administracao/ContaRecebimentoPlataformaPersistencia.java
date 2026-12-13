package br.com.hubdeservicos.service.administracao;

import br.com.hubdeservicos.dto.credenciamento.ContratosCredenciamento.DadosBean;
import br.com.hubdeservicos.dto.credenciamento.ContratosCredenciamento.ErroRecebedor;
import br.com.hubdeservicos.dto.credenciamento.ContratosCredenciamento.StatusPagarme;
import br.com.hubdeservicos.dto.configuracao.ContaRecebimentoPlataformaBean;
import br.com.hubdeservicos.entity.configuracao.ContaRecebimentoPlataformaEntity;
import br.com.hubdeservicos.entity.configuracao.SituacaoContaRecebimento;
import br.com.hubdeservicos.repository.configuracao.ContaRecebimentoPlataformaRepository;
import br.com.hubdeservicos.service.configuracao.AmbienteServicosService.Ambiente;
import br.com.hubdeservicos.service.configuracao.ConfiguracoesExternasService;
import br.com.hubdeservicos.service.configuracao.CriptografiaCredenciais;
import br.com.hubdeservicos.service.configuracao.CriptografiaCredenciais.CredencialIndisponivel;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.Clock;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Component
public class ContaRecebimentoPlataformaPersistencia {
    private final ContaRecebimentoPlataformaRepository repositorio;
    private final ConfiguracoesExternasService configuracoes;
    private final CriptografiaCredenciais criptografia;
    private final ObjectMapper json;
    private final Clock relogio;
    private final RegistroAdministrativo auditoria;

    public ContaRecebimentoPlataformaPersistencia(ContaRecebimentoPlataformaRepository repositorio,
            ConfiguracoesExternasService configuracoes, CriptografiaCredenciais criptografia,
            ObjectMapper json, Clock relogio, RegistroAdministrativo auditoria) {
        this.repositorio = repositorio;
        this.configuracoes = configuracoes;
        this.criptografia = criptografia;
        this.json = json;
        this.relogio = relogio;
        this.auditoria = auditoria;
    }

    @Transactional(readOnly = true)
    public ContaRecebimentoPlataformaBean consultar(Ambiente ambiente) {
        var conta = carregar(ambiente);
        return resposta(conta, lerDados(conta));
    }

    @Transactional(readOnly = true)
    public Snapshot snapshot(Ambiente ambiente) {
        var conta = carregar(ambiente);
        return new Snapshot(conta, lerDados(conta));
    }

    @Transactional
    public Inicio iniciar(Ambiente ambiente, DadosBean dados) {
        var conta = bloquear(ambiente);
        if (conta.getSituacao() == SituacaoContaRecebimento.EM_ANALISE
                || conta.getSituacao() == SituacaoContaRecebimento.INDETERMINADO) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Consulte o andamento da tentativa existente antes de reenviar.");
        }
        if (conta.getIdRecebedor() != null && conta.getStatusProvedor() != StatusPagarme.ACTIVE) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "A Pagar.me ainda não permite alterar este recebedor. Consulte o andamento ou o suporte.");
        }
        UUID tentativa = UUID.randomUUID();
        UUID novoId = conta.getSituacao() == SituacaoContaRecebimento.EXCLUIDO ? UUID.randomUUID()
                : conta.getIdRegistro();
        String protegido = proteger(ambiente, novoId, dados);
        conta.iniciar(novoId, protegido, tentativa, relogio.instant());
        return new Inicio(novoId, tentativa, conta.codigoPagarme(), conta.getIdRecebedor());
    }

    @Transactional
    public ContaRecebimentoPlataformaBean finalizar(Ambiente ambiente, UUID tentativa,
            String idRecebedor, StatusPagarme status, ErroRecebedor erro, String camposRecusados,
            boolean indeterminado) {
        var conta = bloquear(ambiente);
        if (!tentativa.equals(conta.getTentativa())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "A tentativa foi substituída por outra operação.");
        }
        if (idRecebedor != null) {
            conta.confirmar(idRecebedor, status, relogio.instant());
            String principal = status == StatusPagarme.ACTIVE ? idRecebedor : null;
            auditarMudancaReferencia(ambiente, configuracoes.atualizarRecebedorPrincipal(ambiente, principal));
        } else {
            conta.registrarFalha(erro, camposRecusados, indeterminado, relogio.instant());
        }
        return resposta(conta, lerDados(conta));
    }

    @Transactional
    public ContaRecebimentoPlataformaBean atualizarStatus(Ambiente ambiente, String idRecebedor,
            StatusPagarme status) {
        var conta = bloquear(ambiente);
        if (idRecebedor != null && idRecebedor.equals(conta.getIdRecebedor()) && status != null) {
            conta.atualizarStatus(status, relogio.instant());
            String principal = status == StatusPagarme.ACTIVE ? idRecebedor : null;
            auditarMudancaReferencia(ambiente, configuracoes.atualizarRecebedorPrincipal(ambiente, principal));
        }
        return resposta(conta, lerDados(conta));
    }

    @Transactional
    public ContaRecebimentoPlataformaBean excluir(Ambiente ambiente) {
        var conta = bloquear(ambiente);
        conta.excluir(relogio.instant());
        auditarMudancaReferencia(ambiente, configuracoes.atualizarRecebedorPrincipal(ambiente, null));
        return resposta(conta, null);
    }

    private ContaRecebimentoPlataformaEntity carregar(Ambiente ambiente) {
        return repositorio.findById(ambiente).orElseThrow(() -> indisponivel(ambiente));
    }

    private ContaRecebimentoPlataformaEntity bloquear(Ambiente ambiente) {
        return repositorio.findForUpdate(ambiente).orElseThrow(() -> indisponivel(ambiente));
    }

    private static ResponseStatusException indisponivel(Ambiente ambiente) {
        return new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                "A configuração da conta de recebimentos não está disponível para " + ambiente + ".");
    }

    private void auditarMudancaReferencia(Ambiente ambiente,
            ConfiguracoesExternasService.AtualizacaoRecebedorPrincipal mudanca) {
        if (mudanca.alterada()) {
            String chave = ambiente == Ambiente.DEV ? "stone.dev.recipientMaster" : "stone.prod.recipientMaster";
            auditoria.registrarAlteracaoServico(mudanca.id(), "STONE", chave);
        }
    }

    private String proteger(Ambiente ambiente, UUID id, DadosBean dados) {
        try {
            return criptografia.criptografar(contexto(ambiente, id), json.writeValueAsString(dados));
        } catch (CredencialIndisponivel erro) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                    "Proteção dos dados cadastrais indisponível.");
        } catch (JsonProcessingException erro) {
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR,
                    "Não foi possível proteger os dados da conta.");
        }
    }

    private DadosBean lerDados(ContaRecebimentoPlataformaEntity conta) {
        if (conta.getDadosProtegidos() == null || conta.getSituacao() == SituacaoContaRecebimento.EXCLUIDO) {
            return null;
        }
        try {
            String jsonAberto = criptografia.descriptografar(contexto(conta.getAmbiente(), conta.getIdRegistro()),
                    conta.getDadosProtegidos());
            return json.readValue(jsonAberto, DadosBean.class);
        } catch (CredencialIndisponivel | JsonProcessingException erro) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                    "Dados protegidos da conta de recebimentos indisponíveis.");
        }
    }

    private static String contexto(Ambiente ambiente, UUID id) {
        return "conta-recebimento-plataforma:" + ambiente.name() + ":" + id;
    }

    private ContaRecebimentoPlataformaBean resposta(ContaRecebimentoPlataformaEntity conta, DadosBean dados) {
        ContaRecebimentoPlataformaBean bean = new ContaRecebimentoPlataformaBean();
        bean.setAmbiente(conta.getAmbiente());
        bean.setSituacao(conta.getSituacao());
        bean.setStatusProvedor(conta.getStatusProvedor());
        bean.setErro(conta.getErro());
        bean.setCamposRecusados(conta.getCamposRecusados() == null ? java.util.List.of()
                : java.util.List.of(conta.getCamposRecusados().split(",")));
        bean.setIdRecebedor(conta.getIdRecebedor());
        bean.setAtualizadoEm(conta.getAtualizadoEm());
        bean.setDados(dados);
        return bean;
    }

    public record Snapshot(ContaRecebimentoPlataformaEntity entidade, DadosBean dados) {
    }

    public record Inicio(UUID idRegistro, UUID tentativa, String codigo, String idRecebedor) {
    }
}
