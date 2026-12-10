package br.com.pincelada.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import br.com.pincelada.Acoes
import br.com.pincelada.Nav
import br.com.pincelada.Rota
import br.com.pincelada.data.*
import java.time.LocalDate
import java.time.temporal.ChronoUnit

// ==================== LISTA DE CLIENTES ====================

@Composable
fun TelaClientes(d: AppData, nav: Nav) {
    var busca by rememberSaveable { mutableStateOf("") }
    val hoje = LocalDate.now()
    val lista = d.clientes
        .filter { busca.isBlank() || normalizar(it.nome).contains(normalizar(busca)) }
        .sortedBy { normalizar(it.nome) }
    val sumidas = if (busca.isBlank()) sumidas(d, hoje) else emptyList()
    val toque = rememberToque()

    Scaffold(
        containerColor = Cores.Fundo,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { toque(); nav.ir(Rota.EditarCliente(null)) },
                containerColor = Cores.Rose,
                contentColor = Cores.Branco,
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier.heightIn(min = 64.dp),
                icon = { Icon(Icons.Filled.Add, null, Modifier.size(30.dp)) },
                text = { Text("Nova cliente", style = MaterialTheme.typography.titleMedium) },
            )
        },
    ) { p ->
        LazyColumn(
            Modifier.padding(p).fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 120.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item(key = "titulo") { Text("Clientes", style = MaterialTheme.typography.headlineMedium) }
            item(key = "busca") {
                OutlinedTextField(
                    value = busca,
                    onValueChange = { busca = it },
                    placeholder = { Text("Procurar pelo nome", style = MaterialTheme.typography.bodyLarge) },
                    leadingIcon = { Icon(Icons.Filled.Search, null, Modifier.size(28.dp)) },
                    textStyle = MaterialTheme.typography.bodyLarge,
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = Cores.Branco,
                        unfocusedContainerColor = Cores.Branco,
                        focusedBorderColor = Cores.Rose,
                        unfocusedBorderColor = Cores.Nude,
                    ),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            if (sumidas.isNotEmpty()) {
                item(key = "sumidas-titulo") {
                    Column {
                        Secao("💌 Faz tempo que não vem")
                        Text(
                            "Que tal mandar uma mensagem para chamar de volta?",
                            style = MaterialTheme.typography.bodyMedium,
                            color = Cores.TextoSuave,
                        )
                    }
                }
                items(sumidas.take(5), key = { "s${it.first.id}" }) { (c, dias) ->
                    Cartao(cor = Cores.RoseClaro, borda = Cores.RoseClaro, onClick = { nav.ir(Rota.VerCliente(c.id)) }) {
                        Text(c.nome, style = MaterialTheme.typography.titleLarge)
                        Text("Última vez há $dias dias", style = MaterialTheme.typography.bodyMedium, color = Cores.TextoSuave)
                    }
                }
                item(key = "todas") { Secao("Todas as clientes") }
            }
            if (lista.isEmpty()) {
                item(key = "vazio") {
                    Cartao {
                        Text(
                            if (d.clientes.isEmpty()) "Nenhuma cliente ainda. Elas aparecem aqui quando você marca um horário."
                            else "Nenhuma cliente com esse nome.",
                            style = MaterialTheme.typography.bodyLarge,
                        )
                    }
                }
            }
            items(lista, key = { it.id }) { c ->
                val pf = perfil(d, c, hoje)
                Cartao(onClick = { nav.ir(Rota.VerCliente(c.id)) }) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(c.nome, style = MaterialTheme.typography.titleLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(
                                pf.ultima?.let { "Última vez: ${quando(it, hoje)}" } ?: "Ainda sem atendimento",
                                style = MaterialTheme.typography.bodyMedium,
                                color = Cores.TextoSuave,
                            )
                        }
                        if (pf.divida > 0) Selo("Deve ${moeda(pf.divida)}", Cores.Amarelo, Cores.AmareloClaro)
                    }
                }
            }
        }
    }
}

// ==================== FICHA DA CLIENTE ====================

@Composable
fun TelaCliente(d: AppData, id: Long, nav: Nav, acoes: Acoes) {
    val c = d.cliente(id)
    if (c == null) {
        LaunchedEffect(Unit) { nav.voltar() }
        return
    }
    val ctx = LocalContext.current
    val hoje = LocalDate.now()
    val pf = perfil(d, c, hoje)
    val historico = d.atendimentos.filter { it.clienteId == c.id }
        .sortedWith(compareByDescending<Atendimento> { it.data }.thenByDescending { it.inicioMin })
    var receber by remember { mutableStateOf(false) }
    var apagar by remember { mutableStateOf(false) }

    Column(Modifier.fillMaxSize()) {
        Topo("Ficha da cliente", voltar = nav.voltar) {
            IconButton(onClick = { nav.ir(Rota.EditarCliente(c.id)) }, modifier = Modifier.size(60.dp)) {
                Icon(Icons.Filled.Edit, "Editar", Modifier.size(28.dp), tint = Cores.RoseEscuro)
            }
        }
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Cartao(cor = Cores.RoseClaro, borda = Cores.RoseClaro) {
                Text(c.nome, style = MaterialTheme.typography.headlineMedium)
                if (c.telefone.isNotBlank()) Text(c.telefone, style = MaterialTheme.typography.bodyLarge)
                if (c.aniversarioDia != null && c.aniversarioMes != null) {
                    Text(
                        "🎂 Aniversário: ${"%02d".format(c.aniversarioDia)}/${"%02d".format(c.aniversarioMes)}",
                        style = MaterialTheme.typography.bodyLarge,
                    )
                }
                pf.proximoMarcado?.let {
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "Próximo horário: ${quando(it.dia(), hoje)} às ${hora(it.inicioMin)}",
                        style = MaterialTheme.typography.titleSmall,
                        color = Cores.RoseEscuro,
                    )
                }
            }

            if (c.telefone.isNotBlank()) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    BotaoGrande("💬 WhatsApp", {
                        val msg = if (sumidas(d, hoje).any { it.first.id == c.id }) mensagemSaudade(c) else "Oi, ${primeiroNome(c.nome)}! "
                        abrirWhatsApp(ctx, c.telefone, msg)
                    }, Modifier.weight(1f), cor = Cores.Verde)
                    BotaoContorno("Ligar", { ligar(ctx, c.telefone) }, Modifier.weight(1f), icone = Icons.Filled.Phone)
                }
            }
            BotaoGrande("Marcar horário para ela", { nav.ir(Rota.EditarAtendimento(null, null, c.id)) }, Modifier.fillMaxWidth())

            if (pf.divida > 0) {
                Cartao(cor = Cores.AmareloClaro, borda = Cores.AmareloClaro) {
                    Text("🕓 Deve ${moeda(pf.divida)}", style = MaterialTheme.typography.titleLarge, color = Cores.Amarelo)
                    Spacer(Modifier.height(10.dp))
                    BotaoGrande("Recebi o pagamento", { receber = true }, Modifier.fillMaxWidth(), cor = Cores.Verde)
                }
            }

            Secao("Resumo")
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                MiniCartao("Visitas", "${pf.visitas}", Modifier.weight(1f))
                MiniCartao("Já gastou", moeda(pf.gasto), Modifier.weight(1f))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                MiniCartao("Média por visita", moeda(pf.media), Modifier.weight(1f))
                MiniCartao("Faltas", "${pf.faltas}", Modifier.weight(1f))
            }
            Cartao {
                Linha("Costuma voltar", pf.intervaloDias?.let { "a cada ~$it dias" } ?: "—")
                Linha("Última visita", pf.ultima?.let { "${dataCurta(it)} (${ChronoUnit.DAYS.between(it, hoje)} dias)" } ?: "—")
                Linha("Próxima visita esperada", pf.proximaEsperada?.let { dataCurta(it) } ?: "—")
                Linha("Procedimento preferido", pf.procedimentoFavorito ?: "—")
            }

            Secao("Preferências")
            Cartao {
                Linha("Cor favorita", c.corFavorita.ifBlank { "—" })
                Linha("Formato da unha", c.formatoUnha.ifBlank { "—" })
                Linha("Indicada por", c.indicadaPor.ifBlank { "—" })
                if (c.observacoes.isNotBlank()) {
                    Spacer(Modifier.height(6.dp))
                    Text("Observações", style = MaterialTheme.typography.bodyMedium, color = Cores.TextoSuave)
                    Text(c.observacoes, style = MaterialTheme.typography.bodyLarge)
                }
            }

            Secao("Histórico")
            if (historico.isEmpty()) {
                Text("Nenhum atendimento ainda.", style = MaterialTheme.typography.bodyLarge, color = Cores.TextoSuave)
            }
            historico.take(30).forEach { a ->
                CartaoAtendimento(a, c, mostrarData = true) { nav.ir(Rota.VerAtendimento(a.id)) }
            }
            if (historico.size > 30) {
                Text("Mostrando os 30 mais recentes.", style = MaterialTheme.typography.bodySmall, color = Cores.TextoSuave)
            }

            Spacer(Modifier.height(10.dp))
            BotaoContorno("Apagar cliente", { apagar = true }, Modifier.fillMaxWidth(), cor = Cores.Vermelho, icone = Icons.Filled.Delete)
            Spacer(Modifier.height(40.dp))
        }
    }

    if (receber) {
        var valor by remember { mutableStateOf(centavosTexto(pf.divida)) }
        var erro by remember { mutableStateOf(false) }
        AlertDialog(
            onDismissRequest = { receber = false },
            containerColor = Cores.Fundo,
            title = { Text("Quanto ela pagou?", style = MaterialTheme.typography.titleLarge) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Ela deve ${moeda(pf.divida)}.", style = MaterialTheme.typography.bodyLarge)
                    CampoTexto(valor, { valor = it; erro = false }, "Valor recebido (R$)",
                        teclado = KeyboardOptions(keyboardType = KeyboardType.Decimal))
                    if (erro) Text("Confira o valor.", color = Cores.Vermelho, style = MaterialTheme.typography.bodyMedium)
                }
            },
            confirmButton = {
                BotaoGrande("Confirmar", {
                    val v = lerMoeda(valor)
                    if (v == null || v <= 0) {
                        erro = true
                    } else {
                        receber = false
                        acoes.alterar("Pagamento de ${moeda(v)} registrado ✓") { x ->
                            x.alterarCliente(c.id) {
                                it.copy(recebimentos = it.recebimentos + Recebimento(LocalDate.now().toString(), v))
                            }
                        }
                    }
                }, cor = Cores.Verde)
            },
            dismissButton = {
                TextButton(onClick = { receber = false }, modifier = Modifier.heightIn(min = 56.dp)) {
                    Text("Cancelar", style = MaterialTheme.typography.labelLarge, color = Cores.TextoSuave)
                }
            },
        )
    }

    if (apagar) {
        DialogoConfirmar(
            titulo = "Apagar ${c.nome}?",
            texto = "A ficha e todo o histórico dela serão apagados. Você ainda poderá desfazer logo em seguida.",
            confirmar = "Apagar",
            perigoso = true,
            aoConfirmar = {
                acoes.alterar("Cliente apagada") { x ->
                    x.copy(
                        clientes = x.clientes.filter { it.id != c.id },
                        atendimentos = x.atendimentos.filter { it.clienteId != c.id },
                    )
                }
                nav.voltar()
            },
            aoFechar = { apagar = false },
        )
    }
}

@Composable
private fun Linha(rotulo: String, valor: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 5.dp), verticalAlignment = Alignment.Top) {
        Text(rotulo, style = MaterialTheme.typography.bodyMedium, color = Cores.TextoSuave, modifier = Modifier.weight(1f))
        Text(valor, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
    }
}

// ==================== CADASTRAR / EDITAR CLIENTE ====================

private val formatos = listOf("Quadrada", "Redonda", "Oval", "Amendoada", "Bailarina")

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TelaEditarCliente(d: AppData, id: Long?, nav: Nav, acoes: Acoes) {
    val c = d.cliente(id)
    var nome by remember { mutableStateOf(c?.nome ?: "") }
    var telefone by remember { mutableStateOf(c?.telefone ?: "") }
    var aniDia by remember { mutableStateOf(c?.aniversarioDia?.toString() ?: "") }
    var aniMes by remember { mutableStateOf(c?.aniversarioMes?.toString() ?: "") }
    var cor by remember { mutableStateOf(c?.corFavorita ?: "") }
    var formato by remember { mutableStateOf(c?.formatoUnha ?: "") }
    var obs by remember { mutableStateOf(c?.observacoes ?: "") }
    var indicada by remember { mutableStateOf(c?.indicadaPor ?: "") }
    var erro by remember { mutableStateOf<String?>(null) }

    fun salvar() {
        erro = null
        if (nome.isBlank()) { erro = "Escreva o nome."; return }
        val dia = aniDia.trim().toIntOrNull()
        val mes = aniMes.trim().toIntOrNull()
        if ((aniDia.isNotBlank() || aniMes.isNotBlank()) && (dia == null || mes == null || dia !in 1..31 || mes !in 1..12)) {
            erro = "Confira o aniversário (dia de 1 a 31 e mês de 1 a 12)."; return
        }
        val repetida = d.clientes.any { it.id != id && normalizar(it.nome) == normalizar(nome) }
        if (repetida) { erro = "Já existe uma cliente com esse nome. Use um sobrenome para diferenciar."; return }
        acoes.alterar(if (c == null) "Cliente cadastrada ✓" else "Ficha atualizada ✓") { x ->
            if (c == null) {
                val (novo, x2) = x.novoId()
                x2.copy(
                    clientes = x2.clientes + Cliente(
                        id = novo, nome = nome.trim(), telefone = telefone.trim(),
                        aniversarioDia = dia, aniversarioMes = mes, corFavorita = cor.trim(),
                        formatoUnha = formato.trim(), observacoes = obs.trim(), indicadaPor = indicada.trim(),
                        criadoEm = LocalDate.now().toString(),
                    )
                )
            } else {
                x.alterarCliente(c.id) {
                    it.copy(
                        nome = nome.trim(), telefone = telefone.trim(), aniversarioDia = dia, aniversarioMes = mes,
                        corFavorita = cor.trim(), formatoUnha = formato.trim(), observacoes = obs.trim(),
                        indicadaPor = indicada.trim(),
                    )
                }
            }
        }
        nav.voltar()
    }

    Column(Modifier.fillMaxSize()) {
        Topo(if (c == null) "Nova cliente" else "Editar ficha", voltar = nav.voltar)
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).imePadding().padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            CampoTexto(nome, { nome = it }, "Nome", teclado = KeyboardOptions(capitalization = KeyboardCapitalization.Words))
            CampoTexto(telefone, { telefone = it }, "Telefone com DDD", teclado = KeyboardOptions(keyboardType = KeyboardType.Phone))
            Secao("Aniversário")
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                CampoTexto(aniDia, { aniDia = it.filter(Char::isDigit).take(2) }, "Dia", Modifier.weight(1f),
                    teclado = KeyboardOptions(keyboardType = KeyboardType.Number))
                CampoTexto(aniMes, { aniMes = it.filter(Char::isDigit).take(2) }, "Mês", Modifier.weight(1f),
                    teclado = KeyboardOptions(keyboardType = KeyboardType.Number))
            }
            Secao("Preferências")
            CampoTexto(cor, { cor = it }, "Cor ou esmalte favorito", teclado = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences))
            Text("Formato da unha", style = MaterialTheme.typography.bodyMedium, color = Cores.TextoSuave)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                formatos.forEach { f ->
                    Escolha(f, formato == f, { formato = if (formato == f) "" else f })
                }
            }
            CampoTexto(indicada, { indicada = it }, "Quem indicou (opcional)", teclado = KeyboardOptions(capitalization = KeyboardCapitalization.Words))
            CampoTexto(obs, { obs = it }, "Observações (ex.: unha sensível)", umaLinha = false,
                teclado = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences))
            erro?.let { Text(it, color = Cores.Vermelho, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold) }
            BotaoGrande("Salvar", { salvar() }, Modifier.fillMaxWidth())
            Spacer(Modifier.height(40.dp))
        }
    }
}
