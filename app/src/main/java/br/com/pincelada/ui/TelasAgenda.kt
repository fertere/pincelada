package br.com.pincelada.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import br.com.pincelada.Acoes
import br.com.pincelada.Nav
import br.com.pincelada.Rota
import br.com.pincelada.data.*
import java.time.LocalDate
import java.time.LocalTime

@Composable
fun BotaoMarcar(onClick: () -> Unit) {
    val toque = rememberToque()
    ExtendedFloatingActionButton(
        onClick = { toque(); onClick() },
        containerColor = Cores.Rose,
        contentColor = Cores.Branco,
        shape = RoundedCornerShape(20.dp),
        modifier = Modifier.heightIn(min = 64.dp),
        icon = { Icon(Icons.Filled.Add, null, Modifier.size(30.dp)) },
        text = { Text("Marcar", style = MaterialTheme.typography.titleMedium) },
    )
}

private fun saudacao(): String {
    val h = LocalTime.now().hour
    return when {
        h < 12 -> "Bom dia!"
        h < 18 -> "Boa tarde!"
        else -> "Boa noite!"
    }
}

// ==================== HOJE ====================

@Composable
fun TelaHoje(d: AppData, nav: Nav, acoes: Acoes) {
    val hoje = LocalDate.now()
    val doDia = d.atendimentos.filter { it.data == hoje.toString() }.sortedBy { it.inicioMin }
    val ativos = doDia.filter { it.status != Status.FALTOU }
    val amanha = d.atendimentos.count { it.data == hoje.plusDays(1).toString() && it.status == Status.MARCADA }
    val pendentes = pendentesConfirmar(d, hoje)
    val aniv = aniversariantes(d, hoje)
    val diasSemBackup = if (d.config.ultimoBackup == 0L) 999
    else ((System.currentTimeMillis() - d.config.ultimoBackup) / 86_400_000L).toInt()
    val precisaBackup = d.atendimentos.size >= 3 && diasSemBackup >= 7

    Scaffold(
        containerColor = Cores.Fundo,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        floatingActionButton = { BotaoMarcar { nav.ir(Rota.EditarAtendimento(null, hoje.toString(), null)) } },
    ) { p ->
        LazyColumn(
            Modifier.padding(p).fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 120.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item(key = "topo") {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(saudacao(), style = MaterialTheme.typography.headlineMedium)
                        Text(dataLonga(hoje), style = MaterialTheme.typography.bodyLarge, color = Cores.TextoSuave)
                    }
                    val toque = rememberToque()
                    IconButton(onClick = { toque(); nav.ir(Rota.Configuracoes) }, modifier = Modifier.size(60.dp)) {
                        Icon(Icons.Filled.Settings, "Ajustes", Modifier.size(30.dp), tint = Cores.TextoSuave)
                    }
                }
            }
            item(key = "resumo") {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    MiniCartao("Clientes hoje", "${ativos.size}", Modifier.weight(1f), Cores.RoseClaro)
                    MiniCartao("Previsto hoje", moeda(ativos.sumOf { it.valorCentavos }), Modifier.weight(1f), Cores.RoseClaro)
                }
            }
            if (aniv.isNotEmpty()) {
                item(key = "aniv") {
                    Cartao(cor = Cores.AmareloClaro, borda = Cores.AmareloClaro) {
                        Text("🎂 Aniversário hoje", style = MaterialTheme.typography.titleMedium)
                        aniv.forEach { c ->
                            Text(
                                c.nome,
                                style = MaterialTheme.typography.bodyLarge,
                                modifier = Modifier.clickable { nav.ir(Rota.VerCliente(c.id)) }.padding(vertical = 6.dp),
                            )
                        }
                        Text("Que tal mandar uma mensagem?", style = MaterialTheme.typography.bodyMedium, color = Cores.TextoSuave)
                    }
                }
            }
            if (pendentes.isNotEmpty()) {
                item(key = "pend-titulo") {
                    Cartao(cor = Cores.AmareloClaro, borda = Cores.AmareloClaro) {
                        Text("Ficou sem registrar", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "Toque em cada uma e diga se a cliente veio ou faltou. Assim as contas ficam certas.",
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                }
                items(pendentes, key = { "p${it.id}" }) { a ->
                    CartaoAtendimento(a, d.cliente(a.clienteId), mostrarData = true) { nav.ir(Rota.VerAtendimento(a.id)) }
                }
            }
            item(key = "titulo-hoje") { Secao("Agenda de hoje") }
            if (doDia.isEmpty()) {
                item(key = "vazio") {
                    Cartao {
                        Text("Nenhuma cliente marcada para hoje.", style = MaterialTheme.typography.bodyLarge)
                        Text("Toque em “Marcar” para agendar.", style = MaterialTheme.typography.bodyMedium, color = Cores.TextoSuave)
                    }
                }
            }
            items(doDia, key = { "h${it.id}" }) { a ->
                CartaoAtendimento(a, d.cliente(a.clienteId)) { nav.ir(Rota.VerAtendimento(a.id)) }
            }
            item(key = "amanha") {
                Text(
                    when (amanha) {
                        0 -> "Amanhã: nenhuma cliente marcada ainda."
                        1 -> "Amanhã: 1 cliente marcada."
                        else -> "Amanhã: $amanha clientes marcadas."
                    },
                    style = MaterialTheme.typography.bodyLarge,
                    color = Cores.TextoSuave,
                    modifier = Modifier.padding(top = 4.dp),
                )
            }
            if (precisaBackup) {
                item(key = "backup") {
                    Cartao(cor = Cores.NudeClaro) {
                        Text("🛡️ Guarde uma cópia da agenda", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "Se o celular quebrar ou sumir, a cópia salva tudo. Leva 1 minuto.",
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        Spacer(Modifier.height(10.dp))
                        BotaoContorno("Fazer cópia agora", { acoes.fazerBackup() }, Modifier.fillMaxWidth())
                    }
                }
            }
        }
    }
}

// ==================== AGENDA ====================

@Composable
fun TelaAgenda(d: AppData, nav: Nav) {
    val hoje = LocalDate.now()
    var diaTxt by rememberSaveable { mutableStateOf(hoje.toString()) }
    val dia = LocalDate.parse(diaTxt)
    val semana = semanaDe(dia)
    val doDia = d.atendimentos.filter { it.data == diaTxt }.sortedBy { it.inicioMin }
    val dt = d.dia(dia.dayOfWeek.value)
    val folga = diaTxt in d.config.folgas
    val toque = rememberToque()

    Scaffold(
        containerColor = Cores.Fundo,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        floatingActionButton = { BotaoMarcar { nav.ir(Rota.EditarAtendimento(null, diaTxt, null)) } },
    ) { p ->
        LazyColumn(
            Modifier.padding(p).fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 120.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item(key = "mes") {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(mesAno(dia), style = MaterialTheme.typography.headlineSmall, modifier = Modifier.weight(1f))
                    if (dia != hoje) {
                        TextButton(onClick = { toque(); diaTxt = hoje.toString() }, modifier = Modifier.heightIn(min = 52.dp)) {
                            Text("Ir para hoje", style = MaterialTheme.typography.labelLarge, color = Cores.RoseEscuro)
                        }
                    }
                }
            }
            item(key = "semana") {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { toque(); diaTxt = dia.minusWeeks(1).toString() }, modifier = Modifier.size(48.dp)) {
                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, "Semana anterior", Modifier.size(34.dp))
                    }
                    Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        for (k in 0..6) {
                            val x = semana.inicio.plusDays(k.toLong())
                            val qtd = d.atendimentos.count { it.data == x.toString() && it.status != Status.FALTOU }
                            DiaBolinha(x, selecionado = x == dia, hoje = x == hoje, qtd = qtd, modifier = Modifier.weight(1f)) {
                                toque(); diaTxt = x.toString()
                            }
                        }
                    }
                    IconButton(onClick = { toque(); diaTxt = dia.plusWeeks(1).toString() }, modifier = Modifier.size(48.dp)) {
                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, "Próxima semana", Modifier.size(34.dp))
                    }
                }
            }
            item(key = "info") {
                Column {
                    Text(dataLonga(dia), style = MaterialTheme.typography.titleLarge)
                    Text(
                        when {
                            folga -> "Dia de folga"
                            !dt.aberto -> "Fechado neste dia da semana"
                            else -> "Expediente: ${hora(dt.inicioMin)} às ${hora(dt.fimMin)}"
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = Cores.TextoSuave,
                    )
                }
            }
            if (doDia.isEmpty()) {
                item(key = "vazio") {
                    Cartao {
                        Text("Nenhuma cliente neste dia.", style = MaterialTheme.typography.bodyLarge)
                    }
                }
            } else {
                val previsto = doDia.filter { it.status != Status.FALTOU }.sumOf { it.valorCentavos }
                item(key = "total") {
                    Text(
                        "${doDia.count { it.status != Status.FALTOU }} cliente(s) · ${moeda(previsto)}",
                        style = MaterialTheme.typography.bodyLarge,
                        color = Cores.RoseEscuro,
                    )
                }
            }
            items(doDia, key = { it.id }) { a ->
                CartaoAtendimento(a, d.cliente(a.clienteId)) { nav.ir(Rota.VerAtendimento(a.id)) }
            }
        }
    }
}

@Composable
private fun DiaBolinha(
    dia: LocalDate,
    selecionado: Boolean,
    hoje: Boolean,
    qtd: Int,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val forma = RoundedCornerShape(16.dp)
    val bg = if (selecionado) Cores.Rose else Cores.Branco
    val fg = if (selecionado) Cores.Branco else Cores.Texto
    Column(
        modifier
            .clip(forma)
            .background(bg)
            .border(if (hoje && !selecionado) 2.dp else 1.dp, if (hoje) Cores.Rose else Cores.Nude, forma)
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(diaSemanaCurto(dia).take(3), style = MaterialTheme.typography.labelSmall, color = fg, textAlign = TextAlign.Center)
        Text("${dia.dayOfMonth}", style = MaterialTheme.typography.titleMedium, color = fg)
        Box(
            Modifier.size(8.dp).clip(CircleShape)
                .background(if (qtd > 0) (if (selecionado) Cores.Branco else Cores.Rose) else androidx.compose.ui.graphics.Color.Transparent)
        )
    }
}
