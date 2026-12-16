package br.com.hubdeservicos.service.app;

import br.com.hubdeservicos.entity.app.PagamentoAnuncioEntity;
import br.com.hubdeservicos.repository.app.PagamentoAnuncioPixRepository;
import br.com.hubdeservicos.repository.app.PagamentoAnuncioRepository;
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
public class PagamentoAnuncioPersistencia {
    private final PagamentoAnuncioRepository pagamentos;
    private final PagamentoAnuncioPixRepository pagamentosPix;
    private final UsuarioRepository usuarios;

    public PagamentoAnuncioPersistencia(PagamentoAnuncioRepository pagamentos,
            PagamentoAnuncioPixRepository pagamentosPix, UsuarioRepository usuarios) {
        this.pagamentos = pagamentos;
        this.pagamentosPix = pagamentosPix;
        this.usuarios = usuarios;
    }

    @Transactional
    public Registro registrar(PagamentoAnuncioEntity pagamento) {
        usuarios.bloquearPorId(pagamento.getIdUsuario()).orElseThrow();
        var mesmaChave = pagamentos.findByIdUsuarioAndIdAplicacaoAndIdempotencia(
                pagamento.getIdUsuario(), pagamento.getIdAplicacao(), pagamento.getIdempotencia());
        if (mesmaChave.isPresent()) return new Registro(mesmaChave.get(), false);
        var pixAberto = pagamentosPix.findFirstByIdUsuarioAndIdAplicacaoAndStatusInOrderByCriadoEmDesc(
                pagamento.getIdUsuario(), pagamento.getIdAplicacao(),
                List.of("PROCESSANDO", "PENDENTE", "INDETERMINADO"));
        if (pixAberto.isPresent()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Cancele ou conclua o PIX atual antes de iniciar um pagamento com cartão.");
        }
        var pagamentoAberto = pagamentos.findFirstByIdUsuarioAndIdAplicacaoAndStatusInOrderByCriadoEmDesc(
                pagamento.getIdUsuario(), pagamento.getIdAplicacao(),
                List.of("PROCESSANDO", "PENDENTE", "INDETERMINADO"));
        if (pagamentoAberto.isPresent()) return new Registro(pagamentoAberto.get(), false);
        return new Registro(pagamentos.saveAndFlush(pagamento), true);
    }

    public record Registro(PagamentoAnuncioEntity pagamento, boolean criado) {
    }

    @Transactional(readOnly = true)
    public Optional<PagamentoAnuncioEntity> localizarPorIdempotencia(UUID usuario, UUID aplicacao, UUID idempotencia) {
        return pagamentos.findByIdUsuarioAndIdAplicacaoAndIdempotencia(usuario, aplicacao, idempotencia);
    }

    @Transactional(readOnly = true)
    public Optional<PagamentoAnuncioEntity> localizarPorId(UUID id, UUID usuario, UUID aplicacao) {
        return pagamentos.findByIdAndIdUsuarioAndIdAplicacao(id, usuario, aplicacao);
    }

    @Transactional
    public PagamentoAnuncioEntity atualizar(UUID id, UUID usuario, UUID aplicacao, String status,
            String idPedido, String statusPedido, String mensagem, Instant agora) {
        var pagamento = pagamentos.findByIdAndIdUsuarioAndIdAplicacao(id, usuario, aplicacao).orElseThrow();
        pagamento.atualizarResultado(status, idPedido, statusPedido, mensagem, agora);
        return pagamento;
    }
}
