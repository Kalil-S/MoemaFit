package com.example.moemafit

import android.app.Dialog
import android.os.Bundle
import android.view.View
import android.view.ViewGroup
import android.widget.ImageButton
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import com.google.android.material.card.MaterialCardView

class DetalhesFeedbackActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_detalhe_feedback_prof)

        val btnVoltar = findViewById<ImageButton>(R.id.btn_voltar_detalhes_coletiva)
        btnVoltar.setOnClickListener {
            finish()
        }

        // Dados do feedback escolhido na lista
        findViewById<TextView>(R.id.tvDataDetalhe).text = intent.getStringExtra("data") ?: ""
        findViewById<TextView>(R.id.tvTituloDetalhe).text = "Feedback"
        findViewById<TextView>(R.id.tvAutorDetalhe).text = intent.getStringExtra("autor") ?: ""
        findViewById<TextView>(R.id.tvTextoDetalhe).text = intent.getStringExtra("texto") ?: ""

        // O aluno ainda não envia foto, então a área de anexo fica escondida
        findViewById<View>(R.id.tvTituloAnexo).visibility = View.GONE
        val cardAnexo = findViewById<MaterialCardView>(R.id.card_anexo_imagem)
        cardAnexo.visibility = View.GONE
        cardAnexo.setOnClickListener {
            abrirImagemExpandida()
        }
    }

    private fun abrirImagemExpandida() {
        val dialog = Dialog(this, android.R.style.Theme_Black_NoTitleBar_Fullscreen)
        dialog.setContentView(R.layout.dialog_imagem_expandida)

        dialog.window?.setBackgroundDrawableResource(android.R.color.transparent)
        dialog.window?.setLayout(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.MATCH_PARENT
        )

        val btnFechar = dialog.findViewById<ImageButton>(R.id.btn_fechar_imagem)
        btnFechar.setOnClickListener {
            dialog.dismiss()
        }

        dialog.show()
    }
}