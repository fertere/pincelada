package br.com.pincelada.notif

import android.annotation.SuppressLint
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import br.com.pincelada.MainActivity
import br.com.pincelada.R
import br.com.pincelada.data.AppData
import br.com.pincelada.data.Atendimento
import br.com.pincelada.data.Cliente
import br.com.pincelada.data.Pagamento
import br.com.pincelada.data.Status
import br.com.pincelada.data.Store
import br.com.pincelada.data.aniversariantes
import br.com.pincelada.data.duracaoTexto
import br.com.pincelada.data.hora
import br.com.pincelada.data.moeda
import br.com.pincelada.data.numeroWhatsApp
import br.com.pincelada.data.mensagemUmaHora
import br.com.pincelada.data.mensagemVespera
import br.com.pincelada.data.primeiroNome
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

object Avisos {
    const val CANAL_LEMBRETE = "lembretes"
    const val CANAL_RESUMO = "resumo"
    const val CANAL_CLIENTES = "mensagens_clientes"
    const val CANAL_COMOFOI = "comofoi"

    const val EXTRA_TIPO = "tipo"
    const val EXTRA_ID = "id"
    const val TIPO_LEMBRETE = 1
    const val TIPO_COMOFOI = 2
    const val TIPO_RESUMO = 3
    const val TIPO_WPP_VESPERA = 4
    const val TIPO_WPP_UMA_HORA = 5

    const val ACAO_PAGO = "br.com.pincelada.ACAO_PAGO"
    const val ACAO_FIADO = "br.com.pincelada.ACAO_FIADO"
    const val ACAO_FALTOU = "br.com.pincelada.ACAO_FALTOU"

    private const val COR = 0xFFB05A6E.toInt()
    private const val CODIGO_RESUMO = 1
    private const val CODIGO_TESTE = 2

    fun codigoLembrete(id: Long) = (id * 4).toInt()
    fun codigoComoFoi(id: Long) = (id * 4 + 1).toInt()
    fun codigoWppVespera(id: Long) = (id * 4 + 2).toInt()
    fun codigoWppUmaHora(id: Long) = (id * 4 + 3).toInt()

    fun criarCanais(ctx: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val nm = ctx.getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(
            NotificationChannel(CANAL_LEMBRETE, "Próxima cliente", NotificationManager.IMPORTANCE_HIGH).apply {
                description = "Aviso antes de cada atendimento"
                enableVibration(true)
            }
        )
        nm.createNotificationChannel(
            NotificationChannel(CANAL_COMOFOI, "Como foi o atendimento", NotificationManager.IMPORTANCE_DEFAULT).apply {
                description = "Pergunta se a cliente veio e se pagou"
            }
        )
        nm.createNotificationChannel(
            NotificationChannel(CANAL_RESUMO, "Resumo do dia", NotificationManager.IMPORTANCE_DEFAULT).apply {
                description = "Resumo da agenda pela manhã"
            }
        )
        nm.createNotificationChannel(
            NotificationChannel(CANAL_CLIENTES, "Mensagens para clientes", NotificationManager.IMPORTANCE_HIGH).apply {
                description = "Lembra de enviar a mensagem de WhatsApp 24h e 1h antes"
                enableVibration(true)
            }
        )
    }

    fun podeNotificar(ctx: Context) = NotificationManagerCompat.from(ctx).areNotificationsEnabled()

    // ---------- Agendamento dos alarmes ----------

    private fun intentAlarme(ctx: Context) = Intent(ctx, AlarmeReceiver::class.java)

    fun reagendarTudo(ctx: Context) {
        Store.garantir(ctx)
        val am = ctx.getSystemService(AlarmManager::class.java) ?: return
        val prefs = ctx.getSharedPreferences("alarmes", Context.MODE_PRIVATE)

        prefs.getStringSet("codigos", emptySet()).orEmpty().forEach { s ->
            val code = s.toIntOrNull() ?: return@forEach
            val pi = PendingIntent.getBroadcast(
                ctx, code, intentAlarme(ctx),
                PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
            )
            if (pi != null) {
                am.cancel(pi)
                pi.cancel()
            }
        }

        val d = Store.data.value
        val agora = System.currentTimeMillis()
        val limite = agora + 60L * 24 * 3600 * 1000
        val zona = ZoneId.systemDefault()
        val novos = mutableSetOf<String>()

        for (a in d.atendimentos) {
            if (a.status != Status.MARCADA) continue
            val inicio = LocalDate.parse(a.data).atStartOfDay(zona)
                .plusMinutes(a.inicioMin.toLong()).toInstant().toEpochMilli()
            if (inicio > limite) continue
            if (d.config.lembreteMin > 0) {
                val t = inicio - d.config.lembreteMin * 60_000L
                if (t > agora) {
                    agendar(ctx, am, codigoLembrete(a.id), t, TIPO_LEMBRETE, a.id)
                    novos += codigoLembrete(a.id).toString()
                }
            }
            val temTelefone = d.cliente(a.clienteId)?.telefone?.let { numeroWhatsApp(it) } != null
            if (temTelefone && d.config.enviarVespera) {
                val t = inicio - 24 * 3600_000L
                if (t > agora) {
                    agendar(ctx, am, codigoWppVespera(a.id), t, TIPO_WPP_VESPERA, a.id)
                    novos += codigoWppVespera(a.id).toString()
                }
            }
            // Se o lembrete dela já é 1h antes, a mensagem vai junto nele (evita 2 avisos no mesmo minuto).
            if (temTelefone && d.config.enviarUmaHora && d.config.lembreteMin != 60) {
                val t = inicio - 3600_000L
                if (t > agora) {
                    agendar(ctx, am, codigoWppUmaHora(a.id), t, TIPO_WPP_UMA_HORA, a.id)
                    novos += codigoWppUmaHora(a.id).toString()
                }
            }
            if (d.config.comoFoi) {
                val t = inicio + a.duracaoMin * 60_000L
                if (t > agora) {
                    agendar(ctx, am, codigoComoFoi(a.id), t, TIPO_COMOFOI, a.id)
                    novos += codigoComoFoi(a.id).toString()
                }
            }
        }

        if (d.config.resumoManha) {
            var alvo = LocalDate.now().atStartOfDay().plusMinutes(d.config.resumoMin.toLong())
            if (!alvo.isAfter(LocalDateTime.now())) alvo = alvo.plusDays(1)
            agendar(ctx, am, CODIGO_RESUMO, alvo.atZone(zona).toInstant().toEpochMilli(), TIPO_RESUMO, 0)
            novos += CODIGO_RESUMO.toString()
        }

        prefs.edit().putStringSet("codigos", novos).apply()
    }

    private fun agendar(ctx: Context, am: AlarmManager, code: Int, quando: Long, tipo: Int, id: Long) {
        val i = intentAlarme(ctx).putExtra(EXTRA_TIPO, tipo).putExtra(EXTRA_ID, id)
        val pi = PendingIntent.getBroadcast(
            ctx, code, i, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !am.canScheduleExactAlarms()) {
                am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, quando, pi)
            } else {
                am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, quando, pi)
            }
        } catch (e: SecurityException) {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, quando, pi)
        }
    }

    // ---------- Montagem das notificações ----------

    private fun abrirApp(ctx: Context): PendingIntent = PendingIntent.getActivity(
        ctx, 0,
        Intent(ctx, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    )

    private fun pacoteWhatsApp(ctx: Context): String? =
        listOf("com.whatsapp", "com.whatsapp.w4b").firstOrNull { p ->
            runCatching { ctx.packageManager.getPackageInfo(p, 0) }.isSuccess
        }

    fun arquivoImagem(ctx: Context, nome: String): java.io.File? =
        if (nome.isBlank()) null else java.io.File(java.io.File(ctx.filesDir, "imagens"), nome).takeIf { it.exists() }

    /**
     * Mensagem para a cliente: só texto, só imagem, ou imagem com legenda.
     * Com imagem, usa o "compartilhar" do Android direcionado à conversa da cliente.
     */
    fun intentMensagemCliente(ctx: Context, d: AppData, c: Cliente, a: Atendimento, vespera: Boolean): Intent? {
        val numero = numeroWhatsApp(c.telefone) ?: return null
        val texto = if (vespera) mensagemVespera(d, c, a) else mensagemUmaHora(d, c, a)
        val img = arquivoImagem(ctx, if (vespera) d.config.imgVespera else d.config.imgUmaHora)
            ?: return if (texto.isBlank()) null else intentWhatsApp(ctx, c.telefone, texto)
        val uri = androidx.core.content.FileProvider.getUriForFile(ctx, ctx.packageName + ".files", img)
        val i = Intent(Intent.ACTION_SEND)
            .setType("image/jpeg")
            .putExtra(Intent.EXTRA_STREAM, uri)
            .putExtra("jid", "$numero@s.whatsapp.net")
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        i.clipData = android.content.ClipData.newRawUri("imagem", uri)
        if (texto.isNotBlank()) i.putExtra(Intent.EXTRA_TEXT, texto)
        pacoteWhatsApp(ctx)?.let { i.setPackage(it) }
        return i
    }

    /** Abre a conversa da cliente com a mensagem pronta (WhatsApp normal ou Business). */
    fun intentWhatsApp(ctx: Context, telefone: String, mensagem: String): Intent? {
        val numero = numeroWhatsApp(telefone) ?: return null
        val uri = Uri.parse("https://api.whatsapp.com/send?phone=$numero&text=${Uri.encode(mensagem)}")
        val base = Intent(Intent.ACTION_VIEW, uri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return pacoteWhatsApp(ctx)?.let { Intent(base).setPackage(it) } ?: base
    }

    private fun base(ctx: Context, canal: String) = NotificationCompat.Builder(ctx, canal)
        .setSmallIcon(R.drawable.ic_stat_pincelada)
        .setColor(COR)
        .setAutoCancel(true)
        .setContentIntent(abrirApp(ctx))

    @SuppressLint("MissingPermission")
    private fun publicar(ctx: Context, id: Int, n: android.app.Notification) {
        if (!podeNotificar(ctx)) return
        try {
            NotificationManagerCompat.from(ctx).notify(id, n)
        } catch (_: SecurityException) {
        }
    }

    fun mostrarLembrete(ctx: Context, a: Atendimento, c: Cliente?, minutosAntes: Int, codigo: Int = codigoLembrete(a.id)) {
        val nome = c?.nome ?: "Cliente"
        val linha = "${a.procedimento} · ${moeda(a.valorCentavos)}"
        val detalhe = buildString {
            append(linha)
            append("\nComeça daqui a ${duracaoTexto(minutosAntes)}.")
            if (a.observacao.isNotBlank()) append("\nObs.: ${a.observacao}")
            if (c != null && c.corFavorita.isNotBlank()) append("\nCor favorita: ${c.corFavorita}")
        }
        val b = base(ctx, CANAL_LEMBRETE)
            .setContentTitle("💅 $nome às ${hora(a.inicioMin)}")
            .setContentText(linha)
            .setSubText("Próxima cliente")
            .setStyle(NotificationCompat.BigTextStyle().bigText(detalhe))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
        if (c != null && c.telefone.isNotBlank()) {
            intentMensagemCliente(ctx, Store.data.value, c, a, vespera = false)?.let { wi ->
                b.addAction(
                    0, "📲 Enviar lembrete à cliente",
                    PendingIntent.getActivity(ctx, codigo, wi, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
                )
            }
        }
        b.addAction(0, "Ver agenda", abrirApp(ctx))
        publicar(ctx, codigo, b.build())
    }

    fun mostrarMensagemCliente(ctx: Context, a: Atendimento, c: Cliente, vespera: Boolean) {
        val d = Store.data.value
        val texto = if (vespera) mensagemVespera(d, c, a) else mensagemUmaHora(d, c, a)
        val temImagem = arquivoImagem(ctx, if (vespera) d.config.imgVespera else d.config.imgUmaHora) != null
        val wi = intentMensagemCliente(ctx, d, c, a, vespera) ?: return
        val codigo = if (vespera) codigoWppVespera(a.id) else codigoWppUmaHora(a.id)
        val abrir = PendingIntent.getActivity(
            ctx, codigo, wi, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val quandoTxt = if (vespera) "amanhã" else "daqui a 1 hora"
        val b = base(ctx, CANAL_CLIENTES)
            .setContentTitle("📲 Enviar lembrete para ${primeiroNome(c.nome)}")
            .setContentText("${a.procedimento} $quandoTxt, às ${hora(a.inicioMin)}. Toque para abrir o WhatsApp.")
            .setStyle(
                NotificationCompat.BigTextStyle().bigText(
                    "Toque para abrir o WhatsApp com a mensagem pronta. É só apertar enviar." +
                        (if (temImagem) "\n🖼️ Com imagem." else "") +
                        (if (texto.isNotBlank()) "\n\n“$texto”" else "")
                )
            )
            .setSubText(if (vespera) "Lembrete de véspera" else "Lembrete de 1 hora")
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setContentIntent(abrir)
            .addAction(0, "Abrir WhatsApp", abrir)
        publicar(ctx, codigo, b.build())
    }

    private fun acao(ctx: Context, acao: String, id: Long, k: Int): PendingIntent = PendingIntent.getBroadcast(
        ctx, (id * 10 + k).toInt(),
        Intent(ctx, AcaoReceiver::class.java).setAction(acao).putExtra(EXTRA_ID, id),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    )

    fun mostrarComoFoi(ctx: Context, a: Atendimento, c: Cliente?) {
        val nome = c?.nome ?: "a cliente"
        val b = base(ctx, CANAL_COMOFOI)
            .setContentTitle("Como foi com ${nome}?")
            .setContentText("${a.procedimento} às ${hora(a.inicioMin)} · ${moeda(a.valorCentavos)}")
            .setStyle(
                NotificationCompat.BigTextStyle().bigText(
                    "${a.procedimento} às ${hora(a.inicioMin)} · ${moeda(a.valorCentavos)}\nToque numa opção para registrar:"
                )
            )
            .setSubText("Registrar atendimento")
            .addAction(0, "✅ Pagou", acao(ctx, ACAO_PAGO, a.id, 1))
            .addAction(0, "🕓 Fiado", acao(ctx, ACAO_FIADO, a.id, 2))
            .addAction(0, "❌ Faltou", acao(ctx, ACAO_FALTOU, a.id, 3))
        publicar(ctx, codigoComoFoi(a.id), b.build())
    }

    fun mostrarResumo(ctx: Context) {
        val d = Store.data.value
        val hoje = LocalDate.now()
        val doDia = d.atendimentos
            .filter { it.data == hoje.toString() && it.status == Status.MARCADA }
            .sortedBy { it.inicioMin }
        val aniv = aniversariantes(d, hoje)
        val titulo = when (doDia.size) {
            0 -> "Bom dia! Hoje a agenda está livre"
            1 -> "Bom dia! Hoje você tem 1 cliente"
            else -> "Bom dia! Hoje você tem ${doDia.size} clientes"
        }
        val estilo = NotificationCompat.InboxStyle()
        doDia.take(6).forEach { a ->
            estilo.addLine("${hora(a.inicioMin)}  ·  ${d.cliente(a.clienteId)?.nome ?: "Cliente"}  ·  ${a.procedimento}")
        }
        if (doDia.size > 6) estilo.addLine("e mais ${doDia.size - 6}…")
        aniv.forEach { estilo.addLine("🎂 Aniversário de ${it.nome}") }
        val previsto = doDia.sumOf { it.valorCentavos }
        val texto = if (doDia.isEmpty()) "Aproveite para descansar ou chamar clientes." else "Previsto para hoje: ${moeda(previsto)}"
        estilo.setSummaryText(texto)
        val b = base(ctx, CANAL_RESUMO)
            .setContentTitle(titulo)
            .setContentText(texto)
            .setStyle(estilo)
        publicar(ctx, CODIGO_RESUMO, b.build())
    }

    fun mostrarTeste(ctx: Context) {
        val exemplo = Atendimento(
            id = 0, clienteId = 0, data = LocalDate.now().toString(),
            inicioMin = (LocalDateTime.now().hour + 1).coerceAtMost(23) * 60,
            duracaoMin = 90, procedimento = "Pé e Mão", valorCentavos = 6000,
            observacao = "Este é só um teste do aviso."
        )
        mostrarLembrete(ctx, exemplo, Cliente(0, "Cliente de teste"), 60, CODIGO_TESTE)
    }

    fun cancelar(ctx: Context, codigo: Int) = NotificationManagerCompat.from(ctx).cancel(codigo)
}

/** Dispara quando chega a hora de um aviso. */
class AlarmeReceiver : BroadcastReceiver() {
    override fun onReceive(ctx: Context, intent: Intent) {
        Store.garantir(ctx)
        Avisos.criarCanais(ctx)
        val d = Store.data.value
        val id = intent.getLongExtra(Avisos.EXTRA_ID, -1)
        when (intent.getIntExtra(Avisos.EXTRA_TIPO, 0)) {
            Avisos.TIPO_LEMBRETE -> {
                val a = d.atendimento(id) ?: return
                if (a.status != Status.MARCADA) return
                Avisos.mostrarLembrete(ctx, a, d.cliente(a.clienteId), d.config.lembreteMin)
            }
            Avisos.TIPO_COMOFOI -> {
                val a = d.atendimento(id) ?: return
                if (a.status != Status.MARCADA) return
                Avisos.mostrarComoFoi(ctx, a, d.cliente(a.clienteId))
            }
            Avisos.TIPO_WPP_VESPERA, Avisos.TIPO_WPP_UMA_HORA -> {
                val a = d.atendimento(id) ?: return
                if (a.status != Status.MARCADA) return
                val c = d.cliente(a.clienteId) ?: return
                Avisos.mostrarMensagemCliente(ctx, a, c, intent.getIntExtra(Avisos.EXTRA_TIPO, 0) == Avisos.TIPO_WPP_VESPERA)
            }
            Avisos.TIPO_RESUMO -> {
                Avisos.mostrarResumo(ctx)
                Avisos.reagendarTudo(ctx)
            }
        }
    }
}

/** Botões "Pagou / Fiado / Faltou" da notificação. */
class AcaoReceiver : BroadcastReceiver() {
    override fun onReceive(ctx: Context, intent: Intent) {
        val id = intent.getLongExtra(Avisos.EXTRA_ID, -1)
        if (id < 0) return
        Store.atualizar(ctx) { d ->
            d.alterarAtendimento(id) {
                when (intent.action) {
                    Avisos.ACAO_PAGO -> it.copy(status = Status.ATENDIDA, pagamento = Pagamento.PAGO)
                    Avisos.ACAO_FIADO -> it.copy(status = Status.ATENDIDA, pagamento = Pagamento.FIADO)
                    Avisos.ACAO_FALTOU -> it.copy(status = Status.FALTOU, pagamento = Pagamento.PENDENTE)
                    else -> it
                }
            }
        }
        Avisos.cancelar(ctx, Avisos.codigoComoFoi(id))
    }
}

/** Reagenda os avisos quando o celular liga, o app atualiza ou a hora muda. */
class InicioReceiver : BroadcastReceiver() {
    override fun onReceive(ctx: Context, intent: Intent) {
        Store.garantir(ctx)
        Avisos.criarCanais(ctx)
        Avisos.reagendarTudo(ctx)
    }
}
