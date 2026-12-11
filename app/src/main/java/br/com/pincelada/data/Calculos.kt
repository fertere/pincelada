package br.com.pincelada.data

import java.text.Normalizer
import java.text.NumberFormat
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale
import kotlin.math.max
import kotlin.math.roundToLong

val BR: Locale = Locale.forLanguageTag("pt-BR")

// ---------- Formatação ----------

fun moeda(centavos: Long): String = NumberFormat.getCurrencyInstance(BR).format(centavos / 100.0)

fun centavosTexto(centavos: Long): String =
    String.format(Locale.US, "%.2f", centavos / 100.0).replace('.', ',')

fun lerMoeda(texto: String): Long? {
    var t = texto.replace("R$", "").replace(" ", "").trim()
    if (t.isEmpty()) return null
    t = if (t.contains(',')) t.replace(".", "").replace(',', '.') else t
    val v = t.toDoubleOrNull() ?: return null
    if (v < 0) return null
    return (v * 100).roundToLong()
}

fun hora(min: Int): String = String.format(Locale.US, "%02d:%02d", min / 60, min % 60)

fun duracaoTexto(min: Int): String = when {
    min < 60 -> "$min min"
    min % 60 == 0 -> "${min / 60}h"
    else -> "${min / 60}h${String.format(Locale.US, "%02d", min % 60)}"
}

private val fmtLonga = DateTimeFormatter.ofPattern("EEEE, d 'de' MMMM", BR)
private val fmtCurta = DateTimeFormatter.ofPattern("dd/MM", BR)
private val fmtCompleta = DateTimeFormatter.ofPattern("dd/MM/yyyy", BR)
private val fmtSemana = DateTimeFormatter.ofPattern("EEE", BR)
private val fmtMesAno = DateTimeFormatter.ofPattern("MMMM 'de' yyyy", BR)
private val fmtMesCurto = DateTimeFormatter.ofPattern("MMM", BR)

private fun String.maiuscula() = replaceFirstChar { it.uppercase() }

fun dataLonga(d: LocalDate): String = fmtLonga.format(d).maiuscula()
fun dataCurta(d: LocalDate): String = fmtCurta.format(d)
fun dataCompleta(d: LocalDate): String = fmtCompleta.format(d)
fun diaSemanaCurto(d: LocalDate): String = fmtSemana.format(d).replace(".", "").maiuscula()
fun mesAno(d: LocalDate): String = fmtMesAno.format(d).maiuscula()
fun mesCurto(ym: YearMonth): String = fmtMesCurto.format(ym.atDay(1)).replace(".", "")

val nomesDias = listOf("", "Segunda", "Terça", "Quarta", "Quinta", "Sexta", "Sábado", "Domingo")

fun quando(d: LocalDate, hoje: LocalDate = LocalDate.now()): String = when (d) {
    hoje -> "hoje"
    hoje.plusDays(1) -> "amanhã"
    hoje.minusDays(1) -> "ontem"
    else -> "${diaSemanaCurto(d).lowercase()}, ${dataCurta(d)}"
}

fun normalizar(s: String): String =
    Normalizer.normalize(s, Normalizer.Form.NFD).replace(Regex("\\p{M}"), "").lowercase().trim()

fun primeiroNome(nome: String): String = nome.trim().split(" ").firstOrNull().orEmpty()

fun numeroWhatsApp(telefone: String): String? {
    val d = telefone.filter { it.isDigit() }
    return when {
        d.length in 10..11 -> "55$d"
        d.length in 12..13 && d.startsWith("55") -> d
        else -> null
    }
}

fun mensagemConfirmacao(c: Cliente, a: Atendimento): String {
    val dia = LocalDate.parse(a.data)
    val q = quando(dia)
    val quandoTxt = if (q == "hoje" || q == "amanhã") q else "no dia ${dataCurta(dia)}"
    return "Oi, ${primeiroNome(c.nome)}! Passando para confirmar seu horário de ${a.procedimento} " +
        "$quandoTxt às ${hora(a.inicioMin)}. Até lá! 💅"
}

/** Etiquetas que podem ser usadas nas mensagens. Par (etiqueta, nome mostrado no botão). */
val etiquetasMensagem = listOf(
    "{nome}" to "Nome",
    "{dia}" to "Dia",
    "{hora}" to "Hora",
    "{procedimento}" to "Procedimento",
    "{valor}" to "Valor",
    "{endereco}" to "Endereço",
)

/**
 * Monta a mensagem trocando as etiquetas pelos dados do atendimento.
 * Se o endereço não estiver cadastrado, a linha que tem {endereco} é removida.
 */
fun montarMensagem(modelo: String, c: Cliente, a: Atendimento, endereco: String, hoje: LocalDate = LocalDate.now()): String {
    val dia = LocalDate.parse(a.data)
    val q = quando(dia, hoje)
    val diaTxt = when (q) {
        "hoje", "amanhã" -> "$q (${dataCurta(dia)})"
        else -> "no dia ${dataCurta(dia)}"
    }
    var texto = modelo
    if (endereco.isBlank()) {
        texto = texto.lines().filterNot { it.contains("{endereco}") }.joinToString("\n")
    }
    return texto
        .replace("{nome}", primeiroNome(c.nome))
        .replace("{dia}", diaTxt)
        .replace("{hora}", hora(a.inicioMin))
        .replace("{procedimento}", a.procedimento)
        .replace("{valor}", moeda(a.valorCentavos))
        .replace("{endereco}", endereco.trim())
        .trim()
}

fun mensagemVespera(d: AppData, c: Cliente, a: Atendimento) =
    montarMensagem(d.config.msgVespera, c, a, d.config.endereco)

fun mensagemUmaHora(d: AppData, c: Cliente, a: Atendimento) =
    montarMensagem(d.config.msgUmaHora, c, a, d.config.endereco)

fun mensagemSaudade(c: Cliente): String =
    "Oi, ${primeiroNome(c.nome)}! Tudo bem? Faz um tempinho que você não vem fazer as unhas. " +
        "Tenho horários livres essa semana, quer que eu reserve um para você? 💅"

// ---------- Agenda ----------

fun Atendimento.dia(): LocalDate = LocalDate.parse(data)
fun Atendimento.fimMin(): Int = inicioMin + duracaoMin

fun conflitos(d: AppData, dia: LocalDate, inicio: Int, duracao: Int, ignorar: Long?): List<Atendimento> =
    d.atendimentos.filter {
        it.id != ignorar && it.data == dia.toString() && it.status != Status.FALTOU &&
            inicio < it.fimMin() && it.inicioMin < inicio + duracao
    }

/** Horários de 30 em 30 min dentro do expediente do dia. Par (minuto, livre?). */
fun horariosDoDia(d: AppData, dia: LocalDate, duracao: Int, ignorar: Long?): List<Pair<Int, Boolean>> {
    val dt = d.dia(dia.dayOfWeek.value)
    if (!dt.aberto || dia.toString() in d.config.folgas) return emptyList()
    val lista = mutableListOf<Pair<Int, Boolean>>()
    var m = dt.inicioMin
    while (m + 30 <= dt.fimMin) {
        lista += m to conflitos(d, dia, m, duracao, ignorar).isEmpty()
        m += 30
    }
    return lista
}

/** Atendimentos de dias anteriores que ficaram sem confirmar (nem atendida, nem faltou). */
fun pendentesConfirmar(d: AppData, hoje: LocalDate): List<Atendimento> =
    d.atendimentos.filter { it.status == Status.MARCADA && it.dia().isBefore(hoje) }
        .sortedWith(compareBy({ it.data }, { it.inicioMin }))

// ---------- Dinheiro ----------

data class Periodo(val inicio: LocalDate, val fim: LocalDate) {
    fun contem(dia: LocalDate) = !dia.isBefore(inicio) && !dia.isAfter(fim)
}

fun semanaDe(d: LocalDate): Periodo {
    val seg = d.with(DayOfWeek.MONDAY)
    return Periodo(seg, seg.plusDays(6))
}

fun mesDe(d: LocalDate): Periodo = Periodo(d.withDayOfMonth(1), d.withDayOfMonth(d.lengthOfMonth()))

data class Resumo(
    val atendido: Long,
    val recebido: Long,
    val fiado: Long,
    val aindaVem: Long,
    val qtdAtendidas: Int,
    val qtdMarcadas: Int,
    val faltas: Int,
    val valorFaltas: Long,
)

fun resumo(d: AppData, p: Periodo, hoje: LocalDate = LocalDate.now()): Resumo {
    val doPeriodo = d.atendimentos.filter { p.contem(it.dia()) }
    val atendidas = doPeriodo.filter { it.status == Status.ATENDIDA }
    val marcadas = doPeriodo.filter { it.status == Status.MARCADA && !it.dia().isBefore(hoje) }
    val faltas = doPeriodo.filter { it.status == Status.FALTOU }
    val recebimentos = d.clientes.flatMap { it.recebimentos }
        .filter { p.contem(LocalDate.parse(it.data)) }.sumOf { it.centavos }
    return Resumo(
        atendido = atendidas.sumOf { it.valorCentavos },
        recebido = atendidas.filter { it.pagamento == Pagamento.PAGO }.sumOf { it.valorCentavos } + recebimentos,
        fiado = atendidas.filter { it.pagamento == Pagamento.FIADO }.sumOf { it.valorCentavos },
        aindaVem = marcadas.sumOf { it.valorCentavos },
        qtdAtendidas = atendidas.size,
        qtdMarcadas = marcadas.size,
        faltas = faltas.size,
        valorFaltas = faltas.sumOf { it.valorCentavos },
    )
}

fun dividaCliente(d: AppData, c: Cliente): Long {
    val fiado = d.atendimentos.filter {
        it.clienteId == c.id && it.status == Status.ATENDIDA && it.pagamento == Pagamento.FIADO
    }.sumOf { it.valorCentavos }
    return max(0L, fiado - c.recebimentos.sumOf { it.centavos })
}

fun devedoras(d: AppData): List<Pair<Cliente, Long>> =
    d.clientes.map { it to dividaCliente(d, it) }.filter { it.second > 0 }.sortedByDescending { it.second }

/** Valor atendido em cada um dos últimos 12 meses (do mais antigo ao atual). */
fun ultimos12Meses(d: AppData, hoje: LocalDate = LocalDate.now()): List<Pair<YearMonth, Long>> {
    val atual = YearMonth.from(hoje)
    return (11 downTo 0).map { k ->
        val ym = atual.minusMonths(k.toLong())
        ym to d.atendimentos.filter {
            it.status == Status.ATENDIDA && YearMonth.from(it.dia()) == ym
        }.sumOf { it.valorCentavos }
    }
}

// ---------- Perfil da cliente ----------

data class PerfilCliente(
    val visitas: Int,
    val gasto: Long,
    val media: Long,
    val intervaloDias: Int?,
    val ultima: LocalDate?,
    val proximaEsperada: LocalDate?,
    val faltas: Int,
    val divida: Long,
    val proximoMarcado: Atendimento?,
    val procedimentoFavorito: String?,
)

fun perfil(d: AppData, c: Cliente, hoje: LocalDate = LocalDate.now()): PerfilCliente {
    val dela = d.atendimentos.filter { it.clienteId == c.id }
    val visitas = dela.filter { it.status == Status.ATENDIDA }.sortedBy { it.data }
    val datas = visitas.map { it.dia() }.distinct()
    val intervalo = if (datas.size >= 2) {
        (ChronoUnit.DAYS.between(datas.first(), datas.last()) / (datas.size - 1)).toInt().coerceAtLeast(1)
    } else null
    val ultima = datas.lastOrNull()
    val gasto = visitas.sumOf { it.valorCentavos }
    return PerfilCliente(
        visitas = visitas.size,
        gasto = gasto,
        media = if (visitas.isEmpty()) 0 else gasto / visitas.size,
        intervaloDias = intervalo,
        ultima = ultima,
        proximaEsperada = if (ultima != null && intervalo != null) ultima.plusDays(intervalo.toLong()) else null,
        faltas = dela.count { it.status == Status.FALTOU },
        divida = dividaCliente(d, c),
        proximoMarcado = dela.filter { it.status == Status.MARCADA && !it.dia().isBefore(hoje) }
            .minWithOrNull(compareBy({ it.data }, { it.inicioMin })),
        procedimentoFavorito = visitas.groupingBy { it.procedimento }.eachCount().maxByOrNull { it.value }?.key,
    )
}

/** Clientes que passaram do tempo normal de voltar e não têm horário marcado. */
fun sumidas(d: AppData, hoje: LocalDate = LocalDate.now()): List<Pair<Cliente, Long>> =
    d.clientes.mapNotNull { c ->
        val p = perfil(d, c, hoje)
        val ultima = p.ultima ?: return@mapNotNull null
        if (p.proximoMarcado != null) return@mapNotNull null
        val dias = ChronoUnit.DAYS.between(ultima, hoje)
        val limite = max(30L, ((p.intervaloDias ?: 20) * 1.5).toLong())
        if (dias >= limite) c to dias else null
    }.sortedByDescending { it.second }

fun aniversariantes(d: AppData, dia: LocalDate): List<Cliente> =
    d.clientes.filter { it.aniversarioDia == dia.dayOfMonth && it.aniversarioMes == dia.monthValue }
