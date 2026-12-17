package br.com.hubdeservicos.service.app;

import br.com.hubdeservicos.dto.app.PagamentoPixDTO.Pedido;
import br.com.hubdeservicos.dto.app.PagamentoPixDTO.Resposta;
import br.com.hubdeservicos.dto.app.JornadaTrabalhoDTO;
import br.com.hubdeservicos.entity.app.PagamentoAnuncioPixEntity;
import br.com.hubdeservicos.entity.usuario.PapelUsuario;
import br.com.hubdeservicos.entity.usuario.UsuarioEntity;
import br.com.hubdeservicos.repository.usuario.UsuarioRepository;
import br.com.hubdeservicos.service.administracao.PermissoesPlataformaService;
import br.com.hubdeservicos.service.autenticacao.AutenticacaoService;
import br.com.hubdeservicos.service.autenticacao.IdentidadeJwtVO;
import br.com.hubdeservicos.service.configuracao.AmbienteServicosService;
import br.com.hubdeservicos.service.configuracao.ParametrosAnuncioService;
import br.com.hubdeservicos.service.credenciamento.AutenticacaoPagarme;
import br.com.hubdeservicos.service.credenciamento.AutenticacaoPagarme.ContaVO;
import br.com.hubdeservicos.service.credenciamento.DocumentosCredenciamento;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

@Service
public class PagamentoPixService {
    private static final Logger LOG = LoggerFactory.getLogger(PagamentoPixService.class);
    private static final ZoneId ZONA_PLATAFORMA = ZoneId.of("America/Sao_Paulo");
    private static final int EXPIRACAO_SEGUNDOS = 3600;
    private static final java.util.regex.Pattern RECEBEDOR = java.util.regex.Pattern
            .compile("(?:re|rp)_[A-Za-z0-9_-]{1,125}");
    private static final java.util.regex.Pattern CODIGO_PIX = java.util.regex.Pattern
            .compile("hub-pix-([0-9a-fA-F-]{36})");

    private final UsuarioRepository usuarios;
    private final PagamentoAnuncioPixPersistencia persistencia;
    private final ParametrosAnuncioService parametros;
    private final AmbienteServicosService ambientes;
    private final AutenticacaoPagarme autenticacaoPagarme;
    private final ClientePedidosPagarme clientePagarme;
    private final AutenticacaoService autenticacao;
    private final PermissoesPlataformaService permissoes;
    private final ObjectMapper json;
    private final Clock relogio;
    private final JornadaTrabalhoValidador jornadasValidador;

    public PagamentoPixService(UsuarioRepository usuarios, PagamentoAnuncioPixPersistencia persistencia,
            ParametrosAnuncioService parametros, AmbienteServicosService ambientes,
            AutenticacaoPagarme autenticacaoPagarme, ClientePedidosPagarme clientePagarme,
            AutenticacaoService autenticacao, PermissoesPlataformaService permissoes,
            ObjectMapper json, Clock relogio, JornadaTrabalhoValidador jornadasValidador) {
        this.usuarios = usuarios;
        this.persistencia = persistencia;
        this.parametros = parametros;
        this.ambientes = ambientes;
        this.autenticacaoPagarme = autenticacaoPagarme;
        this.clientePagarme = clientePagarme;
        this.autenticacao = autenticacao;
        this.permissoes = permissoes;
        this.json = json;
        this.relogio = relogio;
        this.jornadasValidador = jornadasValidador;
    }

    public Resposta gerar(IdentidadeJwtVO identidade, Pedido pedido) {
        UUID idUsuario = autorizar(identidade);
        UUID idAplicacao = identidade.getIdAplicacao();
        if (pedido == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Revise os dados da divulgação.");
        }
        var jornadasValidadas = jornadasValidador.validar(pedido.jornadas());
        String hash = hash(pedido, jornadasValidadas);
        var existente = persistencia.localizarPorIdempotencia(idUsuario, idAplicacao, pedido.idempotencia());
        if (existente.isPresent()) {
            validarMesmoConteudo(existente.get(), hash);
            return responderExistente(existente.get());
        }
        var aberto = persistencia.localizarAberto(idUsuario, idAplicacao);
        if (aberto.isPresent()) {
            Resposta anterior = responderExistente(aberto.get());
            if (encerrado(anterior.status())) return anterior;
            return new Resposta(anterior.id(), anterior.status(), anterior.totalCentavos(), anterior.moeda(),
                    anterior.qrCode(), anterior.qrCodeUrl(), anterior.expiraEm(),
                    "Já existe uma cobrança PIX em andamento. Pague o QR Code atual ou aguarde a expiração.",
                    anterior.atualizadoEm());
        }

        var conta = autenticacaoPagarme.selecionarConta();
        validarAmbienteAtual(conta);
        String recebedor = validarRecebedor(conta.getRecipientMaster());
        var usuario = usuarios.findById(idUsuario).orElseThrow();
        String documentoPagador = usuario.getDocumentoPagador();
        validarPagador(usuario, documentoPagador);
        var enderecoCobranca = enderecoCobranca(usuario);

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

        Instant agora = relogio.instant();
        var snapshot = snapshot(pedido, jornadasValidadas, dadosPreco.getHorasPorPeriodoBanner(),
                precoPush, precoBanner);
        var novo = new PagamentoAnuncioPixEntity(pedido.idempotencia(), idUsuario, idAplicacao, hash,
                conta.getAmbiente().name(), total, precoPush, precoBanner, recebedor, snapshot,
                agora.plusSeconds(EXPIRACAO_SEGUNDOS), agora);
        PagamentoAnuncioPixPersistencia.Registro registro;
        try {
            registro = persistencia.registrar(novo, agora);
        } catch (DataIntegrityViolationException duplicada) {
            var corrida = persistencia.localizarPorIdempotencia(idUsuario, idAplicacao, pedido.idempotencia())
                    .orElseThrow(() -> duplicada);
            validarMesmoConteudo(corrida, hash);
            return responderExistente(corrida);
        }
        PagamentoAnuncioPixEntity persistido = registro.pagamento();
        if (!registro.criado()) {
            boolean mesmaChave = persistido.getIdempotencia().equals(pedido.idempotencia());
            if (mesmaChave) validarMesmoConteudo(persistido, hash);
            Resposta anterior = responderExistente(persistido);
            if (mesmaChave) return anterior;
            return new Resposta(anterior.id(), anterior.status(), anterior.totalCentavos(), anterior.moeda(),
                    anterior.qrCode(), anterior.qrCodeUrl(), anterior.expiraEm(),
                    "Outra cobrança PIX já foi iniciada. Nenhuma cobrança adicional foi criada.",
                    anterior.atualizadoEm());
        }

        LOG.info("Cobrança PIX preparada. referencia={} usuario={} ambiente={} recebedorPlataforma={} valorCentavos={}",
                pedido.idempotencia(), idUsuario, conta.getAmbiente(), recebedor, total);
        return criarNoProvedor(conta, persistido, usuario, documentoPagador, enderecoCobranca);
    }

    public Resposta consultar(IdentidadeJwtVO identidade, UUID id) {
        UUID idUsuario = autorizar(identidade);
        var pagamento = persistencia.localizarPorId(id, idUsuario, identidade.getIdAplicacao())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND,
                        "Cobrança PIX não encontrada."));
        return responderExistente(pagamento);
    }

    public ClientePedidosPagarme.ImagemQrPix carregarImagemQrPix(IdentidadeJwtVO identidade, UUID id) {
        UUID idUsuario = autorizar(identidade);
        var pagamento = persistencia.localizarPorId(id, idUsuario, identidade.getIdAplicacao())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND,
                        "Cobrança PIX não encontrada."));
        if (!pagamento.aberto()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "A imagem do QR Code só fica disponível enquanto a cobrança PIX estiver aberta.");
        }
        ContaVO conta = autenticacaoPagarme.selecionarConta();
        validarAmbienteAtual(conta);
        if (!pagamento.getAmbiente().equals(conta.getAmbiente().name())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "O ambiente global mudou desde a criação desta cobrança PIX.");
        }
        try {
            return clientePagarme.carregarImagemQrPix(conta, pagamento.getQrCodeUrl(),
                    pagamento.getIdTransacaoPagarme());
        } catch (ClientePedidosPagarme.FalhaPagarme erro) {
            LOG.error("Falha ao obter imagem do QR Code PIX. pagamento={} ambiente={} http={} codigo={} diagnostico={}",
                    pagamento.getId(), pagamento.getAmbiente(), erro.getStatusHttp(), erro.getCodigo(),
                    erro.getDiagnosticoSeguro(), erro);
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY,
                    "Não foi possível carregar a imagem do QR Code PIX.");
        }
    }

    public Resposta cancelar(IdentidadeJwtVO identidade, UUID id) {
        UUID idUsuario = autorizar(identidade);
        return cancelar(idUsuario, identidade.getIdAplicacao(), id);
    }

    public void cancelarPixAbertoEmSegundoPlano(UUID idUsuario, UUID idAplicacao) {
        var pixAberto = persistencia.localizarAberto(idUsuario, idAplicacao);
        if (pixAberto.isEmpty()) return;
        UUID idPagamento = pixAberto.get().getId();
        CompletableFuture.runAsync(() -> {
            try {
                Resposta resultado = cancelar(idUsuario, idAplicacao, idPagamento);
                if (!encerrado(resultado.status())) {
                    LOG.warn("Cancelamento automático do PIX não confirmado; ficará sujeito à expiração da Pagar.me. pagamento={} status={}",
                            idPagamento, resultado.status());
                }
            } catch (ResponseStatusException erro) {
                LOG.warn("Cancelamento automático do PIX não confirmado; ficará sujeito à expiração da Pagar.me. pagamento={} http={} detalhe={}",
                        idPagamento, erro.getStatusCode().value(), erro.getReason());
            } catch (RuntimeException erro) {
                LOG.warn("Falha no cancelamento automático do PIX; a cobrança seguirá para expiração na Pagar.me. pagamento={} causa={}",
                        idPagamento, erro.getClass().getSimpleName());
            }
        });
    }

    private Resposta cancelar(UUID idUsuario, UUID idAplicacao, UUID id) {
        var pagamento = persistencia.localizarPorId(id, idUsuario, idAplicacao)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND,
                        "Cobrança PIX não encontrada."));
        if (encerrado(pagamento.getStatus())) return resposta(pagamento);
        if (!pagamento.getAmbiente().equals(ambientes.atual().name())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "O ambiente mudou; o cancelamento não foi tentado e a cobrança segue sujeita à expiração da Pagar.me.");
        }
        ContaVO conta = autenticacaoPagarme.selecionarConta();
        if (!conta.getAmbiente().name().equals(pagamento.getAmbiente())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "A conta ativa não corresponde ao ambiente da cobrança; ela segue sujeita à expiração da Pagar.me.");
        }
        if (pagamento.getIdPedidoPagarme() == null || pagamento.getIdPedidoPagarme().isBlank()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "O pedido PIX ainda não está disponível para cancelamento; a cobrança seguirá até expirar na Pagar.me.");
        }

        try {
            pagamento = atualizarPeloProvedor(pagamento, null);
            if (encerrado(pagamento.getStatus())) return resposta(pagamento);
            if (pagamento.getIdCobrancaPagarme() == null || pagamento.getIdCobrancaPagarme().isBlank()) {
                throw new ResponseStatusException(HttpStatus.CONFLICT,
                        "A cobrança PIX ainda não está pronta para cancelamento. Consulte novamente em instantes.");
            }
            LOG.info("Solicitado cancelamento de cobrança PIX para troca de método. id={} ambiente={} cobranca={}",
                    pagamento.getId(), pagamento.getAmbiente(), resumo(pagamento.getIdCobrancaPagarme()));
            var cobranca = clientePagarme.cancelarCobrancaPix(conta, pagamento.getIdCobrancaPagarme());
            if (cobranca == null || "PENDENTE".equals(statusLocal(cobranca, relogio.instant()))
                    || "PROCESSANDO".equals(statusLocal(cobranca, relogio.instant()))) {
                cobranca = clientePagarme.consultarCobrancaPix(conta, pagamento.getIdCobrancaPagarme());
            }
            String statusCobranca = statusLocal(cobranca, relogio.instant());
            LOG.info("Estado da cobrança PIX consultado após cancelamento. id={} cobrança={} statusProvedor={} statusTransacao={} statusLocal={}",
                    pagamento.getId(), resumo(cobranca.id()), cobranca.status(),
                    cobranca.statusTransacao(), statusCobranca);
            if ("PENDENTE".equals(statusCobranca) || "PROCESSANDO".equals(statusCobranca)) {
                pagamento = atualizarPeloProvedor(pagamento, null);
            } else {
                pagamento = atualizarPelaCobranca(pagamento, cobranca, statusCobranca);
            }
            if ("CANCELADO".equals(pagamento.getStatus()) || "EXPIRADO".equals(pagamento.getStatus())
                    || "PAGO".equals(pagamento.getStatus()) || "RECUSADO".equals(pagamento.getStatus())
                    || "ERRO".equals(pagamento.getStatus())) {
                LOG.info("Cancelamento PIX confirmado pelo provedor. id={} ambiente={} status={}",
                        pagamento.getId(), pagamento.getAmbiente(), pagamento.getStatus());
                return resposta(pagamento);
            }
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "A Pagar.me ainda não confirmou o cancelamento; a cobrança permanecerá aberta até pagamento ou expiração automática.");
        } catch (ClientePedidosPagarme.FalhaPagarme erro) {
            LOG.error("Falha ao cancelar ou confirmar cobrança PIX para troca de método. id={} ambiente={} cobranca={} operacao={} http={} codigo={} diagnostico={}",
                    pagamento.getId(), pagamento.getAmbiente(), resumo(pagamento.getIdCobrancaPagarme()),
                    erro.getOperacao(), erro.getStatusHttp(), erro.getCodigo(), erro.getDiagnosticoSeguro(), erro);
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                    "Não foi possível confirmar o cancelamento do PIX; a cobrança permanecerá sujeita à expiração automática.");
        }
    }

    public void processarWebhook(String corpo) {
        JsonNode evento;
        try {
            evento = json.readTree(corpo == null ? "" : corpo);
        } catch (Exception erro) {
            LOG.warn("Webhook PIX recebido com corpo inválido.");
            return;
        }
        if (evento == null || !evento.isObject()) {
            LOG.warn("Webhook PIX recebido sem objeto de evento.");
            return;
        }
        String eventoId = texto(evento, "id");
        String tipo = texto(evento, "type");
        JsonNode dados = evento.path("data");
        if (!dados.isObject()) dados = evento;
        String idPedido = primeiroId(dados, "or_");
        String idCobranca = primeiroId(dados, "ch_");
        LOG.info("Webhook PIX recebido. evento={} tipo={} pedido={} cobranca={}",
                resumo(eventoId), resumo(tipo), resumo(idPedido), resumo(idCobranca));

        var local = persistencia.localizarPorPedidoOuCobranca(idPedido, idCobranca);
        if (local.isEmpty() && idPedido == null) {
            LOG.warn("Webhook PIX sem pedido localizável. evento={} tipo={}", resumo(eventoId), resumo(tipo));
            return;
        }
        if (local.isEmpty()) {
            local = localizarPeloPedidoRemoto(idPedido);
            if (local.isEmpty()) {
                LOG.warn("Webhook PIX de pedido desconhecido. evento={} pedido={}",
                        resumo(eventoId), resumo(idPedido));
                return;
            }
        }
        var pagamento = local.get();
        if (!pagamento.getAmbiente().equals(ambientes.atual().name())) {
            LOG.warn("Webhook PIX de ambiente diferente do global ignorado. evento={} pagamento={} ambienteCobranca={} ambienteAtual={}",
                    resumo(eventoId), pagamento.getId(), pagamento.getAmbiente(), ambientes.atual());
            return;
        }
        if (eventoId != null && !eventoId.isBlank() && eventoId.equals(pagamento.getUltimoEventoId())) {
            LOG.info("Webhook PIX repetido ignorado. evento={} pagamento={}", resumo(eventoId), pagamento.getId());
            return;
        }
        String idPedidoConsulta = pagamento.getIdPedidoPagarme() != null
                ? pagamento.getIdPedidoPagarme() : idPedido;
        if (idPedidoConsulta == null || idPedidoConsulta.isBlank()) {
            LOG.warn("Webhook PIX sem identificador de pedido para consulta. pagamento={}", pagamento.getId());
            return;
        }
        try {
            atualizarPeloProvedor(pagamento, eventoId);
        } catch (ClientePedidosPagarme.FalhaPagarme erro) {
            LOG.error("Falha ao confirmar webhook PIX no Pagar.me. evento={} pagamento={} pedido={} operacao={} http={} codigo={} diagnostico={}",
                    resumo(eventoId), pagamento.getId(), resumo(idPedidoConsulta), erro.getOperacao(),
                    erro.getStatusHttp(), erro.getCodigo(), erro.getDiagnosticoSeguro(), erro);
            if (erro.getStatusHttp() == 0 || erro.getStatusHttp() >= 500) {
                throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                        "Não foi possível confirmar o PIX agora.");
            }
        }
    }

    private Resposta criarNoProvedor(ContaVO conta, PagamentoAnuncioPixEntity pagamento,
            UsuarioEntity usuario, String documento,
            br.com.hubdeservicos.dto.app.PagamentoAnuncioDTO.EnderecoCobranca enderecoCobranca) {
        Instant agora = relogio.instant();
        try {
            var remoto = clientePagarme.criarPedidoPix(conta, pagamento, usuario, documento,
                    enderecoCobranca, EXPIRACAO_SEGUNDOS);
            String status = statusLocal(remoto, agora);
            if ("PENDENTE".equals(status) && semQrCode(remoto)) status = "PROCESSANDO";
            String mensagem = mensagem(status, remoto.diagnostico());
            var atualizado = persistencia.atualizarCriacao(pagamento.getId(),
                    pagamento.getIdUsuario(), pagamento.getIdAplicacao(), status,
                    remoto.id(), remoto.idCobranca(), remoto.idTransacao(), remoto.status(),
                    remoto.statusCobranca(), remoto.qrCode(), remoto.qrCodeUrl(), remoto.expiraEm(),
                    mensagem, relogio.instant());
            LOG.info("Cobrança PIX criada. id={} ambiente={} status={} pedido={} cobranca={}",
                    pagamento.getId(), pagamento.getAmbiente(), status, resumo(remoto.id()),
                    resumo(remoto.idCobranca()));
            return resposta(atualizado);
        } catch (ClientePedidosPagarme.FalhaPagarme erro) {
            String status = statusFalha(erro.getStatusHttp());
            String mensagem = mensagem(status, erro.getDiagnosticoSeguro());
            var atualizado = persistencia.atualizarCriacao(pagamento.getId(),
                    pagamento.getIdUsuario(), pagamento.getIdAplicacao(), status, null, null, null,
                    null, null, null, null, null, mensagem, relogio.instant());
            LOG.error("Falha na integração PIX Pagar.me. referencia={} ambiente={} recebedorPlataforma={} statusLocal={} operacao={} http={} codigo={} diagnostico={}",
                    pagamento.getId(), pagamento.getAmbiente(), pagamento.getIdRecebedorPlataforma(),
                    status, erro.getOperacao(), erro.getStatusHttp(), erro.getCodigo(),
                    erro.getDiagnosticoSeguro(), erro);
            return resposta(atualizado);
        }
    }

    private Resposta responderExistente(PagamentoAnuncioPixEntity pagamento) {
        if (encerrado(pagamento.getStatus())) return resposta(pagamento);
        if (!pagamento.getAmbiente().equals(ambientes.atual().name())) return resposta(pagamento);
        ContaVO conta = autenticacaoPagarme.selecionarConta();
        if (!conta.getAmbiente().name().equals(pagamento.getAmbiente())) return resposta(pagamento);
        Instant agora = relogio.instant();
        if (pagamento.getIdPedidoPagarme() == null) {
            if (pagamento.expirado(agora)) {
                var atualizado = persistencia.atualizarSituacao(pagamento.getId(), "EXPIRADO",
                        null, null, null, null, null, null, null, null, null,
                        PagamentoAnuncioPixPersistencia.mensagemExpirado(), null, agora);
                return resposta(atualizado);
            }
            if (passouPrazoIdempotencia(pagamento)) {
                var atualizado = persistencia.atualizarSituacao(pagamento.getId(), "INDETERMINADO",
                        null, null, null, null, null, null, null, null, null,
                        "Não foi possível confirmar a geração do PIX. Aguarde a expiração desta cobrança antes de gerar outra.",
                        null, agora);
                return resposta(atualizado);
            }
            return resposta(pagamento);
        }
        try {
            return resposta(atualizarPeloProvedor(pagamento, null));
        } catch (ClientePedidosPagarme.FalhaPagarme erro) {
            LOG.warn("Falha ao consultar PIX no Pagar.me. referencia={} ambiente={} pedido={} http={} codigo={} diagnostico={}",
                    pagamento.getId(), pagamento.getAmbiente(), resumo(pagamento.getIdPedidoPagarme()),
                    erro.getStatusHttp(), erro.getCodigo(), erro.getDiagnosticoSeguro());
            return resposta(pagamento);
        }
    }

    private PagamentoAnuncioPixEntity atualizarPeloProvedor(PagamentoAnuncioPixEntity pagamento,
            String eventoId) {
        ContaVO conta = autenticacaoPagarme.selecionarConta();
        var remoto = clientePagarme.consultarPedidoPix(conta, pagamento.getIdPedidoPagarme());
        Instant agora = relogio.instant();
        String status = statusLocal(remoto, agora);
        if (("PENDENTE".equals(status) || "PROCESSANDO".equals(status))
                && remoto.expiraEm() == null && pagamento.expirado(agora)) {
            status = "EXPIRADO";
        }
        String mensagem = mensagem(status, remoto.diagnostico());
        boolean muda = !status.equals(pagamento.getStatus())
                || !igual(pagamento.getQrCode(), remoto.qrCode())
                || !igual(pagamento.getIdTransacaoPagarme(), remoto.idTransacao())
                || eventoId != null && !eventoId.isBlank();
        if (!muda) return pagamento;
        return persistencia.atualizarSituacao(pagamento.getId(), status, remoto.id(),
                remoto.idCobranca(), remoto.idTransacao(), remoto.endToEndId(), remoto.status(),
                remoto.statusCobranca(), remoto.qrCode(), remoto.qrCodeUrl(), remoto.expiraEm(),
                mensagem, eventoId, agora);
    }

    private PagamentoAnuncioPixEntity atualizarPelaCobranca(PagamentoAnuncioPixEntity pagamento,
            ClientePedidosPagarme.CobrancaPixRemota cobranca, String status) {
        return persistencia.atualizarSituacao(pagamento.getId(), status,
                pagamento.getIdPedidoPagarme(), cobranca.id(), cobranca.idTransacao(), cobranca.endToEndId(),
                pagamento.getStatusPedidoPagarme(), cobranca.status(), cobranca.qrCode(), cobranca.qrCodeUrl(),
                cobranca.expiraEm(), mensagem(status, "Estado confirmado pela cobrança no Pagar.me."),
                null, relogio.instant());
    }

    private java.util.Optional<PagamentoAnuncioPixEntity> localizarPeloPedidoRemoto(String idPedido) {
        if (idPedido == null || !idPedido.matches("or_[A-Za-z0-9_-]{8,74}")) return java.util.Optional.empty();
        try {
            ContaVO conta = autenticacaoPagarme.selecionarConta();
            var remoto = clientePagarme.consultarPedidoPix(conta, idPedido);
            var matcher = CODIGO_PIX.matcher(remoto.codigo() == null ? "" : remoto.codigo());
            if (!matcher.matches()) return java.util.Optional.empty();
            UUID id = UUID.fromString(matcher.group(1));
            return persistencia.localizarPorId(id);
        } catch (ClientePedidosPagarme.FalhaPagarme erro) {
            LOG.warn("Falha ao reconciliar pedido PIX pelo webhook. pedido={} http={} codigo={}",
                    resumo(idPedido), erro.getStatusHttp(), erro.getCodigo());
            if (erro.getStatusHttp() == 0 || erro.getStatusHttp() >= 500) {
                throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                        "Não foi possível reconciliar o PIX agora.");
            }
            return java.util.Optional.empty();
        } catch (IllegalArgumentException erro) {
            return java.util.Optional.empty();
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

    private static void validarPagador(UsuarioEntity usuario, String documento) {
        String nome = usuario.getNome() == null ? "" : usuario.getNome().strip();
        String email = usuario.getEmail() == null ? "" : usuario.getEmail().strip();
        String telefone = usuario.getTelefone() == null ? "" : usuario.getTelefone().replaceAll("[^0-9]", "");
        String documentoNumerico = documento == null ? "" : documento.replaceAll("[^0-9]", "");
        if (nome.isBlank() || nome.length() > 64 || email.isBlank() || email.length() > 64
                || !email.contains("@") || !telefone.matches("55[1-9][0-9](?:[2-5][0-9]{7}|9[0-9]{8})")) {
            throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_ENTITY,
                    "Complete nome, e-mail e telefone em Meu Cadastro antes de pagar com PIX.");
        }
        boolean documentoValido = documentoNumerico.length() == 11
                ? DocumentosCredenciamento.cpfValido(documentoNumerico)
                : documentoNumerico.length() == 14 && DocumentosCredenciamento.cnpjValido(documentoNumerico);
        if (!documentoValido) {
            throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_ENTITY,
                    "Informe um CPF ou CNPJ válido para o pagador do PIX.");
        }
    }

    private static br.com.hubdeservicos.dto.app.PagamentoAnuncioDTO.EnderecoCobranca enderecoCobranca(
            UsuarioEntity usuario) {
        if (!usuario.possuiEnderecoCobranca()) {
            throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_ENTITY,
                    "Complete o endereço de cobrança em Meu Cadastro antes de pagar com PIX.");
        }
        var endereco = new br.com.hubdeservicos.dto.app.PagamentoAnuncioDTO.EnderecoCobranca(
                usuario.getEnderecoCobrancaCep(), usuario.getEnderecoCobrancaLogradouro(),
                usuario.getEnderecoCobrancaNumero(), usuario.getEnderecoCobrancaComplemento(),
                usuario.getEnderecoCobrancaBairro(), usuario.getEnderecoCobrancaCidade(),
                usuario.getEnderecoCobrancaUf());
        if (!endereco.cep().matches("[0-9]{8}") || endereco.logradouro().isBlank()
                || endereco.numero().isBlank() || endereco.bairro().isBlank()
                || endereco.cidade().isBlank() || !endereco.uf().matches("[A-Z]{2}")) {
            throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_ENTITY,
                    "Complete o endereço de cobrança em Meu Cadastro antes de pagar com PIX.");
        }
        return endereco;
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
        if (todasVagas.map(PagamentoPixService::normalizar)
                .map(valor -> valor.toLowerCase(Locale.ROOT))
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
            pedido.vagas().stream().map(PagamentoPixService::normalizar).sorted().forEach(vagas::add);
            ArrayNode personalizadas = canonico.putArray("vagasPersonalizadas");
            pedido.vagasPersonalizadas().stream().map(PagamentoPixService::normalizar).sorted()
                    .forEach(personalizadas::add);
            canonico.put("push", pedido.push());
            ArrayNode datas = canonico.putArray("datasPush");
            pedido.datasPush().stream().map(LocalDateTime::toString).sorted().forEach(datas::add);
            canonico.put("banner", pedido.banner());
            canonico.put("periodosBanner", pedido.periodosBanner());
            canonico.put("inicioBanner", pedido.inicioBanner() == null ? "" : pedido.inicioBanner().toString());
            canonico.set("jornadas", JornadaTrabalhoValidador.jsonCanonico(json, jornadas));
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
        pedido.vagas().stream().map(PagamentoPixService::normalizar).sorted().forEach(vagas::add);
        ArrayNode personalizadas = dados.putArray("vagasPersonalizadas");
        pedido.vagasPersonalizadas().stream().map(PagamentoPixService::normalizar).sorted()
                .forEach(personalizadas::add);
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

    private static void validarMesmoConteudo(PagamentoAnuncioPixEntity pagamento, String hash) {
        if (!MessageDigest.isEqual(pagamento.getHashRequisicao().getBytes(StandardCharsets.UTF_8),
                hash.getBytes(StandardCharsets.UTF_8))) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "A chave de pagamento já foi usada com outros dados.");
        }
    }

    private boolean passouPrazoIdempotencia(PagamentoAnuncioPixEntity pagamento) {
        Duration duracao = pagamento.getAmbiente().equals("DEV") ? Duration.ofMinutes(5) : Duration.ofHours(24);
        return pagamento.getCriadoEm().plus(duracao).isBefore(relogio.instant());
    }

    private static boolean encerrado(String status) {
        return "PAGO".equals(status) || "RECUSADO".equals(status) || "EXPIRADO".equals(status)
                || "ESTORNADO".equals(status) || "ERRO".equals(status) || "CANCELADO".equals(status);
    }

    private static boolean semQrCode(ClientePedidosPagarme.PedidoPixRemoto remoto) {
        return remoto.qrCode() == null || remoto.qrCode().isBlank();
    }

    private static String statusLocal(ClientePedidosPagarme.PedidoPixRemoto remoto, Instant agora) {
        String pedido = normalizarStatus(remoto.status());
        String cobranca = normalizarStatus(remoto.statusCobranca());
        String transacao = normalizarStatus(remoto.statusTransacao());
        if (estornado(pedido) || estornado(cobranca) || estornado(transacao)) return "ESTORNADO";
        if (pago(pedido) || pago(cobranca) || pago(transacao)) return "PAGO";
        if (falhou(pedido) || falhou(cobranca) || falhou(transacao)) return "RECUSADO";
        if (cancelado(pedido) || cancelado(cobranca) || cancelado(transacao)) return "CANCELADO";
        if (expirado(pedido) || expirado(cobranca) || expirado(transacao)) return "EXPIRADO";
        if (processando(pedido) || processando(cobranca) || processando(transacao)) return "PROCESSANDO";
        if (remoto.expiraEm() != null && !agora.isBefore(remoto.expiraEm())) return "EXPIRADO";
        return "PENDENTE";
    }

    private static String statusLocal(ClientePedidosPagarme.CobrancaPixRemota remoto, Instant agora) {
        String cobranca = normalizarStatus(remoto.status());
        String transacao = normalizarStatus(remoto.statusTransacao());
        if (estornado(cobranca) || estornado(transacao)) return "ESTORNADO";
        if (pago(cobranca) || pago(transacao)) return "PAGO";
        if (falhou(cobranca) || falhou(transacao)) return "RECUSADO";
        if (cancelado(cobranca) || cancelado(transacao)) return "CANCELADO";
        if (expirado(cobranca) || expirado(transacao)) return "EXPIRADO";
        if (processando(cobranca) || processando(transacao)) return "PROCESSANDO";
        if (remoto.expiraEm() != null && !agora.isBefore(remoto.expiraEm())) return "EXPIRADO";
        return "PENDENTE";
    }

    private static String normalizarStatus(String status) {
        return status == null ? "" : status.toLowerCase(Locale.ROOT);
    }

    private static boolean pago(String status) {
        return "paid".equals(status) || "overpaid".equals(status);
    }

    private static boolean estornado(String status) {
        return "refunded".equals(status) || "pending_refund".equals(status);
    }

    private static boolean falhou(String status) {
        return "failed".equals(status) || "with_error".equals(status) || "error".equals(status)
                || "underpaid".equals(status);
    }

    private static boolean cancelado(String status) {
        return "canceled".equals(status) || "cancelled".equals(status);
    }

    private static boolean expirado(String status) {
        return "expired".equals(status);
    }

    private static boolean processando(String status) {
        return "processing".equals(status) || "authorized".equals(status);
    }

    private static String statusFalha(int statusHttp) {
        if (statusHttp == 401 || statusHttp == 403) return "ERRO";
        if (statusHttp == 400 || statusHttp == 412 || statusHttp == 422) return "RECUSADO";
        return "INDETERMINADO";
    }

    private static String mensagem(String status) {
        return switch (status) {
            case "PAGO" -> "Pagamento PIX confirmado.";
            case "PENDENTE" -> "PIX gerado. Pague com o QR Code ou o código copia e cola.";
            case "PROCESSANDO" -> "O PIX está sendo processado. Consulte o status em instantes.";
            case "RECUSADO" -> "O PIX foi recusado. Gere uma nova cobrança.";
            case "CANCELADO" -> "O PIX foi cancelado. Você pode escolher outra forma de pagamento.";
            case "EXPIRADO" -> "O PIX expirou. Gere uma nova cobrança.";
            case "ESTORNADO" -> "O pagamento PIX foi estornado.";
            case "ERRO" -> "O serviço de pagamento está indisponível. Tente novamente mais tarde.";
            default -> "Não foi possível confirmar o PIX. Consulte o status antes de gerar outra cobrança.";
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

    private static long centavos(BigDecimal valor) {
        return valor.setScale(2, RoundingMode.UNNECESSARY).movePointRight(2).longValueExact();
    }

    private static String normalizar(String valor) {
        return valor == null ? "" : valor.strip().replaceAll("\\s+", " ");
    }

    private static String texto(JsonNode objeto, String campo) {
        JsonNode valor = objeto == null ? null : objeto.get(campo);
        return valor == null || valor.isNull() ? "" : valor.asText();
    }

    private static String primeiroId(JsonNode objeto, String prefixo) {
        if (objeto == null) return null;
        for (String campo : List.of("id", "order_id")) {
            String valor = texto(objeto, campo);
            if (valor.startsWith(prefixo)) return valor;
        }
        JsonNode pedido = objeto.path("order");
        if (pedido.isObject()) {
            String valor = texto(pedido, "id");
            if (valor.startsWith(prefixo)) return valor;
        }
        JsonNode cobranca = objeto.path("charge");
        if (cobranca.isObject()) {
            String valor = texto(cobranca, "id");
            if (valor.startsWith(prefixo)) return valor;
        }
        JsonNode cobrancas = objeto.path("charges");
        if (cobrancas.isArray()) {
            for (JsonNode item : cobrancas) {
                String valor = texto(item, "id");
                if (valor.startsWith(prefixo)) return valor;
            }
        }
        return null;
    }

    private static String resumo(String valor) {
        if (valor == null || valor.isBlank()) return "-";
        String limpo = valor.replaceAll("[^A-Za-z0-9_.-]", "");
        return limpo.substring(0, Math.min(limpo.length(), 80));
    }

    private static boolean igual(String a, String b) {
        return a == null ? b == null || b.isBlank() : a.equals(b);
    }

    private static Resposta resposta(PagamentoAnuncioPixEntity pagamento) {
        return new Resposta(pagamento.getId(), pagamento.getStatus(), pagamento.getValorCentavos(), "BRL",
                pagamento.getQrCode(), pagamento.getQrCodeUrl(), pagamento.getExpiraEm(),
                pagamento.getMensagem(), pagamento.getAtualizadoEm());
    }
}
