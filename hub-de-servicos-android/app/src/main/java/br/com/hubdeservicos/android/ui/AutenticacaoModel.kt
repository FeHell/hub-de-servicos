package br.com.hubdeservicos.android.ui

import android.os.Handler
import android.os.Looper
import br.com.hubdeservicos.android.R
import br.com.hubdeservicos.android.auth.AnuncioApi
import br.com.hubdeservicos.android.auth.CadastroUsuario
import br.com.hubdeservicos.android.auth.ConfiguracaoAnuncio
import br.com.hubdeservicos.android.auth.PedidoPagamentoAnuncio
import br.com.hubdeservicos.android.auth.PedidoPagamentoPix
import br.com.hubdeservicos.android.auth.FormaPagamentoAnuncio
import br.com.hubdeservicos.android.auth.PagamentoAnuncioResultado
import br.com.hubdeservicos.android.auth.CredenciamentoApi
import br.com.hubdeservicos.android.auth.CartaoSeguro
import br.com.hubdeservicos.android.auth.EnderecoCobranca
import br.com.hubdeservicos.android.auth.ConfiguracaoTokenizacao
import br.com.hubdeservicos.android.auth.ModalidadeCredenciamento
import br.com.hubdeservicos.android.auth.ProvedorCredenciamento
import br.com.hubdeservicos.android.auth.RascunhoCredenciamento
import br.com.hubdeservicos.android.auth.RecebedorCredenciamento
import br.com.hubdeservicos.android.auth.SituacaoRecebedor
import br.com.hubdeservicos.android.auth.PerfilApi
import br.com.hubdeservicos.android.auth.NotificacoesApi
import br.com.hubdeservicos.android.auth.NotificacaoPush
import br.com.hubdeservicos.android.auth.ResultadoCaixaNotificacoes
import br.com.hubdeservicos.android.auth.Municipio
import br.com.hubdeservicos.android.auth.PapelUsuario
import br.com.hubdeservicos.android.auth.Remuneracao
import br.com.hubdeservicos.android.auth.FalhaApi
import br.com.hubdeservicos.android.auth.SessaoApp
import br.com.hubdeservicos.android.auth.Usuario
import br.com.hubdeservicos.android.rede.ResultadoCep
import br.com.hubdeservicos.android.rede.ViaCep
import java.io.IOException
import java.math.BigDecimal
import java.util.UUID
import java.util.concurrent.Executors
import org.json.JSONException

enum class Tela(internal val papelNecessario: PapelUsuario? = null) {
    RESTAURAR, LOGIN, CADASTRO, HOME, PERFIL,
    CREDENCIAMENTO(PapelUsuario.TRABALHADOR), CARTAO_CREDITO(PapelUsuario.EMPRESA),
    ENCONTRAR_TRABALHADOR(PapelUsuario.EMPRESA), LOCALIZACAO_VAGA(PapelUsuario.EMPRESA),
    CELEBRACAO_PAGAMENTO(PapelUsuario.EMPRESA)
}

data class Estado(
    val tela: Tela = Tela.RESTAURAR,
    val email: String = "",
    val usuario: Usuario? = null,
    val carregando: Boolean = false,
    val mensagem: Int? = null,
    val erro: Int? = null,
    val erroPerfil: String? = null,
    val perfil: CadastroUsuario? = null,
    val nome: String = "",
    val telefone: String = "",
    val remuneracao: Remuneracao? = null,
    val enderecoCobranca: EnderecoCobranca = EnderecoCobranca(),
    val credenciamento: RascunhoCredenciamento? = null,
    val recebedor: RecebedorCredenciamento? = null,
    val novoCredenciamento: Boolean = true,
    val etapaCredenciamento: Int = 0,
    val camposInvalidos: List<String> = emptyList(),
    val confirmarAlteracaoAprovada: Boolean? = null,
    val cartoes: List<CartaoSeguro> = emptyList(),
    val cartoesCarregados: Boolean = false,
    val configuracaoCartoes: ConfiguracaoTokenizacao? = null,
    // Rascunho local do anúncio de vaga (somente front-end, sem persistência no backend).
    val anuncio: RascunhoAnuncio = RascunhoAnuncio(),
    val configuracaoAnuncio: ConfiguracaoAnuncio? = null,
    val pagamentoAnuncio: PagamentoAnuncioResultado? = null,
    // Tela de origem quando o cadastro de cartão é aberto a partir do anúncio.
    val retornoCartao: Tela? = null,
    // Tela anterior ao cadastro aberto porque falta o endereço de cobrança.
    val retornoPerfil: Tela? = null,
    // Tela de origem ao abrir o mapa da vaga a partir do cadastro.
    val retornoLocalizacao: Tela? = null,
    // Ponto escolhido no mapa para a vaga e salvo no perfil do usuário Empresa.
    val localizacaoVaga: LocalizacaoVaga? = null
) {
    internal fun reiniciarCredenciamento(): Estado = copy(
        credenciamento = RascunhoCredenciamento(), recebedor = null, novoCredenciamento = true,
        etapaCredenciamento = 0, camposInvalidos = emptyList(), confirmarAlteracaoAprovada = null,
        carregando = false, erro = null, erroPerfil = null, mensagem = null
    )

    internal fun podeAcessar(destino: Tela): Boolean = destino.papelNecessario?.let { papel ->
        usuario != null && perfil?.papeis?.contains(papel) == true
    } ?: true

    internal val podeSelecionarPagamento: Boolean
        get() = !carregando && pagamentoAnuncio?.status != "PAGO" &&
            !(pagamentoAnuncio?.formaPagamento == FormaPagamentoAnuncio.CARTAO_CREDITO &&
                pagamentoAnuncio.emAberto)

    internal fun selecionarPagamento(forma: FormaPagamentoAnuncio): Estado {
        if (!podeSelecionarPagamento || (forma == anuncio.formaPagamento && forma != FormaPagamentoAnuncio.PIX)) {
            return this
        }
        return copy(anuncio = anuncio.copy(formaPagamento = forma, idempotenciaPagamento = null),
            pagamentoAnuncio = null, erro = null, erroPerfil = null)
    }

    internal fun protegerTelaFinanceira(): Estado {
        if (podeAcessar(tela)) return this
        if (usuario == null) return Estado(Tela.LOGIN, email = email)
        return copy(tela = Tela.HOME, credenciamento = null, recebedor = null, novoCredenciamento = true,
            etapaCredenciamento = 0, camposInvalidos = emptyList(), confirmarAlteracaoAprovada = null,
            mensagem = null, erro = null, erroPerfil = null)
    }
}

class AutenticacaoModel(private val sessao: SessaoApp, private val apiPerfil: PerfilApi,
                        private val apiCredenciamento: CredenciamentoApi, private val apiNotificacoes: NotificacoesApi,
                        private val apiAnuncio: AnuncioApi,
                        private val buscarTokenPush: (((String) -> Unit) -> Unit) = {}) {
    private val fila = Executors.newSingleThreadExecutor()
    internal val bannersHome = BannersHome(fila, registrar = { id ->
        sessao.autenticado { acesso -> apiAnuncio.registrarVisualizacaoBanner(acesso, id) }
    }) { sessao.autenticado(apiAnuncio::consultarBanners) }
    private val filaCep = Executors.newSingleThreadExecutor()
    private val filaQrPix = Executors.newSingleThreadExecutor()
    private val viaCep = ViaCep()
    private val principal = Handler(Looper.getMainLooper())
    private var observador: ((Estado) -> Unit)? = null
    private var estado = Estado()
    @Volatile private var tokenPushAtual: String? = null

    init {
        restaurar()
    }

    fun observar(novoObservador: ((Estado) -> Unit)?) {
        observador = novoObservador
        novoObservador?.invoke(estado)
    }

    fun tokenPushAtualizado(token: String) {
        if (token.isBlank()) return
        tokenPushAtual = token
        fila.execute {
            runCatching { sessao.registrarTokenPush(token) }
        }
    }

    fun editarEmail(email: String) {
        estado = estado.copy(email = email)
    }

    fun mudarTela(tela: Tela) {
        when (tela) {
            Tela.CREDENCIAMENTO -> abrirCredenciamento()
            Tela.CARTAO_CREDITO -> abrirCartaoCredito()
            Tela.ENCONTRAR_TRABALHADOR -> abrirEncontrarTrabalhador()
            Tela.LOCALIZACAO_VAGA -> abrirLocalizacaoVaga()
            else -> if (!estado.carregando) atualizar(Estado(tela, email = estado.email))
        }
    }

    fun voltar(): Boolean {
        when (estado.tela) {
            Tela.CADASTRO -> mudarTela(Tela.LOGIN)
            Tela.PERFIL -> voltarHome()
            Tela.CARTAO_CREDITO -> fecharCartaoCredito()
            Tela.ENCONTRAR_TRABALHADOR -> fecharEncontrarTrabalhador()
            Tela.LOCALIZACAO_VAGA -> fecharLocalizacaoVaga()
            Tela.CELEBRACAO_PAGAMENTO -> fecharCelebracaoPagamento()
            Tela.CREDENCIAMENTO -> {
                if (!estado.carregando) {
                    if (estado.etapaCredenciamento == 0) fecharCredenciamento()
                    else etapaCredenciamento(estado.etapaCredenciamento - 1)
                }
            }
            else -> return false
        }
        return true
    }

    fun revalidarAoAbrir() {
        val tela = estado.tela
        if (tela == Tela.HOME || tela.papelNecessario != null) executar(cadastral = true) {
            val perfil = consultarPerfil()
            if (tela == Tela.HOME) estadoComPerfil(tela, perfil)
            else estado.copy(perfil = perfil, carregando = false)
        }
    }

    fun restaurar() = executar {
        sessao.restaurar()?.let(::home) ?: Estado(Tela.LOGIN)
    }

    fun entrar(email: String, senha: String) = executar {
        home(sessao.entrar(email, senha))
    }

    fun cadastrar(email: String, senha: String) = executar {
        val conta = sessao.cadastrar(email, senha)
        try {
            home(sessao.entrar(conta.email, senha))
        } catch (falha: FalhaApi) {
            contaCriada(conta.email, quandoFalha(falha, Tela.LOGIN))
        } catch (_: IOException) {
            contaCriada(conta.email, R.string.erro_conexao)
        } catch (_: JSONException) {
            contaCriada(conta.email, R.string.erro_resposta)
        }
    }

    fun abrirCredenciamento() {
        if (estado.carregando || !estado.podeAcessar(Tela.CREDENCIAMENTO)) return
        atualizar(estado.copy(tela = Tela.CREDENCIAMENTO, etapaCredenciamento = 0, credenciamento = null, recebedor = null,
            confirmarAlteracaoAprovada = null))
        executar(cadastral = true) {
            val perfil = consultarPerfil()
            val atual = estado.copy(perfil = perfil, carregando = false)
            if (!atual.podeAcessar(Tela.CREDENCIAMENTO)) return@executar atual
            val registro = sessao.autenticado {
                apiCredenciamento.consultarCredenciamento(it, ProvedorCredenciamento.STONE)
            }
            val recebedor = registro?.recebedor ?: sessao.autenticado {
                apiCredenciamento.consultarRecebedor(it, ProvedorCredenciamento.STONE)
            }
            atual.copy(novoCredenciamento = registro == null,
                credenciamento = registro ?: RascunhoCredenciamento().comTelefoneSugerido(perfil.telefone),
                etapaCredenciamento = if (registro?.modalidade == null) 0 else 1, recebedor = recebedor)
        }
    }

    fun excluirCredenciamento() {
        if (!podeEditarCredenciamento()) return
        val dados = estado.credenciamento ?: return
        executar(cadastral = true, excluindoCredenciamento = true) {
            sessao.autenticado { apiCredenciamento.excluirCredenciamento(it, ProvedorCredenciamento.STONE, dados) }
            val limpo = estado.reiniciarCredenciamento().copy(mensagem = R.string.cred_formulario_excluido)
            try {
                limpo.copy(perfil = consultarPerfil())
            } catch (falha: FalhaApi) {
                if (falha.status == 401) Estado(Tela.LOGIN, erro = R.string.erro_sessao)
                else limpo.copy(erro = R.string.cred_excluido_perfil_indisponivel)
            } catch (_: IOException) {
                limpo.copy(erro = R.string.cred_excluido_perfil_indisponivel)
            } catch (_: JSONException) {
                limpo.copy(erro = R.string.cred_excluido_perfil_indisponivel)
            }
        }
    }

    fun abrirCartaoCredito(retorno: Tela? = null) {
        if (estado.carregando || !estado.podeAcessar(Tela.CARTAO_CREDITO)) return
        atualizar(estado.copy(tela = Tela.CARTAO_CREDITO, cartoes = emptyList(), cartoesCarregados = false,
            configuracaoCartoes = null, retornoCartao = retorno,
            carregando = false, mensagem = null, erro = null, erroPerfil = null))
        executar(cadastral = true) {
            val cartoes = sessao.autenticado { apiCredenciamento.listarCartoes(it) }
            estado.copy(tela = Tela.CARTAO_CREDITO, cartoes = cartoes, cartoesCarregados = true, carregando = false)
        }
    }

    // Abre o cadastro de cartão a partir do anúncio e volta para ele ao concluir/fechar.
    fun abrirCadastroCartaoDoAnuncio() {
        if (estado.carregando || estado.tela != Tela.ENCONTRAR_TRABALHADOR) return
        abrirCartaoCredito(Tela.ENCONTRAR_TRABALHADOR)
    }

    fun adicionarCartao(numero: String, titular: String, documento: String, validade: String, cvv: String) {
        if (estado.carregando || estado.tela != Tela.CARTAO_CREDITO || !estado.podeAcessar(Tela.CARTAO_CREDITO)) return
        executar(cadastral = true) {
            val cartoes = sessao.autenticado { apiCredenciamento.adicionarCartao(it, numero, titular,
                documento, validade, cvv, "Conecta Cheff") }
            estado.copy(tela = Tela.CARTAO_CREDITO, cartoes = cartoes, cartoesCarregados = true, carregando = false,
                mensagem = R.string.cartao_sucesso, erro = null)
        }
    }

    fun excluirCartao(idCartao: String) {
        if (estado.carregando || estado.tela != Tela.CARTAO_CREDITO || !estado.podeAcessar(Tela.CARTAO_CREDITO)) return
        executar(cadastral = true) {
            val cartoes = sessao.autenticado { apiCredenciamento.excluirCartao(it, idCartao) }
            estado.copy(tela = Tela.CARTAO_CREDITO, cartoes = cartoes, cartoesCarregados = true, carregando = false,
                mensagem = R.string.cartao_excluido, erro = null, erroPerfil = null)
        }
    }

    fun fecharCartaoCredito() {
        if (estado.carregando || estado.tela != Tela.CARTAO_CREDITO) return
        val retorno = estado.retornoCartao
        when (retorno) {
            Tela.ENCONTRAR_TRABALHADOR -> {
                atualizar(estado.copy(tela = retorno, retornoCartao = null, cartoes = emptyList(),
                    cartoesCarregados = false, mensagem = null, erro = null, erroPerfil = null))
                executar(cadastral = true) {
                    val cartoes = sessao.autenticado { apiCredenciamento.listarCartoes(it) }
                    estado.copy(cartoes = cartoes, cartoesCarregados = true, carregando = false)
                }
            }
            Tela.PERFIL -> atualizar(estado.copy(tela = Tela.PERFIL, retornoCartao = null,
                cartoes = emptyList(), cartoesCarregados = false, mensagem = null, erro = null, erroPerfil = null))
            else -> atualizar(estado.copy(tela = Tela.HOME, retornoCartao = null))
        }
    }

    fun abrirEncontrarTrabalhador() {
        if (estado.carregando || !estado.podeAcessar(Tela.ENCONTRAR_TRABALHADOR)) return
        atualizar(estado.copy(tela = Tela.ENCONTRAR_TRABALHADOR, anuncio = RascunhoAnuncio(),
            cartoes = emptyList(), cartoesCarregados = false, retornoCartao = null,
            configuracaoAnuncio = null, pagamentoAnuncio = null,
            carregando = false, mensagem = null, erro = null, erroPerfil = null))
        executar(cadastral = true) {
            val parametros = sessao.autenticado { apiAnuncio.consultarConfiguracaoAnuncio(it) }
            val cartoes = sessao.autenticado { apiCredenciamento.listarCartoes(it) }
            estado.copy(configuracaoAnuncio = parametros, cartoes = cartoes,
                cartoesCarregados = true, carregando = false)
        }
    }

    fun recarregarConfiguracaoAnuncio() {
        if (estado.tela != Tela.ENCONTRAR_TRABALHADOR || estado.carregando) return
        executar(cadastral = true) {
            val parametros = sessao.autenticado { apiAnuncio.consultarConfiguracaoAnuncio(it) }
            val cartoes = sessao.autenticado { apiCredenciamento.listarCartoes(it) }
            estado.copy(configuracaoAnuncio = parametros, cartoes = cartoes,
                cartoesCarregados = true, carregando = false)
        }
    }

    fun fecharEncontrarTrabalhador() {
        if (!estado.carregando && estado.tela == Tela.ENCONTRAR_TRABALHADOR) {
            atualizar(estado.copy(tela = Tela.HOME))
        }
    }

    fun abrirLocalizacaoVaga(retorno: Tela? = null) {
        if (estado.carregando || !estado.podeAcessar(Tela.LOCALIZACAO_VAGA)) return
        atualizar(estado.copy(tela = Tela.LOCALIZACAO_VAGA, retornoLocalizacao = retorno,
            carregando = false, mensagem = null, erro = null, erroPerfil = null))
    }

    fun fecharLocalizacaoVaga() {
        if (estado.tela == Tela.LOCALIZACAO_VAGA) {
            atualizar(estado.copy(tela = estado.retornoLocalizacao ?: Tela.HOME, retornoLocalizacao = null))
        }
    }

    fun fecharCelebracaoPagamento() {
        if (estado.tela == Tela.CELEBRACAO_PAGAMENTO && !estado.carregando) {
            atualizar(estado.copy(tela = Tela.HOME))
        }
    }

    // Mostra a Home imediatamente e persiste no perfil; em caso de falha a Home exibe o erro.
    fun salvarLocalizacaoVaga(localizacao: LocalizacaoVaga) {
        if (estado.tela != Tela.LOCALIZACAO_VAGA) return
        val retorno = estado.retornoLocalizacao ?: Tela.HOME
        atualizar(estado.copy(tela = retorno, retornoLocalizacao = null, localizacaoVaga = localizacao,
            carregando = false, mensagem = null, erro = null, erroPerfil = null))
        executar(cadastral = true) {
            val perfil = sessao.autenticado { apiPerfil.salvarLocalizacaoVaga(it, localizacao) }
            estado.copy(perfil = perfil, localizacaoVaga = perfil.localizacaoVaga, carregando = false)
        }
    }

    // Atualiza o rascunho local sem notificar a tela: a própria view já reflete a escolha.
    internal fun guardarRascunhoAnuncio(rascunho: RascunhoAnuncio) {
        val anterior = estado.anuncio
        val alterado = rascunho.copy(idempotenciaPagamento = anterior.idempotenciaPagamento,
            etapaAtual = anterior.etapaAtual) != anterior
        val pagamento = estado.pagamentoAnuncio
        val pagamentoEmAberto = pagamento?.emAberto == true
        val mesmaFormaPagamento = pagamento?.formaPagamento == rascunho.formaPagamento
        estado = estado.copy(
            anuncio = rascunho.copy(idempotenciaPagamento = if (pagamentoEmAberto && mesmaFormaPagamento)
                anterior.idempotenciaPagamento ?: estado.pagamentoAnuncio?.id else if (alterado) null
                else anterior.idempotenciaPagamento),
            pagamentoAnuncio = if (alterado && !pagamentoEmAberto) null else estado.pagamentoAnuncio
        )
    }

    private fun dadosPagamentoValidos(rascunho: RascunhoAnuncio) =
        rascunho.podeContinuar(estado.perfil?.documentoPagador) &&
            estado.perfil?.enderecoCobranca?.valido() == true

    fun pagarAnuncio(rascunho: RascunhoAnuncio) {
        if (estado.tela != Tela.ENCONTRAR_TRABALHADOR || estado.carregando
            || !estado.podeAcessar(Tela.ENCONTRAR_TRABALHADOR)
            || !dadosPagamentoValidos(rascunho)
            || estado.pagamentoAnuncio?.status == "PAGO" || estado.pagamentoAnuncio?.emAberto == true) return
        iniciarPagamentoAnuncio(rascunho)
    }

    private fun iniciarPagamentoAnuncio(rascunho: RascunhoAnuncio) {
        // Uma chave por intenção de pagamento, inclusive se a sessão precisar repetir a requisição.
        val idempotencia = UUID.randomUUID().toString()
        val preparado = rascunho.copy(idempotenciaPagamento = idempotencia)
        estado = estado.copy(anuncio = preparado, pagamentoAnuncio = null)
        executar(cadastral = true, operacaoPagamentoAnuncio = true) {
            val resultado = when (preparado.formaPagamento) {
                FormaPagamentoAnuncio.CARTAO_CREDITO -> sessao.autenticado {
                    apiAnuncio.pagarAnuncio(it, PedidoPagamentoAnuncio(
                        idempotencia = idempotencia,
                        vagas = preparado.vagas,
                        vagasPersonalizadas = preparado.vagasPersonalizadas,
                        push = preparado.push,
                        datasPush = preparado.datasPush,
                        banner = preparado.banner,
                        periodosBanner = preparado.periodosBanner,
                        inicioBanner = preparado.inicioBanner,
                        cartaoId = requireNotNull(preparado.cartaoId),
                        jornadas = preparado.jornadas
                    ))
                }
                FormaPagamentoAnuncio.PIX -> {
                    val pix = PedidoPagamentoPix(idempotencia,
                        preparado.vagas, preparado.vagasPersonalizadas, preparado.push, preparado.datasPush,
                        preparado.banner, preparado.periodosBanner, preparado.inicioBanner, preparado.jornadas)
                    sessao.autenticado { apiAnuncio.pagarAnuncioPix(it, pix) }
                }
            }
            estado.copy(anuncio = preparado.copy(idempotenciaPagamento = resultado.id),
                pagamentoAnuncio = resultado,
                tela = if (resultado.status == "PAGO") Tela.CELEBRACAO_PAGAMENTO else Tela.ENCONTRAR_TRABALHADOR,
                carregando = false, erro = null, erroPerfil = null)
        }
    }

    fun consultarPagamentoAnuncio(id: String) {
        if (estado.tela != Tela.ENCONTRAR_TRABALHADOR || estado.carregando
            || estado.pagamentoAnuncio?.status == "PAGO") return
        executar(cadastral = true, operacaoPagamentoAnuncio = true) {
            val formaPagamento = estado.pagamentoAnuncio?.formaPagamento ?: estado.anuncio.formaPagamento
            val resultado = sessao.autenticado {
                when (formaPagamento) {
                    FormaPagamentoAnuncio.CARTAO_CREDITO -> apiAnuncio.consultarPagamentoAnuncio(it, id)
                    FormaPagamentoAnuncio.PIX -> apiAnuncio.consultarPagamentoPix(it, id)
                }
            }
            estado.copy(anuncio = estado.anuncio.copy(idempotenciaPagamento = resultado.id),
                pagamentoAnuncio = resultado,
                tela = if (resultado.status == "PAGO") Tela.CELEBRACAO_PAGAMENTO else Tela.ENCONTRAR_TRABALHADOR,
                carregando = false, erro = null, erroPerfil = null)
        }
    }

    fun alterarFormaPagamentoAnuncio(novaForma: FormaPagamentoAnuncio) {
        if (estado.tela != Tela.ENCONTRAR_TRABALHADOR || !estado.podeAcessar(estado.tela)) return
        val selecionado = estado.selecionarPagamento(novaForma)
        if (selecionado === estado) return
        if (novaForma == FormaPagamentoAnuncio.PIX && dadosPagamentoValidos(selecionado.anuncio)) {
            estado = selecionado
            iniciarPagamentoAnuncio(selecionado.anuncio)
        } else {
            atualizar(selecionado)
        }
    }

    fun carregarQrCodePix(idPagamento: String, aoCarregar: (ByteArray?) -> Unit) {
        val pagamentoAtual = estado.pagamentoAnuncio
        if (estado.tela != Tela.ENCONTRAR_TRABALHADOR || pagamentoAtual?.id != idPagamento ||
            pagamentoAtual.formaPagamento != FormaPagamentoAnuncio.PIX) return
        filaQrPix.execute {
            val imagem = runCatching {
                sessao.autenticado { apiAnuncio.carregarQrCodePix(it, idPagamento) }
            }.getOrNull()
            principal.post {
                val pagamentoVisivel = estado.pagamentoAnuncio
                if (estado.tela == Tela.ENCONTRAR_TRABALHADOR && pagamentoVisivel?.id == idPagamento &&
                    pagamentoVisivel.formaPagamento == FormaPagamentoAnuncio.PIX) {
                    aoCarregar(imagem)
                }
            }
        }
    }

    private fun podeEditarCredenciamento() = estado.tela == Tela.CREDENCIAMENTO &&
        estado.podeAcessar(Tela.CREDENCIAMENTO) && !estado.carregando

    fun editarCredenciamento(valores: Map<String, String>) {
        if (podeEditarCredenciamento()) {
            estado = estado.copy(credenciamento = estado.credenciamento?.atualizar(valores))
        }
    }

    fun selecionarModalidadeCredenciamento(modalidade: ModalidadeCredenciamento) {
        if (!podeEditarCredenciamento()) return
        val atual = estado.credenciamento ?: return
        val atualizado = atual.atualizar(mapOf("modalidade" to modalidade.name))
            .comTelefoneSugerido(estado.perfil?.telefone)
        atualizar(estado.copy(credenciamento = atualizado, etapaCredenciamento = 1,
            mensagem = null, erro = null, erroPerfil = null, camposInvalidos = emptyList()))
    }

    fun validarCredenciamento() {
        if (!podeEditarCredenciamento()) return
        val dados = estado.credenciamento ?: return
        executar(cadastral = true) {
            val resultado = sessao.autenticado { apiCredenciamento.validarCredenciamento(it, ProvedorCredenciamento.STONE, dados) }
            estado.copy(carregando = false, credenciamento = dados.validar(resultado), camposInvalidos = emptyList())
        }
    }

    fun etapaCredenciamento(indice: Int) {
        if (podeEditarCredenciamento()) atualizar(estado.copy(etapaCredenciamento = indice))
    }

    fun prepararEnvioRecebedor(reenvio: Boolean): Boolean {
        if (!podeEditarCredenciamento()) return false
        val dados = estado.credenciamento ?: return false
        val recebedor = estado.recebedor ?: return false
        val erro = when {
            reenvio && dados.pendenteSalvar -> R.string.cred_salvar_antes_novo_envio
            !reenvio && (dados.alterado || dados.completude?.apto != true) -> R.string.cred_validar_antes_envio
            else -> null
        }
        if (erro != null) atualizar(estado.copy(erro = erro, erroPerfil = null, mensagem = null))
        return erro == null && if (reenvio) recebedor.podeReenviar && !recebedor.emProcessamento
            else recebedor.situacao == SituacaoRecebedor.NAO_ENVIADO && recebedor.podeEnviar
    }

    fun enviarRecebedor(reenvio: Boolean) {
        if (!podeEditarCredenciamento()) return
        val dados = estado.credenciamento ?: return
        val recebedor = estado.recebedor ?: return
        if (dados.modalidade != ModalidadeCredenciamento.INDIVIDUAL || !prepararEnvioRecebedor(reenvio)) return
        executar(cadastral = true, operacaoRecebedor = true, alteraSituacao = true) {
            val resultado = sessao.autenticado {
                if (reenvio) apiCredenciamento.reenviarRecebedor(it, ProvedorCredenciamento.STONE, recebedor)
                else apiCredenciamento.enviarRecebedor(it, ProvedorCredenciamento.STONE, recebedor.ambiente, dados)
            }
            val gravado = sessao.autenticado { apiCredenciamento.consultarCredenciamento(it, ProvedorCredenciamento.STONE) }
            if (gravado == null) return@executar estado.reiniciarCredenciamento()
            val atual = gravado.recebedor ?: resultado
            val aguardando = atual.envioAceito && !atual.aprovado && atual.statusProvedor in setOf(null, "REGISTRATION", "AFFILIATION")
            estado.copy(carregando = false, recebedor = atual, novoCredenciamento = false,
                mensagem = if (aguardando) R.string.cred_envio_em_analise else null,
                credenciamento = gravado, etapaCredenciamento = if (gravado.modalidade != dados.modalidade) 0
                    else estado.etapaCredenciamento)
        }
    }

    fun atualizarRecebedor() {
        if (!podeEditarCredenciamento() || estado.recebedor?.podeConsultar != true) return
        executar(cadastral = true, operacaoRecebedor = true, alteraSituacao = true) {
            val resultado = sessao.autenticado { apiCredenciamento.atualizarRecebedor(it, ProvedorCredenciamento.STONE) }
            if (estado.credenciamento?.versao != resultado.versao) {
                estado.copy(carregando = false, recebedor = null, erro = R.string.cred_versao_desatualizada)
            } else estado.copy(carregando = false, recebedor = resultado)
        }
    }

    fun fecharCredenciamento() {
        if (!estado.carregando) atualizar(estado.copy(tela = Tela.HOME, credenciamento = null,
            recebedor = null, camposInvalidos = emptyList(), confirmarAlteracaoAprovada = null, mensagem = null, erro = null, erroPerfil = null))
    }

    fun confirmarAlteracaoCredenciamento(confirmar: Boolean) {
        if (!podeEditarCredenciamento()) return
        val aprovada = estado.confirmarAlteracaoAprovada ?: return
        estado = estado.copy(confirmarAlteracaoAprovada = null)
        if (confirmar) salvarCredenciamento(confirmarAlteracaoAprovada = aprovada)
    }

    fun salvarCredenciamento(confirmarAlteracaoAprovada: Boolean? = null) {
        if (!podeEditarCredenciamento()) return
        val dados = estado.credenciamento ?: return
        executar(cadastral = true, alteraSituacao = true) {
            val gravado = sessao.autenticado {
                apiCredenciamento.salvarCredenciamento(it, ProvedorCredenciamento.STONE, estado.novoCredenciamento,
                    dados, confirmarAlteracaoAprovada)
            }
            estado.copy(carregando = false, credenciamento = gravado, novoCredenciamento = false,
                recebedor = gravado.recebedor, camposInvalidos = emptyList(), mensagem = R.string.credenciamento_salvo)
        }
    }

    fun abrirPerfil() = abrirPerfil(null)

    fun abrirPerfilParaPagamento() {
        if (estado.tela != Tela.ENCONTRAR_TRABALHADOR) return
        abrirPerfil(Tela.ENCONTRAR_TRABALHADOR)
    }

    private fun abrirPerfil(retorno: Tela?) {
        if (estado.carregando) return
        atualizar(estado.copy(retornoPerfil = retorno))
        executar(cadastral = true) {
            val atual = consultarPerfil()
            estadoComPerfil(Tela.PERFIL, atual)
        }
    }

    fun editarPerfil(nome: String, telefone: String, remuneracao: Remuneracao?,
                     enderecoCobranca: EnderecoCobranca, documentoPagador: String) {
        estado = estado.copy(nome = nome, telefone = telefone, remuneracao = remuneracao,
            enderecoCobranca = enderecoCobranca,
            perfil = estado.perfil?.copy(documentoPagador = documentoPagador))
    }

    fun selecionarPapel(papel: PapelUsuario, selecionado: Boolean) {
        val telaAtual = estado.tela
        executar(cadastral = true) {
            val atual = sessao.autenticado { apiPerfil.selecionarPapel(it, papel, selecionado) }
            estadoComPerfil(if (telaAtual == Tela.PERFIL) Tela.PERFIL else Tela.HOME, atual)
        }
    }

    internal fun pesquisarMunicipios(idUsuario: String, termo: String, receber: (List<Municipio>?) -> Unit) {
        operarMunicipio(idUsuario, { apiPerfil.pesquisarMunicipios(it, termo) }, receber)
    }

    internal fun consultarCep(cep: String, receber: (ResultadoCep) -> Unit) {
        filaCep.execute {
            val resultado = viaCep.consultar(cep)
            principal.post { receber(resultado) }
        }
    }

    internal fun selecionarMunicipio(idUsuario: String, municipio: Municipio, receber: (Municipio?) -> Unit) {
        atualizarMunicipio(idUsuario, { apiPerfil.selecionarMunicipio(it, municipio.codigoIbge) }, receber)
    }

    internal fun registrarMunicipio(idUsuario: String, cidade: String, uf: String, confirmada: Boolean,
                                    receber: (Municipio?) -> Unit) {
        atualizarMunicipio(idUsuario, { apiPerfil.registrarMunicipio(it, cidade, uf, confirmada) }, receber)
    }

    private fun atualizarMunicipio(idUsuario: String, gravar: (String) -> CadastroUsuario, receber: (Municipio?) -> Unit) {
        operarMunicipio(idUsuario, gravar) { cadastro ->
            if (cadastro != null) {
                atualizar(estado.copy(perfil = estado.perfil?.copy(municipio = cadastro.municipio) ?: cadastro))
            }
            receber(cadastro?.municipio)
        }
    }

    private fun <T> operarMunicipio(idUsuario: String, operacao: (String) -> T, receber: (T?) -> Unit) {
        if (estado.usuario?.id != idUsuario) return
        fila.execute {
            // A identidade e o token são verificados na mesma fila das mudanças de sessão.
            val resultado = runCatching {
                if (sessao.restaurar()?.id == idUsuario) sessao.autenticado(operacao) else null
            }.getOrNull()
            principal.post { if (estado.usuario?.id == idUsuario) receber(resultado) }
        }
    }

    internal fun abrirCaixaDeNotificacoes(idUsuario: String,
                                         receber: (ResultadoCaixaNotificacoes?) -> Unit) {
        operarMunicipio(idUsuario, { acesso ->
            val pagina = apiNotificacoes.listarNotificacoes(acesso, 0, 20)
            var falhaMarcarLeitura = false
            val itens = mutableListOf<NotificacaoPush>()
            for (item in pagina.itens) {
                if (item.lidaEm == null) {
                    val marcada = runCatching { apiNotificacoes.marcarNotificacaoLida(acesso, item.id) }.getOrNull()
                    if (marcada != null) {
                        itens.add(marcada)
                    } else {
                        falhaMarcarLeitura = true
                        itens.add(item)
                    }
                } else {
                    itens.add(item)
                }
            }
            val resultado = ResultadoCaixaNotificacoes(itens.toList(), falhaMarcarLeitura)
            resultado
        }, receber)
    }

    fun voltarHome() {
        val retorno = estado.retornoPerfil
        if (retorno != null && !estado.carregando) {
            atualizar(estado.copy(tela = retorno, retornoPerfil = null, mensagem = null,
                erro = null, erroPerfil = null))
            return
        }
        executar(cadastral = true) {
            estadoComPerfil(Tela.HOME, consultarPerfil()).copy(retornoPerfil = null)
        }
    }

    fun salvarPerfil() = executar(cadastral = true) {
        val atual = salvarDados()
        val retorno = estado.retornoPerfil
        if (retorno != null) estadoComPerfil(retorno, atual).copy(retornoPerfil = null)
        else estadoComPerfil(Tela.PERFIL, atual).copy(mensagem = R.string.perfil_salvo)
    }

    private fun consultarPerfil() = sessao.autenticado(apiPerfil::consultarCadastro)

    private fun salvarDados() = sessao.autenticado {
        apiPerfil.atualizarCadastro(it, estado.nome.trim(), estado.telefone.trim(), estado.remuneracao,
            estado.enderecoCobranca, estado.perfil?.documentoPagador.orEmpty())
    }

    private fun estadoComPerfil(tela: Tela, perfil: CadastroUsuario) =
        estado.copy(tela = tela, usuario = estado.usuario, perfil = perfil, nome = perfil.nome.orEmpty(),
            telefone = perfil.telefone.orEmpty(),
            remuneracao = perfil.remuneracao.takeIf { PapelUsuario.TRABALHADOR in perfil.papeis },
            enderecoCobranca = perfil.enderecoCobranca ?: EnderecoCobranca(),
            localizacaoVaga = perfil.localizacaoVaga, carregando = false,
            mensagem = null, erro = null, erroPerfil = null)

    fun sair() = executar {
        tokenPushAtual?.let { token -> runCatching { sessao.desativarTokenPush(token) } }
        sessao.sair()
        tokenPushAtual = null
        Estado(Tela.LOGIN)
    }

    private fun home(usuario: Usuario): Estado = try {
        runCatching { buscarTokenPush(::tokenPushAtualizado) }
        val perfil = consultarPerfil()
        Estado(Tela.HOME, usuario = usuario, perfil = perfil, localizacaoVaga = perfil.localizacaoVaga)
    } catch (falha: FalhaApi) {
        if (falha.status == 401) Estado(Tela.LOGIN)
        else Estado(Tela.HOME, usuario = usuario)
    } catch (_: IOException) {
        Estado(Tela.HOME, usuario = usuario)
    } catch (_: JSONException) {
        Estado(Tela.HOME, usuario = usuario)
    }

    private fun contaCriada(email: String, erro: Int) =
        Estado(Tela.LOGIN, email = email, mensagem = R.string.conta_criada_login, erro = erro)

    private fun executar(cadastral: Boolean = false, operacaoRecebedor: Boolean = false,
                         alteraSituacao: Boolean = false, excluindoCredenciamento: Boolean = false,
                         operacaoPagamentoAnuncio: Boolean = false,
                         operacao: () -> Estado) {
        if (estado.carregando) return
        val anterior = estado
        atualizar(anterior.copy(carregando = true, mensagem = null, erro = null, erroPerfil = null))
        fila.execute {
            val novoEstado = try {
                operacao()
            } catch (falha: FalhaApi) {
                if (cadastral && falha.status == 401) Estado(Tela.LOGIN, erro = R.string.erro_sessao)
                else if (operacaoPagamentoAnuncio) {
                    val detalhe = falha.mensagemPerfil
                        ?: "O backend respondeu HTTP ${falha.status} sem detalhe legível."
                    val referencia = anterior.anuncio.idempotenciaPagamento
                        ?.let { "\nReferência: $it" }.orEmpty()
                    anterior.copy(erroPerfil = "HTTP ${falha.status}: $detalhe$referencia", erro = null)
                }
                else if (anterior.tela == Tela.CARTAO_CREDITO && falha.mensagemPerfil != null)
                    anterior.copy(erroPerfil = falha.mensagemPerfil)
                else if (anterior.tela == Tela.CREDENCIAMENTO &&
                    falha.codigo == "CONFIRMAR_ALTERACAO_CREDENCIAMENTO") {
                    anterior.copy(confirmarAlteracaoAprovada = falha.aprovado)
                }
                else if (anterior.tela == Tela.CREDENCIAMENTO && falha.codigo == "VERSAO_CREDENCIAMENTO_DESATUALIZADA") {
                    anterior.copy(recebedor = null, erro = R.string.cred_versao_desatualizada)
                }
                else if (excluindoCredenciamento && falha.status >= 500) {
                    anterior.reiniciarCredenciamento().copy(credenciamento = null, erro = R.string.cred_exclusao_verificar)
                }
                else if (alteraSituacao && falha.status >= 500) {
                    anterior.copy(recebedor = null, erroPerfil = falha.mensagemPerfil,
                        erro = if (falha.mensagemPerfil == null) R.string.erro_servico else null)
                }
                else if (operacaoRecebedor && falha.completude != null) {
                    anterior.copy(credenciamento = anterior.credenciamento?.validar(falha.completude))
                }
                else if (operacaoRecebedor && falha.mensagemPerfil != null) {
                    anterior.copy(erroPerfil = falha.mensagemPerfil)
                }
                else if (anterior.tela == Tela.CREDENCIAMENTO && falha.mensagemPerfil == null &&
                    falha.status in setOf(403, 409, 503)) {
                    anterior.copy(erroPerfil = null, erro = when (falha.status) {
                        403 -> R.string.cred_acesso_indisponivel
                        409 -> R.string.cred_conta_ja_salva
                        else -> R.string.cred_conta_indisponivel
                    })
                }
                else if (cadastral && falha.mensagemPerfil != null) anterior.copy(erroPerfil = falha.mensagemPerfil,
                    camposInvalidos = falha.camposInvalidos,
                    etapaCredenciamento = falha.camposInvalidos.firstOrNull()?.let {
                        when (it.substringBefore('.')) {
                            "empresa", "pessoaFisica" -> 1
                            "representante" -> 2
                            "contaBancaria" -> if (anterior.credenciamento?.modalidade ==
                                ModalidadeCredenciamento.INDIVIDUAL) 2 else 3
                            else -> 0
                        }
                    } ?: anterior.etapaCredenciamento)
                else anterior.copy(erro = quandoFalha(falha, anterior.tela))
            } catch (_: IOException) {
                if (excluindoCredenciamento) anterior.reiniciarCredenciamento().copy(credenciamento = null, erro = R.string.cred_exclusao_verificar)
                else if (operacaoPagamentoAnuncio) anterior.copy(pagamentoAnuncio = pagamentoIndeterminado(anterior),
                    erro = R.string.erro_conexao)
                else anterior.copy(erro = R.string.erro_conexao, recebedor = anterior.recebedor.takeUnless { alteraSituacao })
            } catch (_: JSONException) {
                if (excluindoCredenciamento) anterior.reiniciarCredenciamento().copy(credenciamento = null, erro = R.string.cred_exclusao_verificar)
                else if (operacaoPagamentoAnuncio) anterior.copy(pagamentoAnuncio = pagamentoIndeterminado(anterior),
                    erro = R.string.erro_resposta)
                else anterior.copy(erro = R.string.erro_resposta, recebedor = anterior.recebedor.takeUnless { alteraSituacao })
            } catch (_: IllegalArgumentException) {
                if (operacaoPagamentoAnuncio) anterior.copy(pagamentoAnuncio = pagamentoIndeterminado(anterior),
                    erro = R.string.erro_resposta)
                else anterior.copy(erro = R.string.erro_resposta, recebedor = anterior.recebedor.takeUnless { alteraSituacao })
            } catch (_: IllegalStateException) {
                if (operacaoPagamentoAnuncio) anterior.copy(pagamentoAnuncio = pagamentoIndeterminado(anterior),
                    erro = R.string.erro_configuracao)
                else anterior.copy(erro = R.string.erro_configuracao)
            }
            val cartoesCarregados = novoEstado.cartoesCarregados ||
                (anterior.tela == Tela.CARTAO_CREDITO && novoEstado.tela == Tela.CARTAO_CREDITO)
            principal.post { atualizar(novoEstado.copy(cartoesCarregados = cartoesCarregados)) }
        }
    }

    private fun atualizar(novoEstado: Estado) {
        estado = novoEstado.protegerTelaFinanceira()
        val trabalhador = estado.tela == Tela.HOME &&
            estado.perfil?.papeis?.contains(PapelUsuario.TRABALHADOR) == true
        if (!trabalhador) bannersHome.sair()
        else if (!estado.carregando && observador != null) estado.usuario?.id?.let(bannersHome::entrar)
        observador?.invoke(estado)
    }

    private fun quandoFalha(falha: FalhaApi, tela: Tela): Int = when (falha.status) {
        400 -> when {
            falha.senhaForaDoLimite -> R.string.senha_regras
            tela == Tela.CADASTRO -> R.string.erro_dados_cadastro
            else -> R.string.erro_dados_login
        }
        401 -> if (tela == Tela.LOGIN) R.string.erro_credenciais else R.string.erro_sessao
        409 -> R.string.erro_cadastro_conflito
        429 -> R.string.erro_limite
        else -> R.string.erro_servico
    }

    private fun pagamentoIndeterminado(estado: Estado): PagamentoAnuncioResultado? {
        val id = estado.anuncio.idempotenciaPagamento ?: return null
        val centavos = runCatching {
            estado.configuracaoAnuncio?.let { estado.anuncio.total(it).movePointRight(2).longValueExact() } ?: 0L
        }.getOrDefault(0L)
        val cartao = estado.cartoes.firstOrNull { it.id == estado.anuncio.cartaoId }
        return PagamentoAnuncioResultado(id, "INDETERMINADO", centavos, "BRL",
            cartao?.bandeira.orEmpty(), cartao?.ultimosQuatro.orEmpty(),
            "Não foi possível confirmar a resposta. Verifique o pagamento antes de tentar outra vez.",
            estado.anuncio.formaPagamento)
    }
}
