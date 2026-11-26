package br.com.hubdeservicos.service.credenciamento;

import io.swagger.v3.oas.annotations.media.Schema;

import java.util.Objects;

import br.com.hubdeservicos.dto.credenciamento.ContratosCredenciamento.CredenciamentoBean;
import br.com.hubdeservicos.dto.credenciamento.ContratosCredenciamento.CredenciamentoResumoBean;
import br.com.hubdeservicos.dto.credenciamento.ContratosCredenciamento.DadosBean;
import br.com.hubdeservicos.dto.credenciamento.ContratosCredenciamento.Modalidade;
import br.com.hubdeservicos.dto.credenciamento.ContratosCredenciamento.RecebedorBean;
import br.com.hubdeservicos.dto.credenciamento.ContratosCredenciamento.CompletudeBean;
import br.com.hubdeservicos.dto.credenciamento.ContratosCredenciamento.ConfirmacaoAlteracao;
import br.com.hubdeservicos.dto.credenciamento.ContratosCredenciamento.StatusPagarme;
import br.com.hubdeservicos.dto.administracao.ContratosAdministrativos.PaginaBean;
import br.com.hubdeservicos.dto.credenciamento.PagarmeRecebedorBean;
import br.com.hubdeservicos.dto.credenciamento.PagarmeRecebedorBean.UnidadeMonetaria;
import br.com.hubdeservicos.service.configuracao.AmbienteServicosService.Ambiente;
import br.com.hubdeservicos.entity.auditoria.AuditoriaEntity;
import br.com.hubdeservicos.entity.credenciamento.CredenciamentoEntity;
import br.com.hubdeservicos.entity.credenciamento.ProvedorCredenciamento;
import br.com.hubdeservicos.entity.credenciamento.RecebedorExternoEntity;
import br.com.hubdeservicos.entity.credenciamento.RecebedorExternoEntity.Chave;
import br.com.hubdeservicos.entity.usuario.PapelUsuario;
import br.com.hubdeservicos.repository.auditoria.AuditoriaRepository;
import br.com.hubdeservicos.repository.credenciamento.CredenciamentoRepository;
import br.com.hubdeservicos.repository.credenciamento.RecebedorExternoRepository;
import br.com.hubdeservicos.repository.usuario.UsuarioPermissaoPlataformaRepository;
import br.com.hubdeservicos.repository.usuario.UsuarioRepository;
import br.com.hubdeservicos.service.app.AutenticacaoAppService;
import br.com.hubdeservicos.service.autenticacao.AutenticacaoService;
import br.com.hubdeservicos.service.autenticacao.IdentidadeJwtVO;
import br.com.hubdeservicos.service.configuracao.CriptografiaCredenciais;
import br.com.hubdeservicos.service.configuracao.AmbienteServicosService;
import br.com.hubdeservicos.service.configuracao.CriptografiaCredenciais.CredencialIndisponivel;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.Clock;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.stereotype.Service;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.ErrorResponseException;

@Service
public class CredenciamentoService {
    private final CredenciamentoRepository registros;
    private final UsuarioRepository usuarios;
    private final UsuarioPermissaoPlataformaRepository permissoes;
    private final AutenticacaoService autenticacao;
    private final AuditoriaRepository auditoria;
    private final CriptografiaCredenciais criptografia;
    private final ObjectMapper json;
    private final Clock relogio;
    private final ValidacaoCredenciamento validacao;
    private final MapeadorPagarme mapeador;
    private final AutenticacaoPagarme pagarme;
    private final ComparacaoCredenciamento comparacao;
    private final RecebedorExternoRepository recebedores;
    private final AmbienteServicosService ambientes;
    private final SituacaoCredenciamento situacoes;

    public CredenciamentoService(CredenciamentoRepository registros, UsuarioRepository usuarios,
            UsuarioPermissaoPlataformaRepository permissoes, AutenticacaoService autenticacao,
            AuditoriaRepository auditoria, CriptografiaCredenciais criptografia, ObjectMapper json, Clock relogio,
            ValidacaoCredenciamento validacao, MapeadorPagarme mapeador, AutenticacaoPagarme pagarme,
            ComparacaoCredenciamento comparacao, RecebedorExternoRepository recebedores,
            AmbienteServicosService ambientes, SituacaoCredenciamento situacoes) {
        this.registros = registros;
        this.usuarios = usuarios;
        this.permissoes = permissoes;
        this.autenticacao = autenticacao;
        this.auditoria = auditoria;
        this.criptografia = criptografia;
        this.json = json;
        this.relogio = relogio;
        this.validacao = validacao;
        this.mapeador = mapeador;
        this.pagarme = pagarme;
        this.comparacao = comparacao;
        this.recebedores = recebedores;
        this.ambientes = ambientes;
        this.situacoes = situacoes;
    }

    @PreAuthorize("@acessoAdministrativo.plataforma(authentication)")
    @Transactional(readOnly = true)
    public PaginaBean<CredenciamentoResumoBean> listarAdministrativo(int pagina, int tamanho, String nome,
            String telefone) {
        PageRequest requisicao = PaginaBean.requisicao(pagina, tamanho, Sort.unsorted());
        String nomeProcurado = normalizar(nome);
        String telefoneProcurado = digitos(telefone);
        List<CredenciamentoPesquisaVO> encontrados = new ArrayList<>();

        for (CredenciamentoEntity registro : registros.listarNaoExcluidos()) {
            DadosBean dados = ler(registro);
            String nomeCliente = nomeCliente(dados);
            String telefoneCliente = telefoneCliente(dados);
            boolean nomeEncontrado = nomeProcurado.isEmpty() || normalizar(nomeCliente).contains(nomeProcurado);
            boolean telefoneEncontrado = telefoneProcurado.isEmpty()
                    || digitos(telefoneCliente).contains(telefoneProcurado);

            if (nomeEncontrado && telefoneEncontrado) {
                encontrados.add(new CredenciamentoPesquisaVO(registro, dados, nomeCliente, telefoneCliente));
            }
        }

        int inicio = (int) Math.min(requisicao.getOffset(), encontrados.size());
        int fim = Math.min(inicio + requisicao.getPageSize(), encontrados.size());
        List<CredenciamentoResumoBean> itens = encontrados.subList(inicio, fim).stream()
                .map(this::resumoAdministrativo).toList();
        PaginaBean<CredenciamentoResumoBean> resultado = new PaginaBean<>();
        resultado.setItens(itens);
        resultado.setPagina(requisicao.getPageNumber());
        resultado.setTamanho(requisicao.getPageSize());
        resultado.setTotal(encontrados.size());
        return resultado;
    }

    @PreAuthorize("@acessoAdministrativo.plataforma(authentication)")
    @Transactional(readOnly = true)
    public CredenciamentoBean consultarAdministrativo(UUID id) {
        CredenciamentoEntity registro = registros.findById(id).filter(cadastro -> !cadastro.excluido())
                .orElseThrow(CredenciamentoService::ausente);
        return resposta(registro, ler(registro));
    }

    @PreAuthorize("@acessoAdministrativo.plataforma(authentication)")
    @Transactional
    public CredenciamentoBean atualizarAdministrativo(IdentidadeJwtVO operador, UUID id, DadosBean dados,
            Long versaoEsperada, ConfirmacaoAlteracao confirmacao) {
        if (versaoEsperada == null) {
            throw conflitoVersao();
        }

        CredenciamentoEntity registro = registros.bloquearNaoExcluido(id)
                .orElseThrow(CredenciamentoService::ausente);
        conferirVersao(registro, versaoEsperada);
        DadosBean anterior = ler(registro);

        if (comparacao.iguais(anterior, dados)) {
            return resposta(registro, anterior);
        }

        var historico = recebedores.findByIdCredenciamentoOrderByIdAmbiente(registro.getId());
        if (!historico.isEmpty()) {
            var protegidos = historico.stream()
                    .filter(recebedor -> SituacaoCredenciamento.requerConfirmacao(recebedor, registro.versao()))
                    .toList();
            boolean aprovado = protegidos.stream()
                    .anyMatch(recebedor -> recebedor.statusProvedor() == StatusPagarme.ACTIVE
                            && situacoes.aprovacaoConfirmada(recebedor));
            if (!protegidos.isEmpty()
                    && (confirmacao == null || aprovado && confirmacao != ConfirmacaoAlteracao.APROVACAO)) {
                var status = HttpStatus.CONFLICT;
                var problema = ProblemDetail.forStatusAndDetail(status,
                        "Confirme a alteração dos dados já submetidos à Stone.");
                problema.setProperty("codigo", "CONFIRMAR_ALTERACAO_CREDENCIAMENTO");
                problema.setProperty("aprovado", aprovado);
                throw new ErrorResponseException(status, problema, null);
            }
        }

        CredenciamentoEntity atualizado = gravar(operador, registro.getProvedor(), dados, registro.getSolicitante(),
                registro.getId(), Optional.of(registro));
        return resposta(atualizado, dados);
    }

    @PreAuthorize("@acessoAdministrativo.plataforma(authentication)")
    @Transactional
    public void excluirAdministrativo(IdentidadeJwtVO operador, UUID id, Long versaoEsperada) {
        if (versaoEsperada == null) {
            throw conflitoVersao();
        }

        CredenciamentoEntity registro = registros.bloquearNaoExcluido(id)
                .orElseThrow(CredenciamentoService::ausente);
        conferirVersao(registro, versaoEsperada);
        boolean preservarHistorico = registros.possuiHistorico(registro.getId());

        if (!preservarHistorico) {
            registros.delete(registro);
        } else {
            try {
                String dadosVazios = criptografia.criptografar(contexto(registro.getId(), registro.getSolicitante()),
                        "{}");
                registro.excluir(dadosVazios, relogio.instant());
            } catch (CredencialIndisponivel erro) {
                throw dadosIndisponiveis();
            }
        }

        var metadados = json.createObjectNode().put("idRecurso", registro.getId().toString())
                .put("historicoPreservado", preservarHistorico);
        var auditoriaPreparada = new AuditoriaEntity(operador.getIdUsuario(), operador.getIdAplicacao(),
                "EXCLUIR_CREDENCIAMENTO", "credenciamento_empresarial", null, metadados, null);
        auditoria.save(auditoriaPreparada);
        registros.flush();
    }

    @PreAuthorize("@acessoAdministrativo.plataforma(authentication)")
    @Transactional(readOnly = true)
    public UUID titularElegivelParaEnvioAdministrativo(UUID id) {
        CredenciamentoEntity registro = registros.findById(id).filter(cadastro -> !cadastro.excluido())
                .orElseThrow(CredenciamentoService::ausente);
        conferirTitularTrabalhador(registro.getSolicitante(), false);
        DadosBean dados = ler(registro);
        if (dados.getModalidade() != Modalidade.INDIVIDUAL) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "A submissão à Stone está disponível apenas para Pessoa Física.");
        }
        return registro.getSolicitante();
    }

    UUID conferirTitularTrabalhador(UUID titular, boolean escrita) {
        if (escrita) {
            usuarios.bloquearPorId(titular).orElseThrow(CredenciamentoService::ausente);
        } else {
            usuarios.findById(titular).orElseThrow(CredenciamentoService::ausente);
        }

        List<String> codigos = permissoes.listarCodigosAtivos(titular);
        if (!codigos.contains(PapelUsuario.TRABALHADOR.codigoPermissao())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                    "O titular precisa ter selecionado o perfil Trabalhador para enviar à Stone.");
        }
        return titular;
    }

    void registrarSubmissaoAdministrativa(IdentidadeJwtVO operador, UUID credenciamento, UUID tentativa) {
        var metadados = json.createObjectNode().put("idRecurso", credenciamento.toString())
                .put("tentativa", tentativa.toString());
        var auditoriaPreparada = new AuditoriaEntity(operador.getIdUsuario(), operador.getIdAplicacao(),
                "SUBMETER_CREDENCIAMENTO_STONE", "credenciamento_empresarial", null, metadados, null);
        auditoria.save(auditoriaPreparada);
    }

    @Transactional(readOnly = true)
    public CredenciamentoBean consultar(IdentidadeJwtVO identidade, ProvedorCredenciamento provedor) {
        UUID usuario = autorizar(identidade, false);
        var registro = registros.findBySolicitanteAndProvedor(usuario, provedor)
                .orElseThrow(CredenciamentoService::ausente);
        return resposta(registro, ler(registro));
    }

    @Transactional(readOnly = true)
    public CompletudeBean validar(IdentidadeJwtVO identidade, DadosBean dados) {
        autorizar(identidade, false);
        return validacao.avaliar(dados);
    }

    @PreAuthorize("@acessoAdministrativo.plataforma(authentication)")
    @Transactional(readOnly = true)
    public PreviaBean preparar(UUID id, UnidadeMonetaria unidade) {
        var registro = registros.findById(id).filter(cadastro -> !cadastro.excluido())
                .orElseThrow(CredenciamentoService::ausente);
        var ambiente = pagarme.selecionarConta().getAmbiente();
        var chave = new RecebedorExternoEntity.Chave(registro.getId(), registro.getProvedor(), ambiente);
        var payload = mapeador.preparar(ler(registro), unidade, registro.getSolicitante(), chave.codigo());
        PreviaBean previaPreparado = new PreviaBean();
        previaPreparado.setAmbiente(ambiente);
        previaPreparado.setUnidadeMonetaria(unidade);
        previaPreparado.setPayload(payload);
        return previaPreparado;
    }

    @Schema(name = "Previa")
    public static final class PreviaBean {
        private Ambiente ambiente;

        private UnidadeMonetaria unidadeMonetaria;

        private PagarmeRecebedorBean payload;

        public PreviaBean() {
        }

        public Ambiente getAmbiente() {
            return ambiente;
        }

        public void setAmbiente(Ambiente ambiente) {
            this.ambiente = ambiente;
        }

        public UnidadeMonetaria getUnidadeMonetaria() {
            return unidadeMonetaria;
        }

        public void setUnidadeMonetaria(UnidadeMonetaria unidadeMonetaria) {
            this.unidadeMonetaria = unidadeMonetaria;
        }

        public PagarmeRecebedorBean getPayload() {
            return payload;
        }

        public void setPayload(PagarmeRecebedorBean payload) {
            this.payload = payload;
        }

        @Override
        public boolean equals(Object objeto) {
            if (this == objeto) {
                return true;
            }
            if (!(objeto instanceof PreviaBean outro)) {
                return false;
            }
            return Objects.equals(ambiente, outro.ambiente) && Objects.equals(unidadeMonetaria, outro.unidadeMonetaria)
                    && Objects.equals(payload, outro.payload);
        }

        @Override
        public int hashCode() {
            int resultado = 0;
            resultado = 31 * resultado + Objects.hashCode(ambiente);
            resultado = 31 * resultado + Objects.hashCode(unidadeMonetaria);
            resultado = 31 * resultado + Objects.hashCode(payload);
            return resultado;
        }

        @Override
        public String toString() {
            return "Previa[" + "ambiente=" + ambiente + ", unidadeMonetaria=" + unidadeMonetaria + ", payload="
                    + payload + "]";
        }
    }

    DadosBean ler(CredenciamentoEntity registro) {
        return lerProtegidos(registro, registro.getDadosProtegidos());
    }

    DadosBean lerProtegidos(CredenciamentoEntity registro, String protegido) {
        try {
            return json.readValue(
                    criptografia.descriptografar(contexto(registro.getId(), registro.getSolicitante()), protegido),
                    DadosBean.class);
        } catch (JsonProcessingException | CredencialIndisponivel erro) {
            throw dadosIndisponiveis();
        }
    }

    @Transactional
    public CredenciamentoBean salvar(IdentidadeJwtVO identidade, ProvedorCredenciamento provedor, DadosBean dados,
            boolean criar, Long versaoEsperada, ConfirmacaoAlteracao confirmacao, UUID idEsperado) {
        UUID usuario = autorizar(identidade, true);
        var atual = registros.findBySolicitanteAndProvedor(usuario, provedor);
        if (criar && atual.isPresent()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Já existe um credenciamento para este provedor.");
        }
        if (!criar && atual.isEmpty()) {
            throw ausente();
        }
        if (atual.isPresent()) {
            var cadastro = atual.get();
            conferirIdentidade(cadastro, idEsperado);
            conferirVersao(cadastro, versaoEsperada);
            var anterior = ler(cadastro);
            if (comparacao.iguais(anterior, dados)) {
                return resposta(cadastro, anterior);
            }
            var historico = recebedores.findByIdCredenciamentoOrderByIdAmbiente(cadastro.getId());
            if (!historico.isEmpty() && versaoEsperada == null) {
                throw conflitoVersao();
            }
            var protegidos = historico.stream()
                    .filter(r -> SituacaoCredenciamento.requerConfirmacao(r, cadastro.versao())).toList();
            boolean aprovado = protegidos.stream()
                    .anyMatch(r -> r.statusProvedor() == StatusPagarme.ACTIVE && situacoes.aprovacaoConfirmada(r));
            if (!protegidos.isEmpty()
                    && (confirmacao == null || aprovado && confirmacao != ConfirmacaoAlteracao.APROVACAO)) {
                var status = HttpStatus.CONFLICT;
                var problema = ProblemDetail.forStatusAndDetail(status,
                        "Confirme a alteração dos dados já submetidos à Stone.");
                problema.setProperty("codigo", "CONFIRMAR_ALTERACAO_CREDENCIAMENTO");
                problema.setProperty("aprovado", aprovado);
                throw new ErrorResponseException(status, problema, null);
            }
        }
        UUID id = atual.map(CredenciamentoEntity::getId).orElseGet(UUID::randomUUID);
        return resposta(gravar(identidade, provedor, dados, usuario, id, atual), dados);
    }

    @Transactional
    public void excluir(IdentidadeJwtVO identidade, ProvedorCredenciamento provedor, UUID idEsperado,
            Long versaoEsperada) {
        UUID usuario = autorizar(identidade, true);
        var cadastro = registros.findBySolicitanteAndProvedor(usuario, provedor).orElse(null);
        if (cadastro == null) {
            return;
        }
        if (idEsperado == null || versaoEsperada == null) {
            throw conflitoVersao();
        }
        if (!idEsperado.equals(cadastro.getId())) {
            boolean jaExcluido = registros.findById(idEsperado)
                    .filter(registro -> usuario.equals(registro.getSolicitante()) && provedor == registro.getProvedor()
                            && registro.excluido())
                    .isPresent();
            if (jaExcluido) {
                return;
            }
            throw conflitoVersao();
        }
        conferirVersao(cadastro, versaoEsperada);
        recebedores.findByIdCredenciamentoOrderByIdAmbiente(cadastro.getId());
        boolean preservarHistorico = registros.possuiHistorico(cadastro.getId());
        if (!preservarHistorico) {
            registros.delete(cadastro);
        } else {
            try {
                cadastro.excluir(criptografia.criptografar(contexto(cadastro.getId(), usuario), "{}"),
                        relogio.instant());
            } catch (CredencialIndisponivel erro) {
                throw dadosIndisponiveis();
            }
        }
        var auditoriaEntityPreparado = new AuditoriaEntity(identidade.getIdUsuario(), identidade.getIdAplicacao(),
                "EXCLUIR_CREDENCIAMENTO", "credenciamento_empresarial", null, json.createObjectNode()
                        .put("idRecurso", cadastro.getId().toString()).put("historicoPreservado", preservarHistorico),
                null);
        auditoria.save(auditoriaEntityPreparado);
        registros.flush();
    }

    static void conferirIdentidade(CredenciamentoEntity cadastro, UUID idEsperado) {
        if (idEsperado != null && !idEsperado.equals(cadastro.getId())) {
            throw conflitoVersao();
        }
    }

    CredenciamentoEntity gravar(IdentidadeJwtVO identidade, ProvedorCredenciamento provedor, DadosBean dados,
            UUID usuario, UUID id, Optional<CredenciamentoEntity> atual) {
        if (atual.isPresent() && iguais(atual.get(), dados)) {
            return atual.get();
        }
        String protegido;
        try {
            protegido = criptografia.criptografar(contexto(id, usuario), json.writeValueAsString(dados));
        } catch (JsonProcessingException | CredencialIndisponivel erro) {
            throw dadosIndisponiveis();
        }
        var agora = relogio.instant();
        var registro = atual.orElseGet(() -> {
            var credenciamentoEntityPreparado = new CredenciamentoEntity(id, usuario, provedor, protegido, agora);
            return credenciamentoEntityPreparado;
        });
        if (atual.isEmpty()) {
            registros.save(registro);
        } else {
            registro.atualizar(protegido, agora);
        }
        var metadados = json.createObjectNode().put("idRecurso", id.toString()).put("provedor", provedor.name());
        var auditoriaEntityPreparado2 = new AuditoriaEntity(identidade.getIdUsuario(), identidade.getIdAplicacao(),
                atual.isEmpty() ? "CRIAR_CREDENCIAMENTO" : "ATUALIZAR_CREDENCIAMENTO", "credenciamento_empresarial",
                null, metadados, null);
        auditoria.save(auditoriaEntityPreparado2);
        return registro;
    }

    boolean iguais(CredenciamentoEntity registro, DadosBean novos) {
        return comparacao.iguais(ler(registro), novos);
    }

    static void conferirVersao(CredenciamentoEntity cadastro, Long versaoEsperada) {
        if (versaoEsperada != null && cadastro.versao() != versaoEsperada) {
            throw conflitoVersao();
        }
    }

    private CredenciamentoResumoBean resumoAdministrativo(CredenciamentoPesquisaVO pesquisa) {
        CredenciamentoEntity registro = pesquisa.registro();
        CredenciamentoBean respostaCompleta = resposta(registro, pesquisa.dados());
        CredenciamentoResumoBean resumoPreparado = new CredenciamentoResumoBean();
        resumoPreparado.setId(registro.getId());
        resumoPreparado.setProvedor(registro.getProvedor());
        resumoPreparado.setNomeCliente(pesquisa.nomeCliente());
        resumoPreparado.setTelefone(pesquisa.telefone());
        resumoPreparado.setModalidade(pesquisa.dados().getModalidade());
        resumoPreparado.setAtualizadoEm(registro.getAtualizadoEm());
        resumoPreparado.setVersao(registro.versao());
        resumoPreparado.setCompletude(respostaCompleta.getCompletude());
        resumoPreparado.setRecebedor(respostaCompleta.getRecebedor());
        return resumoPreparado;
    }

    private static String nomeCliente(DadosBean dados) {
        if (dados.getPessoaFisica() != null) {
            return dados.getPessoaFisica().getNome();
        }

        if (dados.getEmpresa() != null) {
            String nomeFantasia = dados.getEmpresa().getNomeFantasia();
            if (nomeFantasia != null && !nomeFantasia.isBlank()) {
                return nomeFantasia;
            }
            return dados.getEmpresa().getRazaoSocial();
        }

        return dados.getRepresentante() == null ? null : dados.getRepresentante().getNome();
    }

    private static String telefoneCliente(DadosBean dados) {
        if (dados.getPessoaFisica() != null) {
            return dados.getPessoaFisica().getTelefone();
        }

        if (dados.getEmpresa() != null) {
            String telefoneEmpresa = dados.getEmpresa().getTelefone();
            if (telefoneEmpresa != null && !telefoneEmpresa.isBlank()) {
                return telefoneEmpresa;
            }
        }

        return dados.getRepresentante() == null ? null : dados.getRepresentante().getTelefone();
    }

    private static String normalizar(String valor) {
        return valor == null ? "" : valor.strip().toLowerCase(Locale.ROOT);
    }

    private static String digitos(String valor) {
        return valor == null ? "" : valor.replaceAll("[^0-9]", "");
    }

    private record CredenciamentoPesquisaVO(CredenciamentoEntity registro, DadosBean dados, String nomeCliente,
            String telefone) {
    }

    static ErrorResponseException conflitoVersao() {
        var status = HttpStatus.CONFLICT;
        var problema = ProblemDetail.forStatusAndDetail(status,
                "Os dados do credenciamento mudaram. Recarregue o formulário.");
        problema.setProperty("codigo", "VERSAO_CREDENCIAMENTO_DESATUALIZADA");
        var errorResponseExceptionPreparado = new ErrorResponseException(status, problema, null);
        return errorResponseExceptionPreparado;
    }

    private UUID autorizar(IdentidadeJwtVO identidade, boolean escrita) {
        return autorizar(identidade, escrita, false);
    }

    UUID autorizarTrabalhador(IdentidadeJwtVO identidade, boolean escrita) {
        return autorizar(identidade, escrita, true);
    }

    private UUID autorizar(IdentidadeJwtVO identidade, boolean escrita, boolean somenteTrabalhador) {
        UUID id = autenticacao.consultarUsuario(AutenticacaoAppService.SLUG, identidade).getId();
        if (escrita) {
            usuarios.bloquearPorId(id).orElseThrow(CredenciamentoService::ausente);
        }
        var codigos = permissoes.listarCodigosAtivos(id);
        if (!codigos.contains(PapelUsuario.EMPRESA.codigoPermissao())
                && !codigos.contains(PapelUsuario.TRABALHADOR.codigoPermissao())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                    "Habilite o perfil Empresa ou Trabalhador para acessar o credenciamento.");
        }
        if (somenteTrabalhador && !codigos.contains(PapelUsuario.TRABALHADOR.codigoPermissao())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                    "Habilite o perfil Trabalhador para enviar o credenciamento.");
        }
        return id;
    }

    private CredenciamentoBean resposta(CredenciamentoEntity registro, DadosBean dados) {
        var ambiente = ambientes.atual();
        var chavePreparado = new Chave(registro.getId(), registro.getProvedor(), ambiente);
        var estado = recebedores.findById(chavePreparado)
                .map(recebedor -> respostaRecebedor(recebedor, registro, dados))
                .orElseGet(() -> SituacaoCredenciamento.naoEnviado(ambiente, registro.versao()));
        CredenciamentoBean credenciamentoPreparado = new CredenciamentoBean();
        credenciamentoPreparado.setId(registro.getId());
        credenciamentoPreparado.setProvedor(registro.getProvedor());
        credenciamentoPreparado.setDados(dados);
        credenciamentoPreparado.setAtualizadoEm(registro.getAtualizadoEm());
        credenciamentoPreparado.setCompletude(validacao.avaliar(dados));
        credenciamentoPreparado.setVersao(registro.versao());
        credenciamentoPreparado.setRecebedor(estado);
        return credenciamentoPreparado;
    }

    RecebedorBean respostaRecebedor(RecebedorExternoEntity recebedor, CredenciamentoEntity cadastro, DadosBean dados) {
        var operacao = situacoes.operacaoDeReenvio(recebedor, cadastro.versao(), dados,
                protegido -> lerProtegidos(cadastro, protegido));
        return situacoes.resposta(recebedor, cadastro.versao(), operacao,
                operacao != null && validacao.avaliar(dados).getApto());
    }

    private static String contexto(UUID id, UUID usuario) {
        return "credenciamento:" + id + ":" + usuario;
    }

    static ResponseStatusException ausente() {
        var responseStatusExceptionPreparado = new ResponseStatusException(HttpStatus.NOT_FOUND,
                "Credenciamento ainda não cadastrado.");
        return responseStatusExceptionPreparado;
    }

    private static ResponseStatusException dadosIndisponiveis() {
        var responseStatusExceptionPreparado2 = new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                "Dados protegidos do credenciamento indisponíveis.");
        return responseStatusExceptionPreparado2;
    }
}
