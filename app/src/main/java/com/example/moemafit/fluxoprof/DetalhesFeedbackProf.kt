package com.example.moemafit.fluxoprof

import android.app.Dialog
import android.graphics.Bitmap
import android.os.Bundle
import android.view.View
import android.view.ViewGroup
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.example.moemafit.FeedbackRepository
import com.example.moemafit.Feedback
import com.example.moemafit.R
import com.example.moemafit.formatarDataCompleta
import com.google.android.material.card.MaterialCardView

class DetalhesFeedbackActivity : AppCompatActivity() {

    private var imagemCarregada: Bitmap? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_detalhe_feedback_prof)

        findViewById<ImageButton>(R.id.btn_voltar_detalhes_coletiva).setOnClickListener { finish() }

        val id = intent.getStringExtra(EXTRA_FEEDBACK_ID)
        if (id == null) {
            Toast.makeText(this, "Feedback não encontrado", Toast.LENGTH_SHORT).show()
            finish()
            return
        }

        findViewById<MaterialCardView>(R.id.card_anexo_imagem).setOnClickListener {
            imagemCarregada?.let { abrirImagemExpandida(it) }
        }

        FeedbackRepository.buscar(
            id,
            onResultado = { fb ->
                if (fb == null) {
                    Toast.makeText(this, "Feedback não encontrado", Toast.LENGTH_SHORT).show()
                    finish()
                    return@buscar
                }
                mostrar(fb)
                if (!fb.lido) FeedbackRepository.marcarComoLido(fb.id)
            },
            onErro = {
                Toast.makeText(this, "Erro ao carregar: ${it.message}", Toast.LENGTH_LONG).show()
            }
        )
    }

    private fun mostrar(fb: Feedback) {
        findViewById<TextView>(R.id.tv_det_data).text = formatarDataCompleta(fb.criadoEm)
        findViewById<TextView>(R.id.tv_det_titulo).text = fb.titulo.ifBlank { "(sem assunto)" }
        findViewById<TextView>(R.id.tv_det_autor).text = fb.alunoNome
        findViewById<TextView>(R.id.tv_det_mensagem).text = fb.descricao


        if (fb.temAnexo) {
            findViewById<View>(R.id.area_anexo).visibility = View.VISIBLE
            FeedbackRepository.buscarImagem(fb.id) { bmp ->
                if (bmp != null) {
                    imagemCarregada = bmp
                    findViewById<ImageView>(R.id.iv_det_anexo).setImageBitmap(bmp)
                } else {
                    Toast.makeText(this, "Não foi possível carregar a foto", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    private fun abrirImagemExpandida(bitmap: Bitmap) {
        val dialog = Dialog(this, android.R.style.Theme_Black_NoTitleBar_Fullscreen)
        dialog.setContentView(R.layout.dialog_imagem_expandida)

        dialog.window?.setBackgroundDrawableResource(android.R.color.transparent)
        dialog.window?.setLayout(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.MATCH_PARENT
        )

        dialog.findViewById<ImageView>(R.id.iv_imagem_expandida).setImageBitmap(bitmap)
        dialog.findViewById<ImageButton>(R.id.btn_fechar_imagem).setOnClickListener {
            dialog.dismiss()
        }

        dialog.show()
    }

    companion object {
        const val EXTRA_FEEDBACK_ID = "feedback_id"
    }
}
