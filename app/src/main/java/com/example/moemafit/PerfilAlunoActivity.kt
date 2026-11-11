package com.example.moemafit

import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.ImageButton
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.google.android.material.card.MaterialCardView
import com.google.firebase.firestore.FirebaseFirestore

class PerfilAlunoActivity : AppCompatActivity() {

    private val db = FirebaseFirestore.getInstance()

    private lateinit var tvNome: TextView
    private lateinit var tvEmail: TextView
    private lateinit var tvObjetivo: TextView
    private lateinit var tvPeso: TextView
    private lateinit var tvValidade: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_perfil_aluno)

        tvNome = findViewById(R.id.tvNomeAluno)
        tvEmail = findViewById(R.id.tvEmailAluno)
        tvObjetivo = findViewById(R.id.tvObjetivo)
        tvPeso = findViewById(R.id.tvPeso)
        tvValidade = findViewById(R.id.tvValidade)

        // Botão de voltar (seta superior esquerda)
        findViewById<ImageButton>(R.id.btn_voltar_perfil)?.setOnClickListener {
            finish()
        }


        findViewById<View>(R.id.tvTituloHistorico).visibility = View.GONE
        findViewById<MaterialCardView>(R.id.cardFichaPerfil).apply {
            visibility = View.GONE
            setOnClickListener {
                startActivity(Intent(this@PerfilAlunoActivity, MinhaFichaAlunoActivity::class.java))
            }
        }

        // Valores neutros enquanto carrega (nada de dados de exemplo)
        tvNome.text = ""
        tvEmail.text = ""
        tvObjetivo.text = "—"
        tvPeso.text = "—"
        tvValidade.text = "—"

        carregarPerfil()
    }

    private fun carregarPerfil() {
        val alunoId = SessionManager.getAlunoId(this)
        if (alunoId == null) {
            // Sem sessão: volta para o login
            val intent = Intent(this, MainActivity::class.java)
            intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
            startActivity(intent)
            finish()
            return
        }

        db.collection("Alunos").document(alunoId).get()
            .addOnSuccessListener { doc ->
                if (!doc.exists()) {
                    Toast.makeText(this, "Perfil não encontrado", Toast.LENGTH_SHORT).show()
                    return@addOnSuccessListener
                }

                tvNome.text = doc.getString("Nome") ?: ""
                tvEmail.text = doc.getString("Email") ?: ""

                // Campos que o professor ainda não preenche no pré-cadastro.
                // Se um dia existirem no documento, já aparecem aqui.
                tvObjetivo.text = doc.getString("Objetivo")?.takeIf { it.isNotBlank() } ?: "—"
                tvPeso.text = doc.get("Peso")?.toString()?.takeIf { it.isNotBlank() }
                    ?.let { "$it kg" } ?: "—"
            }
            .addOnFailureListener { e ->
                Toast.makeText(this, "Erro ao carregar perfil: ${e.message}", Toast.LENGTH_SHORT).show()
            }
    }
}