package br.com.hubdeservicos.android.auth

import br.com.hubdeservicos.android.rede.comConexaoHttp
import br.com.hubdeservicos.android.ui.JornadaTrabalho
import java.io.IOException
import java.math.BigDecimal
import java.net.HttpURLConnection
import java.net.URLEncoder
import java.time.LocalDateTime
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

data class Usuario(val id: String, val email: String)

class Tokens(val acesso: String, val atualizacao: String)
class Acesso(val tokens: Tokens, val usuario: Usuario)

class FalhaApi(
    val status: Int,
    val senhaForaDoLimite: Boolean = false,
    val mensagemPerfil: String? = null,
    val camposInvalidos: List<String> = emptyList(),
    val completude: CompletudeCredenciamento? = null,
    val codigo: String? = null,
    val aprovado: Boolean = false
) : IOException()

interface AutenticacaoApi {
    fun cadastrar(email: String, senha: String): Usuario
    fun entrar(email: String, senha: String): Acesso
    fun renovar(atualizacao: String): Tokens
    fun consultar(acesso: String): Usuario
    fun registrarTokenPush(acesso: String, token: String)
    fun desativarTokenPush(acesso: String, token: String)
    fun sair(acesso: String)
}

interface PerfilApi {
    fun consultarCadastro(acesso: String): CadastroUsuario
    fun atualizarCadastro(acesso: String, nome: String, telefone: String, remuneracao: Remuneracao? = null,
                          enderecoCobranca: EnderecoCobranca? = null,
                          documentoPagador: String? = null): CadastroUsuario
    fun selecionarPapel(acesso: String, papel: PapelUsuario, selecionado: Boolean): CadastroUsuario
    fun registrarMunicipio(acesso: String, cidade: String, estado: String, confirmada: Boolean = false): CadastroUsuario
    fun pesquisarMunicipios(acesso: String, nome: String): List<Municipio>
    fun selecionarMunicipio(acesso: String, codigoIbge: Int): CadastroUsuario
    fun salvarLocalizacaoVaga(acesso: String, localizacao: LocalizacaoVaga): CadastroUsuario
}

data class ConfiguracaoAnuncio(
    val precoPushPorData: BigDecimal,
    val precoBannerPorPeriodo: BigDecimal,
    val horasPorPeriodoBanner: Int,
    val maximoPeriodosBanner: Int
) {
    init {
        require(precoPushPorData >= BigDecimal.ZERO && precoBannerPorPeriodo >= BigDecimal.ZERO)
        require(horasPorPeriodoBanner in 1..168 && maximoPeriodosBanner in 1..48)
    }
}

data class PedidoPagamentoAnuncio(
    val idempotencia: String,
    val vagas: Set<String>,
    val vagasPersonalizadas: List<String>,
    val push: Boolean,
    val datasPush: List<LocalDateTime>,
    val banner: Boolean,
    val periodosBanner: Int,
    val inicioBanner: LocalDateTime?,
    val cartaoId: String,
    val jornadas: List<JornadaTrabalho> = emptyList()
)

enum class FormaPagamentoAnuncio { CARTAO_CREDITO, PIX }

data class PedidoPagamentoPix(
    val idempotencia: String,
    val vagas: Set<String>,
    val vagasPersonalizadas: List<String>,
    val push: Boolean,
    val datasPush: List<LocalDateTime>,
    val banner: Boolean,
    val periodosBanner: Int,
    val inicioBanner: LocalDateTime?,
    val jornadas: List<JornadaTrabalho> = emptyList()
)

data class EnderecoCobranca(
    val cep: String = "",
    val logradouro: String = "",
    val numero: String = "",
    val complemento: String = "",
    val bairro: String = "",
    val cidade: String = "",
    val uf: String = ""
) {
    fun valido(): Boolean = cep.filter(Char::isDigit).length == 8 &&
        logradouro.isNotBlank() && logradouro.length <= 100 &&
        numero.isNotBlank() && numero.length <= 20 && complemento.length <= 128 &&
        bairro.isNotBlank() && bairro.length <= 80 && cidade.isNotBlank() && cidade.length <= 64 &&
        uf.matches(Regex("[A-Z]{2}"))

    fun possuiAlgumDado(): Boolean = listOf(cep, logradouro, numero, complemento, bairro, cidade, uf)
        .any(String::isNotBlank)

    companion object {
        fun de(json: JSONObject) = EnderecoCobranca(
            cep = json.optString("cep"),
            logradouro = json.optString("logradouro"),
            numero = json.optString("numero"),
            complemento = json.optString("complemento"),
            bairro = json.optString("bairro"),
            cidade = json.optString("cidade"),
            uf = json.optString("uf").uppercase()
        )
    }
}

data class PagamentoAnuncioResultado(
    val id: String,
    val status: String,
    val totalCentavos: Long,
    val moeda: String,
    val bandeira: String,
    val ultimosQuatro: String,
    val mensagem: String,
    val formaPagamento: FormaPagamentoAnuncio = FormaPagamentoAnuncio.CARTAO_CREDITO,
    val qrCode: String? = null,
    val qrCodeUrl: String? = null,
    val expiraEm: String? = null
) {
    val emAberto: Boolean
        get() = status == "PENDENTE" || status == "PROCESSANDO" || status == "INDETERMINADO"

    companion object {
        fun de(json: JSONObject,
               formaPagamento: FormaPagamentoAnuncio = FormaPagamentoAnuncio.CARTAO_CREDITO): PagamentoAnuncioResultado {
            val id = json.getString("id")
            val status = json.getString("status")
            require(id.isNotBlank() && status.isNotBlank())
            return PagamentoAnuncioResultado(id, status, json.getLong("totalCentavos"),
                json.optString("moeda", "BRL"), json.optString("bandeira", if (formaPagamento == FormaPagamentoAnuncio.PIX) "PIX" else "Cartão"),
                json.optString("ultimosQuatro", ""), json.optString("mensagem", ""), formaPagamento,
                json.optString("qrCode").takeIf { it.isNotBlank() },
                json.optString("qrCodeUrl").takeIf { it.isNotBlank() },
                json.optString("expiraEm").takeIf { it.isNotBlank() })
        }
    }
}

interface AnuncioApi {
    fun consultarBanners(acesso: String): List<BannerHome> = emptyList()
    fun registrarVisualizacaoBanner(acesso: String, id: String) {}
    fun consultarConfiguracaoAnuncio(acesso: String): ConfiguracaoAnuncio
    fun pagarAnuncio(acesso: String, pedido: PedidoPagamentoAnuncio): PagamentoAnuncioResultado
    fun consultarPagamentoAnuncio(acesso: String, id: String): PagamentoAnuncioResultado
    fun pagarAnuncioPix(acesso: String, pedido: PedidoPagamentoPix): PagamentoAnuncioResultado =
        throw UnsupportedOperationException("A cobrança PIX não está disponível nesta implementação.")
    fun consultarPagamentoPix(acesso: String, id: String): PagamentoAnuncioResultado =
        throw UnsupportedOperationException("A consulta PIX não está disponível nesta implementação.")
    fun cancelarPagamentoPix(acesso: String, id: String): PagamentoAnuncioResultado =
        throw UnsupportedOperationException("O cancelamento PIX não está disponível nesta implementação.")
    fun carregarQrCodePix(acesso: String, id: String): ByteArray =
        throw UnsupportedOperationException("O carregamento da imagem PIX não está disponível nesta implementação.")
}

class ApiAutenticacao(origem: String) : AutenticacaoApi, PerfilApi, CredenciamentoApi, NotificacoesApi, AnuncioApi {
    private val base = origem.trimEnd('/').takeIf { it.isNotBlank() }?.plus("/api/v1/app")

    override fun cadastrar(email: String, senha: String): Usuario =
        usuario(requisicao("POST", "/cadastro", credenciais(email, senha)))

    override fun entrar(email: String, senha: String): Acesso {
        val resposta = requisicao("POST", "/login", credenciais(email, senha))
        return Acesso(tokens(resposta), usuario(resposta.getJSONObject("usuario")))
    }

    override fun renovar(atualizacao: String): Tokens =
        tokens(requisicao("POST", "/renovar", JSONObject().put("tokenAtualizacao", atualizacao)))

    override fun consultar(acesso: String): Usuario =
        usuario(requisicao("GET", "/eu", acesso = acesso))

    override fun registrarTokenPush(acesso: String, token: String) {
        requisicao("PUT", "/notificacoes/fcm", JSONObject().put("token", token), acesso, perfil = true)
    }

    override fun desativarTokenPush(acesso: String, token: String) {
        requisicao("DELETE", "/notificacoes/fcm", JSONObject().put("token", token), acesso, perfil = true)
    }

    override fun sair(acesso: String) {
        requisicao("POST", "/logout", acesso = acesso)
    }

    override fun listarNotificacoes(acesso: String, pagina: Int, tamanho: Int): PaginaNotificacoes {
        require(pagina >= 0 && tamanho in 1..100)
        val resposta = requisicao("GET", "/notificacoes?pagina=$pagina&tamanho=$tamanho", acesso = acesso, perfil = true)
        val itensJson = resposta.getJSONArray("itens")
        val itens = List(itensJson.length()) { indice -> NotificacaoPush.de(itensJson.getJSONObject(indice)) }
        val resultado = PaginaNotificacoes(itens, resposta.optInt("total", itens.size))
        return resultado
    }

    override fun marcarNotificacaoLida(acesso: String, idNotificacao: String): NotificacaoPush {
        require(idNotificacao.matches(Regex("[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}")))
        val resposta = requisicao("PUT", "/notificacoes/$idNotificacao/leitura", null, acesso, perfil = true)
        val resultado = NotificacaoPush.de(resposta)
        return resultado
    }

    override fun consultarBanners(acesso: String): List<BannerHome> {
        val inicio = android.os.SystemClock.elapsedRealtime()
        val resposta = requisicao("GET", "/home/banners", acesso = acesso, perfil = true)
        return BannerHome.ler(resposta, inicio)
    }

    override fun registrarVisualizacaoBanner(acesso: String, id: String) {
        val oportunidade = java.util.UUID.fromString(id)
        requisicao("PUT", "/home/banners/$oportunidade/visualizacao", acesso = acesso, perfil = true)
    }

    override fun consultarConfiguracaoAnuncio(acesso: String): ConfiguracaoAnuncio {
        val resposta = requisicao("GET", "/anuncios/configuracao", acesso = acesso, perfil = true)
        return ConfiguracaoAnuncio(
            BigDecimal(resposta.get("precoPushPorData").toString()),
            BigDecimal(resposta.get("precoBannerPorPeriodo").toString()),
            resposta.getInt("horasPorPeriodoBanner"),
            resposta.getInt("maximoPeriodosBanner")
        )
    }

    override fun pagarAnuncio(acesso: String, pedido: PedidoPagamentoAnuncio): PagamentoAnuncioResultado {
        val datas = JSONArray().apply { pedido.datasPush.forEach { put(it.toString()) } }
        val corpo = JSONObject()
            .put("idempotencia", pedido.idempotencia)
            .put("vagas", JSONArray(pedido.vagas.sorted()))
            .put("vagasPersonalizadas", JSONArray(pedido.vagasPersonalizadas))
            .put("push", pedido.push)
            .put("datasPush", datas)
            .put("banner", pedido.banner)
            .put("periodosBanner", pedido.periodosBanner)
            .put("inicioBanner", pedido.inicioBanner?.toString() ?: JSONObject.NULL)
            .put("jornadas", jornadasJson(pedido.jornadas))
            .put("cartaoId", pedido.cartaoId)
        return PagamentoAnuncioResultado.de(requisicao("POST", "/anuncios/pagamentos", corpo,
            acesso, perfil = true))
    }

    override fun consultarPagamentoAnuncio(acesso: String, id: String): PagamentoAnuncioResultado {
        require(id.matches(Regex("[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}")))
        return PagamentoAnuncioResultado.de(requisicao("GET", "/anuncios/pagamentos/$id",
            acesso = acesso, perfil = true))
    }

    override fun pagarAnuncioPix(acesso: String, pedido: PedidoPagamentoPix): PagamentoAnuncioResultado {
        val datas = JSONArray().apply { pedido.datasPush.forEach { put(it.toString()) } }
        val corpo = JSONObject()
            .put("idempotencia", pedido.idempotencia)
            .put("vagas", JSONArray(pedido.vagas.sorted()))
            .put("vagasPersonalizadas", JSONArray(pedido.vagasPersonalizadas))
            .put("push", pedido.push)
            .put("datasPush", datas)
            .put("banner", pedido.banner)
            .put("periodosBanner", pedido.periodosBanner)
            .put("inicioBanner", pedido.inicioBanner?.toString() ?: JSONObject.NULL)
            .put("jornadas", jornadasJson(pedido.jornadas))
        return PagamentoAnuncioResultado.de(requisicao("POST", "/anuncios/pagamentos/pix", corpo,
            acesso, perfil = true), FormaPagamentoAnuncio.PIX)
    }

    private fun jornadasJson(jornadas: List<JornadaTrabalho>) = JSONArray().apply {
        jornadas.forEach { jornada ->
            put(JSONObject()
                .put("modalidade", jornada.modalidade.name)
                .put("dataInicio", jornada.dataInicio.toString())
                .put("dataFim", jornada.dataFim?.toString() ?: JSONObject.NULL)
                .put("horaInicio", jornada.horaInicio.toString())
                .put("horaFim", jornada.horaFim?.toString() ?: JSONObject.NULL))
        }
    }

    override fun consultarPagamentoPix(acesso: String, id: String): PagamentoAnuncioResultado {
        require(id.matches(Regex("[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}")))
        return PagamentoAnuncioResultado.de(requisicao("GET", "/anuncios/pagamentos/pix/$id",
            acesso = acesso, perfil = true), FormaPagamentoAnuncio.PIX)
    }

    override fun cancelarPagamentoPix(acesso: String, id: String): PagamentoAnuncioResultado {
        require(id.matches(Regex("[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}")))
        return PagamentoAnuncioResultado.de(requisicao("POST", "/anuncios/pagamentos/pix/$id/cancelar",
            acesso = acesso, perfil = true), FormaPagamentoAnuncio.PIX)
    }

    override fun carregarQrCodePix(acesso: String, id: String): ByteArray {
        require(id.matches(Regex("[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}")))
        val url = base ?: throw IllegalStateException("Origem da API ausente")
        return comConexaoHttp("$url/anuncios/pagamentos/pix/$id/qrcode", 30_000) { conexao ->
            conexao.requestMethod = "GET"
            conexao.setRequestProperty("Accept", "image/png, image/jpeg, image/webp, application/problem+json")
            conexao.setRequestProperty("Authorization", "Bearer $acesso")
            val status = conexao.responseCode
            if (status !in 200..299) {
                val problema = runCatching {
                    conexao.errorStream?.bufferedReader(Charsets.UTF_8)?.use { JSONObject(it.readText()) }
                }.getOrNull()
                val detalhe = problema?.optString("detail")?.takeIf { it.isNotBlank() }
                throw FalhaApi(status, mensagemPerfil = detalhe.takeIf { status in setOf(400, 401, 403, 404, 409, 410, 422, 429, 502, 503) })
            }
            val tipo = conexao.contentType?.substringBefore(';')?.trim()?.lowercase()
            if (tipo !in setOf("image/png", "image/jpeg", "image/webp")) {
                throw FalhaApi(502, mensagemPerfil = "O backend não retornou uma imagem válida do QR Code PIX.")
            }
            val imagem = conexao.inputStream.use { entrada ->
                val buffer = ByteArray(8_192)
                val saida = java.io.ByteArrayOutputStream()
                while (true) {
                    val lidos = entrada.read(buffer)
                    if (lidos < 0) break
                    if (saida.size() + lidos > 1_000_000) {
                        throw FalhaApi(502, mensagemPerfil = "A imagem do QR Code PIX excede o limite permitido.")
                    }
                    saida.write(buffer, 0, lidos)
                }
                saida.toByteArray()
            }
            if (imagem.isEmpty()) {
                throw FalhaApi(502, mensagemPerfil = "A imagem do QR Code PIX está vazia ou excede o limite permitido.")
            }
            imagem
        }
    }

    override fun consultarCadastro(acesso: String) =
        CadastroUsuario.de(requisicao("GET", "/perfil", acesso = acesso, perfil = true))

    override fun atualizarCadastro(acesso: String, nome: String, telefone: String, remuneracao: Remuneracao?,
                                   enderecoCobranca: EnderecoCobranca?, documentoPagador: String?): CadastroUsuario {
        val dados = JSONObject().put("nome", nome).put("telefone", telefone)
            .put("remuneracao", remuneracao?.json())
        documentoPagador?.let { dados.put("documentoPagador", it.filter(Char::isDigit)) }
        enderecoCobranca?.let { endereco ->
            dados.put("enderecoCobranca", JSONObject()
                .put("cep", endereco.cep.filter(Char::isDigit))
                .put("logradouro", endereco.logradouro.trim())
                .put("numero", endereco.numero.trim())
                .put("complemento", endereco.complemento.trim())
                .put("bairro", endereco.bairro.trim())
                .put("cidade", endereco.cidade.trim())
                .put("uf", endereco.uf.trim().uppercase()))
        }
        return atualizarPerfil("", dados, acesso)
    }

    override fun selecionarPapel(acesso: String, papel: PapelUsuario, selecionado: Boolean) =
        atualizarPerfil("/papeis/${papel.name}", JSONObject().put("selecionado", selecionado), acesso)

    override fun registrarMunicipio(acesso: String, cidade: String, estado: String, confirmada: Boolean) =
        atualizarPerfil("/localizacao",
            JSONObject().put("cidade", cidade).put("estado", estado).put("confirmada", confirmada), acesso)

    override fun pesquisarMunicipios(acesso: String, nome: String): List<Municipio> {
        val termo = URLEncoder.encode(nome, "UTF-8")
        val itens = JSONArray(resposta("GET", "/perfil/municipios?nome=$termo", acesso = acesso, perfil = true))
        return List(itens.length()) { Municipio.de(itens.getJSONObject(it)) }
    }

    override fun selecionarMunicipio(acesso: String, codigoIbge: Int) =
        atualizarPerfil("/localizacao/manual", JSONObject().put("codigoIbge", codigoIbge), acesso)

    override fun salvarLocalizacaoVaga(acesso: String, localizacao: LocalizacaoVaga) =
        atualizarPerfil("/localizacao-vaga", JSONObject().put("latitude", localizacao.latitude)
            .put("longitude", localizacao.longitude).put("rotulo", localizacao.rotulo), acesso)

    private fun atualizarPerfil(sufixo: String, dados: JSONObject, acesso: String) =
        CadastroUsuario.de(requisicao("PUT", "/perfil$sufixo", dados, acesso, perfil = true))

    override fun consultarCredenciamento(acesso: String, provedor: ProvedorCredenciamento): RascunhoCredenciamento? =
        try {
            RascunhoCredenciamento.de(requisicao("GET", "/credenciamentos/${provedor.name}", acesso = acesso, perfil = true))
        } catch (falha: FalhaApi) {
            if (falha.status != 404) throw falha
            null
        }

    override fun salvarCredenciamento(acesso: String, provedor: ProvedorCredenciamento, novo: Boolean,
                                      dados: RascunhoCredenciamento, confirmarAlteracaoAprovada: Boolean?): RascunhoCredenciamento =
        RascunhoCredenciamento.de(requisicao(if (novo) "POST" else "PUT", "/credenciamentos/${provedor.name}",
            dados.json(), acesso, perfil = true, cabecalhos = cabecalhosCredenciamento(dados, confirmarAlteracaoAprovada)))

    override fun excluirCredenciamento(acesso: String, provedor: ProvedorCredenciamento, dados: RascunhoCredenciamento) {
        requisicao("DELETE", "/credenciamentos/${provedor.name}", acesso = acesso, perfil = true,
            cabecalhos = cabecalhosCredenciamento(dados))
    }

    override fun validarCredenciamento(acesso: String, provedor: ProvedorCredenciamento,
                                      dados: RascunhoCredenciamento): CompletudeCredenciamento =
        CompletudeCredenciamento.de(requisicao("POST", "/credenciamentos/${provedor.name}/validacao",
            dados.json(), acesso, perfil = true))

    override fun consultarRecebedor(acesso: String, provedor: ProvedorCredenciamento) =
        RecebedorCredenciamento.de(requisicao("GET", "/credenciamentos/${provedor.name}/recebedor", acesso = acesso, perfil = true))

    override fun enviarRecebedor(acesso: String, provedor: ProvedorCredenciamento, ambiente: AmbienteRecebedor,
                                 dados: RascunhoCredenciamento) =
        RecebedorCredenciamento.de(requisicao("POST", "/credenciamentos/${provedor.name}/recebedor",
            JSONObject().put("ambiente", ambiente.name).put("dados", dados.json()), acesso, perfil = true,
            cabecalhos = cabecalhosCredenciamento(dados)))

    override fun reenviarRecebedor(acesso: String, provedor: ProvedorCredenciamento, recebedor: RecebedorCredenciamento) =
        RecebedorCredenciamento.de(requisicao("POST", "/credenciamentos/${provedor.name}/recebedor/reenvio",
            JSONObject().put("ambiente", recebedor.ambiente.name).put("versao", requireNotNull(recebedor.versao))
                .put("tentativa", requireNotNull(recebedor.tentativa)), acesso, perfil = true))

    override fun atualizarRecebedor(acesso: String, provedor: ProvedorCredenciamento) =
        RecebedorCredenciamento.de(requisicao("POST", "/credenciamentos/${provedor.name}/recebedor/consulta", acesso = acesso, perfil = true))

    override fun configuracaoCartoes(acesso: String): ConfiguracaoTokenizacao {
        val resposta = requisicao("GET", "/cartoes/configuracao", acesso = acesso, perfil = true)
        return ConfiguracaoTokenizacao(resposta.getString("publicKey"), resposta.getString("ambiente"))
    }

    override fun listarCartoes(acesso: String): List<CartaoSeguro> = cartoes(resposta("GET", "/cartoes", acesso = acesso, perfil = true))

    override fun adicionarCartao(acesso: String, numero: String, titular: String, documento: String,
                                 validade: String, cvv: String, label: String): List<CartaoSeguro> {
        val partes = validade.split('/')
        require(partes.size == 2)
        val corpo = JSONObject().put("type", "card").put("card", JSONObject()
            .put("number", numero.filter(Char::isDigit)).put("holder_name", titular.trim())
            .put("holder_document", documento.filter(Char::isDigit))
            .put("exp_month", partes[0].filter(Char::isDigit))
            .put("exp_year", partes[1].filter(Char::isDigit))
            .put("cvv", cvv.filter(Char::isDigit)).put("label", label))
        return cartoes(resposta("POST", "/cartoes", corpo, acesso, perfil = true))
    }

    override fun excluirCartao(acesso: String, idCartao: String): List<CartaoSeguro> {
        require(idCartao.matches(Regex("card_[A-Za-z0-9_-]{1,74}")))
        return cartoes(resposta("DELETE", "/cartoes/$idCartao", acesso = acesso, perfil = true))
    }

    private fun cartoes(json: String): List<CartaoSeguro> {
        val lista = org.json.JSONArray(json)
        return List(lista.length()) { indice ->
            val item = lista.getJSONObject(indice)
            CartaoSeguro(item.getString("id"), item.optString("bandeira", "Cartão"),
                item.getString("ultimosQuatro"))
        }
    }

    private fun cabecalhosCredenciamento(dados: RascunhoCredenciamento, confirmarAlteracaoAprovada: Boolean? = null) = buildMap {
        dados.versao?.let { put("X-Versao-Credenciamento", it.toString()) }
        dados.id?.let { put("X-Credenciamento-Id", it) }
        confirmarAlteracaoAprovada?.let { aprovada ->
            put("X-Confirmar-Alteracao-Credenciamento", if (aprovada) "APROVACAO" else "SUBMISSAO")
        }
    }

    private fun requisicao(
        metodo: String,
        rota: String,
        corpo: JSONObject? = null,
        acesso: String? = null,
        perfil: Boolean = false,
        cabecalhos: Map<String, String> = emptyMap()
    ): JSONObject {
        return JSONObject(resposta(metodo, rota, corpo, acesso, perfil, cabecalhos))
    }

    private fun resposta(
        metodo: String, rota: String, corpo: JSONObject? = null, acesso: String? = null, perfil: Boolean = false,
        cabecalhos: Map<String, String> = emptyMap()
    ): String {
        val url = base ?: throw IllegalStateException("Origem da API ausente")
        val tempoLeituraMs = when {
            metodo == "POST" && rota.startsWith("/credenciamentos/") &&
                (rota.endsWith("/recebedor") || rota.endsWith("/recebedor/consulta") || rota.endsWith("/recebedor/reenvio")) -> 25_000
            rota.startsWith("/anuncios/pagamentos") -> 30_000
            else -> 8_000
        }
        return comConexaoHttp(url + (if (perfil) "" else "/autenticacao") + rota, tempoLeituraMs) { conexao ->
            conexao.requestMethod = metodo
            conexao.setRequestProperty("Accept", "application/json, application/problem+json")
            if (acesso != null) conexao.setRequestProperty("Authorization", "Bearer $acesso")
            cabecalhos.forEach(conexao::setRequestProperty)
            if (corpo != null) {
                conexao.doOutput = true
                conexao.setRequestProperty("Content-Type", "application/json")
                val bytes = corpo.toString().toByteArray(Charsets.UTF_8)
                conexao.setFixedLengthStreamingMode(bytes.size)
                conexao.outputStream.use { it.write(bytes) }
            }
            val status = conexao.responseCode
            if (status !in 200..299) {
                val problema = if (perfil || (status == 400 && rota == "/cadastro")) runCatching {
                    conexao.errorStream?.bufferedReader(Charsets.UTF_8)?.use { reader ->
                        JSONObject(reader.readText())
                    }
                }.getOrNull() else null
                val detalhe = problema?.optString("detail")?.takeIf { it.isNotBlank() }
                val campos = if (rota.startsWith("/credenciamentos/"))
                    problema?.optJSONArray("camposInvalidos")?.let { lista ->
                        List(lista.length()) { indice -> lista.optString(indice) }
                    }.orEmpty() else emptyList()
                throw FalhaApi(status, !perfil && detalhe?.contains("72 bytes", ignoreCase = true) == true,
                    detalhe.takeIf { perfil && (status in setOf(400, 409, 410, 422, 429, 502, 503)
                        || rota.startsWith("/credenciamentos/") && status in setOf(403, 503)
                        || rota.startsWith("/cartoes") && status in setOf(403, 503)
                        || rota.startsWith("/anuncios/pagamentos")) }, campos,
                    problema?.optJSONObject("completude")?.let(CompletudeCredenciamento::de),
                    problema?.optString("codigo")?.takeIf { it.isNotBlank() },
                    problema?.optBoolean("aprovado") == true)
            }
            if (status == HttpURLConnection.HTTP_NO_CONTENT) "{}"
            else conexao.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
        }
    }

    private fun credenciais(email: String, senha: String) =
        JSONObject().put("email", email).put("senha", senha)

    private fun usuario(json: JSONObject) = Usuario(json.texto("id"), json.texto("email"))

    private fun tokens(json: JSONObject) = Tokens(json.texto("tokenAcesso"), json.texto("tokenAtualizacao"))

    private fun JSONObject.texto(chave: String): String =
        getString(chave).takeIf { it.isNotBlank() } ?: throw JSONException("Campo ausente na resposta")
}
