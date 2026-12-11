package br.com.pincelada.ui

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import br.com.pincelada.Acoes
import br.com.pincelada.Nav
import br.com.pincelada.data.*
import br.com.pincelada.notif.Avisos
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset

private fun ignorandoBateria(ctx: Context): Boolean {
    val pm = ctx.getSystemService(PowerManager::class.java) ?: return true
    return pm.isIgnoringBatteryOptimizations(ctx.packageName)
}

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun TelaConfig(d: AppData, nav: Nav, acoes: Acoes) {
    val ctx = LocalContext.current
    var atualizar by remember { mutableIntStateOf(0) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { atualizar++ }
    val notifOk = remember(atualizar) { Avisos.podeNotificar(ctx) }
    val bateriaOk = remember(atualizar) { ignorandoBateria(ctx) }

    var editandoProc by remember { mutableStateOf<Procedimento?>(null) }
    var novoProc by remember { mutableStateOf(false) }
    var editandoHora by remember { mutableStateOf<Triple<Int, Boolean, Int>?>(null) } // dia, éInício, minutoAtual
    var horaResumo by remember { mutableStateOf(false) }
    var novaFolga by remember { mutableStateOf(false) }
    var restaurar by remember { mutableStateOf<AppData?>(null) }

    val abrirArquivo = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            runCatching {
                val texto = ctx.contentResolver.openInputStream(uri)!!.bufferedReader().use { it.readText() }
                Store.importar(texto)
            }.onSuccess { restaurar = it }
                .onFailure { Toast.makeText(ctx, "Esse arquivo não é uma cópia do Pincelada.", Toast.LENGTH_LONG).show() }
        }
    }

    fun mudarConfig(msg: String, f: (Config) -> Config) = acoes.alterar(msg) { it.copy(config = f(it.config)) }

    Column(Modifier.fillMaxSize()) {
        Topo("Ajustes", voltar = nav.voltar)
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // ---------- Procedimentos ----------
            Secao("Procedimentos e preços")
            d.procedimentos.forEach { p ->
                Cartao(onClick = { editandoProc = p }) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(p.nome, style = MaterialTheme.typography.titleMedium)
                            Text(duracaoTexto(p.duracaoMin), style = MaterialTheme.typography.bodyMedium, color = Cores.TextoSuave)
                        }
                        Text(moeda(p.precoCentavos), style = MaterialTheme.typography.titleMedium, color = Cores.RoseEscuro)
                    }
                }
            }
            BotaoContorno("Novo procedimento", { novoProc = true }, Modifier.fillMaxWidth(), icone = Icons.Filled.Add)

            // ---------- Horário de trabalho ----------
            Secao("Dias e horários de atendimento")
            d.dias.sortedBy { it.diaSemana }.forEach { dt ->
                Cartao {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(nomesDias[dt.diaSemana], style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                        Text(if (dt.aberto) "Atendo" else "Fechado", style = MaterialTheme.typography.bodyMedium, color = Cores.TextoSuave)
                        Spacer(Modifier.width(10.dp))
                        Switch(
                            checked = dt.aberto,
                            onCheckedChange = { v ->
                                acoes.alterar(if (v) "${nomesDias[dt.diaSemana]}: atendendo" else "${nomesDias[dt.diaSemana]}: fechado") { x ->
                                    x.copy(dias = x.dias.map { if (it.diaSemana == dt.diaSemana) it.copy(aberto = v) else it })
                                }
                            },
                            colors = SwitchDefaults.colors(checkedTrackColor = Cores.Rose),
                        )
                    }
                    if (dt.aberto) {
                        Spacer(Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                            Escolha("Das ${hora(dt.inicioMin)}", false, { editandoHora = Triple(dt.diaSemana, true, dt.inicioMin) }, Modifier.weight(1f))
                            Escolha("Até ${hora(dt.fimMin)}", false, { editandoHora = Triple(dt.diaSemana, false, dt.fimMin) }, Modifier.weight(1f))
                        }
                    }
                }
            }

            // ---------- Folgas ----------
            Secao("Folgas e dias bloqueados")
            val hoje = LocalDate.now()
            val futuras = d.config.folgas.map { LocalDate.parse(it) }.filter { !it.isBefore(hoje) }.sorted()
            if (futuras.isEmpty()) {
                Text("Nenhuma folga marcada.", style = MaterialTheme.typography.bodyLarge, color = Cores.TextoSuave)
            }
            futuras.forEach { f ->
                Cartao {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(dataLonga(f), style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                        IconButton(onClick = {
                            mudarConfig("Folga removida") { c -> c.copy(folgas = c.folgas - f.toString()) }
                        }, modifier = Modifier.size(52.dp)) {
                            Icon(Icons.Filled.Close, "Remover", tint = Cores.Vermelho)
                        }
                    }
                }
            }
            BotaoContorno("Marcar uma folga", { novaFolga = true }, Modifier.fillMaxWidth(), icone = Icons.Filled.Add)

            // ---------- Mensagens para clientes ----------
            Secao("Mensagens para as clientes")
            Cartao(cor = Cores.VerdeClaro, borda = Cores.VerdeClaro, onClick = { nav.ir(br.com.pincelada.Rota.Mensagens) }) {
                Text("📲 Lembretes no WhatsApp", style = MaterialTheme.typography.titleMedium, color = Cores.Verde)
                Text(
                    buildString {
                        append("1 dia antes: ${if (d.config.enviarVespera) "ligado" else "desligado"}")
                        append(" · 1 hora antes: ${if (d.config.enviarUmaHora) "ligado" else "desligado"}")
                    },
                    style = MaterialTheme.typography.bodyMedium,
                )
                Text(
                    if (d.config.endereco.isBlank()) "Endereço ainda não cadastrado" else "Endereço cadastrado ✓",
                    style = MaterialTheme.typography.bodySmall,
                    color = Cores.TextoSuave,
                )
                Text("Toque para personalizar as mensagens", style = MaterialTheme.typography.labelMedium, color = Cores.RoseEscuro)
            }

            // ---------- Avisos ----------
            Secao("Avisos")
            if (!notifOk) {
                Cartao(cor = Cores.VermelhoClaro, borda = Cores.VermelhoClaro) {
                    Text("Os avisos estão desligados", style = MaterialTheme.typography.titleMedium, color = Cores.Vermelho)
                    Text("Sem isso, o app não consegue lembrar das clientes.", style = MaterialTheme.typography.bodyMedium)
                    Spacer(Modifier.height(8.dp))
                    BotaoGrande("Ligar os avisos", {
                        val i = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                            .putExtra(Settings.EXTRA_APP_PACKAGE, ctx.packageName)
                        runCatching { ctx.startActivity(i) }
                    }, Modifier.fillMaxWidth(), cor = Cores.Vermelho)
                }
            }
            Text("Avisar antes de cada cliente:", style = MaterialTheme.typography.bodyLarge)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(0 to "Não avisar", 15 to "15 min", 30 to "30 min", 60 to "1 hora", 120 to "2 horas").forEach { (m, t) ->
                    Escolha(t, d.config.lembreteMin == m, { mudarConfig("Aviso: $t") { it.copy(lembreteMin = m) } })
                }
            }
            Cartao {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Resumo do dia pela manhã", style = MaterialTheme.typography.titleMedium)
                        Text("Lista das clientes do dia", style = MaterialTheme.typography.bodyMedium, color = Cores.TextoSuave)
                    }
                    Switch(
                        checked = d.config.resumoManha,
                        onCheckedChange = { v -> mudarConfig(if (v) "Resumo ligado" else "Resumo desligado") { it.copy(resumoManha = v) } },
                        colors = SwitchDefaults.colors(checkedTrackColor = Cores.Rose),
                    )
                }
                if (d.config.resumoManha) {
                    Spacer(Modifier.height(8.dp))
                    Escolha("Às ${hora(d.config.resumoMin)}", false, { horaResumo = true }, Modifier.fillMaxWidth())
                }
            }
            Cartao {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Perguntar “Como foi?”", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "Depois de cada horário, com botões Pagou / Fiado / Faltou",
                            style = MaterialTheme.typography.bodyMedium,
                            color = Cores.TextoSuave,
                        )
                    }
                    Switch(
                        checked = d.config.comoFoi,
                        onCheckedChange = { v -> mudarConfig(if (v) "“Como foi?” ligado" else "“Como foi?” desligado") { it.copy(comoFoi = v) } },
                        colors = SwitchDefaults.colors(checkedTrackColor = Cores.Rose),
                    )
                }
            }
            BotaoContorno("Testar um aviso agora", {
                Avisos.criarCanais(ctx)
                Avisos.mostrarTeste(ctx)
                if (!Avisos.podeNotificar(ctx)) Toast.makeText(ctx, "Os avisos estão desligados.", Toast.LENGTH_LONG).show()
            }, Modifier.fillMaxWidth(), icone = Icons.Filled.Notifications)

            if (!bateriaOk) {
                Cartao(cor = Cores.AmareloClaro, borda = Cores.AmareloClaro) {
                    Text("🔋 Ajuste importante do Samsung", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "Para os avisos chegarem na hora certa, permita que o Pincelada funcione sem restrição de bateria.",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    Spacer(Modifier.height(8.dp))
                    BotaoGrande("Permitir", {
                        val pedir = Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:${ctx.packageName}"))
                        runCatching { ctx.startActivity(pedir) }.onFailure {
                            runCatching { ctx.startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)) }
                        }
                    }, Modifier.fillMaxWidth(), cor = Cores.Amarelo)
                }
            }

            // ---------- Backup ----------
            Secao("Cópia de segurança")
            Cartao {
                Text(
                    if (d.config.ultimoBackup == 0L) "Nenhuma cópia feita ainda."
                    else "Última cópia: ${dataCompleta(Instant.ofEpochMilli(d.config.ultimoBackup).atZone(ZoneId.systemDefault()).toLocalDate())}",
                    style = MaterialTheme.typography.bodyLarge,
                )
                Text(
                    "Envie a cópia para o seu WhatsApp, Google Drive ou e-mail. Se trocar de celular, é só restaurar.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = Cores.TextoSuave,
                )
                Spacer(Modifier.height(10.dp))
                BotaoGrande("Fazer cópia agora", { acoes.fazerBackup() }, Modifier.fillMaxWidth(), icone = Icons.Filled.Share)
                Spacer(Modifier.height(8.dp))
                BotaoContorno("Restaurar uma cópia", { abrirArquivo.launch(arrayOf("*/*")) }, Modifier.fillMaxWidth(), icone = Icons.Filled.Refresh)
            }

            val versao = br.com.pincelada.BuildConfig.VERSION_NAME
            Text(
                "Pincelada $versao · seus dados ficam só neste celular",
                style = MaterialTheme.typography.bodySmall,
                color = Cores.TextoSuave,
                modifier = Modifier.padding(top = 10.dp),
            )
            Spacer(Modifier.height(40.dp))
        }
    }

    // ---------- Diálogos ----------

    if (editandoProc != null || novoProc) {
        DialogoProcedimento(
            p = editandoProc,
            aoFechar = { editandoProc = null; novoProc = false },
            aoSalvar = { nome, preco, dur ->
                val orig = editandoProc
                editandoProc = null; novoProc = false
                acoes.alterar("Procedimento salvo ✓") { x ->
                    if (orig == null) {
                        val (id, x2) = x.novoId()
                        x2.copy(procedimentos = x2.procedimentos + Procedimento(id, nome, preco, dur))
                    } else {
                        x.copy(procedimentos = x.procedimentos.map {
                            if (it.id == orig.id) it.copy(nome = nome, precoCentavos = preco, duracaoMin = dur) else it
                        })
                    }
                }
            },
            aoApagar = editandoProc?.let { orig ->
                {
                    editandoProc = null
                    acoes.alterar("Procedimento removido") { x -> x.copy(procedimentos = x.procedimentos.filter { it.id != orig.id }) }
                }
            },
        )
    }

    editandoHora?.let { (diaSemana, ehInicio, atual) ->
        DialogoHora(atual, { m ->
            acoes.alterar("Horário atualizado ✓") { x ->
                x.copy(dias = x.dias.map {
                    if (it.diaSemana != diaSemana) it
                    else if (ehInicio) it.copy(inicioMin = m, fimMin = maxOf(it.fimMin, m + 30))
                    else it.copy(fimMin = maxOf(m, it.inicioMin + 30))
                })
            }
        }, { editandoHora = null })
    }

    if (horaResumo) {
        DialogoHora(d.config.resumoMin, { m -> mudarConfig("Resumo às ${hora(m)}") { it.copy(resumoMin = m) } }, { horaResumo = false })
    }

    if (novaFolga) {
        val estado = rememberDatePickerState()
        DatePickerDialog(
            onDismissRequest = { novaFolga = false },
            confirmButton = {
                TextButton(onClick = {
                    novaFolga = false
                    estado.selectedDateMillis?.let { ms ->
                        val dia = Instant.ofEpochMilli(ms).atZone(ZoneOffset.UTC).toLocalDate().toString()
                        mudarConfig("Folga marcada ✓") { c -> c.copy(folgas = (c.folgas + dia).distinct()) }
                    }
                }) { Text("Marcar folga", style = MaterialTheme.typography.labelLarge) }
            },
            dismissButton = {
                TextButton(onClick = { novaFolga = false }) { Text("Cancelar", style = MaterialTheme.typography.labelLarge) }
            },
        ) { DatePicker(state = estado) }
    }

    restaurar?.let { novo ->
        DialogoConfirmar(
            titulo = "Restaurar esta cópia?",
            texto = "A cópia tem ${novo.clientes.size} cliente(s) e ${novo.atendimentos.size} atendimento(s). " +
                "Ela vai SUBSTITUIR tudo que está no app agora.",
            confirmar = "Restaurar",
            perigoso = true,
            aoConfirmar = { acoes.alterar("Cópia restaurada ✓") { novo } },
            aoFechar = { restaurar = null },
        )
    }
}

@Composable
private fun DialogoProcedimento(
    p: Procedimento?,
    aoFechar: () -> Unit,
    aoSalvar: (String, Long, Int) -> Unit,
    aoApagar: (() -> Unit)?,
) {
    var nome by remember { mutableStateOf(p?.nome ?: "") }
    var preco by remember { mutableStateOf(p?.let { centavosTexto(it.precoCentavos) } ?: "") }
    var dur by remember { mutableStateOf(p?.duracaoMin?.toString() ?: "60") }
    var erro by remember { mutableStateOf<String?>(null) }
    AlertDialog(
        onDismissRequest = aoFechar,
        containerColor = Cores.Fundo,
        title = { Text(if (p == null) "Novo procedimento" else "Editar procedimento", style = MaterialTheme.typography.titleLarge) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                CampoTexto(nome, { nome = it }, "Nome", teclado = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences))
                CampoTexto(preco, { preco = it }, "Preço (R$)", teclado = KeyboardOptions(keyboardType = KeyboardType.Decimal))
                CampoTexto(dur, { dur = it.filter(Char::isDigit).take(3) }, "Duração em minutos", teclado = KeyboardOptions(keyboardType = KeyboardType.Number))
                erro?.let { Text(it, color = Cores.Vermelho, style = MaterialTheme.typography.bodyMedium) }
                if (aoApagar != null) {
                    TextButton(onClick = aoApagar, modifier = Modifier.heightIn(min = 52.dp)) {
                        Text("Remover procedimento", color = Cores.Vermelho, style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
        },
        confirmButton = {
            BotaoGrande("Salvar", {
                val v = lerMoeda(preco)
                val m = dur.toIntOrNull()
                when {
                    nome.isBlank() -> erro = "Escreva o nome."
                    v == null -> erro = "Confira o preço."
                    m == null || m < 10 -> erro = "Duração mínima: 10 minutos."
                    else -> aoSalvar(nome.trim(), v, m)
                }
            })
        },
        dismissButton = {
            TextButton(onClick = aoFechar, modifier = Modifier.heightIn(min = 56.dp)) {
                Text("Cancelar", style = MaterialTheme.typography.labelLarge, color = Cores.TextoSuave)
            }
        },
    )
}
