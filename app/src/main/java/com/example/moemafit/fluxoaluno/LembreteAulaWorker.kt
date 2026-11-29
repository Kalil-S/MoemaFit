package com.example.moemafit.fluxoaluno

import android.Manifest
import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.app.TaskStackBuilder
import androidx.core.content.ContextCompat
import androidx.work.Worker
import androidx.work.WorkerParameters
import com.google.android.gms.tasks.Tasks
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.QuerySnapshot
import com.google.firebase.firestore.Source
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

/**
 * Roda em segundo plano (mesmo com o app fechado) e faz dois avisos para o aluno:
 *  1) "Nova aula coletiva": o professor criou uma aula que o aluno ainda não conhecia.
 *  2) "Hoje tem aula": chegou o dia de uma aula em que o aluno está inscrito.
 *
 * Respeita as chaves da tela de Configurações do aluno:
 *  - "Avisos da academia"      (notificacoes_ativadas) -> aula nova
 *  - "Lembretes do calendário" (lembrete_calendario)   -> dia da aula
 */
class LembreteAulaWorker(context: Context, params: WorkerParameters) : Worker(context, params) {

    private data class Aula(
        val id: String,
        val nome: String,
        val data: String,
        val horario: String,
        val sala: String
    )

    companion object {
        const val PREFS = "lembretes_aula"
        private const val KEY_EMAIL_BASE = "email_base"
        private const val KEY_CONHECIDAS = "aulas_conhecidas"
        private const val KEY_AVISOS_DO_DIA = "avisos_do_dia"

        private const val CHANNEL_ID = "moemafit_notificacoes_aluno" // mesmo canal da tela de Configurações
        private const val HORA_INICIO = 7  // não avisa antes das 07:00
        private const val HORA_FIM = 22    // nem a partir das 22:00
        private const val ID_VARIAS_NOVAS = 4001

        // Evita avisos repetidos se duas verificações rodarem ao mesmo tempo
        private val trava = Any()
    }

    override fun doWork(): Result {
        val ctx = applicationContext

        // Só o aluno logado recebe esses avisos
        val sessao = ctx.getSharedPreferences("sessao", Context.MODE_PRIVATE)
        val email = sessao.getString("email", null)?.trim().orEmpty()
        if (sessao.getString("tipoUsuario", null) != "aluno" || email.isEmpty()) {
            return Result.success()
        }

        // Lê direto do servidor. Se estiver sem internet, tenta de novo no próximo ciclo.
        val aulas: QuerySnapshot = try {
            Tasks.await(
                FirebaseFirestore.getInstance()
                    .collection("AulasColetivas")
                    .whereEqualTo("ativa", true)
                    .get(Source.SERVER)
            )
        } catch (e: Exception) {
            return Result.success()
        }

        synchronized(trava) {
            processar(aulas, email)
        }
        return Result.success()
    }

    private fun processar(aulas: QuerySnapshot, email: String) {
        val ctx = applicationContext
        val config = ctx.getSharedPreferences("config_aluno", Context.MODE_PRIVATE)
        val avisosAtivos = config.getBoolean("notificacoes_ativadas", true)
        val lembretesAtivos = config.getBoolean("lembrete_calendario", true)

        val prefs = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

        val formatoData = SimpleDateFormat("dd/MM/yyyy", Locale("pt", "BR"))
        val agora = Calendar.getInstance()
        val hoje = formatoData.format(agora.time)
        val hora = agora.get(Calendar.HOUR_OF_DAY)
        val minutosAgora = hora * 60 + agora.get(Calendar.MINUTE)
        val podeAvisarAgora = hora in HORA_INICIO until HORA_FIM && podeNotificar()

        val inicioDeHoje = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
        }.time

        // Primeira verificação deste aluno neste aparelho: só memoriza as aulas que já existem,
        // para não avisar de tudo de uma vez.
        val primeiraVez = prefs.getString(KEY_EMAIL_BASE, null) != email
        val conhecidas: MutableSet<String> =
            if (primeiraVez) mutableSetOf()
            else prefs.getStringSet(KEY_CONHECIDAS, emptySet())!!.toMutableSet()
        val avisadasDoDia: MutableSet<String> =
            if (primeiraVez) mutableSetOf()
            else prefs.getStringSet(KEY_AVISOS_DO_DIA, emptySet())!!.toMutableSet()

        // Limpa o que não vale mais: aulas apagadas e avisos de dias anteriores
        conhecidas.retainAll(aulas.documents.map { it.id }.toSet())
        avisadasDoDia.retainAll { it.endsWith("|$hoje") }

        val novas = mutableListOf<Aula>()
        val doDia = mutableListOf<Aula>()

        for (doc in aulas.documents) {
            val aula = Aula(
                id = doc.id,
                nome = doc.getString("nomeAula")?.trim().takeUnless { it.isNullOrEmpty() } ?: "Aula coletiva",
                data = doc.getString("data")?.trim().orEmpty(),
                horario = doc.getString("horario")?.trim().orEmpty(),
                sala = doc.getString("sala")?.trim().orEmpty()
            )
            val participantes = (doc.get("participantes") as? List<*>)
                ?.mapNotNull { it?.toString()?.trim() } ?: emptyList()
            val alunoInscrito = participantes.any { it.equals(email, ignoreCase = true) }

            // 1) Aula nova
            if (doc.id !in conhecidas) {
                val dataAula = runCatching { formatoData.parse(aula.data) }.getOrNull()
                val jaPassou = dataAula != null && dataAula.before(inicioDeHoje)
                when {
                    primeiraVez || !avisosAtivos || jaPassou || alunoInscrito -> conhecidas.add(doc.id)
                    podeAvisarAgora -> novas.add(aula)
                    // fora do horário (ou sem permissão): deixa para a próxima verificação
                }
            }

            // 2) Chegou o dia da aula em que o aluno está inscrito
            if (lembretesAtivos && alunoInscrito && aula.data == hoje) {
                val chave = "${doc.id}|$hoje"
                if (chave !in avisadasDoDia) {
                    val minutosAula = minutosDoHorario(aula.horario)
                    val jaComecou = minutosAula != null && minutosAula < minutosAgora
                    val aulaEmBreve = minutosAula != null && minutosAula - minutosAgora in 0..120
                    when {
                        jaComecou -> avisadasDoDia.add(chave) // já começou: não avisa mais
                        podeAvisarAgora || (aulaEmBreve && podeNotificar()) -> doDia.add(aula)
                    }
                }
            }
        }

        // Dispara as notificações
        if (novas.isNotEmpty()) {
            garantirCanal()
            if (novas.size == 1) {
                val aula = novas[0]
                mostrar(
                    id = "nova_${aula.id}".hashCode(),
                    titulo = "Nova aula coletiva!",
                    texto = "${descricao(aula)}. Toque para participar.",
                    pendingIntent = abrirListaDeAulas(aula.id.hashCode())
                )
            } else {
                mostrar(
                    id = ID_VARIAS_NOVAS,
                    titulo = "Novas aulas coletivas!",
                    texto = "${novas.size} novas aulas foram criadas. Toque para ver.",
                    pendingIntent = abrirListaDeAulas(ID_VARIAS_NOVAS)
                )
            }
            novas.forEach { conhecidas.add(it.id) }
        }

        for (aula in doDia) {
            garantirCanal()
            mostrar(
                id = "dia_${aula.id}".hashCode(),
                titulo = "Hoje tem aula coletiva!",
                texto = "Chegou o dia: ${descricao(aula)}.",
                pendingIntent = abrirHome("dia_${aula.id}".hashCode())
            )
            avisadasDoDia.add("${aula.id}|$hoje")
        }

        prefs.edit()
            .putString(KEY_EMAIL_BASE, email)
            .putStringSet(KEY_CONHECIDAS, conhecidas)
            .putStringSet(KEY_AVISOS_DO_DIA, avisadasDoDia)
            .apply()
    }

    // "Yoga — 15/05/2026 às 18:00, sala 3"
    private fun descricao(aula: Aula): String {
        val partes = mutableListOf<String>()
        if (aula.data.isNotEmpty() && aula.horario.isNotEmpty()) partes.add("${aula.data} às ${aula.horario}")
        else if (aula.data.isNotEmpty()) partes.add(aula.data)
        else if (aula.horario.isNotEmpty()) partes.add("às ${aula.horario}")
        if (aula.sala.isNotEmpty()) partes.add("sala ${aula.sala}")
        return if (partes.isEmpty()) aula.nome else "${aula.nome} — ${partes.joinToString(", ")}"
    }

    // "18:30" -> 1110 (minutos desde meia-noite)
    private fun minutosDoHorario(horario: String): Int? {
        val partes = horario.split(":")
        if (partes.size < 2) return null
        val h = partes[0].trim().toIntOrNull() ?: return null
        val m = partes[1].trim().toIntOrNull() ?: return null
        return h * 60 + m
    }

    private fun podeNotificar(): Boolean {
        val ctx = applicationContext
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS)
            != PackageManager.PERMISSION_GRANTED
        ) {
            return false
        }
        return NotificationManagerCompat.from(ctx).areNotificationsEnabled()
    }

    private fun garantirCanal() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val canal = NotificationChannel(
                CHANNEL_ID, "Notificações Aluno MoemaFit", NotificationManager.IMPORTANCE_DEFAULT
            ).apply { description = "Canal para lembretes do aluno" }
            val gerenciador = applicationContext.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            gerenciador.createNotificationChannel(canal)
        }
    }

    // Abre a Home e, por cima, a lista de aulas coletivas (o "voltar" cai na Home)
    private fun abrirListaDeAulas(codigo: Int): PendingIntent? {
        val ctx = applicationContext
        return TaskStackBuilder.create(ctx)
            .addNextIntent(Intent(ctx, HomeAlunoActivity::class.java))
            .addNextIntent(Intent(ctx, ParticiparAulaColetivaActivity::class.java))
            .getPendingIntent(codigo, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    }

    private fun abrirHome(codigo: Int): PendingIntent {
        val ctx = applicationContext
        val intent = Intent(ctx, HomeAlunoActivity::class.java)
        intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        return PendingIntent.getActivity(
            ctx, codigo, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    @SuppressLint("MissingPermission") // a permissão é conferida em podeNotificar()
    private fun mostrar(id: Int, titulo: String, texto: String, pendingIntent: PendingIntent?) {
        val notificacao = NotificationCompat.Builder(applicationContext, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_popup_reminder)
            .setContentTitle(titulo)
            .setContentText(texto)
            .setStyle(NotificationCompat.BigTextStyle().bigText(texto))
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()
        try {
            NotificationManagerCompat.from(applicationContext).notify(id, notificacao)
        } catch (e: SecurityException) {
            e.printStackTrace()
        }
    }
}
