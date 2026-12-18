package br.com.hubdeservicos.service.configuracao;

import br.com.hubdeservicos.common.StatusCadastro;
import br.com.hubdeservicos.dto.configuracao.ContratosConfiguracao.ConfiguracaoExternaInfoBean;
import br.com.hubdeservicos.dto.configuracao.ContratosConfiguracao.ServicoInfoBean;
import br.com.hubdeservicos.entity.configuracao.ConfiguracaoSistemaEntity;
import br.com.hubdeservicos.entity.configuracao.ServicoExterno;
import br.com.hubdeservicos.repository.configuracao.ConfiguracaoSistemaRepository;
import br.com.hubdeservicos.service.configuracao.CriptografiaCredenciais.CredencialIndisponivel;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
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
            .flatMap(prefixo -> Stream.of(prefixo + "projectId", prefixo + "enabled", prefixo + "serviceAccountJson"))
            .toList();
    private static final Pattern FIREBASE_PROJECT_ID = Pattern.compile("[a-z][a-z0-9-]{4,28}[a-z0-9]");
    private static final int LIMITE_JSON_CONTA_SERVICO = 16_384;
    private static final List<String> HCTI_AMBIENTES = List.of("hcti.dev.", "hcti.prod.");
    private static final List<String> HCTI_CHAVES = HCTI_AMBIENTES.stream()
            .flatMap(p -> Stream.of(p + "enabled", p + "apiId", p + "apiKey", p + "creditLimit"))
            .toList();
    private static final ObjectMapper JSON = new ObjectMapper();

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
        return descrever(servico);
    }

    @Transactional
    public Set<ConfiguracaoSistemaEntity> atualizar(ServicoExterno servico, Map<String, String> valores) {
        var entradas = repositorio.findForUpdateByServicoOrderByChave(servico.name()).stream()
                .collect(Collectors.toMap(ConfiguracaoSistemaEntity::getChave, Function.identity()));
        if (servico == ServicoExterno.FIREBASE_ANDROID) {
            validarFirebaseAndroid(entradas, valores);
        } else if (servico == ServicoExterno.HTML_CSS_TO_IMAGE) {
            validarHcti(entradas, valores);
        }
        var chaves = chaves(servico);
        var alteradas = new LinkedHashSet<ConfiguracaoSistemaEntity>();
        for (var atualizacao : valores.entrySet()) {
            String chave = atualizacao.getKey();
            if (servico == ServicoExterno.STONE && chave.endsWith(".recipientMaster")) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                        "O recebedor principal é gerenciado pelo cadastro de conta de recebimentos.");
            }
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
            String ativacao = valorPublico(entradas, valores, chaveAtivacao, "false");
            String projeto = valorPublico(entradas, valores, chaveProjeto, "");
            if (!ativacao.equals("true") && !ativacao.equals("false")) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Selecione uma opção de envio válida.");
            }
            if ((ativacao.equals("true") || !projeto.isEmpty()) && !FIREBASE_PROJECT_ID.matcher(projeto).matches()) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                        "Informe um ID de projeto Firebase válido para este ambiente.");
            }
        }
        for (String ambiente : FIREBASE_AMBIENTES) {
            String chaveCredencial = ambiente + "serviceAccountJson";
            String json = valores.get(chaveCredencial);
            if (json == null || json.isBlank()) {
                continue;
            }
            if (json.length() > LIMITE_JSON_CONTA_SERVICO) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                        "O arquivo de conta de serviço excede o tamanho permitido.");
            }
            String projeto = valorPublico(entradas, valores, ambiente + "projectId", "");
            validarContaServico(json, projeto);
        }
    }

    private static void validarContaServico(String json, String projeto) {
        if (projeto.isBlank() || !FIREBASE_PROJECT_ID.matcher(projeto).matches()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Configure um ID de projeto Firebase válido antes de enviar a conta de serviço.");
        }
        JsonNode conta;
        try {
            conta = JSON.readTree(json);
        } catch (JsonProcessingException erro) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "O arquivo selecionado não contém um JSON de conta de serviço válido.");
        }
        if (conta == null || !conta.isObject() || !"service_account".equals(conta.path("type").asText())
                || !projeto.equals(conta.path("project_id").asText())
                || conta.path("client_email").asText().isBlank()
                || !conta.path("private_key").asText().contains("-----BEGIN PRIVATE KEY-----")) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "A conta de serviço deve pertencer ao projeto Firebase configurado neste ambiente.");
        }
    }

    private static void validarHcti(Map<String, ConfiguracaoSistemaEntity> entradas, Map<String, String> valores) {
        for (String prefixo : HCTI_AMBIENTES) {
            if (valores.keySet().stream().noneMatch(chave -> chave.startsWith(prefixo))) {
                continue;
            }
            String ativo = valorPublico(entradas, valores, prefixo + "enabled", "false");
            String id = valorPublico(entradas, valores, prefixo + "apiId", "");
            String limite = valorPublico(entradas, valores, prefixo + "creditLimit", "");
            String chave = prefixo + "apiKey";
            String nova = valores.get(chave) == null ? "" : valores.get(chave).strip();
            var atual = entradas.get(chave);
            boolean salva = atual != null && atual.isSensivel() && atual.getStatus() == StatusCadastro.ATIVO
                    && !atual.getValor().isBlank();
            if (!ativo.equals("true") && !ativo.equals("false")) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Ativação inválida.");
            }
            if (!limite.isEmpty() && !limite.matches("[1-9][0-9]{0,8}")) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Informe uma cota inteira positiva ou deixe em branco.");
            }
            if ((!id.isEmpty() && (!id.matches("[!-~]{1,256}") || id.contains(":")))
                    || (!nova.isEmpty() && !nova.matches("[!-~]{1,2048}"))) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Confira o formato das credenciais do HCTI.");
            }
            if (ativo.equals("true") && (id.isEmpty() || (nova.isEmpty() && !salva))) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Informe API ID e API Key para ativar o HCTI.");
            }
        }
    }

    private static String valorPublico(Map<String, ConfiguracaoSistemaEntity> entradas, Map<String, String> valores,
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

    private ServicoInfoBean descrever(ServicoExterno servico) {
        var chaves = chaves(servico);
        var configuracoes = repositorio.findByServicoOrderByChave(servico.name()).stream()
                .filter(e -> chaves.contains(e.getChave())).map(e -> {
                    boolean sensivel = e.isSensivel() || sensivel(e.getChave());
                    boolean cadastrada = !e.getValor().isBlank();
                    String valor = null;
                    if (cadastrada && !sensivel) {
                        valor = e.getValor();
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
        return lerStone(ambientes.atual());
    }

    /** Lê credenciais do ambiente solicitado, sem alterar a seleção global DEV_MODE. */
    public StoneVO lerStone(AmbienteServicosService.Ambiente ambiente) {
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

    @Transactional
    public AtualizacaoRecebedorPrincipal atualizarRecebedorPrincipal(AmbienteServicosService.Ambiente ambiente,
            String idRecebedor) {
        String chave = ambiente == AmbienteServicosService.Ambiente.DEV ? "stone.dev.recipientMaster"
                : "stone.prod.recipientMaster";
        var entrada = repositorio.findForUpdateByServicoOrderByChave(ServicoExterno.STONE.name()).stream()
                .filter(item -> item.getChave().equals(chave)).findFirst()
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                        "A referência do recebedor principal não está configurada para " + ambiente + "."));
        if (entrada.getStatus() != StatusCadastro.ATIVO || entrada.isSensivel()) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                    "A referência do recebedor principal está indisponível para " + ambiente + ".");
        }
        String valor = idRecebedor == null ? "" : idRecebedor;
        boolean alterada = !entrada.getValor().equals(valor);
        if (alterada) {
            entrada.atualizarValor(valor, relogio.instant());
        }
        return new AtualizacaoRecebedorPrincipal(entrada.getId(), alterada);
    }

    public record AtualizacaoRecebedorPrincipal(java.util.UUID id, boolean alterada) {
    }

    public FirebaseAndroidVO lerFirebaseAndroid() {
        var ambiente = ambientes.atual();
        String prefixo = ambiente == AmbienteServicosService.Ambiente.DEV ? "firebase.android.dev."
                : "firebase.android.prod.";
        var entradas = repositorio.findByServicoOrderByChave(ServicoExterno.FIREBASE_ANDROID.name());
        String habilitado = valorAtivo(entradas, prefixo + "enabled", false);
        String projeto = valorAtivo(entradas, prefixo + "projectId", false);
        String credencialCifrada = valorAtivo(entradas, prefixo + "serviceAccountJson", true);
        if (!"true".equals(habilitado) || projeto.isBlank()) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                    "O envio Firebase Android está desativado ou sem projeto configurado para " + ambiente + ".");
        }
        String credencial = "";
        if (!credencialCifrada.isBlank()) {
            try {
                credencial = criptografia.descriptografar(
                        contexto(ServicoExterno.FIREBASE_ANDROID, prefixo + "serviceAccountJson"), credencialCifrada);
            } catch (CredencialIndisponivel erro) {
                throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                        "Credencial de conta de serviço Firebase indisponível.");
            }
        }
        return new FirebaseAndroidVO(ambiente, projeto, credencial);
    }

    public HctiVO lerHcti() {
        return lerHcti(ambientes.atual());
    }

    /** A consulta administrativa usa somente as credenciais do ambiente indicado. */
    public HctiVO lerHcti(AmbienteServicosService.Ambiente ambiente) {
        String prefixo = ambiente == AmbienteServicosService.Ambiente.DEV ? "hcti.dev." : "hcti.prod.";
        var servico = ServicoExterno.HTML_CSS_TO_IMAGE;
        var entradas = repositorio.findByServicoOrderByChave(servico.name());
        String id = valorAtivo(entradas, prefixo + "apiId", false);
        String chave = prefixo + "apiKey";
        String cifrada = valorAtivo(entradas, chave, true);
        String limite = valorAtivo(entradas, prefixo + "creditLimit", false);
        if (!"true".equals(valorAtivo(entradas, prefixo + "enabled", false)) || id.isBlank() || cifrada.isBlank()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Ative o HCTI e salve as credenciais de " + ambiente + " antes de consultar.");
        }
        try {
            var segredo = criptografia.descriptografar(contexto(servico, chave), cifrada);
            Integer cota = limite.isBlank() ? null : Integer.valueOf(limite);
            var configuracao = new HctiVO(ambiente, id, segredo, cota);
            return configuracao;
        } catch (CredencialIndisponivel | NumberFormatException erro) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                    "Não foi possível ler a configuração do HCTI para " + ambiente + ".");
        }
    }

    @com.fasterxml.jackson.annotation.JsonIgnoreType
    public record HctiVO(AmbienteServicosService.Ambiente ambiente, String apiId,
            @com.fasterxml.jackson.annotation.JsonIgnore String apiKey, Integer cota) {
        @Override
        public String toString() {
            return "HCTI " + ambiente;
        }
    }

    private static boolean sensivel(String chave) {
        return STONE_SECRET_DEV.equals(chave) || STONE_SECRET_PROD.equals(chave)
                || HCTI_AMBIENTES.stream().anyMatch(prefixo -> (prefixo + "apiKey").equals(chave))
                || FIREBASE_AMBIENTES.stream().anyMatch(ambiente -> (ambiente + "serviceAccountJson").equals(chave));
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
    public record FirebaseAndroidVO(AmbienteServicosService.Ambiente ambiente, String projectId,
            @com.fasterxml.jackson.annotation.JsonIgnore String serviceAccountJson) {
        @Override
        public String toString() {
            return "Firebase Android";
        }
    }

    private static List<String> chaves(ServicoExterno servico) {
        return switch (servico) {
        case STONE -> STONE_CHAVES;
        case FIREBASE_ANDROID -> FIREBASE_CHAVES;
        case HTML_CSS_TO_IMAGE -> HCTI_CHAVES;
        };
    }

    private static String contexto(ServicoExterno servico, String chave) {
        return servico.name() + ":" + chave;
    }

}
