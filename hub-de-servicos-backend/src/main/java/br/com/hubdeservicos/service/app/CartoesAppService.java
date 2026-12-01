package br.com.hubdeservicos.service.app;

import br.com.hubdeservicos.dto.cartao.CartoesTokenizacaoDTO.CartaoResumoDTO;
import br.com.hubdeservicos.dto.cartao.CartoesTokenizacaoDTO.ConfiguracaoDTO;
import br.com.hubdeservicos.dto.cartao.CartoesTokenizacaoDTO.AdicionarDTO;
import br.com.hubdeservicos.entity.usuario.PapelUsuario;
import br.com.hubdeservicos.entity.cartao.CartaoPagarmeEntity;
import br.com.hubdeservicos.entity.cartao.CarteiraCartaoPagarmeEntity;
import br.com.hubdeservicos.repository.cartao.CartaoPagarmeRepository;
import br.com.hubdeservicos.repository.cartao.CarteiraCartaoPagarmeRepository;
import br.com.hubdeservicos.repository.usuario.UsuarioRepository;
import br.com.hubdeservicos.service.autenticacao.IdentidadeJwtVO;
import br.com.hubdeservicos.service.credenciamento.AutenticacaoPagarme;
import br.com.hubdeservicos.service.credenciamento.AutenticacaoPagarme.ContaVO;
import br.com.hubdeservicos.service.configuracao.ConfiguracoesExternasService;
import br.com.hubdeservicos.service.configuracao.AmbienteServicosService;
import br.com.hubdeservicos.service.administracao.PermissoesPlataformaService;
import br.com.hubdeservicos.service.autenticacao.AutenticacaoService;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class CartoesAppService {
    private final UsuarioRepository usuarios;
    private final CarteiraCartaoPagarmeRepository carteiras;
    private final CartaoPagarmeRepository cartoes;
    private final ConfiguracoesExternasService configuracoes;
    private final AmbienteServicosService ambientes;
    private final AutenticacaoPagarme autenticacao;
    private final ClienteCartoesPagarme clientePagarme;
    private final PermissoesPlataformaService permissoes;
    private final AutenticacaoService appAutenticacao;

    public CartoesAppService(UsuarioRepository usuarios, CarteiraCartaoPagarmeRepository carteiras,
            CartaoPagarmeRepository cartoes, ConfiguracoesExternasService configuracoes,
            AmbienteServicosService ambientes,
            AutenticacaoPagarme autenticacao, ClienteCartoesPagarme clientePagarme,
            PermissoesPlataformaService permissoes,
            AutenticacaoService appAutenticacao) {
        this.usuarios = usuarios;
        this.carteiras = carteiras;
        this.cartoes = cartoes;
        this.configuracoes = configuracoes;
        this.ambientes = ambientes;
        this.autenticacao = autenticacao;
        this.clientePagarme = clientePagarme;
        this.permissoes = permissoes;
        this.appAutenticacao = appAutenticacao;
    }

    @Transactional(readOnly = true)
    public ConfiguracaoDTO configuracao(IdentidadeJwtVO identidade) {
        autorizar(identidade);
        var stone = configuracoes.lerStone();
        String publicKey = stone.getPublicKey();
        boolean chavePublicaValida = publicKey != null && (stone.getAmbiente().name().equals("DEV")
                ? publicKey.matches("pk_test_[A-Za-z0-9_-]+")
                : publicKey.matches("pk_[A-Za-z0-9_-]+") && !publicKey.startsWith("pk_test_"));
        if (!chavePublicaValida) {
            throw indisponivel();
        }
        return new ConfiguracaoDTO(stone.getAmbiente().name(), publicKey);
    }

    @Transactional
    public List<CartaoResumoDTO> listar(IdentidadeJwtVO identidade) {
        UUID usuario = autorizar(identidade);
        var carteira = carteiras.findByIdUsuarioAndIdAplicacaoAndAmbiente(usuario,
                identidade.getIdAplicacao(), ambientes.atual().name());
        if (carteira.isEmpty()) {
            return List.of();
        }
        return cartoes.findByIdCarteiraOrderByCriadoEm(carteira.get().getId()).stream()
                .map(cartao -> new CartaoResumoDTO(cartao.getIdCartaoPagarme(), cartao.getBandeira(),
                        cartao.getUltimosQuatro()))
                .toList();
    }

    @Transactional
    public List<CartaoResumoDTO> adicionar(IdentidadeJwtVO identidade, AdicionarDTO dados) {
        UUID usuario = autorizar(identidade);
        if (dados == null || dados.card() == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Informe os dados do cartão.");
        }
        usuarios.bloquearPorId(usuario).orElseThrow();
        ContaVO conta = autenticacao.selecionarConta();
        String tokenTemporario = clientePagarme.tokenizar(conta, dados.card());
        var carteira = localizarOuCriarCarteira(identidade, usuario, conta);
        CartaoResumoDTO cartao = clientePagarme.criar(conta, carteira.getIdCustomerPagarme(), tokenTemporario);
        salvarResumo(carteira.getId(), cartao);
        return listar(identidade);
    }

    @Transactional
    public List<CartaoResumoDTO> excluir(IdentidadeJwtVO identidade, String idCartao) {
        UUID usuario = autorizar(identidade);
        ContaVO conta = autenticacao.selecionarConta();
        var carteira = carteiras.findByIdUsuarioAndIdAplicacaoAndAmbiente(usuario,
                identidade.getIdAplicacao(), conta.getAmbiente().name())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Cartão não encontrado."));
        List<CartaoResumoDTO> atuais = clientePagarme.listar(conta, carteira.getIdCustomerPagarme());
        boolean pertenceCarteira = atuais.stream().anyMatch(cartao -> cartao.id().equals(idCartao));
        if (pertenceCarteira) {
            clientePagarme.excluir(conta, carteira.getIdCustomerPagarme(), idCartao);
        }
        cartoes.deleteByIdCarteiraAndIdCartaoPagarme(carteira.getId(), idCartao);
        return listar(identidade);
    }

    private CarteiraCartaoPagarmeEntity localizarOuCriarCarteira(IdentidadeJwtVO identidade, UUID usuario, ContaVO conta) {
        var atual = carteiras.findByIdUsuarioAndIdAplicacaoAndAmbiente(usuario,
                identidade.getIdAplicacao(), conta.getAmbiente().name());
        if (atual.isPresent()) return atual.get();
        String referencia = identidade.getIdAplicacao() + ":" + usuario + ":" + conta.getAmbiente();
        String codigo;
        try {
            byte[] resumo = java.security.MessageDigest.getInstance("SHA-256").digest(referencia.getBytes(java.nio.charset.StandardCharsets.UTF_8));
            codigo = "hub-" + java.util.HexFormat.of().formatHex(resumo, 0, 20);
        } catch (java.security.NoSuchAlgorithmException erro) {
            throw new IllegalStateException("SHA-256 indisponível.", erro);
        }
        String corpoCustomer = "{\"name\":\"Conta Empresa Hub\",\"code\":\"" + codigo + "\"}";
        String customerId = clientePagarme.criarCustomer(conta, corpoCustomer);
        var carteira = new CarteiraCartaoPagarmeEntity(UUID.randomUUID(), usuario,
                identidade.getIdAplicacao(), conta.getAmbiente().name(), customerId);
        return carteiras.save(carteira);
    }

    private void salvarResumo(UUID idCarteira, CartaoResumoDTO remoto) {
        if (!cartoes.existsByIdCarteiraAndIdCartaoPagarme(idCarteira, remoto.id())) {
            var cartao = new CartaoPagarmeEntity(UUID.randomUUID(), idCarteira,
                    remoto.id(), remoto.bandeira(), remoto.ultimosQuatro());
            cartoes.save(cartao);
        }
    }

    private UUID autorizar(IdentidadeJwtVO identidade) {
        if (identidade == null) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Apenas contas Empresa podem gerenciar cartões.");
        }
        UUID usuario = appAutenticacao.consultarUsuario(AutenticacaoAppService.SLUG, identidade).getId();
        if (!permissoes.consultarPapeis(usuario).contains(PapelUsuario.EMPRESA)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Apenas contas Empresa podem gerenciar cartões.");
        }
        return usuario;
    }

    private static ResponseStatusException indisponivel() {
        return new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Chave pública Pagar.me indisponível.");
    }
}
