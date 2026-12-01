package br.com.hubdeservicos.service.usuario;

import br.com.hubdeservicos.entity.usuario.UsuarioEntity;
import br.com.hubdeservicos.repository.usuario.UsuarioRepository;
import java.util.Objects;
import org.hibernate.exception.ConstraintViolationException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

@Service
public class TelefoneUsuarioService {
    private final UsuarioRepository usuarios;
    public TelefoneUsuarioService(UsuarioRepository usuarios) {
        this.usuarios = usuarios;
    }

    public void atualizar(UsuarioEntity usuario, String entrada) {
        String telefone = normalizar(entrada);
        if (Objects.equals(usuario.getTelefone(), telefone)) {
            return;
        }
        verificarDisponibilidade(usuario.getId(), telefone);
        usuario.atualizarTelefone(telefone);
        try {
            usuarios.flush();
        } catch (DataIntegrityViolationException erro) {
            if (erro.getCause() instanceof ConstraintViolationException violacao
                    && "uk_usuario_telefone".equals(violacao.getConstraintName())) {
                throw duplicado();
            }
            throw erro;
        }
    }

    public static String normalizar(String entrada) {
        if (entrada == null || entrada.isBlank()) {
            return null;
        }
        if (!entrada.strip().matches("[+]?[0-9(). -]+")) {
            throw invalido();
        }
        String numero = entrada.replaceAll("[^0-9]", "");
        if (entrada.strip().startsWith("+") || numero.length() >= 12) {
            if (!numero.startsWith("55")) {
                throw invalido();
            }
            numero = numero.substring(2);
        }
        if (!numero.matches("[1-9][0-9]([2-5][0-9]{7}|9[0-9]{8})")) {
            throw invalido();
        }
        return "+55" + numero;
    }

    private void verificarDisponibilidade(java.util.UUID id, String telefone) {
        if (telefone != null && usuarios.existsByTelefoneAndIdNot(telefone, id)) {
            throw duplicado();
        }
    }

    private static ResponseStatusException invalido() {
        var responseStatusExceptionPreparado = new ResponseStatusException(HttpStatus.BAD_REQUEST,
                "Informe um telefone brasileiro válido com DDD.");
        return responseStatusExceptionPreparado;
    }

    private static ResponseStatusException duplicado() {
        var responseStatusExceptionPreparado2 = new ResponseStatusException(HttpStatus.CONFLICT,
                "Este telefone já está em uso por outra conta.");
        return responseStatusExceptionPreparado2;
    }
}
