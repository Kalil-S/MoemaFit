package com.example.moemafit.fluxoprof

import android.content.Intent
import android.content.res.ColorStateList
import android.graphics.Color
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.widget.ImageButton
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.example.moemafit.R
import com.google.android.material.button.MaterialButton
import com.google.android.material.card.MaterialCardView
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import java.text.SimpleDateFormat
import java.util.Locale

class PerfilAlunoAchadoActivity : AppCompatActivity() {

    private val db = FirebaseFirestore.getInstance()

    private lateinit var txtNome: TextView
    private lateinit var txtEmail: TextView
    private lateinit var txtObjetivo: TextView
    private lateinit var txtPeso: TextView
    private lateinit var txtValidade: TextView

    private lateinit var containerFichas: LinearLayout
    private lateinit var cardEmptyState: MaterialCardView
    private lateinit var btnNovaFicha: MaterialButton

    private var alunoId: String? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_aluno_achado)

        txtNome = findViewById(R.id.txt_nome_perfil)
        txtEmail = findViewById(R.id.txt_email_perfil)
        txtObjetivo = findViewById(R.id.txt_objetivo_perfil)
        txtPeso = findViewById(R.id.txt_peso_perfil)
        txtValidade = findViewById(R.id.txt_validade_perfil)

        containerFichas = findViewById(R.id.container_fichas)
        cardEmptyState = findViewById(R.id.card_empty_state_fichas)
        btnNovaFicha = findViewById(R.id.btn_nova_ficha)

        findViewById<ImageButton>(R.id.btn_voltar_detalhes_coletiva).setOnClickListener { finish() }

        findViewById<MaterialButton>(R.id.btn_criar_ficha_empty).setOnClickListener {
            startActivity(Intent(this, CriarFicha::class.java))
        }
        btnNovaFicha.setOnClickListener {
            startActivity(Intent(this, CriarFicha::class.java))
        }

        alunoId = intent.getStringExtra("ALUNO_ID")
        if (alunoId == null) {
            Toast.makeText(this, "Erro ao recuperar dados do aluno.", Toast.LENGTH_SHORT).show()
            finish()
        }
    }

    // Recarrega ao voltar de CriarFicha ou da tela da ficha
    override fun onResume() {
        super.onResume()
        alunoId?.let {
            carregarDadosDoAluno(it)
            carregarFichas(it)
        }
    }

    private fun carregarDadosDoAluno(id: String) {
        db.collection("Alunos").document(id).get()
            .addOnSuccessListener { document ->
                if (document != null && document.exists()) {
                    txtNome.text = document.getString("Nome") ?: "Nome não informado"
                    txtEmail.text = document.getString("Email") ?: "Email não informado"
                }
            }
            .addOnFailureListener {
                Toast.makeText(this, "Erro ao conectar com o banco de dados.", Toast.LENGTH_SHORT).show()
            }
    }

    // Lista todas as fichas, da mais nova para a mais antiga. A primeira é a ativa.
    private fun carregarFichas(id: String) {
        db.collection("Alunos")
            .document(id)
            .collection("Fichas")
            .orderBy("dataCriacao", Query.Direction.DESCENDING)
            .get()
            .addOnSuccessListener { fichas ->
                containerFichas.removeAllViews()

                if (fichas.isEmpty) {
                    preencherResumo(null)
                    containerFichas.visibility = View.GONE
                    btnNovaFicha.visibility = View.GONE
                    cardEmptyState.visibility = View.VISIBLE
                    return@addOnSuccessListener
                }

                containerFichas.visibility = View.VISIBLE
                btnNovaFicha.visibility = View.VISIBLE
                cardEmptyState.visibility = View.GONE

                preencherResumo(fichas.documents[0])

                val inflater = LayoutInflater.from(this)
                val formato = SimpleDateFormat("dd/MM/yyyy", Locale.getDefault())

                fichas.documents.forEachIndexed { indice, ficha ->
                    val ativa = indice == 0
                    val item = inflater.inflate(R.layout.item_ficha_professor, containerFichas, false)

                    item.findViewById<TextView>(R.id.txtNomeFichaItem).text =
                        ficha.getString("nomeFicha")?.takeIf { it.isNotBlank() } ?: "Ficha sem nome"

                    val criada = ficha.getTimestamp("dataCriacao")?.toDate()?.let { formato.format(it) } ?: "--"
                    val validade = ficha.getString("validade")?.takeIf { it.isNotBlank() } ?: "--"
                    item.findViewById<TextView>(R.id.txtDatasFichaItem).text =
                        "Criada em $criada  •  Validade: $validade"

                    item.findViewById<TextView>(R.id.txtStatusFichaItem).apply {
                        text = if (ativa) "Ativa" else "Inativa"
                        backgroundTintList = ColorStateList.valueOf(
                            Color.parseColor(if (ativa) "#1E8E3E" else "#9E9E9E")
                        )
                    }

                    item.setOnClickListener {
                        val intent = Intent(this, FichaAlunoAchadoActivity::class.java)
                        intent.putExtra("ALUNO_ID", id)
                        intent.putExtra("FICHA_ID", ficha.id)
                        startActivity(intent)
                    }

                    containerFichas.addView(item)
                }
            }
            .addOnFailureListener { e ->
                Toast.makeText(this, "Erro ao buscar fichas: ${e.message}", Toast.LENGTH_SHORT).show()
            }
    }

    // Objetivo, peso e validade vêm da ficha ativa
    private fun preencherResumo(fichaAtiva: DocumentSnapshot?) {
        if (fichaAtiva == null) {
            txtObjetivo.text = "--"
            txtPeso.text = "--"
            txtValidade.text = "--"
            return
        }

        txtObjetivo.text = fichaAtiva.getString("objetivo")?.takeIf { it.isNotBlank() } ?: "--"
        txtValidade.text = fichaAtiva.getString("validade")?.takeIf { it.isNotBlank() } ?: "--"

        val peso = fichaAtiva.getDouble("pesoAluno") ?: 0.0
        txtPeso.text = if (peso > 0) {
            val texto = if (peso % 1.0 == 0.0) peso.toInt().toString() else peso.toString().replace('.', ',')
            "$texto kg"
        } else "--"
    }
}