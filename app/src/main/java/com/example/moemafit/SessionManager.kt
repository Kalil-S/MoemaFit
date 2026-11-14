package com.example.moemafit

import android.content.Context
import androidx.core.content.edit

object SessionManager {
    private const val PREFS_NAME = "moemafit_session"

    fun salvarUsuario(context: Context, id: String, tipo: String) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit {
                putString("user_id", id)
                    .putString("user_tipo", tipo)
            }
    }

    fun getUserId(context: Context): String? =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString("user_id", null)

    fun limpar(context: Context) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit {
                clear()
            }
    }
}