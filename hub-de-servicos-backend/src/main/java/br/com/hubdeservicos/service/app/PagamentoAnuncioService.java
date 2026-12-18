package br.com.hubdeservicos.service.app;

import br.com.hubdeservicos.dto.app.PagamentoAnuncioDTO.Pedido;
import br.com.hubdeservicos.dto.app.PagamentoAnuncioDTO.Resposta;
import br.com.hubdeservicos.dto.app.PagamentoAnuncioDTO.EnderecoCobranca;
import br.com.hubdeservicos.dto.app.JornadaTrabalhoDTO;
import br.com.hubdeservicos.entity.app.PagamentoAnuncioEntity;
import br.com.hubdeservicos.entity.usuario.PapelUsuario;
import br.com.hubdeservicos.repository.app.PagamentoAnuncioRepository;
import br.com.hubdeservicos.repository.cartao.CartaoPagarmeRepository;
import br.com.hubdeservicos.repository.cartao.CarteiraCartaoPagarmeRepository;
import br.com.hubdeservicos.repository.usuario.UsuarioRepository;
import br.com.hubdeservicos.service.administracao.PermissoesPlataformaService;
import br.com.hubdeservicos.service.autenticacao.AutenticacaoService;
import br.com.hubdeservicos.service.autenticacao.IdentidadeJwtVO;
import br.com.hubdeservicos.service.configuracao.AmbienteServicosService;
import br.com.hubdeservicos.service.configuracao.ParametrosAnuncioService;
import br.com.hubdeservicos.service.credenciamento.AutenticacaoPagarme;
import br.com.hubdeservicos.service.credenciamento.AutenticacaoPagarme.ContaVO;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Clock;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

@Service
public class PagamentoAnuncioService {
    private static final Logger LOG = LoggerFactory.getLogger(PagamentoAnuncioService.class);
    private static final ZoneId ZONA_PLATAFORMA = ZoneId.of("America/Sao_Paulo");
    // O credenciamento Pagar.me Core v5 retorna re_ para recebedores existentes e
    // rp_ para outros contratos. A validação deve aceitar os dois formatos.
    private static final java.util.regex.Pattern RECEBEDOR = java.util.regex.Pattern
            .compile("(?:re|rp)_[A-Za-z0-9_-]{1,125}");

    private final UsuarioRepository usuarios;
    private final CarteiraCartaoPagarmeRepository carteiras;
    private final CartaoPagarmeRepository cartoes;
    private final PagamentoAnuncioRepository pagamentos;
    private final PagamentoAnuncioPersistencia persistencia;
    private final ParametrosAnuncioService parametros;
    private final AmbienteServicosService ambientes;
    private final AutenticacaoPagarme autenticacaoPagarme;
    private final PagamentoPixService pagamentosPix;
    private final ClientePedidosPagarme clientePagarme;
    private final AutenticacaoService autenticacao;
    private final PermissoesPlataformaService permissoes;
    private final ObjectMapper json;
    private final Clock relogio;
    private final JornadaTrabalhoValidador jornadasValidador;

    public PagamentoAnuncioService(UsuarioRepository usuarios, CarteiraCartaoPagarmeRepository carteiras,
            CartaoPagarmeRepository cartoes, PagamentoAnuncioRepository pagamentos,
            PagamentoAnuncioPersistencia persistencia, ParametrosAnuncioService parametros,
            AmbienteServicosService ambientes, AutenticacaoPagarme autenticacaoPagarme,
            PagamentoPixService pagamentosPix, ClientePedidosPagarme clientePagarme, AutenticacaoService autenticacao,
            PermissoesPlataformaService permissoes, ObjectMapper json, Clock relogio,
            JornadaTrabalhoValidador jornadasValidador) {
        this.usuarios = usuarios;
        this.carteiras = carteiras;
        this.cartoes = cartoes;
        this.pagamentos = pagamentos;
        this.persistencia = persistencia;
        this.parametros = parametros;
        this.ambientes = ambientes;
        this.autenticacaoPagarme = autenticacaoPagarme;
        this.pagamentosPix = pagamentosPix;
        this.clientePagarme = clientePagarme;
        this.autenticacao = autenticacao;
        this.permissoes = permissoes;
        this.json = json;
        this.relogio = relogio;
        this.jornadasValidador = jornadasValidador;
    }

    public Resposta pagar(IdentidadeJwtVO identidade, Pedido pedido) {
        UUID idUsuario = autorizar(identidade);
        UUID idAplicacao = identidade.getIdAplicacao();
        if (pedido == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Revise os dados da divulgação.");
        }
        var jornadasValidadas = jornadasValidador.validar(pedido.jornadas());
        String hash = hash(pedido, jornadasValidadas);
        var existente = pagamentos.findByIdUsuarioAndIdAplicacaoAndIdempotencia(
                idUsuario, idAplicacao, pedido.idempotencia());
        if (existente.isPresent()) {
            PagamentoAnuncioEntity atual = existente.get();
            validarMesmoConteudo(atual, hash);
            return responderExistente(atual, idUsuario, idAplicacao);
        }
        var pagamentoAberto = pagamentos.findFirstByIdUsuarioAndIdAplicacaoAndStatusInOrderByCriadoEmDesc(
                idUsuario, idAplicacao, List.of("PROCESSANDO", "PENDENTE", "INDETERMINADO"));
        if (pagamentoAberto.isPresent()) {
            Resposta anterior = responderExistente(pagamentoAberto.get(), idUsuario, idAplicacao);
            if (!encerrado(anterior.status())) {
                return new Resposta(anterior.id(), anterior.status(), anterior.totalCentavos(), anterior.moeda(),
                        anterior.bandeira(), anterior.ultimosQuatro(),
                        "Há outro pagamento em andamento. A nova cobrança não foi criada.", anterior.atualizadoEm());
            }
        }

        var conta = autenticacaoPagarme.selecionarConta();
        validarAmbienteAtual(conta);
        String recebedor = validarRecebedor(conta.getRecipientMaster());
        var usuario = usuarios.findById(idUsuario).orElseThrow();
        ContratacaoOportunidadeService.validarMunicipioPush(pedido.push(), usuario);
        if (!usuario.possuiEnderecoCobranca()) {
            throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_ENTITY,
                    "Complete o endereço de cobrança em Meu Cadastro antes de efetuar o pagamento.");
        }
        EnderecoCobranca enderecoCobranca = new EnderecoCobranca(
                usuario.getEnderecoCobrancaCep(), usuario.getEnderecoCobrancaLogradouro(),
                usuario.getEnderecoCobrancaNumero(), usuario.getEnderecoCobrancaComplemento(),
                usuario.getEnderecoCobrancaBairro(), usuario.getEnderecoCobrancaCidade(),
                usuario.getEnderecoCobrancaUf());
        var carteira = carteiras.findByIdUsuarioAndIdAplicacaoAndAmbiente(idUsuario,
                idAplicacao, conta.getAmbiente().name()).orElseThrow(() ->
                        new ResponseStatusException(HttpStatus.UNPROCESSABLE_ENTITY,
                                "Cadastre um cartão de crédito antes de efetuar o pagamento."));
        var cartao = cartoes.findByIdCarteiraAndIdCartaoPagarme(carteira.getId(), pedido.cartaoId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNPROCESSABLE_ENTITY,
                        "O cartão escolhido não pertence à carteira ativa. Atualize a lista de cartões."));

        var dadosPreco = parametros.consultar();
        validarPedido(pedido, dadosPreco.getMaximoPeriodosBanner());
        long precoPush = centavos(dadosPreco.getPrecoPushPorData());
        long precoBanner = centavos(dadosPreco.getPrecoBannerPorPeriodo());
        long total = Math.addExact(pedido.push() ? Math.multiplyExact(precoPush, pedido.datasPush().size()) : 0,
                pedido.banner() ? Math.multiplyExact(precoBanner, pedido.periodosBanner()) : 0);
        if (total < 100 || total > Integer.MAX_VALUE) {
            throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_ENTITY,
                    "O valor do anúncio está fora do limite permitido para pagamento.");
        }

        LOG.info("Pagamento de divulgação preparado. referencia={} usuario={} ambiente={} recebedorPlataforma={} valorCentavos={} cartaoFinal={}",
                pedido.idempotencia(), idUsuario, conta.getAmbiente(), recebedor, total, cartao.getUltimosQuatro());
        try {
            clientePagarme.atualizarEnderecoCobranca(conta, carteira.getIdCustomerPagarme(),
                    cartao.getIdCartaoPagarme(), enderecoCobranca);
            clientePagarme.atualizarDadosCustomer(conta, carteira.getIdCustomerPagarme(),
                    cartao.getIdCartaoPagarme(), usuario);
        } catch (ClientePedidosPagarme.FalhaPagarme erro) {
            LOG.error("Falha ao preparar cartão ou cliente da cobrança Pagar.me. referencia={} ambiente={} recebedorPlataforma={} cartaoFinal={} operacao={} http={} codigo={} diagnostico={}",
                    pedido.idempotencia(), conta.getAmbiente(), recebedor, cartao.getUltimosQuatro(),
                    erro.getOperacao(), erro.getStatusHttp(), erro.getCodigo(), erro.getDiagnosticoSeguro(), erro);
            HttpStatus status = erro.getStatusHttp() == 422 ? HttpStatus.UNPROCESSABLE_ENTITY
                    : erro.getStatusHttp() == 401 || erro.getStatusHttp() == 403
                            ? HttpStatus.SERVICE_UNAVAILABLE : HttpStatus.BAD_GATEWAY;
            throw new ResponseStatusException(status, erro.getDiagnosticoSeguro());
        }
        var snapshot = snapshot(pedido, jornadasValidadas, dadosPreco.getHorasPorPeriodoBanner(),
                precoPush, precoBanner);
        var novo = new PagamentoAnuncioEntity(pedido.idempotencia(), idUsuario, idAplicacao, hash,
                conta.getAmbiente().name(), total, precoPush, precoBanner, carteira.getIdCustomerPagarme(),
                cartao.getIdCartaoPagarme(), cartao.getBandeira(), cartao.getUltimosQuatro(), recebedor,
                snapshot, relogio.instant());
        PagamentoAnuncioPersistencia.Registro registro;
        try {
            registro = persistencia.registrar(novo);
        } catch (DataIntegrityViolationException duplicada) {
            var corrida = persistencia.localizarPorIdempotencia(idUsuario, idAplicacao, pedido.idempotencia())
                    .orElseThrow(() -> duplicada);
            validarMesmoConteudo(corrida, hash);
            return responderExistente(corrida, idUsuario, idAplicacao);
        }
        PagamentoAnuncioEntity persistido = registro.pagamento();
        if (!registro.criado()) {
            boolean mesmaChave = persistido.getIdempotencia().equals(pedido.idempotencia());
            if (mesmaChave) validarMesmoConteudo(persistido, hash);
            Resposta anterior = responderExistente(persistido, idUsuario, idAplicacao);
            if (mesmaChave) return anterior;
            return new Resposta(anterior.id(), anterior.status(), anterior.totalCentavos(), anterior.moeda(),
                    anterior.bandeira(), anterior.ultimosQuatro(),
                    "Outro pagamento já foi iniciado. Nenhuma cobrança adicional foi criada.",
                    anterior.atualizadoEm());
        }
        pagamentosPix.cancelarPixAbertoEmSegundoPlano(idUsuario, idAplicacao, persistido.getAmbiente());
        return iniciarOuConsultar(conta, persistido, idUsuario, idAplicacao, false);
    }

    public Resposta consultar(IdentidadeJwtVO identidade, UUID id) {
        UUID idUsuario = autorizar(identidade);
        UUID idAplicacao = identidade.getIdAplicacao();
        PagamentoAnuncioEntity pagamento = persistencia.localizarPorId(id, idUsuario, idAplicacao)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND,
                        "Pagamento não encontrado."));
        return responderExistente(pagamento, idUsuario, idAplicacao);
    }

    private Resposta responderExistente(PagamentoAnuncioEntity pagamento, UUID usuario, UUID aplicacao) {
        if (encerrado(pagamento.getStatus())) return resposta(pagamento);
        if (!pagamento.getAmbiente().equals(ambientes.atual().name())) return resposta(pagamento);
        ContaVO conta = autenticacaoPagarme.selecionarConta();
        if (!conta.getAmbiente().name().equals(pagamento.getAmbiente())) return resposta(pagamento);
        boolean consultarRemoto = pagamento.getIdPedidoPagarme() != null;
        if (!consultarRemoto && passouPrazoIdempotencia(pagamento)) {
            var atualizado = persistencia.atualizar(pagamento.getId(), usuario, aplicacao, "INDETERMINADO",
                    null, pagamento.getStatusPedidoPagarme(),
                    "Não foi possível confirmar o pagamento. Entre em contato com o suporte antes de tentar novamente.",
                    relogio.instant());
            return resposta(atualizado);
        }
        return iniciarOuConsultar(conta, pagamento, usuario, aplicacao, consultarRemoto);
    }

    private Resposta iniciarOuConsultar(ContaVO conta, PagamentoAnuncioEntity pagamento,
            UUID usuario, UUID aplicacao, boolean consultarRemoto) {
        try {
            LOG.info("Chamada Pagar.me para pagamento. referencia={} operacao={} ambiente={} recebedorPlataforma={} valorCentavos={} cartaoFinal={}",
                    pagamento.getId(), consultarRemoto ? "consultar" : "criar", pagamento.getAmbiente(),
                    pagamento.getIdRecebedorPlataforma(), pagamento.getValorCentavos(), pagamento.getUltimosQuatro());
            ClientePedidosPagarme.PedidoRemoto pedido = consultarRemoto
                    ? clientePagarme.consultarPedido(conta, pagamento.getIdPedidoPagarme())
                    : clientePagarme.criarPedido(conta, pagamento);
            String status = statusLocal(pedido.status());
            String mensagem = mensagem(status, pedido.diagnostico());
            var atualizado = persistencia.atualizar(pagamento.getId(), usuario, aplicacao, status,
                    pedido.id(), seguroStatus(pedido.status()), mensagem, relogio.instant());
            if ("RECUSADO".equals(status) || "ERRO".equals(status)) {
                LOG.warn("Pagar.me retornou resultado não aprovado. referencia={} ambiente={} recebedorPlataforma={} status={} pedido={} diagnostico={}",
                        pagamento.getId(), pagamento.getAmbiente(), pagamento.getIdRecebedorPlataforma(),
                        status, pedido.id(), pedido.diagnostico());
            } else {
                LOG.info("Pagamento de divulgação atualizado. id={} ambiente={} status={} pedido={}",
                        pagamento.getId(), pagamento.getAmbiente(), status, pedido.id());
            }
            return resposta(atualizado);
        } catch (ClientePedidosPagarme.FalhaPagarme erro) {
            String status = statusFalha(erro.getStatusHttp());
            String mensagem = mensagem(status, erro.getDiagnosticoSeguro());
            var atualizado = persistencia.atualizar(pagamento.getId(), usuario, aplicacao, status,
                    pagamento.getIdPedidoPagarme(), pagamento.getStatusPedidoPagarme(), mensagem, relogio.instant());
            LOG.error("Falha na integração de pagamento Pagar.me. referencia={} ambiente={} recebedorPlataforma={} cartaoFinal={} statusLocal={} operacao={} http={} codigo={} diagnostico={}",
                    pagamento.getId(), pagamento.getAmbiente(), pagamento.getIdRecebedorPlataforma(),
                    pagamento.getUltimosQuatro(), status, erro.getOperacao(), erro.getStatusHttp(),
                    erro.getCodigo(), erro.getDiagnosticoSeguro(), erro);
            return resposta(atualizado);
        }
    }

    private UUID autorizar(IdentidadeJwtVO identidade) {
        if (identidade == null) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Apenas contas Empresa podem pagar anúncios.");
        }
        UUID usuario = autenticacao.consultarUsuario(AutenticacaoAppService.SLUG, identidade).getId();
        if (!permissoes.consultarPapeis(usuario).contains(PapelUsuario.EMPRESA)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Apenas contas Empresa podem pagar anúncios.");
        }
        return usuario;
    }

    private void validarAmbienteAtual(ContaVO conta) {
        if (ambientes.atual() != conta.getAmbiente()) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                    "O ambiente global de pagamentos mudou. Atualize a tela e tente novamente.");
        }
    }

    private static String validarRecebedor(String id) {
        if (id == null || !RECEBEDOR.matcher(id).matches()) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                    "A conta de recebimentos da plataforma não está ativa no ambiente selecionado.");
        }
        return id;
    }

    private void validarPedido(Pedido pedido, int maximoPeriodosBanner) {
        if (pedido == null || pedido.vagas() == null || pedido.vagasPersonalizadas() == null
                || pedido.push() == null || pedido.datasPush() == null || pedido.banner() == null
                || pedido.periodosBanner() == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Revise os dados da divulgação.");
        }
        if (!pedido.push() && !pedido.banner()) {
            throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_ENTITY,
                    "Selecione o envio de push, o banner ou ambos.");
        }
        LocalDateTime inicioPermitido = LocalDateTime.ofInstant(relogio.instant(), ZONA_PLATAFORMA)
                .truncatedTo(ChronoUnit.MINUTES);
        if (pedido.push()) {
            if (pedido.datasPush().isEmpty() || pedido.datasPush().size() != pedido.datasPush().stream().distinct().count()
                    || pedido.datasPush().stream().anyMatch(data -> data.isBefore(inicioPermitido))) {
                throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_ENTITY,
                        "Informe datas de push futuras e sem repetição.");
            }
        }
        if (pedido.banner() && (pedido.inicioBanner() == null
                || pedido.inicioBanner().isBefore(inicioPermitido)
                || pedido.periodosBanner() < 1 || pedido.periodosBanner() > maximoPeriodosBanner)) {
            throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_ENTITY,
                    "Informe um início futuro e uma duração válida para o banner.");
        }
        if (pedido.vagas().stream().anyMatch(valor -> normalizar(valor).isEmpty())
                || pedido.vagasPersonalizadas().stream().anyMatch(valor -> normalizar(valor).isEmpty())) {
            throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_ENTITY,
                    "Remova categorias de vaga vazias.");
        }
        var rotulos = new java.util.HashSet<String>();
        var todasVagas = java.util.stream.Stream.concat(pedido.vagas().stream(),
                pedido.vagasPersonalizadas().stream());
        if (todasVagas.map(PagamentoAnuncioService::normalizar)
                .map(valor -> valor.toLowerCase(java.util.Locale.ROOT))
                .anyMatch(valor -> !rotulos.add(valor))) {
            throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_ENTITY,
                    "Remova categorias de vaga duplicadas.");
        }
    }

    private String hash(Pedido pedido, List<JornadaTrabalhoDTO> jornadas) {
        try {
            ObjectNode canonico = json.createObjectNode();
            canonico.put("idempotencia", pedido.idempotencia().toString());
            ArrayNode vagas = canonico.putArray("vagas");
            pedido.vagas().stream().map(PagamentoAnuncioService::normalizar).sorted().forEach(vagas::add);
            ArrayNode personalizadas = canonico.putArray("vagasPersonalizadas");
            pedido.vagasPersonalizadas().stream().map(PagamentoAnuncioService::normalizar).sorted().forEach(personalizadas::add);
            canonico.put("push", pedido.push());
            ArrayNode datas = canonico.putArray("datasPush");
            pedido.datasPush().stream().map(LocalDateTime::toString).sorted().forEach(datas::add);
            canonico.put("banner", pedido.banner());
            canonico.put("periodosBanner", pedido.periodosBanner());
            canonico.put("inicioBanner", pedido.inicioBanner() == null ? "" : pedido.inicioBanner().toString());
            canonico.set("jornadas", JornadaTrabalhoValidador.jsonCanonico(json, jornadas));
            canonico.put("cartaoId", pedido.cartaoId());
            byte[] bytes = MessageDigest.getInstance("SHA-256").digest(json.writeValueAsBytes(canonico));
            return java.util.HexFormat.of().formatHex(bytes);
        } catch (Exception erro) {
            throw new IllegalStateException("Não foi possível validar a chave de idempotência.", erro);
        }
    }

    private ObjectNode snapshot(Pedido pedido, List<JornadaTrabalhoDTO> jornadas, int horasPorPeriodo,
            long precoPush, long precoBanner) {
        ObjectNode dados = json.createObjectNode();
        ArrayNode vagas = dados.putArray("vagas");
        pedido.vagas().stream().map(PagamentoAnuncioService::normalizar).sorted().forEach(vagas::add);
        ArrayNode personalizadas = dados.putArray("vagasPersonalizadas");
        pedido.vagasPersonalizadas().stream().map(PagamentoAnuncioService::normalizar).sorted().forEach(personalizadas::add);
        dados.put("push", pedido.push());
        ArrayNode datas = dados.putArray("datasPush");
        pedido.datasPush().stream().sorted().forEach(data -> datas.add(data.toString()));
        dados.put("banner", pedido.banner());
        dados.put("periodosBanner", pedido.periodosBanner());
        if (pedido.inicioBanner() != null) dados.put("inicioBanner", pedido.inicioBanner().toString());
        dados.set("jornadas", JornadaTrabalhoValidador.jsonCanonico(json, jornadas));
        dados.put("horasPorPeriodoBanner", horasPorPeriodo);
        dados.put("precoPushPorDataCentavos", precoPush);
        dados.put("precoBannerPorPeriodoCentavos", precoBanner);
        return dados;
    }

    private static void validarMesmoConteudo(PagamentoAnuncioEntity pagamento, String hash) {
        if (!MessageDigest.isEqual(pagamento.getHashRequisicao().getBytes(StandardCharsets.UTF_8),
                hash.getBytes(StandardCharsets.UTF_8))) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "A chave de pagamento já foi usada com outros dados.");
        }
    }

    private boolean passouPrazoIdempotencia(PagamentoAnuncioEntity pagamento) {
        Duration duracao = pagamento.getAmbiente().equals("DEV") ? Duration.ofMinutes(5) : Duration.ofHours(24);
        return pagamento.getCriadoEm().plus(duracao).isBefore(relogio.instant());
    }

    private static boolean encerrado(String status) {
        return "PAGO".equals(status) || "RECUSADO".equals(status) || "ERRO".equals(status)
                || "ESTORNADO".equals(status);
    }

    private static String statusLocal(String statusRemoto) {
        return switch (statusRemoto.toLowerCase(java.util.Locale.ROOT)) {
            case "paid" -> "PAGO";
            case "refunded", "pending_refund" -> "ESTORNADO";
            case "failed", "canceled", "cancelled" -> "RECUSADO";
            default -> "PENDENTE";
        };
    }

    private static String statusFalha(int statusHttp) {
        if (statusHttp == 401 || statusHttp == 403) return "ERRO";
        if (statusHttp == 400 || statusHttp == 412 || statusHttp == 422) return "RECUSADO";
        return "INDETERMINADO";
    }

    private static String mensagem(String status) {
        return switch (status) {
            case "PAGO" -> "Pagamento aprovado.";
            case "RECUSADO" -> "Pagamento recusado. Confira o cartão ou selecione outro.";
            case "ESTORNADO" -> "O pagamento foi estornado.";
            case "ERRO" -> "O serviço de pagamento está indisponível. Tente novamente mais tarde.";
            default -> "Pagamento em processamento. Consulte o status antes de tentar novamente.";
        };
    }

    private static String mensagem(String status, String diagnostico) {
        String base = mensagem(status);
        if (diagnostico == null || diagnostico.isBlank()) return base;
        String prefixo = " Diagnóstico: ";
        int limite = Math.max(0, 200 - base.length() - prefixo.length());
        if (limite == 0) return base;
        String detalhe = diagnostico.length() <= limite ? diagnostico : diagnostico.substring(0, limite);
        return base + prefixo + detalhe;
    }

    private static String seguroStatus(String status) {
        if (status == null || status.isBlank()) return null;
        return status.length() <= 40 ? status : status.substring(0, 40);
    }

    private static long centavos(BigDecimal valor) {
        return valor.setScale(2, RoundingMode.UNNECESSARY).movePointRight(2).longValueExact();
    }

    private static String normalizar(String valor) {
        return valor == null ? "" : valor.strip().replaceAll("\\s+", " ");
    }

    private static Resposta resposta(PagamentoAnuncioEntity pagamento) {
        return new Resposta(pagamento.getId(), pagamento.getStatus(), pagamento.getValorCentavos(), "BRL",
                pagamento.getBandeira(), pagamento.getUltimosQuatro(), pagamento.getMensagem(),
                pagamento.getAtualizadoEm());
    }
}
