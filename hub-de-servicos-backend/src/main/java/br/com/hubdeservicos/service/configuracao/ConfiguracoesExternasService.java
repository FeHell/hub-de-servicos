package br.com.hubdeservicos.service.configuracao;

import br.com.hubdeservicos.common.StatusCadastro;
import br.com.hubdeservicos.dto.configuracao.ContratosConfiguracao.ConfiguracaoExternaInfoBean;
import br.com.hubdeservicos.dto.configuracao.ContratosConfiguracao.ServicoInfoBean;
import br.com.hubdeservicos.entity.configuracao.ConfiguracaoSistemaEntity;
import br.com.hubdeservicos.entity.configuracao.ServicoExterno;
import br.com.hubdeservicos.repository.configuracao.ConfiguracaoSistemaRepository;
import br.com.hubdeservicos.service.configuracao.CriptografiaCredenciais.CredencialIndisponivel;
import java.time.Clock;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
@Transactional(readOnly = true)
public class ConfiguracoesExternasService {
    private static final String STONE_SECRET_DEV = "stone.dev.secretKey";
    private static final String STONE_SECRET_PROD = "stone.prod.secretKey";
    private static final List<String> STONE_DEV;
    static {

        STONE_DEV = List.of("stone.dev.accountId", "stone.dev.publicKey", STONE_SECRET_DEV,
                "stone.dev.recipientMaster");
    }
    private static final List<String> STONE_PROD;
    static {

        STONE_PROD = List.of("stone.prod.accountId", "stone.prod.publicKey", STONE_SECRET_PROD,
                "stone.prod.recipientMaster");
    }
    private static final List<String> STONE_CHAVES = Stream
            .concat(STONE_DEV.stream(), STONE_PROD.stream()).toList();
    private static final List<String> FIREBASE_AMBIENTES = List.of("firebase.android.dev.", "firebase.android.prod.");
    private static final List<String> FIREBASE_CHAVES = FIREBASE_AMBIENTES.stream()
            .flatMap(prefixo -> Stream.of(prefixo + "projectId", prefixo + "enabled")).toList();
    private static final Pattern FIREBASE_PROJECT_ID = Pattern.compile("[a-z][a-z0-9-]{4,28}[a-z0-9]");

    private final AmbienteServicosService ambientes;
    private final ConfiguracaoSistemaRepository repositorio;
    private final CriptografiaCredenciais criptografia;
    private final Clock relogio;

    public ConfiguracoesExternasService(ConfiguracaoSistemaRepository repositorio, CriptografiaCredenciais criptografia,
            Clock relogio, AmbienteServicosService ambientes) {
        this.repositorio = repositorio;
        this.criptografia = criptografia;
        this.relogio = relogio;
        this.ambientes = ambientes;
    }

    public ServicoInfoBean consultar(ServicoExterno servico) {
        return descrever(servico, false);
    }

    public ServicoInfoBean consultarComCredenciais(ServicoExterno servico) {
        try {
            return descrever(servico, true);
        } catch (CredencialIndisponivel erro) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                    "Não foi possível consultar a credencial protegida.");
        }
    }

    @Transactional
    public Set<ConfiguracaoSistemaEntity> atualizar(ServicoExterno servico, Map<String, String> valores) {
        var entradas = repositorio.findForUpdateByServicoOrderByChave(servico.name()).stream()
                .collect(Collectors.toMap(ConfiguracaoSistemaEntity::getChave, Function.identity()));
        if (servico == ServicoExterno.FIREBASE_ANDROID) {
            validarFirebaseAndroid(entradas, valores);
        }
        var chaves = chaves(servico);
        var alteradas = new LinkedHashSet<ConfiguracaoSistemaEntity>();
        for (var atualizacao : valores.entrySet()) {
            String chave = atualizacao.getKey();
            String valor = atualizacao.getValue() == null ? "" : atualizacao.getValue().strip();
            var entrada = entradas.get(chave);
            if (!chaves.contains(chave) || entrada == null) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Configuração inválida para este serviço.");
            }
            boolean sensivel = sensivel(chave);
            if (entrada.isSensivel() != sensivel || entrada.getStatus() != StatusCadastro.ATIVO) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "A configuração solicitada está indisponível.");
            }
            if (sensivel && valor.isEmpty()) {
                continue;
            }
            if (sensivel) {
                if (valor.chars().anyMatch(Character::isISOControl)) {
                    throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                            "Configuração contém caracteres inválidos.");
                }
                try {
                    valor = criptografia.criptografar(contexto(servico, chave), valor);
                } catch (CredencialIndisponivel erro) {
                    throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                            "Proteção de credenciais indisponível. Verifique a chave mestra do backend.");
                }
            } else {
                if (valor.chars().anyMatch(Character::isISOControl)) {
                    throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                            "Configuração contém caracteres inválidos.");
                }
            }
            if (!entrada.getValor().equals(valor)) {
                entrada.atualizarValor(valor, relogio.instant());
                alteradas.add(entrada);
            }
        }
        return alteradas;
    }

    private static void validarFirebaseAndroid(Map<String, ConfiguracaoSistemaEntity> entradas,
            Map<String, String> valores) {
        for (String ambiente : FIREBASE_AMBIENTES) {
            String chaveAtivacao = ambiente + "enabled";
            String chaveProjeto = ambiente + "projectId";
            if (!valores.containsKey(chaveAtivacao) && !valores.containsKey(chaveProjeto)) {
                continue;
            }
            String ativacao = valorFirebase(entradas, valores, chaveAtivacao, "false");
            String projeto = valorFirebase(entradas, valores, chaveProjeto, "");
            if (!ativacao.equals("true") && !ativacao.equals("false")) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Selecione uma opção de envio válida.");
            }
            if ((ativacao.equals("true") || !projeto.isEmpty()) && !FIREBASE_PROJECT_ID.matcher(projeto).matches()) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                        "Informe um ID de projeto Firebase válido para este ambiente.");
            }
        }
    }

    private static String valorFirebase(Map<String, ConfiguracaoSistemaEntity> entradas, Map<String, String> valores,
            String chave, String padrao) {
        var entrada = entradas.get(chave);
        if (entrada == null || entrada.getStatus() != StatusCadastro.ATIVO || entrada.isSensivel()) {
            return padrao;
        }
        String valor = valores.getOrDefault(chave, entrada.getValor());
        return valor == null ? "" : valor.strip();
    }

    private static String valorAtivo(List<ConfiguracaoSistemaEntity> entradas, String chave, boolean sensivel) {
        return entradas.stream()
                .filter(e -> e.getChave().equals(chave) && e.isSensivel() == sensivel
                        && e.getStatus() == StatusCadastro.ATIVO)
                .map(ConfiguracaoSistemaEntity::getValor).findFirst().orElse("");
    }

    private ServicoInfoBean descrever(ServicoExterno servico, boolean incluirCredenciais) {
        var chaves = chaves(servico);
        var configuracoes = repositorio.findByServicoOrderByChave(servico.name()).stream()
                .filter(e -> chaves.contains(e.getChave())).map(e -> {
                    boolean sensivel = e.isSensivel() || sensivel(e.getChave());
                    boolean cadastrada = !e.getValor().isBlank();
                    String valor = null;
                    if (cadastrada && !sensivel) {
                        valor = e.getValor();
                    } else {
                        if (cadastrada && incluirCredenciais) {
                            valor = criptografia.descriptografar(contexto(servico, e.getChave()), e.getValor());
                        }
                    }
                    ConfiguracaoExternaInfoBean configuracaoExternaInfoPreparado = new ConfiguracaoExternaInfoBean();
                    configuracaoExternaInfoPreparado.setChave(e.getChave());
                    configuracaoExternaInfoPreparado.setConfigurada(cadastrada);
                    configuracaoExternaInfoPreparado.setSensivel(sensivel);
                    configuracaoExternaInfoPreparado.setStatus(e.getStatus());
                    configuracaoExternaInfoPreparado.setValor(valor);
                    return configuracaoExternaInfoPreparado;
                }).toList();
        ServicoInfoBean servicoInfoPreparado = new ServicoInfoBean();
        servicoInfoPreparado.setServico(servico);
        servicoInfoPreparado.setConfiguracoes(configuracoes);
        return servicoInfoPreparado;
    }

    public StoneVO lerStone() {
        var ambiente = ambientes.atual();
        var chaves = ambiente == AmbienteServicosService.Ambiente.DEV ? STONE_DEV : STONE_PROD;
        var entradas = repositorio.findByServicoOrderByChave(ServicoExterno.STONE.name());
        var valores = chaves.stream().map(chave -> valorAtivo(entradas, chave, sensivel(chave))).toList();
        var faltantes = java.util.stream.IntStream.of(0, 2).filter(i -> valores.get(i).isBlank()).mapToObj(chaves::get)
                .toList();
        if (!faltantes.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                    "Configuração Stone " + ambiente + " incompleta. Preencha " + String.join(", ", faltantes) + ".");
        }
        try {
            String chave = ambiente == AmbienteServicosService.Ambiente.DEV ? STONE_SECRET_DEV : STONE_SECRET_PROD;
            var stonePreparado = new StoneVO(ambiente, valores.get(0), valores.get(1), valores.get(3),
                    criptografia.descriptografar(contexto(ServicoExterno.STONE, chave), valores.get(2)));
            return stonePreparado;
        } catch (CredencialIndisponivel erro) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                    "Credencial Stone indisponível no ambiente selecionado.");
        }
    }

    public FirebaseAndroidVO lerFirebaseAndroid() {
        var ambiente = ambientes.atual();
        String prefixo = ambiente == AmbienteServicosService.Ambiente.DEV ? "firebase.android.dev."
                : "firebase.android.prod.";
        var entradas = repositorio.findByServicoOrderByChave(ServicoExterno.FIREBASE_ANDROID.name());
        String habilitado = valorAtivo(entradas, prefixo + "enabled", false);
        String projeto = valorAtivo(entradas, prefixo + "projectId", false);
        if (!"true".equals(habilitado) || projeto.isBlank()) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                    "O envio Firebase Android está desativado ou sem projeto configurado para " + ambiente + ".");
        }
        return new FirebaseAndroidVO(ambiente, projeto);
    }

    private static boolean sensivel(String chave) {
        return STONE_SECRET_DEV.equals(chave) || STONE_SECRET_PROD.equals(chave);
    }

    @com.fasterxml.jackson.annotation.JsonIgnoreType
    public record StoneVO(AmbienteServicosService.Ambiente ambiente, String accountId, String publicKey,
            String recipientMaster, @com.fasterxml.jackson.annotation.JsonIgnore String secretKey) {
        @Override
        public String toString() {
            return "Stone";
        }

        public AmbienteServicosService.Ambiente getAmbiente() {
            return ambiente;
        }

        public String getAccountId() {
            return accountId;
        }

        public String getPublicKey() {
            return publicKey;
        }

        public String getRecipientMaster() {
            return recipientMaster;
        }

        public String getSecretKey() {
            return secretKey;
        }
    }

    @com.fasterxml.jackson.annotation.JsonIgnoreType
    public record FirebaseAndroidVO(AmbienteServicosService.Ambiente ambiente, String projectId) {
        @Override
        public String toString() {
            return "Firebase Android";
        }
    }

    private static List<String> chaves(ServicoExterno servico) {
        return switch (servico) {
        case STONE -> STONE_CHAVES;
        case FIREBASE_ANDROID -> FIREBASE_CHAVES;
        };
    }

    private static String contexto(ServicoExterno servico, String chave) {
        return servico.name() + ":" + chave;
    }

}
