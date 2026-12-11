package br.com.pincelada.ui

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.view.HapticFeedbackConstants
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import br.com.pincelada.data.*
import br.com.pincelada.notif.Avisos

/** Pequena vibração ao tocar, para ela sentir que o botão respondeu. */
@Composable
fun rememberToque(): () -> Unit {
    val v = LocalView.current
    return remember(v) { { v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY); Unit } }
}

@Composable
fun BotaoGrande(
    texto: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    cor: Color = Cores.Rose,
    corTexto: Color = Cores.Branco,
    icone: ImageVector? = null,
    enabled: Boolean = true,
) {
    val toque = rememberToque()
    Button(
        onClick = { toque(); onClick() },
        enabled = enabled,
        modifier = modifier.heightIn(min = 60.dp),
        shape = RoundedCornerShape(18.dp),
        colors = ButtonDefaults.buttonColors(containerColor = cor, contentColor = corTexto),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
    ) {
        if (icone != null) {
            Icon(icone, contentDescription = null, modifier = Modifier.size(26.dp))
            Spacer(Modifier.width(10.dp))
        }
        Text(texto, style = MaterialTheme.typography.labelLarge, textAlign = TextAlign.Center)
    }
}

@Composable
fun BotaoContorno(
    texto: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    cor: Color = Cores.RoseEscuro,
    icone: ImageVector? = null,
) {
    val toque = rememberToque()
    OutlinedButton(
        onClick = { toque(); onClick() },
        modifier = modifier.heightIn(min = 58.dp),
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(2.dp, cor),
        colors = ButtonDefaults.outlinedButtonColors(contentColor = cor, containerColor = Cores.Branco),
        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 10.dp),
    ) {
        if (icone != null) {
            Icon(icone, contentDescription = null, modifier = Modifier.size(24.dp))
            Spacer(Modifier.width(10.dp))
        }
        Text(texto, style = MaterialTheme.typography.labelLarge, textAlign = TextAlign.Center)
    }
}

@Composable
fun Cartao(
    modifier: Modifier = Modifier,
    cor: Color = Cores.Branco,
    borda: Color = Cores.Nude,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val toque = rememberToque()
    val forma = RoundedCornerShape(22.dp)
    var m = modifier.fillMaxWidth().clip(forma).background(cor)
    if (onClick != null) m = m.clickable { toque(); onClick() }
    Column(m.border(1.dp, borda, forma).padding(18.dp), content = content)
}

@Composable
fun Topo(titulo: String, voltar: (() -> Unit)? = null, acoes: @Composable RowScope.() -> Unit = {}) {
    val toque = rememberToque()
    Row(
        Modifier.fillMaxWidth().padding(start = 4.dp, end = 8.dp, top = 8.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (voltar != null) {
            IconButton(onClick = { toque(); voltar() }, modifier = Modifier.size(60.dp)) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Voltar", modifier = Modifier.size(30.dp))
            }
        } else Spacer(Modifier.width(12.dp))
        Text(
            titulo,
            style = MaterialTheme.typography.headlineSmall,
            modifier = Modifier.weight(1f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        acoes()
    }
}

@Composable
fun Secao(texto: String, modifier: Modifier = Modifier) {
    Text(
        texto,
        style = MaterialTheme.typography.titleMedium,
        color = Cores.RoseEscuro,
        modifier = modifier.padding(top = 8.dp, bottom = 2.dp),
    )
}

@Composable
fun MiniCartao(titulo: String, valor: String, modifier: Modifier = Modifier, cor: Color = Cores.Branco) {
    Cartao(modifier = modifier, cor = cor) {
        Text(titulo, style = MaterialTheme.typography.bodyMedium, color = Cores.TextoSuave)
        Spacer(Modifier.height(4.dp))
        Text(valor, style = MaterialTheme.typography.headlineSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

fun coresStatus(s: Status): Pair<Color, Color> = when (s) {
    Status.MARCADA -> Cores.Cinza to Cores.CinzaClaro
    Status.ATENDIDA -> Cores.Verde to Cores.VerdeClaro
    Status.FALTOU -> Cores.Vermelho to Cores.VermelhoClaro
}

fun textoStatus(s: Status) = when (s) {
    Status.MARCADA -> "🕐 Marcada"
    Status.ATENDIDA -> "✅ Atendida"
    Status.FALTOU -> "❌ Faltou"
}

@Composable
fun SeloStatus(s: Status) {
    val (fg, bg) = coresStatus(s)
    Text(
        textoStatus(s),
        style = MaterialTheme.typography.labelMedium,
        color = fg,
        modifier = Modifier.clip(RoundedCornerShape(50)).background(bg).padding(horizontal = 12.dp, vertical = 6.dp),
    )
}

@Composable
fun Selo(texto: String, fg: Color, bg: Color) {
    Text(
        texto,
        style = MaterialTheme.typography.labelMedium,
        color = fg,
        modifier = Modifier.clip(RoundedCornerShape(50)).background(bg).padding(horizontal = 12.dp, vertical = 6.dp),
    )
}

@Composable
fun CartaoAtendimento(a: Atendimento, c: Cliente?, mostrarData: Boolean = false, onClick: () -> Unit) {
    val corFundo = if (a.status == Status.FALTOU) Cores.CinzaClaro else Cores.Branco
    Cartao(cor = corFundo, onClick = onClick) {
        Row(verticalAlignment = Alignment.Top) {
            Column(Modifier.width(88.dp)) {
                Text(hora(a.inicioMin), style = MaterialTheme.typography.headlineSmall, color = Cores.Rose)
                Text(duracaoTexto(a.duracaoMin), style = MaterialTheme.typography.bodySmall, color = Cores.TextoSuave)
                if (mostrarData) {
                    Text(dataCurta(a.dia()), style = MaterialTheme.typography.bodySmall, color = Cores.TextoSuave)
                }
            }
            Column(Modifier.weight(1f)) {
                Text(
                    c?.nome ?: "Cliente",
                    style = MaterialTheme.typography.titleLarge,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(a.procedimento, style = MaterialTheme.typography.bodyLarge)
                Text(moeda(a.valorCentavos), style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SeloStatus(a.status)
                    if (a.status == Status.ATENDIDA && a.pagamento == Pagamento.FIADO) {
                        Selo("🕓 Fiado", Cores.Amarelo, Cores.AmareloClaro)
                    }
                }
            }
        }
    }
}

/** Botão grande de escolha (procedimento, horário...). */
@Composable
fun Escolha(
    texto: String,
    selecionado: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    habilitado: Boolean = true,
    subtitulo: String? = null,
) {
    val toque = rememberToque()
    val forma = RoundedCornerShape(16.dp)
    val bg = when {
        selecionado -> Cores.Rose
        !habilitado -> Cores.CinzaClaro
        else -> Cores.Branco
    }
    val fg = when {
        selecionado -> Cores.Branco
        !habilitado -> Cores.Cinza.copy(alpha = 0.6f)
        else -> Cores.Texto
    }
    var m = modifier.heightIn(min = 56.dp).clip(forma).background(bg)
        .border(2.dp, if (selecionado) Cores.Rose else Cores.Nude, forma)
    if (habilitado) m = m.clickable { toque(); onClick() }
    Column(
        m.padding(horizontal = 18.dp, vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(texto, style = MaterialTheme.typography.labelLarge, color = fg)
        if (subtitulo != null) Text(subtitulo, style = MaterialTheme.typography.labelSmall, color = fg)
    }
}

@Composable
fun CampoTexto(
    valor: String,
    aoMudar: (String) -> Unit,
    rotulo: String,
    modifier: Modifier = Modifier,
    teclado: androidx.compose.foundation.text.KeyboardOptions = androidx.compose.foundation.text.KeyboardOptions.Default,
    umaLinha: Boolean = true,
) {
    OutlinedTextField(
        value = valor,
        onValueChange = aoMudar,
        label = { Text(rotulo, style = MaterialTheme.typography.bodyMedium) },
        textStyle = MaterialTheme.typography.bodyLarge,
        singleLine = umaLinha,
        minLines = if (umaLinha) 1 else 2,
        keyboardOptions = teclado,
        shape = RoundedCornerShape(14.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedContainerColor = Cores.Branco,
            unfocusedContainerColor = Cores.Branco,
            focusedBorderColor = Cores.Rose,
            unfocusedBorderColor = Cores.Nude,
        ),
        modifier = modifier.fillMaxWidth(),
    )
}

@Composable
fun DialogoConfirmar(
    titulo: String,
    texto: String,
    confirmar: String,
    aoConfirmar: () -> Unit,
    aoFechar: () -> Unit,
    perigoso: Boolean = false,
) {
    AlertDialog(
        onDismissRequest = aoFechar,
        title = { Text(titulo, style = MaterialTheme.typography.titleLarge) },
        text = { Text(texto, style = MaterialTheme.typography.bodyLarge) },
        confirmButton = {
            BotaoGrande(confirmar, { aoFechar(); aoConfirmar() }, cor = if (perigoso) Cores.Vermelho else Cores.Rose)
        },
        dismissButton = {
            TextButton(onClick = aoFechar, modifier = Modifier.heightIn(min = 56.dp)) {
                Text("Cancelar", style = MaterialTheme.typography.labelLarge, color = Cores.TextoSuave)
            }
        },
        containerColor = Cores.Fundo,
    )
}

fun abrirWhatsApp(ctx: Context, telefone: String, mensagem: String) {
    val i = Avisos.intentWhatsApp(ctx, telefone, mensagem)
    if (i == null) {
        Toast.makeText(ctx, "Telefone inválido. Use DDD + número.", Toast.LENGTH_LONG).show()
        return
    }
    runCatching { ctx.startActivity(i) }.onFailure {
        Toast.makeText(ctx, "Não consegui abrir o WhatsApp.", Toast.LENGTH_LONG).show()
    }
}

fun abrirMensagemCliente(ctx: Context, d: AppData, c: Cliente, a: Atendimento) {
    val i = Avisos.intentMensagemCliente(ctx, d, c, a, vespera = true)
    if (i == null) {
        Toast.makeText(ctx, "Confira o telefone da cliente (DDD + número).", Toast.LENGTH_LONG).show()
        return
    }
    runCatching { ctx.startActivity(i) }.onFailure {
        Toast.makeText(ctx, "Não consegui abrir o WhatsApp.", Toast.LENGTH_LONG).show()
    }
}

fun ligar(ctx: Context, telefone: String) {
    runCatching {
        ctx.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:${telefone.filter { it.isDigit() }}")))
    }
}
