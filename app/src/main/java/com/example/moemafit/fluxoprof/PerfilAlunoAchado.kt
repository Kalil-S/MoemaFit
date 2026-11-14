package com.example.moemafit.fluxoprof

import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.ImageButton
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import com.example.moemafit.fluxoaluno.FichaAlunoAchadoActivity
import com.example.moemafit.R
import com.google.android.material.button.MaterialButton
import com.google.android.material.card.MaterialCardView
import com.google.firebase.firestore.FirebaseFirestore

class PerfilAlunoAchadoActivity : AppCompatActivity() {

    private val db = FirebaseFirestore.getInstance()

    private lateinit var txtNome: TextView
    private lateinit var txtEmail: TextView
    private lateinit var txtObjetivo: TextView
    private lateinit var txtPeso: TextView
    private lateinit var txtValidade: TextView

    private lateinit var cardFicha: MaterialCardView
    private lateinit var cardEmptyState: MaterialCardView

    private var alunoId: String? = null

    private val fichaLauncher = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if (result.resultCode == RESULT_OK && result.data?.getBooleanExtra("ficha_excluida", false) == true) {
            mostrarSemFicha()
        }
    }

    private val criarFichaLauncher = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if (result.resultCode == RESULT_OK && result.data?.getBooleanExtra("ficha_criada", false) == true) {
            mostrarComFicha()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_aluno_achado)

        txtNome = findViewById(R.id.txt_nome_perfil)
        txtEmail = findViewById(R.id.txt_email_perfil)
        txtObjetivo = findViewById(R.id.txt_objetivo_perfil)
        txtPeso = findViewById(R.id.txt_peso_perfil)
        txtValidade = findViewById(R.id.txt_validade_perfil)

        cardFicha = findViewById(R.id.card_ficha_ativa)
        cardEmptyState = findViewById(R.id.card_empty_state_fichas)

        findViewById<ImageButton>(R.id.btn_voltar_detalhes_coletiva).setOnClickListener {
            finish()
        }

        cardFicha.setOnClickListener {
            fichaLauncher.launch(Intent(this, FichaAlunoAchadoActivity::class.java))
        }

        findViewById<MaterialButton>(R.id.btn_criar_ficha_empty).setOnClickListener {
            criarFichaLauncher.launch(Intent(this, CriarFicha::class.java))
        }

        // Recupera o ID do aluno passado pela tela de busca
        alunoId = intent.getStringExtra("ALUNO_ID")

        if (alunoId != null) {
            carregarDadosDoAluno(alunoId!!)
        } else {
            Toast.makeText(this, "Erro ao recuperar dados do aluno.", Toast.LENGTH_SHORT).show()
            finish()
        }
    }

    private fun carregarDadosDoAluno(id: String) {
        db.collection("Alunos").document(id).get()
            .addOnSuccessListener { document ->
                if (document != null && document.exists()) {
                    txtNome.text = document.getString("Nome") ?: "Nome não informado"
                    txtEmail.text = document.getString("Email") ?: "Email não informado"

                    // Puxa dados físicos/metas (se estiver vazio no banco, deixa "--")
                    val objetivo = document.getString("Objetivo")
                    val peso = document.getString("Peso")
                    val validade = document.getString("Validade")

                    txtObjetivo.text = if (objetivo.isNullOrEmpty()) "--" else objetivo
                    txtPeso.text = if (peso.isNullOrEmpty()) "--" else peso
                    txtValidade.text = if (validade.isNullOrEmpty()) "--" else validade

                    val temFicha = document.getBoolean("temFichaAtiva") ?: false

                    if (temFicha) {
                        mostrarComFicha()
                    } else {
                        mostrarSemFicha()
                    }
                }
            }
            .addOnFailureListener {
                Toast.makeText(this, "Erro ao conectar com o banco de dados.", Toast.LENGTH_SHORT).show()
            }
    }

    private fun mostrarSemFicha() {
        cardFicha.visibility = View.GONE
        cardEmptyState.visibility = View.VISIBLE
    }

    private fun mostrarComFicha() {
        cardFicha.visibility = View.VISIBLE
        cardEmptyState.visibility = View.GONE
    }
}