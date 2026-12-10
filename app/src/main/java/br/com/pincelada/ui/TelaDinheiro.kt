package br.com.pincelada.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import br.com.pincelada.Nav
import br.com.pincelada.Rota
import br.com.pincelada.data.*
import java.time.LocalDate
import java.time.YearMonth

@Composable
fun TelaDinheiro(d: AppData, nav: Nav) {
    val hoje = LocalDate.now()
    var porMes by rememberSaveable { mutableStateOf(false) }
    var refTxt by rememberSaveable { mutableStateOf(hoje.toString()) }
    val ref = LocalDate.parse(refTxt)
    val p = if (porMes) mesDe(ref) else semanaDe(ref)
    val r = resumo(d, p, hoje)
    val toque = rememberToque()
    val ehAtual = p.contem(hoje)

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Text("Meu dinheiro", style = MaterialTheme.typography.headlineMedium)

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Escolha("Semana", !porMes, { porMes = false; refTxt = hoje.toString() }, Modifier.weight(1f))
            Escolha("Mês", porMes, { porMes = true; refTxt = hoje.toString() }, Modifier.weight(1f))
        }

        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = {
                toque(); refTxt = (if (porMes) ref.minusMonths(1) else ref.minusWeeks(1)).toString()
            }, modifier = Modifier.size(56.dp)) {
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, "Anterior", Modifier.size(34.dp))
            }
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    if (porMes) mesAno(p.inicio) else "${dataCurta(p.inicio)} a ${dataCurta(p.fim)}",
                    style = MaterialTheme.typography.titleLarge,
                    textAlign = TextAlign.Center,
                )
                if (ehAtual) {
                    Text(
                        if (porMes) "este mês" else "esta semana",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Cores.TextoSuave,
                    )
                }
            }
            IconButton(onClick = {
                toque(); refTxt = (if (porMes) ref.plusMonths(1) else ref.plusWeeks(1)).toString()
            }, modifier = Modifier.size(56.dp)) {
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, "Próximo", Modifier.size(34.dp))
            }
        }

        Cartao(cor = Cores.VerdeClaro, borda = Cores.VerdeClaro) {
            Text("✅ Já fiz", style = MaterialTheme.typography.titleMedium, color = Cores.Verde)
            Text(moeda(r.atendido), style = MaterialTheme.typography.displaySmall, color = Cores.Verde)
            Text(
                "${r.qtdAtendidas} atendimento(s)",
                style = MaterialTheme.typography.bodyMedium,
                color = Cores.TextoSuave,
            )
            Spacer(Modifier.height(8.dp))
            Text("Recebido: ${moeda(r.recebido)}", style = MaterialTheme.typography.bodyLarge)
            if (r.fiado > 0) Text("Ficou fiado: ${moeda(r.fiado)}", style = MaterialTheme.typography.bodyLarge, color = Cores.Amarelo)
        }

        Cartao(cor = Cores.RoseClaro, borda = Cores.RoseClaro) {
            Text("🗓️ Ainda vem", style = MaterialTheme.typography.titleMedium, color = Cores.RoseEscuro)
            Text(moeda(r.aindaVem), style = MaterialTheme.typography.displaySmall, color = Cores.RoseEscuro)
            Text(
                "${r.qtdMarcadas} horário(s) marcado(s)",
                style = MaterialTheme.typography.bodyMedium,
                color = Cores.TextoSuave,
            )
        }

        Cartao {
            Text("Previsão para ${if (porMes) "o mês" else "a semana"}", style = MaterialTheme.typography.titleMedium)
            Text(moeda(r.atendido + r.aindaVem), style = MaterialTheme.typography.headlineMedium)
            Text("O que já fez + o que está marcado", style = MaterialTheme.typography.bodySmall, color = Cores.TextoSuave)
        }

        if (r.faltas > 0) {
            Cartao(cor = Cores.VermelhoClaro, borda = Cores.VermelhoClaro) {
                Text("❌ ${r.faltas} falta(s)", style = MaterialTheme.typography.titleMedium, color = Cores.Vermelho)
                Text("Deixou de entrar ${moeda(r.valorFaltas)}", style = MaterialTheme.typography.bodyLarge)
            }
        }

        val dev = devedoras(d)
        Secao("Fiado a receber")
        if (dev.isEmpty()) {
            Text("Ninguém está devendo. 👏", style = MaterialTheme.typography.bodyLarge, color = Cores.TextoSuave)
        } else {
            Text("Total: ${moeda(dev.sumOf { it.second })}", style = MaterialTheme.typography.titleMedium, color = Cores.Amarelo)
            dev.forEach { (c, v) ->
                Cartao(onClick = { nav.ir(Rota.VerCliente(c.id)) }) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(c.nome, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                        Text(moeda(v), style = MaterialTheme.typography.titleMedium, color = Cores.Amarelo)
                    }
                }
            }
        }

        Secao("Últimos 12 meses")
        GraficoMeses(ultimos12Meses(d, hoje))
        Spacer(Modifier.height(40.dp))
    }
}

@Composable
private fun GraficoMeses(meses: List<Pair<YearMonth, Long>>) {
    val maximo = (meses.maxOfOrNull { it.second } ?: 0L).coerceAtLeast(1L)
    val atual = meses.last()
    val anterior = meses[meses.size - 2]
    Cartao {
        Text("Este mês: ${moeda(atual.second)}", style = MaterialTheme.typography.titleMedium)
        val dif = atual.second - anterior.second
        Text(
            when {
                anterior.second == 0L && atual.second == 0L -> "Ainda sem atendimentos para comparar."
                dif > 0 -> "▲ ${moeda(dif)} a mais que ${mesCurto(anterior.first)}"
                dif < 0 -> "▼ ${moeda(-dif)} a menos que ${mesCurto(anterior.first)} (o mês ainda pode estar em andamento)"
                else -> "Igual a ${mesCurto(anterior.first)}"
            },
            style = MaterialTheme.typography.bodyMedium,
            color = Cores.TextoSuave,
        )
        Spacer(Modifier.height(14.dp))
        Row(
            Modifier.fillMaxWidth().height(170.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.Bottom,
        ) {
            meses.forEachIndexed { i, (ym, v) ->
                val ultimo = i == meses.lastIndex
                Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                    val altura = (130f * v / maximo).coerceAtLeast(if (v > 0) 6f else 2f)
                    Box(
                        Modifier.fillMaxWidth(0.8f).height(altura.dp)
                            .clip(RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp))
                            .background(if (ultimo) Cores.Rose else Cores.Nude)
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        mesCurto(ym).take(3),
                        style = MaterialTheme.typography.labelSmall,
                        color = if (ultimo) Cores.RoseEscuro else Cores.TextoSuave,
                        fontWeight = if (ultimo) FontWeight.Bold else FontWeight.Normal,
                        maxLines = 1,
                    )
                }
            }
        }
        Spacer(Modifier.height(10.dp))
        val melhor = meses.maxByOrNull { it.second }
        if (melhor != null && melhor.second > 0) {
            Text(
                "Melhor mês: ${mesCurto(melhor.first)} (${moeda(melhor.second)})",
                style = MaterialTheme.typography.bodyMedium,
                color = Cores.TextoSuave,
            )
        }
    }
}
