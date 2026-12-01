package com.example.moemafit.fluxoprof

import android.os.Bundle
import android.view.View
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.example.moemafit.R
import com.google.android.material.button.MaterialButton
import com.google.android.material.textfield.TextInputEditText
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore

class RedefinirSenhaActivity : AppCompatActivity() {

    private val db = FirebaseFirestore.getInstance()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_redefinir_senha)

        val edtSenhaAtual = findViewById<TextInputEditText>(R.id.edtSenhaAtual)
        val edtSenhaNova = findViewById<TextInputEditText>(R.id.edtSenhaNova)
        val btnSalvar = findViewById<MaterialButton>(R.id.btnSalvar)

        findViewById<View>(R.id.btnVoltar).setOnClickListener { finish() }

        btnSalvar.setOnClickListener {
            val senhaAtual = edtSenhaAtual.text.toString().trim()
            val novaSenha = edtSenhaNova.text.toString().trim()

            if (senhaAtual.isEmpty() || novaSenha.isEmpty()) {
                Toast.makeText(this, "Preencha a senha atual e a nova senha.", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            if (novaSenha.length < 2) {
                Toast.makeText(this, "A nova senha deve ter pelo menos 2 caracteres.", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            if (novaSenha == senhaAtual) {
                Toast.makeText(this, "A nova senha deve ser diferente da senha atual.", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            val sessao = getSharedPreferences("sessao", MODE_PRIVATE)
            val professorId = sessao.getString("professorId", null)
            val emailLogado = intent.getStringExtra("EMAIL")
                ?: sessao.getString("professorEmail", null)

            if (professorId.isNullOrBlank() && emailLogado.isNullOrBlank()) {
                Toast.makeText(this, "Sessão expirada. Faça login novamente.", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            btnSalvar.isEnabled = false
            btnSalvar.text = "Salvando..."

            if (!professorId.isNullOrBlank()) {
                db.collection("Professor").document(professorId).get()
                    .addOnSuccessListener { doc ->
                        if (doc.exists()) {
                            validarEAtualizarSenha(doc, senhaAtual, novaSenha, btnSalvar)
                        } else {
                            buscarPorEmail(emailLogado, senhaAtual, novaSenha, btnSalvar)
                        }
                    }
                    .addOnFailureListener { e ->
                        restaurarBotao(btnSalvar)
                        Toast.makeText(this, "Erro ao conectar com o banco: ${e.message}", Toast.LENGTH_LONG).show()
                    }
            } else {
                buscarPorEmail(emailLogado, senhaAtual, novaSenha, btnSalvar)
            }
        }
    }

    private fun buscarPorEmail(
        email: String?,
        senhaAtual: String,
        novaSenha: String,
        btnSalvar: MaterialButton
    ) {
        if (email.isNullOrBlank()) {
            restaurarBotao(btnSalvar)
            Toast.makeText(this, "Cadastro do professor não encontrado.", Toast.LENGTH_SHORT).show()
            return
        }

        db.collection("Professor")
            .whereEqualTo("email", email)
            .limit(1)
            .get()
            .addOnSuccessListener { docs ->
                val doc = docs.documents.firstOrNull()
                if (doc == null) {
                    restaurarBotao(btnSalvar)
                    Toast.makeText(this, "Cadastro do professor não encontrado.", Toast.LENGTH_SHORT).show()
                } else {
                    validarEAtualizarSenha(doc, senhaAtual, novaSenha, btnSalvar)
                }
            }
            .addOnFailureListener { e ->
                restaurarBotao(btnSalvar)
                Toast.makeText(this, "Erro ao conectar com o banco: ${e.message}", Toast.LENGTH_LONG).show()
            }
    }

    private fun validarEAtualizarSenha(
        doc: DocumentSnapshot,
        senhaAtual: String,
        novaSenha: String,
        btnSalvar: MaterialButton
    ) {
        val senhaSalva = doc.getString("senha") ?: doc.getString("Senha").orEmpty()
        if (senhaSalva != senhaAtual) {
            restaurarBotao(btnSalvar)
            Toast.makeText(this, "Senha atual incorreta.", Toast.LENGTH_SHORT).show()
            return
        }

        val campoSenha = if (doc.contains("Senha")) "Senha" else "senha"
        doc.reference.update(campoSenha, novaSenha)
            .addOnSuccessListener {
                Toast.makeText(this, "Senha redefinida com sucesso!", Toast.LENGTH_SHORT).show()
                finish()
            }
            .addOnFailureListener { e ->
                restaurarBotao(btnSalvar)
                Toast.makeText(this, "Erro ao salvar senha: ${e.message}", Toast.LENGTH_LONG).show()
            }
    }

    private fun restaurarBotao(btnSalvar: MaterialButton) {
        btnSalvar.isEnabled = true
        btnSalvar.text = "Salvar Nova Senha"
    }
}