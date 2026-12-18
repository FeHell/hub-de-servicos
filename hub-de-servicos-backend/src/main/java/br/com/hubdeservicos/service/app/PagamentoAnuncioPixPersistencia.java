package br.com.hubdeservicos.service.app;

import br.com.hubdeservicos.entity.app.PagamentoAnuncioPixEntity;
import br.com.hubdeservicos.repository.app.PagamentoAnuncioRepository;
import br.com.hubdeservicos.repository.app.PagamentoAnuncioPixRepository;
import br.com.hubdeservicos.repository.usuario.UsuarioRepository;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class PagamentoAnuncioPixPersistencia {
    private final PagamentoAnuncioPixRepository pagamentos;
    private final PagamentoAnuncioRepository pagamentosCartao;
    private final UsuarioRepository usuarios;
    private final ContratacaoOportunidadeService contratacoes;

    public PagamentoAnuncioPixPersistencia(PagamentoAnuncioPixRepository pagamentos,
            PagamentoAnuncioRepository pagamentosCartao,
            UsuarioRepository usuarios, ContratacaoOportunidadeService contratacoes) {
        this.pagamentos = pagamentos;
        this.pagamentosCartao = pagamentosCartao;
        this.usuarios = usuarios;
        this.contratacoes = contratacoes;
    }

    @Transactional
    public Registro registrar(PagamentoAnuncioPixEntity pagamento, Instant agora) {
        usuarios.bloquearPorId(pagamento.getIdUsuario()).orElseThrow();
        var mesmaChave = pagamentos.findByIdUsuarioAndIdAplicacaoAndIdempotencia(
                pagamento.getIdUsuario(), pagamento.getIdAplicacao(), pagamento.getIdempotencia());
        if (mesmaChave.isPresent()) return new Registro(mesmaChave.get(), false, null);
        var cartaoAberto = pagamentosCartao.findFirstByIdUsuarioAndIdAplicacaoAndStatusInOrderByCriadoEmDesc(
                pagamento.getIdUsuario(), pagamento.getIdAplicacao(),
                List.of("PROCESSANDO", "PENDENTE", "INDETERMINADO"));
        if (cartaoAberto.isPresent()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Conclua ou consulte o pagamento com cartão atual antes de gerar um PIX.");
        }
        // Capturar o ID sob o bloqueio do usuário evita que a tarefa assíncrona cancele o novo PIX.
        UUID idPixAnterior = localizarAberto(pagamento.getIdUsuario(), pagamento.getIdAplicacao(),
                pagamento.getAmbiente()).filter(pix -> !pix.expirado(agora))
                .map(PagamentoAnuncioPixEntity::getId).orElse(null);
        var persistido = pagamentos.saveAndFlush(pagamento);
        // A oportunidade nasce já na geração do QR Code (serviços PENDENTE):
        // o PIX pode ser salvo e a tela fechada, e o webhook apenas a confirma.
        contratacoes.registrarPix(persistido, agora);
        return new Registro(persistido, true, idPixAnterior);
    }

    public record Registro(PagamentoAnuncioPixEntity pagamento, boolean criado, UUID idPixAnterior) {
    }

    @Transactional(readOnly = true)
    public Optional<PagamentoAnuncioPixEntity> localizarPorIdempotencia(UUID usuario, UUID aplicacao,
            UUID idempotencia) {
        return pagamentos.findByIdUsuarioAndIdAplicacaoAndIdempotencia(usuario, aplicacao, idempotencia);
    }

    @Transactional(readOnly = true)
    public Optional<PagamentoAnuncioPixEntity> localizarPorId(UUID id, UUID usuario, UUID aplicacao) {
        return pagamentos.findByIdAndIdUsuarioAndIdAplicacao(id, usuario, aplicacao);
    }

    @Transactional(readOnly = true)
    public Optional<PagamentoAnuncioPixEntity> localizarAberto(UUID usuario, UUID aplicacao, String ambiente) {
        return pagamentos.findFirstByIdUsuarioAndIdAplicacaoAndAmbienteAndStatusInOrderByCriadoEmDesc(
                usuario, aplicacao, ambiente, List.of("PROCESSANDO", "PENDENTE", "INDETERMINADO"));
    }

    @Transactional
    public PagamentoAnuncioPixEntity atualizarCriacao(UUID id, UUID usuario, UUID aplicacao,
            String status, String idPedido, String idCobranca, String idTransacao,
            String statusPedido, String statusCobranca, String qrCode, String qrCodeUrl,
            Instant expiraEm, String mensagem, Instant agora) {
        var pagamento = pagamentos.findByIdAndIdUsuarioAndIdAplicacao(id, usuario, aplicacao).orElseThrow();
        pagamento.registrarPix(idPedido, idCobranca, idTransacao, statusPedido, statusCobranca,
                qrCode, qrCodeUrl, expiraEm, status, mensagem, agora);
        if ("PAGO".equals(status)) {
            contratacoes.confirmarPix(pagamento, agora);
        } else if ("ESTORNADO".equals(status)) {
            contratacoes.estornarPix(pagamento, agora);
        }
        return pagamento;
    }

    @Transactional(readOnly = true)
    public Optional<PagamentoAnuncioPixEntity> localizarPorPedidoOuCobranca(String idPedido, String idCobranca) {
        if (idPedido != null) {
            var porPedido = pagamentos.findFirstByIdPedidoPagarme(idPedido);
            if (porPedido.isPresent()) return porPedido;
        }
        if (idCobranca != null) return pagamentos.findFirstByIdCobrancaPagarme(idCobranca);
        return Optional.empty();
    }

    @Transactional(readOnly = true)
    public Optional<PagamentoAnuncioPixEntity> localizarPorId(UUID id) {
        return pagamentos.findById(id);
    }

    @Transactional
    public PagamentoAnuncioPixEntity atualizarSituacao(UUID id, String status, String idPedido,
            String idCobranca, String idTransacao, String endToEndId, String statusPedido,
            String statusCobranca, String qrCode, String qrCodeUrl, Instant expiraEm,
            String mensagem, String eventoId, Instant agora) {
        var pagamento = pagamentos.findById(id).orElseThrow();
        pagamento.atualizarSituacao(status, idPedido, idCobranca, idTransacao, endToEndId,
                statusPedido, statusCobranca, qrCode, qrCodeUrl, expiraEm, mensagem, eventoId, agora);
        if ("PAGO".equals(status)) {
            contratacoes.confirmarPix(pagamento, agora);
        } else if ("ESTORNADO".equals(status)) {
            contratacoes.estornarPix(pagamento, agora);
        }
        return pagamento;
    }

    public static String mensagemExpirado() {
        return "O PIX expirou. Gere uma nova cobrança.";
    }
}
