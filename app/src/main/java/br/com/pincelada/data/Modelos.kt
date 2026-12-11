package br.com.pincelada.data

import kotlinx.serialization.Serializable

@Serializable
enum class Status { MARCADA, ATENDIDA, FALTOU }

@Serializable
enum class Pagamento { PENDENTE, PAGO, FIADO }

@Serializable
data class Procedimento(
    val id: Long,
    val nome: String,
    val precoCentavos: Long,
    val duracaoMin: Int,
)

/** Pagamento recebido de uma cliente para abater fiado. */
@Serializable
data class Recebimento(
    val data: String,
    val centavos: Long,
)

@Serializable
data class Cliente(
    val id: Long,
    val nome: String,
    val telefone: String = "",
    val aniversarioDia: Int? = null,
    val aniversarioMes: Int? = null,
    val corFavorita: String = "",
    val formatoUnha: String = "",
    val observacoes: String = "",
    val indicadaPor: String = "",
    val recebimentos: List<Recebimento> = emptyList(),
    val criadoEm: String = "",
)

@Serializable
data class Atendimento(
    val id: Long,
    val clienteId: Long,
    val data: String,          // yyyy-MM-dd
    val inicioMin: Int,        // minutos desde 00:00
    val duracaoMin: Int,
    val procedimento: String,
    val valorCentavos: Long,
    val status: Status = Status.MARCADA,
    val pagamento: Pagamento = Pagamento.PENDENTE,
    val formaPagamento: String = "",
    val observacao: String = "",
)

/** diaSemana: 1 = segunda ... 7 = domingo */
@Serializable
data class DiaTrabalho(
    val diaSemana: Int,
    val aberto: Boolean,
    val inicioMin: Int,
    val fimMin: Int,
)

@Serializable
data class Config(
    val lembreteMin: Int = 60,
    val resumoManha: Boolean = true,
    val resumoMin: Int = 7 * 60 + 30,
    val comoFoi: Boolean = true,
    val ultimoBackup: Long = 0L,
    val folgas: List<String> = emptyList(),
    // Mensagens para as clientes no WhatsApp
    val enviarVespera: Boolean = true,
    val enviarUmaHora: Boolean = true,
    val msgVespera: String = MSG_VESPERA_PADRAO,
    val msgUmaHora: String = MSG_UMA_HORA_PADRAO,
    val endereco: String = "",
    val imgVespera: String = "",   // nome do arquivo em files/imagens (vazio = sem imagem)
    val imgUmaHora: String = "",
)

const val MSG_VESPERA_PADRAO =
    "Oi, {nome}! 💅 Passando para lembrar do seu horário de {procedimento} {dia}, às {hora}.\n" +
        "Endereço: {endereco}\n" +
        "Posso confirmar?"

const val MSG_UMA_HORA_PADRAO =
    "Oi, {nome}! Te espero daqui a pouco, às {hora}, para o seu {procedimento}. 💅\n" +
        "Endereço: {endereco}"

val procedimentosPadrao = listOf(
    Procedimento(1, "Manicure", 3000, 40),
    Procedimento(2, "Pedicure", 3500, 50),
    Procedimento(3, "Pé e Mão", 6000, 90),
)

val diasPadrao = listOf(
    DiaTrabalho(1, true, 8 * 60, 18 * 60),
    DiaTrabalho(2, true, 8 * 60, 18 * 60),
    DiaTrabalho(3, true, 8 * 60, 18 * 60),
    DiaTrabalho(4, true, 8 * 60, 18 * 60),
    DiaTrabalho(5, true, 8 * 60, 18 * 60),
    DiaTrabalho(6, true, 8 * 60, 12 * 60),
    DiaTrabalho(7, false, 8 * 60, 12 * 60),
)

@Serializable
data class AppData(
    val versao: Int = 1,
    val proximoId: Long = 1000,
    val clientes: List<Cliente> = emptyList(),
    val atendimentos: List<Atendimento> = emptyList(),
    val procedimentos: List<Procedimento> = procedimentosPadrao,
    val dias: List<DiaTrabalho> = diasPadrao,
    val config: Config = Config(),
) {
    fun cliente(id: Long?): Cliente? = clientes.firstOrNull { it.id == id }
    fun atendimento(id: Long?): Atendimento? = atendimentos.firstOrNull { it.id == id }
    fun dia(diaSemana: Int): DiaTrabalho =
        dias.firstOrNull { it.diaSemana == diaSemana } ?: DiaTrabalho(diaSemana, false, 8 * 60, 18 * 60)

    fun novoId(): Pair<Long, AppData> = proximoId to copy(proximoId = proximoId + 1)

    fun alterarAtendimento(id: Long, f: (Atendimento) -> Atendimento): AppData =
        copy(atendimentos = atendimentos.map { if (it.id == id) f(it) else it })

    fun alterarCliente(id: Long, f: (Cliente) -> Cliente): AppData =
        copy(clientes = clientes.map { if (it.id == id) f(it) else it })
}
