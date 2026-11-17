package com.example.moemafit

import android.content.Context

object SessionManager {

    private const val PREFS = "sessao_moemafit"
    private const val KEY_ALUNO_ID = "aluno_id"

    fun salvarAluno(context: Context, alunoId: String) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_ALUNO_ID, alunoId)
            .apply()
    }

    fun getAlunoId(context: Context): String? =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(KEY_ALUNO_ID, null)

    fun limpar(context: Context) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .clear()
            .apply()
    }
}