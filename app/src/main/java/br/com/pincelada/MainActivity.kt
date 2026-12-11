package br.com.pincelada

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color as AColor
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import br.com.pincelada.data.AppData
import br.com.pincelada.data.Store
import br.com.pincelada.notif.Avisos
import br.com.pincelada.ui.*
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import java.io.File
import java.time.LocalDate

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(AColor.TRANSPARENT, AColor.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.light(AColor.TRANSPARENT, AColor.TRANSPARENT),
        )
        Store.garantir(this)
        Avisos.criarCanais(this)
        Avisos.reagendarTudo(this)
        setContent { PinceladaTema { App() } }
    }
}

sealed interface Rota {
    data class EditarAtendimento(val id: Long?, val data: String?, val clienteId: Long?) : Rota
    data class VerAtendimento(val id: Long) : Rota
    data class VerCliente(val id: Long) : Rota
    data class EditarCliente(val id: Long?) : Rota
    data object Configuracoes : Rota
    data object Mensagens : Rota
}

class Nav(val ir: (Rota) -> Unit, val voltar: () -> Unit)

/** Toda mudança passa por aqui: salva e oferece "Desfazer". */
class Acoes(val ctx: Context, private val snackbar: SnackbarHostState, private val scope: CoroutineScope) {
    fun alterar(mensagem: String, bloco: (AppData) -> AppData) {
        val antes = Store.atualizar(ctx, bloco)
        scope.launch {
            snackbar.currentSnackbarData?.dismiss()
            val r = snackbar.showSnackbar(mensagem, actionLabel = "Desfazer", duration = SnackbarDuration.Long)
            if (r == SnackbarResult.ActionPerformed) {
                Store.substituir(ctx, antes)
                snackbar.showSnackbar("Pronto, desfeito.", duration = SnackbarDuration.Short)
            }
        }
    }

    fun avisar(mensagem: String) {
        scope.launch {
            snackbar.currentSnackbarData?.dismiss()
            snackbar.showSnackbar(mensagem, duration = SnackbarDuration.Short)
        }
    }

    /** Gera o arquivo de cópia e abre o "Compartilhar" (WhatsApp, Drive, e-mail...). */
    fun fazerBackup() {
        runCatching {
            val d = Store.data.value
            val pasta = File(ctx.cacheDir, "backup").apply { mkdirs() }
            pasta.listFiles()?.forEach { it.delete() }
            val f = File(pasta, "pincelada-copia-${LocalDate.now()}.json")
            f.writeText(Store.exportar(d))
            val uri = FileProvider.getUriForFile(ctx, ctx.packageName + ".files", f)
            val envio = Intent(Intent.ACTION_SEND)
                .setType("*/*")
                .putExtra(Intent.EXTRA_STREAM, uri)
                .putExtra(Intent.EXTRA_SUBJECT, "Cópia de segurança do Pincelada")
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            ctx.startActivity(Intent.createChooser(envio, "Guardar a cópia em…"))
            Store.atualizar(ctx) { it.copy(config = it.config.copy(ultimoBackup = System.currentTimeMillis())) }
        }.onFailure {
            Toast.makeText(ctx, "Não foi possível gerar a cópia.", Toast.LENGTH_LONG).show()
        }
    }
}

@Composable
fun App() {
    val ctx = LocalContext.current
    val d by Store.data.collectAsState()
    val pilha = remember { mutableStateListOf<Rota>() }
    var aba by rememberSaveable { mutableIntStateOf(0) }
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val toque = rememberToque()

    val nav = remember { Nav(ir = { pilha.add(it) }, voltar = { if (pilha.isNotEmpty()) pilha.removeAt(pilha.lastIndex) }) }
    val acoes = remember(ctx) { Acoes(ctx, snackbar, scope) }

    BackHandler(enabled = pilha.isNotEmpty()) { nav.voltar() }

    // Pede permissão de notificação (Android 13+) na primeira vez.
    val pedirPermissao = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        Avisos.reagendarTudo(ctx)
    }
    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) pedirPermissao.launch(Manifest.permission.POST_NOTIFICATIONS)
    }

    Scaffold(
        containerColor = Cores.Fundo,
        snackbarHost = {
            SnackbarHost(snackbar) { dados ->
                Snackbar(
                    snackbarData = dados,
                    containerColor = Cores.Texto,
                    contentColor = Cores.Branco,
                    actionColor = Cores.Nude,
                    shape = androidx.compose.foundation.shape.RoundedCornerShape(16.dp),
                )
            }
        },
        bottomBar = {
            if (pilha.isEmpty()) {
                NavigationBar(containerColor = Cores.Branco, tonalElevation = 0.dp) {
                    val cores = NavigationBarItemDefaults.colors(
                        selectedIconColor = Cores.RoseEscuro,
                        selectedTextColor = Cores.RoseEscuro,
                        indicatorColor = Cores.RoseClaro,
                        unselectedIconColor = Cores.TextoSuave,
                        unselectedTextColor = Cores.TextoSuave,
                    )
                    val itens = listOf("Hoje", "Agenda", "Clientes", "Dinheiro")
                    itens.forEachIndexed { i, nome ->
                        NavigationBarItem(
                            selected = aba == i,
                            onClick = { toque(); aba = i },
                            colors = cores,
                            label = { Text(nome, style = MaterialTheme.typography.labelMedium) },
                            icon = {
                                when (i) {
                                    0 -> Icon(Icons.Filled.Home, null, Modifier.size(28.dp))
                                    1 -> Icon(Icons.Filled.DateRange, null, Modifier.size(28.dp))
                                    2 -> Icon(Icons.Filled.Person, null, Modifier.size(28.dp))
                                    else -> BasicText(
                                        "R$",
                                        style = TextStyle(
                                            fontSize = 19.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = if (aba == 3) Cores.RoseEscuro else Cores.TextoSuave,
                                        ),
                                    )
                                }
                            },
                        )
                    }
                }
            }
        },
    ) { pad ->
        Box(Modifier.fillMaxSize().padding(pad)) {
            when (val r = pilha.lastOrNull()) {
                null -> when (aba) {
                    0 -> TelaHoje(d, nav, acoes)
                    1 -> TelaAgenda(d, nav)
                    2 -> TelaClientes(d, nav)
                    else -> TelaDinheiro(d, nav)
                }
                is Rota.EditarAtendimento -> key(r) { TelaEditarAtendimento(d, r, nav, acoes) }
                is Rota.VerAtendimento -> key(r) { TelaAtendimento(d, r.id, nav, acoes) }
                is Rota.VerCliente -> key(r) { TelaCliente(d, r.id, nav, acoes) }
                is Rota.EditarCliente -> key(r) { TelaEditarCliente(d, r.id, nav, acoes) }
                Rota.Configuracoes -> TelaConfig(d, nav, acoes)
                Rota.Mensagens -> TelaMensagens(d, nav, acoes)
            }
        }
    }
}
