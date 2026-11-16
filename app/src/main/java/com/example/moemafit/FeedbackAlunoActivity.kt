package com.example.moemafit

import android.os.Bundle
import android.util.Log
import android.widget.EditText
import android.widget.ImageButton
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.google.android.material.button.MaterialButton
import com.google.firebase.Timestamp
import com.google.firebase.firestore.FirebaseFirestore

class FeedbackAlunoActivity : AppCompatActivity() {

    private val db = FirebaseFirestore.getInstance()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_feedback_aluno)

        // Botão de voltar (seta superior) -> Fecha a tela e volta ao Menu Aluno
        findViewById<ImageButton>(R.id.btnVoltarFeedback).setOnClickListener {
            finish()
        }

        val etFeedback = findViewById<EditText>(R.id.etFeedback)
        val btnEnviar = findViewById<MaterialButton>(R.id.btnEnviarFeedback)

        // Ação do botão enviar: grava o feedback no Firestore (coleção "Feedbacks")
        btnEnviar.setOnClickListener {
            val texto = etFeedback.text.toString().trim()

            if (texto.isEmpty()) {
                Toast.makeText(this, "Escreva seu feedback antes de enviar", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            // Quem enviou: lê o aluno guardado no login (se não houver, fica "Aluno")
            val prefs = getSharedPreferences("sessao_moemafit", MODE_PRIVATE)
            val nomeAluno = prefs.getString("aluno_nome", null)?.takeIf { it.isNotBlank() } ?: "Aluno"
            val alunoId = prefs.getString("aluno_id", null) ?: ""

            val feedback = hashMapOf(
                "texto" to texto,
                "nomeAluno" to nomeAluno,
                "alunoId" to alunoId,
                "data" to Timestamp.now()
            )

            btnEnviar.isEnabled = false // evita enviar duas vezes
            db.collection("Feedbacks").add(feedback)
                .addOnSuccessListener {
                    Toast.makeText(this, "Feedback enviado com sucesso!", Toast.LENGTH_SHORT).show()
                    finish()
                }
                .addOnFailureListener { e ->
                    btnEnviar.isEnabled = true
                    Log.e("MoemaFit", "Erro ao enviar feedback", e)
                    Toast.makeText(this, "Erro ao enviar: ${e.message}", Toast.LENGTH_LONG).show()
                }
        }
    }
}