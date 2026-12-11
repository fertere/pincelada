package br.com.pincelada.ui

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import br.com.pincelada.Acoes
import br.com.pincelada.Nav
import br.com.pincelada.data.*
import java.io.File
import java.time.LocalDate

private fun pastaImagens(ctx: Context) = File(ctx.filesDir, "imagens").apply { mkdirs() }

/** Copia a imagem escolhida para dentro do app, já reduzida (até 1600 px) e em JPEG. */
private fun copiarImagem(ctx: Context, uri: Uri, prefixo: String): String? = runCatching {
    val maximo = 1600
    val bmp: Bitmap = if (Build.VERSION.SDK_INT >= 28) {
        ImageDecoder.decodeBitmap(ImageDecoder.createSource(ctx.contentResolver, uri)) { dec, info, _ ->
            val w = info.size.width
            val h = info.size.height
            val escala = minOf(1f, maximo.toFloat() / maxOf(w, h))
            dec.setTargetSize((w * escala).toInt().coerceAtLeast(1), (h * escala).toInt().coerceAtLeast(1))
            dec.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
        }
    } else {
        val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        ctx.contentResolver.openInputStream(uri)!!.use { BitmapFactory.decodeStream(it, null, opts) }
        var amostra = 1
        while (maxOf(opts.outWidth, opts.outHeight) / amostra > maximo * 2) amostra *= 2
        ctx.contentResolver.openInputStream(uri)!!.use {
            BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = amostra })!!
        }
    }
    val nome = "$prefixo-${System.currentTimeMillis()}.jpg"
    File(pastaImagens(ctx), nome).outputStream().use { bmp.compress(Bitmap.CompressFormat.JPEG, 88, it) }
    nome
}.getOrNull()

/** Apaga imagens antigas que não estão mais em uso. */
private fun limparImagens(ctx: Context, emUso: Set<String>) {
    pastaImagens(ctx).listFiles()?.forEach { if (it.name !in emUso) it.delete() }
}

@Composable
private fun rememberMiniatura(ctx: Context, nome: String) = remember(nome) {
    if (nome.isBlank()) null
    else runCatching {
        val f = File(pastaImagens(ctx), nome)
        BitmapFactory.decodeFile(f.absolutePath, BitmapFactory.Options().apply { inSampleSize = 2 })?.asImageBitmap()
    }.getOrNull()
}

@Composable
fun TelaMensagens(d: AppData, nav: Nav, acoes: Acoes) {
    val ctx = LocalContext.current
    val cfg = d.config
    var vespera by remember { mutableStateOf(TextFieldValue(cfg.msgVespera, TextRange(cfg.msgVespera.length))) }
    var umaHora by remember { mutableStateOf(TextFieldValue(cfg.msgUmaHora, TextRange(cfg.msgUmaHora.length))) }
    var imgVespera by remember { mutableStateOf(cfg.imgVespera) }
    var imgUmaHora by remember { mutableStateOf(cfg.imgUmaHora) }
    var endereco by remember { mutableStateOf(cfg.endereco) }
    var enviarVespera by remember { mutableStateOf(cfg.enviarVespera) }
    var enviarUmaHora by remember { mutableStateOf(cfg.enviarUmaHora) }
    var erro by remember { mutableStateOf<String?>(null) }
    var avisoSemNome by remember { mutableStateOf(false) }

    // Exemplo usado na prévia
    val amanha = LocalDate.now().plusDays(1)
    val exCliente = Cliente(0, "Maria Souza")
    val exAtend = Atendimento(0, 0, amanha.toString(), 14 * 60, 90, "Pé e Mão", 6000)

    val mudou = vespera.text != cfg.msgVespera || umaHora.text != cfg.msgUmaHora ||
        imgVespera != cfg.imgVespera || imgUmaHora != cfg.imgUmaHora ||
        endereco != cfg.endereco || enviarVespera != cfg.enviarVespera || enviarUmaHora != cfg.enviarUmaHora

    fun gravar() {
        val v1 = vespera.text.trim()
        val v2 = umaHora.text.trim()
        val i1 = imgVespera
        val i2 = imgUmaHora
        acoes.alterar("Mensagens salvas ✓") { x ->
            x.copy(
                config = x.config.copy(
                    msgVespera = v1,
                    msgUmaHora = v2,
                    imgVespera = i1,
                    imgUmaHora = i2,
                    endereco = endereco.trim(),
                    enviarVespera = enviarVespera,
                    enviarUmaHora = enviarUmaHora,
                )
            )
        }
        // Mantém também as imagens anteriores, para o "Desfazer" continuar funcionando.
        limparImagens(ctx, setOf(i1, i2, cfg.imgVespera, cfg.imgUmaHora))
        nav.voltar()
    }

    fun salvar() {
        erro = null
        if (enviarVespera && vespera.text.isBlank() && imgVespera.isBlank()) {
            erro = "Na mensagem de 1 dia antes, escreva um texto ou escolha uma imagem."; return
        }
        if (enviarUmaHora && umaHora.text.isBlank() && imgUmaHora.isBlank()) {
            erro = "Na mensagem de 1 hora antes, escreva um texto ou escolha uma imagem."; return
        }
        val faltaNome = (enviarVespera && vespera.text.isNotBlank() && "{nome}" !in vespera.text) ||
            (enviarUmaHora && umaHora.text.isNotBlank() && "{nome}" !in umaHora.text)
        if (faltaNome) { avisoSemNome = true; return }
        gravar()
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
                        "da cliente com a mensagem pronta. É só apertar enviar.",
                    style = MaterialTheme.typography.bodyMedium,
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    "Onde estiver {nome}, o app coloca sozinho o nome da cliente. " +
                        "O mesmo vale para {dia}, {hora}, {procedimento}, {valor} e {endereco}.",
                    style = MaterialTheme.typography.bodyMedium,
                )
                Text(
                    "A mensagem pode ser só texto, só imagem, ou imagem com texto.",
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

            EditorMensagem(
                titulo = "1 dia antes",
                prefixoImagem = "vespera",
                ligado = enviarVespera,
                aoLigar = { enviarVespera = it },
                valor = vespera,
                aoMudar = { vespera = it },
                imagem = imgVespera,
                aoMudarImagem = { imgVespera = it },
                padrao = MSG_VESPERA_PADRAO,
                previa = montarMensagem(vespera.text, exCliente, exAtend, endereco),
            )

            EditorMensagem(
                titulo = "1 hora antes",
                prefixoImagem = "umahora",
                ligado = enviarUmaHora,
                aoLigar = { enviarUmaHora = it },
                valor = umaHora,
                aoMudar = { umaHora = it },
                imagem = imgUmaHora,
                aoMudarImagem = { imgUmaHora = it },
                padrao = MSG_UMA_HORA_PADRAO,
                previa = montarMensagem(umaHora.text, exCliente, exAtend.copy(data = LocalDate.now().toString()), endereco),
            )

            erro?.let {
                Text(it, style = MaterialTheme.typography.bodyLarge, color = Cores.Vermelho, fontWeight = FontWeight.SemiBold)
            }
            BotaoGrande("Salvar mensagens", { salvar() }, Modifier.fillMaxWidth(), enabled = mudou)
            Text(
                "As imagens ficam guardadas só neste celular (a cópia de segurança leva apenas os textos).",
                style = MaterialTheme.typography.bodySmall,
                color = Cores.TextoSuave,
            )
            Spacer(Modifier.height(40.dp))
        }
    }

    if (avisoSemNome) {
        DialogoConfirmar(
            titulo = "Falta o nome da cliente",
            texto = "Uma das mensagens não tem {nome}, então a cliente não vai ser chamada pelo nome. " +
                "Use o botão “+ Nome da cliente” para colocar. Quer salvar assim mesmo?",
            confirmar = "Salvar assim mesmo",
            aoConfirmar = { gravar() },
            aoFechar = { avisoSemNome = false },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun EditorMensagem(
    titulo: String,
    prefixoImagem: String,
    ligado: Boolean,
    aoLigar: (Boolean) -> Unit,
    valor: TextFieldValue,
    aoMudar: (TextFieldValue) -> Unit,
    imagem: String,
    aoMudarImagem: (String) -> Unit,
    padrao: String,
    previa: String,
) {
    val ctx = LocalContext.current
    val escolher = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            val nome = copiarImagem(ctx, uri, prefixoImagem)
            if (nome != null) aoMudarImagem(nome)
            else Toast.makeText(ctx, "Não consegui abrir essa imagem.", Toast.LENGTH_LONG).show()
        }
    }
    val miniatura = rememberMiniatura(ctx, imagem)

    Cartao {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(titulo, style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
            Text(if (ligado) "Ligado" else "Desligado", style = MaterialTheme.typography.bodyMedium, color = Cores.TextoSuave)
            Spacer(Modifier.width(8.dp))
            Switch(checked = ligado, onCheckedChange = aoLigar, colors = SwitchDefaults.colors(checkedTrackColor = Cores.Rose))
        }
        if (ligado) {
            // ----- Imagem -----
            Spacer(Modifier.height(12.dp))
            Text("Imagem (opcional)", style = MaterialTheme.typography.titleSmall)
            Spacer(Modifier.height(6.dp))
            if (imagem.isBlank()) {
                BotaoContorno("🖼️  Adicionar imagem", {
                    escolher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                }, Modifier.fillMaxWidth())
            } else {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    BotaoContorno("Trocar imagem", {
                        escolher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    }, Modifier.weight(1f))
                    BotaoContorno("Tirar imagem", { aoMudarImagem("") }, Modifier.weight(1f), cor = Cores.Vermelho)
                }
            }

            // ----- Texto -----
            Spacer(Modifier.height(14.dp))
            Text(
                if (imagem.isBlank()) "Texto" else "Texto (opcional, vai como legenda da imagem)",
                style = MaterialTheme.typography.titleSmall,
            )
            Spacer(Modifier.height(6.dp))
            OutlinedTextField(
                value = valor,
                onValueChange = aoMudar,
                placeholder = {
                    Text(
                        if (imagem.isBlank()) "Escreva a mensagem" else "Deixe vazio para mandar só a imagem",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                },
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
                "Toque no texto onde quer o nome, depois toque no botão abaixo:",
                style = MaterialTheme.typography.bodySmall,
                color = Cores.TextoSuave,
            )
            Spacer(Modifier.height(6.dp))
            Escolha(
                "+ Nome da cliente", "{nome}" in valor.text,
                { aoMudar(inserir(valor, "{nome}")) }, Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(8.dp))
            Text("Outras informações:", style = MaterialTheme.typography.bodySmall, color = Cores.TextoSuave)
            Spacer(Modifier.height(6.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                etiquetasMensagem.filter { it.first != "{nome}" }.forEach { (etiqueta, nome) ->
                    Escolha("+ $nome", false, { aoMudar(inserir(valor, etiqueta)) })
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                if (valor.text != padrao) {
                    TextButton(onClick = { aoMudar(TextFieldValue(padrao, TextRange(padrao.length))) }, modifier = Modifier.heightIn(min = 52.dp)) {
                        Text("Usar texto padrão", style = MaterialTheme.typography.labelLarge, color = Cores.RoseEscuro)
                    }
                }
                if (valor.text.isNotEmpty() && imagem.isNotBlank()) {
                    TextButton(onClick = { aoMudar(TextFieldValue("")) }, modifier = Modifier.heightIn(min = 52.dp)) {
                        Text("Só a imagem", style = MaterialTheme.typography.labelLarge, color = Cores.RoseEscuro)
                    }
                }
            }

            // ----- Prévia -----
            Spacer(Modifier.height(10.dp))
            Text("Como a cliente vai receber (exemplo com “Maria”):", style = MaterialTheme.typography.titleSmall, color = Cores.Verde)
            Spacer(Modifier.height(6.dp))
            Cartao(cor = Cores.VerdeClaro, borda = Cores.VerdeClaro) {
                if (miniatura != null) {
                    Image(
                        bitmap = miniatura,
                        contentDescription = "Imagem da mensagem",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxWidth().heightIn(max = 260.dp).clip(RoundedCornerShape(12.dp)),
                    )
                    if (previa.isNotBlank()) Spacer(Modifier.height(8.dp))
                }
                if (previa.isNotBlank()) {
                    Text(previa, style = MaterialTheme.typography.bodyLarge)
                } else if (miniatura == null) {
                    Text(
                        "Mensagem vazia: escreva um texto ou escolha uma imagem.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Cores.Vermelho,
                    )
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
