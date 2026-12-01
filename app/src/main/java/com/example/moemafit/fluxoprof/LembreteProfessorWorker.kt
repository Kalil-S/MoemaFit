package com.example.moemafit.fluxoprof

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
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.QuerySnapshot
import com.google.firebase.firestore.Source
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

/**
 * Roda em segundo plano (mesmo com o app fechado) e faz dois avisos para o professor:
 *  - Feedback/problema reportado por um aluno (novo documento em "feedbacks").
 *  - Dia de aula coletiva (aula ativa marcada para hoje).
 *
 * Só avisa se o interruptor correspondente estiver LIGADO em Configurações.
 * Atenção: na tela de Configurações os nomes das chaves são "desativar_*", mas o valor
 * gravado é true quando o interruptor está LIGADO (e o padrão é false = desligado).
 */
class LembreteProfessorWorker(context: Context, params: WorkerParameters) : Worker(context, params) {

    private data class Aula(
        val id: String,
        val nome: String,
        val data: String,
        val horario: String,
        val sala: String
    )

    private data class NovoFeedback(val id: String, val aluno: String, val titulo: String)

    companion object {
        const val PREFS = "lembretes_professor"
        private const val KEY_EMAIL_BASE = "email_base"
        private const val KEY_FEEDBACKS_CONHECIDOS = "feedbacks_conhecidos"
        private const val KEY_AVISOS_DO_DIA = "avisos_do_dia"

        private const val CHANNEL_ID = "moemafit_notificacoes" // mesmo canal da tela de Configurações
        private const val HORA_INICIO = 7  // não avisa antes das 07:00
        private const val HORA_FIM = 22    // nem a partir das 22:00
        private const val ID_VARIOS_FEEDBACKS = 4101

        // Evita avisos repetidos se duas verificações rodarem ao mesmo tempo
        private val trava = Any()
    }

    override fun doWork(): Result {
        val ctx = applicationContext

        // Só o professor logado recebe esses avisos
        val sessao = ctx.getSharedPreferences("sessao", Context.MODE_PRIVATE)
        val email = sessao.getString("professorEmail", null)?.trim().orEmpty()
        if (sessao.getString("tipoUsuario", null) != "professor" || email.isEmpty()) {
            return Result.success()
        }

        // Lê direto do servidor. Se estiver sem internet, tenta de novo no próximo ciclo.
        val (feedbacks, aulas) = try {
            val db = FirebaseFirestore.getInstance()
            Pair(
                Tasks.await(
                    db.collection("feedbacks")
                        .orderBy("criadoEm", Query.Direction.DESCENDING)
                        .limit(30)
                        .get(Source.SERVER)
                ),
                Tasks.await(
                    db.collection("AulasColetivas")
                        .whereEqualTo("ativa", true)
                        .get(Source.SERVER)
                )
            )
        } catch (e: Exception) {
            return Result.success()
        }

        synchronized(trava) {
            processar(feedbacks, aulas, email)
        }
        return Result.success()
    }

    private fun processar(feedbacks: QuerySnapshot, aulas: QuerySnapshot, email: String) {
        val ctx = applicationContext
        val config = ctx.getSharedPreferences("config", Context.MODE_PRIVATE)
        val feedbacksAtivos = config.getBoolean("desativar_feedbacks", false) // true = ligado
        val calendarioAtivo = config.getBoolean("desativar_calendario", false) // true = ligado

        val prefs = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

        val formatoData = SimpleDateFormat("dd/MM/yyyy", Locale("pt", "BR"))
        val agora = Calendar.getInstance()
        val hoje = formatoData.format(agora.time)
        val hora = agora.get(Calendar.HOUR_OF_DAY)
        val minutosAgora = hora * 60 + agora.get(Calendar.MINUTE)
        val podeAvisarAgora = hora in HORA_INICIO until HORA_FIM && podeNotificar()

        // Primeira verificação deste professor neste aparelho: só memoriza o que já existe,
        // para não avisar de tudo de uma vez.
        val primeiraVez = prefs.getString(KEY_EMAIL_BASE, null) != email
        val conhecidos: MutableSet<String> =
            if (primeiraVez) mutableSetOf()
            else prefs.getStringSet(KEY_FEEDBACKS_CONHECIDOS, emptySet())!!.toMutableSet()
        val avisadasDoDia: MutableSet<String> =
            if (primeiraVez) mutableSetOf()
            else prefs.getStringSet(KEY_AVISOS_DO_DIA, emptySet())!!.toMutableSet()

        // Limpa o que não vale mais: feedbacks fora da lista e avisos de dias anteriores
        conhecidos.retainAll(feedbacks.documents.map { it.id }.toSet())
        avisadasDoDia.retainAll { it.endsWith("|$hoje") }

        // 1) Feedbacks / problemas reportados
        val novos = mutableListOf<NovoFeedback>()
        for (doc in feedbacks.documents) {
            if (doc.id in conhecidos) continue
            val jaLido = doc.getBoolean("lido") == true
            when {
                primeiraVez || !feedbacksAtivos || jaLido -> conhecidos.add(doc.id)
                podeAvisarAgora -> novos.add(
                    NovoFeedback(
                        id = doc.id,
                        aluno = doc.getString("alunoNome")?.trim().takeUnless { it.isNullOrEmpty() } ?: "um aluno",
                        titulo = doc.getString("titulo")?.trim().orEmpty()
                    )
                )
                // fora do horário (ou sem permissão): deixa para a próxima verificação
            }
        }

        // 2) Dia de aula coletiva
        val doDia = mutableListOf<Aula>()
        if (calendarioAtivo) {
            for (doc in aulas.documents) {
                val data = doc.getString("data")?.trim().orEmpty()
                if (data != hoje) continue
                val chave = "${doc.id}|$hoje"
                if (chave in avisadasDoDia) continue

                val aula = Aula(
                    id = doc.id,
                    nome = doc.getString("nomeAula")?.trim().takeUnless { it.isNullOrEmpty() } ?: "Aula coletiva",
                    data = data,
                    horario = doc.getString("horario")?.trim().orEmpty(),
                    sala = doc.getString("sala")?.trim().orEmpty()
                )
                val minutosAula = minutosDoHorario(aula.horario)
                val jaComecou = minutosAula != null && minutosAula < minutosAgora
                val aulaEmBreve = minutosAula != null && minutosAula - minutosAgora in 0..120
                when {
                    jaComecou -> avisadasDoDia.add(chave) // já começou: não avisa mais
                    podeAvisarAgora || (aulaEmBreve && podeNotificar()) -> doDia.add(aula)
                }
            }
        }

        // Dispara as notificações
        if (novos.isNotEmpty()) {
            garantirCanal()
            if (novos.size == 1) {
                val fb = novos[0]
                mostrar(
                    id = "fb_${fb.id}".hashCode(),
                    titulo = "Novo feedback de ${fb.aluno}",
                    texto = if (fb.titulo.isNotEmpty()) "${fb.titulo}. Toque para ver." else "Toque para ver.",
                    pendingIntent = abrirListaDeFeedbacks(fb.id.hashCode())
                )
            } else {
                mostrar(
                    id = ID_VARIOS_FEEDBACKS,
                    titulo = "Novos feedbacks de alunos",
                    texto = "${novos.size} novos feedbacks foram enviados. Toque para ver.",
                    pendingIntent = abrirListaDeFeedbacks(ID_VARIOS_FEEDBACKS)
                )
            }
            novos.forEach { conhecidos.add(it.id) }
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
            .putStringSet(KEY_FEEDBACKS_CONHECIDOS, conhecidos)
            .putStringSet(KEY_AVISOS_DO_DIA, avisadasDoDia)
            .apply()
    }

    // "Yoga — 18:00, sala 3"
    private fun descricao(aula: Aula): String {
        val partes = mutableListOf<String>()
        if (aula.horario.isNotEmpty()) partes.add("às ${aula.horario}")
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
                CHANNEL_ID, "Notificações MoemaFit", NotificationManager.IMPORTANCE_DEFAULT
            ).apply { description = "Canal para lembretes de aulas e feedbacks" }
            val gerenciador = applicationContext.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            gerenciador.createNotificationChannel(canal)
        }
    }

    // Abre a Home e, por cima, a lista de feedbacks (o "voltar" cai na Home)
    private fun abrirListaDeFeedbacks(codigo: Int): PendingIntent? {
        val ctx = applicationContext
        return TaskStackBuilder.create(ctx)
            .addNextIntent(Intent(ctx, HomeProf::class.java))
            .addNextIntent(Intent(ctx, ListaFeedbacksActivity::class.java))
            .getPendingIntent(codigo, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    }

    private fun abrirHome(codigo: Int): PendingIntent {
        val ctx = applicationContext
        val intent = Intent(ctx, HomeProf::class.java)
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
