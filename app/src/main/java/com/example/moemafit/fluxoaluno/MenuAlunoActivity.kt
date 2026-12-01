package com.example.moemafit.fluxoaluno

import android.app.Dialog
import android.content.Intent
import android.os.Bundle
import android.view.View
import android.view.ViewGroup
import android.view.Window
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.edit
import com.example.moemafit.R
import com.example.moemafit.fluxoprof.MainActivity

class MenuAlunoActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_menu_aluno)

        findViewById<View>(R.id.btnVoltar).setOnClickListener { finish() }

        // Redireciona para a tela de Perfil do Aluno
        findViewById<View>(R.id.itemPerfil).setOnClickListener {
            startActivity(Intent(this, PerfilAlunoActivity::class.java))
        }

        // Redireciona para a tela de Configurações do Aluno
        findViewById<View>(R.id.itemConfig).setOnClickListener {
            startActivity(Intent(this, ConfiguracoesAlunoActivity::class.java))
        }

        // Redireciona para a tela de Feedback do Aluno
        findViewById<View>(R.id.itemFeedback).setOnClickListener {
            startActivity(Intent(this, FeedbackAlunoActivity::class.java))
        }

        // Botão Sair - Abre o pop-up customizado do aluno
        findViewById<View>(R.id.itemSair).setOnClickListener {
            mostrarPopupSair()
        }
    }

    private fun mostrarPopupSair() {
        val dialog = Dialog(this)
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE)
        dialog.setContentView(R.layout.dialog_confirmar_sair_aluno)

        // Botão "Sim" -> Limpa a sessão, limpa o histórico e volta para o Login
        dialog.findViewById<View>(R.id.btnSimSairConta)?.setOnClickListener {
            dialog.dismiss()

            getSharedPreferences("sessao", MODE_PRIVATE).edit(commit = true) {
                clear()
            }

            LembreteAulaScheduler.parar(this) // para os avisos de aula deste aluno

            val intent = Intent(this, MainActivity::class.java)
            intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
            startActivity(intent)
            finish()
        }

        // Botão "Não" -> Apenas fecha o pop-up e permanece no menu do aluno
        dialog.findViewById<View>(R.id.btnNaoSairConta)?.setOnClickListener {
            dialog.dismiss()
        }

        dialog.show()
        dialog.window?.apply {
            setBackgroundDrawableResource(android.R.color.transparent)
            setLayout(
                (resources.displayMetrics.widthPixels * 0.85).toInt(),
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        }
    }
}