package com.example.moemafit.fluxoprof

import android.content.Context
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import java.util.concurrent.TimeUnit

/**
 * Liga e desliga os avisos do professor em segundo plano
 * (problema/feedback reportado e dia de aula coletiva).
 */
object LembreteProfessorScheduler {

    private const val TRABALHO_PERIODICO = "lembrete_professor_periodico"
    private const val TRABALHO_IMEDIATO = "lembrete_professor_imediato"

    private val restricoes = Constraints.Builder()
        .setRequiredNetworkType(NetworkType.CONNECTED) // precisa de internet para ler o Firestore
        .build()

    /** Agenda a verificação a cada 15 min (mínimo do Android) e faz uma verificação agora. */
    fun iniciar(context: Context) {
        val workManager = WorkManager.getInstance(context.applicationContext)

        val periodico = PeriodicWorkRequestBuilder<LembreteProfessorWorker>(15, TimeUnit.MINUTES)
            .setConstraints(restricoes)
            .build()
        workManager.enqueueUniquePeriodicWork(
            TRABALHO_PERIODICO,
            ExistingPeriodicWorkPolicy.KEEP, // se já está agendado, não duplica
            periodico
        )

        val imediato = OneTimeWorkRequestBuilder<LembreteProfessorWorker>()
            .setConstraints(restricoes)
            .build()
        workManager.enqueueUniqueWork(TRABALHO_IMEDIATO, ExistingWorkPolicy.KEEP, imediato)
    }

    /** Usado ao sair da conta: para os avisos e apaga o que ficou memorizado. */
    fun parar(context: Context) {
        val workManager = WorkManager.getInstance(context.applicationContext)
        workManager.cancelUniqueWork(TRABALHO_PERIODICO)
        workManager.cancelUniqueWork(TRABALHO_IMEDIATO)
        context.getSharedPreferences(LembreteProfessorWorker.PREFS, Context.MODE_PRIVATE)
            .edit().clear().apply()
    }
}
