package br.com.pincelada.ui

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import br.com.pincelada.Acoes
import br.com.pincelada.Nav
import br.com.pincelada.data.*
import java.time.LocalDate

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TelaMensagens(d: AppData, nav: Nav, acoes: Acoes) {
    val ctx = LocalContext.current
    val cfg = d.config
    var vespera by remember { mutableStateOf(TextFieldValue(cfg.msgVespera, TextRange(cfg.msgVespera.length))) }
    var umaHora by remember { mutableStateOf(TextFieldValue(cfg.msgUmaHora, TextRange(cfg.msgUmaHora.length))) }
    var endereco by remember { mutableStateOf(cfg.endereco) }
    var enviarVespera by remember { mutableStateOf(cfg.enviarVespera) }
    var enviarUmaHora by remember { mutableStateOf(cfg.enviarUmaHora) }

    // Exemplo usado na prévia
    val amanha = LocalDate.now().plusDays(1)
    val exCliente = Cliente(0, "Maria Souza")
    val exAtend = Atendimento(0, 0, amanha.toString(), 14 * 60, 90, "Pé e Mão", 6000)

    val mudou = vespera.text != cfg.msgVespera || umaHora.text != cfg.msgUmaHora ||
        endereco != cfg.endereco || enviarVespera != cfg.enviarVespera || enviarUmaHora != cfg.enviarUmaHora

    fun salvar() {
        acoes.alterar("Mensagens salvas ✓") { x ->
            x.copy(
                config = x.config.copy(
                    msgVespera = vespera.text.trim().ifBlank { MSG_VESPERA_PADRAO },
                    msgUmaHora = umaHora.text.trim().ifBlank { MSG_UMA_HORA_PADRAO },
                    endereco = endereco.trim(),
                    enviarVespera = enviarVespera,
                    enviarUmaHora = enviarUmaHora,
                )
            )
        }
        nav.voltar()
    }

    Column(Modifier.fillMaxSize()) {
        Topo("Mensagens no WhatsApp", voltar = nav.voltar)
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).imePadding().padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Cartao(cor = Cores.RoseClaro, borda = Cores.RoseClaro) {
                Text("Como funciona", style = MaterialTheme.typography.titleMedium, color = Cores.RoseEscuro)
                Text(
                    "Na hora certa chega um aviso “Enviar lembrete”. Toque nele: o WhatsApp abre na conversa " +
                        "da cliente com a mensagem já escrita. É só apertar enviar.",
                    style = MaterialTheme.typography.bodyMedium,
                )
                Text(
                    "Só funciona para clientes com telefone cadastrado.",
                    style = MaterialTheme.typography.bodySmall,
                    color = Cores.TextoSuave,
                )
            }

            // ---------- Endereço ----------
            Secao("Endereço (link do mapa)")
            CampoTexto(endereco, { endereco = it }, "Cole aqui o link do Google Maps",
                teclado = KeyboardOptions(keyboardType = KeyboardType.Uri))
            Text(
                "Como pegar o link: abra o Google Maps, toque no seu endereço → Compartilhar → Copiar link. Depois cole aqui.",
                style = MaterialTheme.typography.bodySmall,
                color = Cores.TextoSuave,
            )
            if (endereco.isNotBlank()) {
                BotaoContorno("Testar o link", {
                    val link = endereco.trim().let { if (it.startsWith("http")) it else "https://maps.google.com/?q=${Uri.encode(it)}" }
                    runCatching { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(link))) }
                        .onFailure { Toast.makeText(ctx, "Não consegui abrir esse link.", Toast.LENGTH_LONG).show() }
                }, Modifier.fillMaxWidth())
            }

            // ---------- Véspera ----------
            EditorMensagem(
                titulo = "1 dia antes",
                ligado = enviarVespera,
                aoLigar = { enviarVespera = it },
                valor = vespera,
                aoMudar = { vespera = it },
                padrao = MSG_VESPERA_PADRAO,
                previa = montarMensagem(vespera.text, exCliente, exAtend, endereco),
            )

            // ---------- 1 hora ----------
            EditorMensagem(
                titulo = "1 hora antes",
                ligado = enviarUmaHora,
                aoLigar = { enviarUmaHora = it },
                valor = umaHora,
                aoMudar = { umaHora = it },
                padrao = MSG_UMA_HORA_PADRAO,
                previa = montarMensagem(
                    umaHora.text, exCliente, exAtend.copy(data = LocalDate.now().toString()), endereco
                ),
            )

            BotaoGrande("Salvar mensagens", { salvar() }, Modifier.fillMaxWidth(), enabled = mudou)
            Spacer(Modifier.height(40.dp))
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun EditorMensagem(
    titulo: String,
    ligado: Boolean,
    aoLigar: (Boolean) -> Unit,
    valor: TextFieldValue,
    aoMudar: (TextFieldValue) -> Unit,
    padrao: String,
    previa: String,
) {
    Cartao {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(titulo, style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
            Text(if (ligado) "Ligado" else "Desligado", style = MaterialTheme.typography.bodyMedium, color = Cores.TextoSuave)
            Spacer(Modifier.width(8.dp))
            Switch(checked = ligado, onCheckedChange = aoLigar, colors = SwitchDefaults.colors(checkedTrackColor = Cores.Rose))
        }
        if (ligado) {
            Spacer(Modifier.height(10.dp))
            OutlinedTextField(
                value = valor,
                onValueChange = aoMudar,
                label = { Text("Mensagem", style = MaterialTheme.typography.bodyMedium) },
                textStyle = MaterialTheme.typography.bodyLarge,
                minLines = 4,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = Cores.Branco,
                    unfocusedContainerColor = Cores.Branco,
                    focusedBorderColor = Cores.Rose,
                    unfocusedBorderColor = Cores.Nude,
                ),
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(10.dp))
            Text(
                "Toque para colocar na mensagem (entra onde está o cursor):",
                style = MaterialTheme.typography.bodySmall,
                color = Cores.TextoSuave,
            )
            Spacer(Modifier.height(6.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                etiquetasMensagem.forEach { (etiqueta, nome) ->
                    Escolha("+ $nome", false, { aoMudar(inserir(valor, etiqueta)) })
                }
            }
            Spacer(Modifier.height(14.dp))
            Text("Como a cliente vai receber:", style = MaterialTheme.typography.titleSmall, color = Cores.Verde)
            Spacer(Modifier.height(6.dp))
            Cartao(cor = Cores.VerdeClaro, borda = Cores.VerdeClaro) {
                Text(previa, style = MaterialTheme.typography.bodyLarge)
            }
            if (valor.text != padrao) {
                TextButton(onClick = { aoMudar(TextFieldValue(padrao, TextRange(padrao.length))) }, modifier = Modifier.heightIn(min = 52.dp)) {
                    Text("Voltar para a mensagem padrão", style = MaterialTheme.typography.labelLarge, color = Cores.RoseEscuro)
                }
            }
        }
    }
}

/** Coloca a etiqueta onde está o cursor (ou no fim do texto). */
private fun inserir(v: TextFieldValue, etiqueta: String): TextFieldValue {
    val ini = v.selection.min.coerceIn(0, v.text.length)
    val fim = v.selection.max.coerceIn(0, v.text.length)
    val antes = v.text.substring(0, ini)
    val espaco = if (antes.isNotEmpty() && !antes.last().isWhitespace()) " " else ""
    val novo = antes + espaco + etiqueta + v.text.substring(fim)
    val cursor = ini + espaco.length + etiqueta.length
    return TextFieldValue(novo, TextRange(cursor))
}
