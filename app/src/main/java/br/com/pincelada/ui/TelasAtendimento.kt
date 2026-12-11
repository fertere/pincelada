package br.com.pincelada.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import br.com.pincelada.Acoes
import br.com.pincelada.Nav
import br.com.pincelada.Rota
import br.com.pincelada.data.*
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

// ==================== MARCAR / EDITAR HORÁRIO ====================

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun TelaEditarAtendimento(d: AppData, rota: Rota.EditarAtendimento, nav: Nav, acoes: Acoes) {
    val existente = d.atendimento(rota.id)
    val clienteInicial = d.cliente(existente?.clienteId ?: rota.clienteId)

    var nome by remember { mutableStateOf(clienteInicial?.nome ?: "") }
    var clienteId by remember { mutableStateOf(clienteInicial?.id) }
    var telefone by remember { mutableStateOf("") }
    var proc by remember { mutableStateOf(existente?.procedimento ?: "") }
    var valor by remember { mutableStateOf(existente?.let { centavosTexto(it.valorCentavos) } ?: "") }
    var duracao by remember { mutableIntStateOf(existente?.duracaoMin ?: 60) }
    var dia by remember {
        mutableStateOf(existente?.dia() ?: rota.data?.let { LocalDate.parse(it) } ?: LocalDate.now())
    }
    var inicio by remember { mutableStateOf(existente?.inicioMin) }
    var obs by remember { mutableStateOf(existente?.observacao ?: "") }
    var mostrarCalendario by remember { mutableStateOf(false) }
    var mostrarRelogio by remember { mutableStateOf(false) }
    var conflito by remember { mutableStateOf<List<Atendimento>>(emptyList()) }
    var erro by remember { mutableStateOf<String?>(null) }

    // Se o nome digitado for igual ao de uma cliente cadastrada, usa ela.
    val clienteIgual = d.clientes.firstOrNull { normalizar(it.nome) == normalizar(nome) }
    val idFinal = clienteId ?: clienteIgual?.id

    fun salvar(forcar: Boolean) {
        erro = null
        if (nome.isBlank()) { erro = "Escreva o nome da cliente."; return }
        if (proc.isBlank()) { erro = "Escolha o procedimento."; return }
        val v = lerMoeda(valor)
        if (v == null) { erro = "Confira o valor (ex.: 45,00)."; return }
        val ini = inicio
        if (ini == null) { erro = "Escolha o horário."; return }
        if (!forcar) {
            val c = conflitos(d, dia, ini, duracao, existente?.id)
            if (c.isNotEmpty()) { conflito = c; return }
        }
        val nomeLimpo = nome.trim()
        val telLimpo = telefone.trim()
        val obsLimpa = obs.trim()
        val diaFinal = dia.toString()
        val dur = duracao
        acoes.alterar(if (existente == null) "Horário marcado ✓" else "Alterações salvas ✓") { antes ->
            var x = antes
            val cid: Long
            if (idFinal != null) {
                cid = idFinal
            } else {
                val (novo, x2) = x.novoId()
                cid = novo
                x = x2.copy(
                    clientes = x2.clientes + Cliente(
                        id = novo, nome = nomeLimpo, telefone = telLimpo, criadoEm = LocalDate.now().toString()
                    )
                )
            }
            if (existente == null) {
                val (novo, x2) = x.novoId()
                x = x2.copy(
                    atendimentos = x2.atendimentos + Atendimento(
                        id = novo, clienteId = cid, data = diaFinal, inicioMin = ini, duracaoMin = dur,
                        procedimento = proc, valorCentavos = v, observacao = obsLimpa,
                    )
                )
            } else {
                x = x.alterarAtendimento(existente.id) {
                    it.copy(
                        clienteId = cid, data = diaFinal, inicioMin = ini, duracaoMin = dur,
                        procedimento = proc, valorCentavos = v, observacao = obsLimpa,
                    )
                }
            }
            x
        }
        nav.voltar()
    }

    Column(Modifier.fillMaxSize()) {
        Topo(if (existente == null) "Marcar horário" else "Editar horário", voltar = nav.voltar)
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).imePadding()
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // 1. Cliente
            Secao("1. Cliente")
            CampoTexto(
                nome, { nome = it; clienteId = null }, "Nome da cliente",
                teclado = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
            )
            if (idFinal != null) {
                Text("✓ Cliente já cadastrada", style = MaterialTheme.typography.bodyMedium, color = Cores.Verde)
            } else if (nome.isNotBlank()) {
                val sugestoes = d.clientes.filter { normalizar(it.nome).contains(normalizar(nome)) }.take(4)
                if (sugestoes.isNotEmpty()) {
                    Text("É alguma destas?", style = MaterialTheme.typography.bodyMedium, color = Cores.TextoSuave)
                    sugestoes.forEach { c ->
                        Cartao(onClick = { nome = c.nome; clienteId = c.id }) {
                            Text(c.nome, style = MaterialTheme.typography.titleMedium)
                        }
                    }
                }
                Text(
                    "Cliente nova: será cadastrada ao salvar.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = Cores.TextoSuave,
                )
                CampoTexto(
                    telefone, { telefone = it }, "Telefone com DDD (opcional)",
                    teclado = KeyboardOptions(keyboardType = KeyboardType.Phone),
                )
            }

            // 2. Procedimento
            Secao("2. Procedimento")
            FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                d.procedimentos.forEach { p ->
                    Escolha(
                        p.nome, selecionado = proc == p.nome,
                        subtitulo = moeda(p.precoCentavos),
                        onClick = { proc = p.nome; valor = centavosTexto(p.precoCentavos); duracao = p.duracaoMin },
                    )
                }
            }
            CampoTexto(valor, { valor = it }, "Valor (R$)", teclado = KeyboardOptions(keyboardType = KeyboardType.Decimal))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Duração: ${duracaoTexto(duracao)}", style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                Escolha("–", false, { if (duracao > 15) duracao -= 15 }, Modifier.width(64.dp))
                Spacer(Modifier.width(10.dp))
                Escolha("+", false, { if (duracao < 480) duracao += 15 }, Modifier.width(64.dp))
            }

            // 3. Dia
            Secao("3. Dia")
            Cartao(onClick = { mostrarCalendario = true }) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("📅  ${dataLonga(dia)}", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                    Text("Trocar", style = MaterialTheme.typography.labelLarge, color = Cores.RoseEscuro)
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                val hoje = LocalDate.now()
                Escolha("Hoje", dia == hoje, { dia = hoje }, Modifier.weight(1f))
                Escolha("Amanhã", dia == hoje.plusDays(1), { dia = hoje.plusDays(1) }, Modifier.weight(1f))
            }

            // 4. Horário
            Secao("4. Horário")
            val horarios = horariosDoDia(d, dia, duracao, existente?.id)
            if (horarios.isEmpty()) {
                val folga = dia.toString() in d.config.folgas
                Text(
                    if (folga) "Este dia está marcado como folga." else "Você não atende neste dia da semana.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = Cores.TextoSuave,
                )
                Text("Se quiser atender mesmo assim, use “Outro horário”.", style = MaterialTheme.typography.bodyMedium, color = Cores.TextoSuave)
            } else {
                Text("Horários cinza já estão ocupados.", style = MaterialTheme.typography.bodySmall, color = Cores.TextoSuave)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    horarios.forEach { (m, livre) ->
                        Escolha(hora(m), inicio == m, { inicio = m }, Modifier.width(96.dp), habilitado = livre || inicio == m)
                    }
                }
            }
            val ini = inicio
            if (ini != null && horarios.none { it.first == ini }) {
                Text("Horário escolhido: ${hora(ini)}", style = MaterialTheme.typography.titleMedium, color = Cores.RoseEscuro)
            }
            BotaoContorno("🕐  Outro horário", { mostrarRelogio = true }, Modifier.fillMaxWidth())

            Secao("Observação (opcional)")
            CampoTexto(obs, { obs = it }, "Ex.: quer francesinha", umaLinha = false,
                teclado = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences))

            erro?.let {
                Text(it, style = MaterialTheme.typography.bodyLarge, color = Cores.Vermelho, fontWeight = FontWeight.SemiBold)
            }
            BotaoGrande(if (existente == null) "Salvar horário" else "Salvar alterações", { salvar(false) }, Modifier.fillMaxWidth())
            Spacer(Modifier.height(40.dp))
        }
    }

    if (mostrarCalendario) {
        val estado = rememberDatePickerState(
            initialSelectedDateMillis = dia.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        )
        DatePickerDialog(
            onDismissRequest = { mostrarCalendario = false },
            confirmButton = {
                TextButton(onClick = {
                    estado.selectedDateMillis?.let { dia = Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate() }
                    mostrarCalendario = false
                }) { Text("OK", style = MaterialTheme.typography.labelLarge) }
            },
            dismissButton = {
                TextButton(onClick = { mostrarCalendario = false }) { Text("Cancelar", style = MaterialTheme.typography.labelLarge) }
            },
        ) { DatePicker(state = estado) }
    }

    if (mostrarRelogio) {
        DialogoHora(inicio ?: (9 * 60), { inicio = it }, { mostrarRelogio = false })
    }

    if (conflito.isNotEmpty()) {
        val nomes = conflito.joinToString(", ") { "${d.cliente(it.clienteId)?.nome ?: "cliente"} (${hora(it.inicioMin)})" }
        DialogoConfirmar(
            titulo = "Horário ocupado",
            texto = "Já tem $nomes nesse horário. Quer marcar mesmo assim?",
            confirmar = "Marcar mesmo assim",
            aoConfirmar = { salvar(true) },
            aoFechar = { conflito = emptyList() },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DialogoHora(inicialMin: Int, aoEscolher: (Int) -> Unit, aoFechar: () -> Unit) {
    val estado = rememberTimePickerState(initialHour = inicialMin / 60, initialMinute = inicialMin % 60, is24Hour = true)
    AlertDialog(
        onDismissRequest = aoFechar,
        containerColor = Cores.Fundo,
        title = { Text("Escolha o horário", style = MaterialTheme.typography.titleLarge) },
        text = { TimePicker(state = estado) },
        confirmButton = {
            BotaoGrande("OK", { aoEscolher(estado.hour * 60 + estado.minute); aoFechar() })
        },
        dismissButton = {
            TextButton(onClick = aoFechar, modifier = Modifier.heightIn(min = 56.dp)) {
                Text("Cancelar", style = MaterialTheme.typography.labelLarge, color = Cores.TextoSuave)
            }
        },
    )
}

// ==================== DETALHE DO ATENDIMENTO ====================

@Composable
fun TelaAtendimento(d: AppData, id: Long, nav: Nav, acoes: Acoes) {
    val a = d.atendimento(id)
    if (a == null) {
        LaunchedEffect(Unit) { nav.voltar() }
        return
    }
    val c = d.cliente(a.clienteId)
    val ctx = LocalContext.current
    var perguntarPagamento by remember { mutableStateOf(false) }
    var confirmarApagar by remember { mutableStateOf(false) }

    Column(Modifier.fillMaxSize()) {
        Topo("Atendimento", voltar = nav.voltar)
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Cartao(cor = Cores.RoseClaro, borda = Cores.RoseClaro) {
                Text(c?.nome ?: "Cliente", style = MaterialTheme.typography.headlineMedium)
                Text(a.procedimento, style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(6.dp))
                Text("📅  ${dataLonga(a.dia())}", style = MaterialTheme.typography.bodyLarge)
                Text("🕐  ${hora(a.inicioMin)} às ${hora(a.fimMin())}", style = MaterialTheme.typography.bodyLarge)
                Spacer(Modifier.height(6.dp))
                Text(moeda(a.valorCentavos), style = MaterialTheme.typography.displaySmall, color = Cores.RoseEscuro)
                if (a.observacao.isNotBlank()) {
                    Text("Obs.: ${a.observacao}", style = MaterialTheme.typography.bodyMedium, color = Cores.TextoSuave)
                }
            }

            Secao("A cliente veio?")
            Text(
                "Toque para marcar. Se errar, é só tocar na opção certa.",
                style = MaterialTheme.typography.bodyMedium,
                color = Cores.TextoSuave,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                BotaoStatus("✅", "Atendida", a.status == Status.ATENDIDA, Status.ATENDIDA, Modifier.weight(1f)) {
                    perguntarPagamento = true
                }
                BotaoStatus("❌", "Faltou", a.status == Status.FALTOU, Status.FALTOU, Modifier.weight(1f)) {
                    if (a.status != Status.FALTOU) {
                        acoes.alterar("Marcado: faltou") { x ->
                            x.alterarAtendimento(a.id) { it.copy(status = Status.FALTOU, pagamento = Pagamento.PENDENTE) }
                        }
                    }
                }
                BotaoStatus("🕐", "Marcada", a.status == Status.MARCADA, Status.MARCADA, Modifier.weight(1f)) {
                    if (a.status != Status.MARCADA) {
                        acoes.alterar("Voltou para marcada") { x ->
                            x.alterarAtendimento(a.id) { it.copy(status = Status.MARCADA, pagamento = Pagamento.PENDENTE) }
                        }
                    }
                }
            }

            if (a.status == Status.ATENDIDA) {
                Secao("Pagamento")
                Cartao(
                    cor = if (a.pagamento == Pagamento.FIADO) Cores.AmareloClaro else Cores.VerdeClaro,
                    borda = androidx.compose.ui.graphics.Color.Transparent,
                    onClick = { perguntarPagamento = true },
                ) {
                    Text(
                        when (a.pagamento) {
                            Pagamento.PAGO -> "💰 Pago" + if (a.formaPagamento.isNotBlank()) " no ${a.formaPagamento}" else ""
                            Pagamento.FIADO -> "🕓 Fiado: ela paga depois"
                            Pagamento.PENDENTE -> "Pagamento não informado"
                        },
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Text("Toque para mudar", style = MaterialTheme.typography.bodySmall, color = Cores.TextoSuave)
                }
            }

            Secao("Mais opções")
            if (c != null && c.telefone.isNotBlank() && a.status == Status.MARCADA) {
                BotaoContorno("💬  Enviar lembrete no WhatsApp", { abrirWhatsApp(ctx, c.telefone, mensagemVespera(d, c, a)) }, Modifier.fillMaxWidth(), cor = Cores.Verde)
            }
            BotaoContorno("Mudar dia, horário ou valor", { nav.ir(Rota.EditarAtendimento(a.id, null, null)) }, Modifier.fillMaxWidth(), icone = Icons.Filled.Edit)
            if (c != null) {
                BotaoContorno("Ver ficha da cliente", { nav.ir(Rota.VerCliente(c.id)) }, Modifier.fillMaxWidth(), icone = Icons.Filled.Person)
            }
            BotaoContorno("Apagar este horário", { confirmarApagar = true }, Modifier.fillMaxWidth(), cor = Cores.Vermelho, icone = Icons.Filled.Delete)
            Spacer(Modifier.height(40.dp))
        }
    }

    if (perguntarPagamento) {
        DialogoPagamento(
            aoFechar = { perguntarPagamento = false },
            aoEscolher = { pg, forma ->
                perguntarPagamento = false
                acoes.alterar(if (pg == Pagamento.FIADO) "Atendida · fiado" else "Atendida · pago ✓") { x ->
                    x.alterarAtendimento(a.id) { it.copy(status = Status.ATENDIDA, pagamento = pg, formaPagamento = forma) }
                }
            },
        )
    }

    if (confirmarApagar) {
        DialogoConfirmar(
            titulo = "Apagar horário?",
            texto = "O horário de ${c?.nome ?: "cliente"} será apagado. Você ainda poderá desfazer logo em seguida.",
            confirmar = "Apagar",
            perigoso = true,
            aoConfirmar = {
                acoes.alterar("Horário apagado") { x -> x.copy(atendimentos = x.atendimentos.filter { it.id != a.id }) }
                nav.voltar()
            },
            aoFechar = { confirmarApagar = false },
        )
    }
}

@Composable
private fun BotaoStatus(
    emoji: String,
    texto: String,
    selecionado: Boolean,
    status: Status,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val toque = rememberToque()
    val (fg, bg) = coresStatus(status)
    val forma = RoundedCornerShape(18.dp)
    Column(
        modifier
            .heightIn(min = 96.dp)
            .clip(forma)
            .background(if (selecionado) fg else Cores.Branco)
            .border(2.dp, if (selecionado) fg else bg, forma)
            .clickable { toque(); onClick() }
            .padding(10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(emoji, style = MaterialTheme.typography.headlineSmall)
        Text(
            texto,
            style = MaterialTheme.typography.labelLarge,
            color = if (selecionado) Cores.Branco else fg,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
fun DialogoPagamento(aoFechar: () -> Unit, aoEscolher: (Pagamento, String) -> Unit) {
    AlertDialog(
        onDismissRequest = aoFechar,
        containerColor = Cores.Fundo,
        title = { Text("Ela já pagou?", style = MaterialTheme.typography.titleLarge) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Pagou com:", style = MaterialTheme.typography.bodyLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    BotaoGrande("Pix", { aoEscolher(Pagamento.PAGO, "Pix") }, Modifier.weight(1f), cor = Cores.Verde)
                    BotaoGrande("Dinheiro", { aoEscolher(Pagamento.PAGO, "Dinheiro") }, Modifier.weight(1f), cor = Cores.Verde)
                }
                BotaoGrande("Cartão", { aoEscolher(Pagamento.PAGO, "Cartão") }, Modifier.fillMaxWidth(), cor = Cores.Verde)
                Spacer(Modifier.height(4.dp))
                BotaoGrande(
                    "🕓  Fiado (paga depois)",
                    { aoEscolher(Pagamento.FIADO, "") },
                    Modifier.fillMaxWidth(),
                    cor = Cores.AmareloClaro,
                    corTexto = Cores.Amarelo,
                )
            }
        },
        confirmButton = {
            TextButton(onClick = aoFechar, modifier = Modifier.heightIn(min = 56.dp)) {
                Text("Cancelar", style = MaterialTheme.typography.labelLarge, color = Cores.TextoSuave)
            }
        },
    )
}
