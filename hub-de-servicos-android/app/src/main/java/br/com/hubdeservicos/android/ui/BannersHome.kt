package br.com.hubdeservicos.android.ui

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.util.LruCache
import br.com.hubdeservicos.android.auth.BannerHome
import java.util.concurrent.Executor
import java.util.concurrent.Executors

internal data class BannerPronto(val dados: BannerHome, val imagem: Bitmap)

internal class BannersHome(
    private val sessao: Executor,
    private val imagens: Executor = Executors.newFixedThreadPool(2),
    private val baixar: (String) -> ByteArray = BannerHome::baixar,
    private val registrar: (String) -> Unit = {},
    private val consultar: () -> List<BannerHome>
) {
    private val principal = Handler(Looper.getMainLooper())
    private val cache = object : LruCache<String, Bitmap>(8 * 1024 * 1024) {
        override fun sizeOf(key: String, value: Bitmap) = value.byteCount
    }
    private var usuario: String? = null
    private var suspenso = false
    @Volatile private var entrada = 0L
    private var prontos = emptyList<BannerPronto>()
    private val exibidos = mutableSetOf<String>()
    var observador: ((List<BannerPronto>) -> Unit)? = null
        set(value) {
            field = value
            value?.invoke(prontos)
        }

    // Uma pausa da Activity não muda a conta. Na volta, revalidar sem apagar a imagem durante a consulta.
    fun suspender() {
        if (usuario == null) return
        suspenso = true
        entrada++
    }

    fun sair() {
        if (usuario == null) return
        usuario = null
        suspenso = false
        entrada++
        prontos = emptyList()
        exibidos.clear()
        observador?.invoke(prontos)
    }

    fun visualizar(item: BannerPronto) {
        val dados = item.dados
        if (suspenso || dados.visualizado || dados.expiraEmMs <= SystemClock.elapsedRealtime() ||
            prontos.none { it === item } || !exibidos.add(dados.id)) return
        val atual = entrada
        sessao.execute {
            if (entrada == atual) runCatching { registrar(dados.id) }.onFailure {
                android.util.Log.w("BannersHome", "Falha ao registrar exibição: ${it.javaClass.simpleName}")
            }
        }
    }

    fun entrar(id: String) {
        if (usuario == id && !suspenso) return
        if (usuario != id) sair()
        usuario = id
        suspenso = false
        val anteriores = prontos.associateBy { it.dados.id }
        val atual = ++entrada
        sessao.execute {
            if (atual != entrada) return@execute
            val anuncios = runCatching(consultar).onFailure {
                android.util.Log.w("BannersHome", "Falha ao consultar banners: ${it.javaClass.simpleName}")
            }.getOrDefault(emptyList())
            // A resposta atual é soberana, inclusive quando um anúncio foi cancelado ou a consulta falhou.
            val reutilizados = anuncios.mapNotNull { anuncio ->
                anteriores[anuncio.id]?.takeIf { it.dados.url == anuncio.url }?.copy(dados = anuncio)
            }
            if (anteriores.isNotEmpty()) principal.post {
                if (atual == entrada) {
                    prontos = reutilizados.filter { it.dados.expiraEmMs > SystemClock.elapsedRealtime() }
                    exibidos.clear()
                    observador?.invoke(prontos)
                }
            }
            for (anuncio in anuncios) {
                if (anteriores[anuncio.id]?.dados?.url == anuncio.url) continue
                imagens.execute imagem@{
                    if (atual != entrada || anuncio.expiraEmMs <= SystemClock.elapsedRealtime()) return@imagem
                    val bitmap = cache.get(anuncio.url) ?: runCatching { decodificar(baixar(anuncio.url)) }
                        .onFailure { android.util.Log.w("BannersHome", "Falha ao carregar imagem: ${it.javaClass.simpleName}") }
                        .getOrNull()?.also { cache.put(anuncio.url, it) } ?: return@imagem
                    principal.post {
                        if (atual == entrada && anuncio.expiraEmMs > SystemClock.elapsedRealtime()) {
                            prontos = (prontos + BannerPronto(anuncio, bitmap)).sortedBy { it.dados.expiraEmMs }
                            observador?.invoke(prontos)
                        }
                    }
                }
            }
        }
    }

    private fun decodificar(bytes: ByteArray): Bitmap? {
        val opcoes = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opcoes)
        if (opcoes.outWidth !in 1..2112 || opcoes.outHeight !in 1..1128) return null
        opcoes.inJustDecodeBounds = false
        if (opcoes.outWidth > 800) opcoes.inSampleSize = 2
        return BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opcoes)
    }
}
