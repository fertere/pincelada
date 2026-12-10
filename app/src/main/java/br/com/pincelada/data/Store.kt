package br.com.pincelada.data

import android.content.Context
import br.com.pincelada.notif.Avisos
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.serialization.json.Json
import java.io.File

/**
 * Guarda todos os dados num arquivo JSON dentro do celular (100% offline).
 * Nada é apagado automaticamente: o histórico fica guardado para sempre.
 */
object Store {
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    private val _data = MutableStateFlow(AppData())
    val data: StateFlow<AppData> = _data

    @Volatile
    private var carregado = false

    private fun arquivo(ctx: Context) = File(ctx.filesDir, "pincelada.json")
    private fun arquivoReserva(ctx: Context) = File(ctx.filesDir, "pincelada.bak.json")

    fun garantir(ctx: Context) {
        if (carregado) return
        synchronized(this) {
            if (carregado) return
            val app = ctx.applicationContext
            val lido = ler(arquivo(app)) ?: ler(arquivoReserva(app))
            if (lido != null) _data.value = lido
            carregado = true
        }
    }

    private fun ler(f: File): AppData? =
        if (!f.exists()) null
        else runCatching { json.decodeFromString(AppData.serializer(), f.readText()) }.getOrNull()

    private fun salvar(ctx: Context, d: AppData) {
        val app = ctx.applicationContext
        val f = arquivo(app)
        val tmp = File(app.filesDir, "pincelada.tmp")
        tmp.writeText(json.encodeToString(AppData.serializer(), d))
        if (f.exists()) runCatching { f.copyTo(arquivoReserva(app), overwrite = true) }
        if (!tmp.renameTo(f)) {
            f.writeText(tmp.readText())
            tmp.delete()
        }
    }

    /** Aplica uma mudança, salva e reagenda os avisos. Devolve o estado ANTERIOR (para "Desfazer"). */
    fun atualizar(ctx: Context, bloco: (AppData) -> AppData): AppData {
        garantir(ctx)
        synchronized(this) {
            val antes = _data.value
            val depois = bloco(antes)
            _data.value = depois
            salvar(ctx, depois)
            runCatching { Avisos.reagendarTudo(ctx.applicationContext) }
            return antes
        }
    }

    fun substituir(ctx: Context, novo: AppData): AppData = atualizar(ctx) { novo }

    fun exportar(d: AppData): String = json.encodeToString(AppData.serializer(), d)

    fun importar(texto: String): AppData = json.decodeFromString(AppData.serializer(), texto)
}
