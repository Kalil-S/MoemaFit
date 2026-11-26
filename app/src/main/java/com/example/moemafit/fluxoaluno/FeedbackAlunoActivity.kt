package com.example.moemafit.fluxoaluno

import android.net.Uri
import android.os.Bundle
import android.view.View
import android.widget.EditText
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.Toast
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import com.example.moemafit.FeedbackRepository
import com.example.moemafit.R
import com.google.android.material.button.MaterialButton
import kotlin.concurrent.thread

class FeedbackAlunoActivity : AppCompatActivity() {

    private var imagemUri: Uri? = null

    // Photo Picker do Android: não precisa pedir permissão de armazenamento
    private val escolherFoto = registerForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            imagemUri = uri
            findViewById<ImageView>(R.id.ivPreview).setImageURI(uri)
            findViewById<View>(R.id.areaPreview).visibility = View.VISIBLE
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_feedback_aluno)

        // Botão de voltar (seta superior) -> Fecha a tela e volta ao Menu Aluno
        findViewById<ImageButton>(R.id.btnVoltarFeedback).setOnClickListener {
            finish()
        }

        val etTitulo = findViewById<EditText>(R.id.etTituloFeedback)
        val etFeedback = findViewById<EditText>(R.id.etFeedback)
        val btnEnviar = findViewById<MaterialButton>(R.id.btnEnviarFeedback)

        // Anexar / remover foto
        findViewById<View>(R.id.btnAnexarFoto).setOnClickListener {
            escolherFoto.launch(
                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
            )
        }
        findViewById<View>(R.id.btnRemoverFoto).setOnClickListener {
            imagemUri = null
            findViewById<View>(R.id.areaPreview).visibility = View.GONE
        }

        // Ação do botão enviar
        btnEnviar.setOnClickListener {
            val titulo = etTitulo.text.toString().trim()
            val texto = etFeedback.text.toString().trim()

            if (titulo.isEmpty()) {
                Toast.makeText(this, "Informe o assunto do feedback", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            if (texto.isEmpty()) {
                Toast.makeText(this, "Escreva o seu feedback", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            btnEnviar.isEnabled = false
            btnEnviar.text = "Enviando..."
            enviar(titulo, texto, btnEnviar)
        }
    }

    private fun enviar(titulo: String, texto: String, btnEnviar: MaterialButton) {
        val uri = imagemUri

        // Redimensionar/comprimir a foto é pesado: faz fora da thread principal
        thread {
            val base64 = if (uri != null) FeedbackRepository.uriParaBase64(this, uri) else null

            runOnUiThread {
                if (uri != null && base64 == null) {
                    Toast.makeText(this, "Não foi possível processar a foto", Toast.LENGTH_LONG).show()
                    restaurarBotao(btnEnviar)
                    return@runOnUiThread
                }

                val sessao = getSharedPreferences("sessao", MODE_PRIVATE)
                FeedbackRepository.enviar(
                    alunoId = sessao.getString("id", null) ?: "desconhecido",
                    alunoNome = sessao.getString("nome", null) ?: "Aluno",
                    titulo = titulo,
                    descricao = texto,
                    imagemBase64 = base64,
                    onSucesso = {
                        Toast.makeText(this, "Feedback enviado com sucesso!", Toast.LENGTH_SHORT).show()
                        finish() // Retorna ao menu após enviar com sucesso
                    },
                    onErro = {
                        Toast.makeText(this, "Erro ao enviar: ${it.message}", Toast.LENGTH_LONG).show()
                        restaurarBotao(btnEnviar)
                    }
                )
            }
        }
    }

    private fun restaurarBotao(btn: MaterialButton) {
        btn.isEnabled = true
        btn.text = "Enviar"
    }
}
