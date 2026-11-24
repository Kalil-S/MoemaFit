package com.example.moemafit.fluxoprof

import android.content.Intent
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
import com.google.android.material.card.MaterialCardView
import com.google.firebase.Timestamp
import com.google.firebase.firestore.FirebaseFirestore
import java.text.SimpleDateFormat
import java.util.Locale

class HistoricoFichasProfessorActivity : AppCompatActivity() {

    private val db = FirebaseFirestore.getInstance()
    private val formato = SimpleDateFormat("dd/MM/yyyy", Locale("pt", "BR"))

    private lateinit var containerCards: LinearLayout
    private lateinit var txtListaVazia: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_historico_fichas_professor)

        containerCards = findViewById(R.id.container_cards)
        txtListaVazia = findViewById(R.id.txt_lista_vazia)

        findViewById<ImageButton>(R.id.btn_voltar_detalhes_coletiva).setOnClickListener {
            finish()
        }
    }

    // Recarrega sempre que a tela volta a aparecer (depois de reativar, excluir ou criar ficha)
    override fun onResume() {
        super.onResume()
        carregarFichas()
    }

    private fun carregarFichas() {
        val professorId = getSharedPreferences("sessao", MODE_PRIVATE)
            .getString("professorId", null)
        if (professorId == null) {
            Toast.makeText(this, "Faça login para ver o histórico.", Toast.LENGTH_SHORT).show()
            finish()
            return
        }

        // Busca em TODAS as subcoleções "Fichas" (Alunos/{id}/Fichas) só as deste professor
        db.collectionGroup("Fichas")
            .whereEqualTo("professorId", professorId)
            .get()
            .addOnSuccessListener { resultado ->
                containerCards.removeAllViews()

                // Mais recentes primeiro (ordenado aqui para não exigir índice composto)
                val fichas = resultado.documents.sortedByDescending {
                    it.getTimestamp("dataCriacao")?.seconds ?: 0L
                }

                txtListaVazia.visibility = if (fichas.isEmpty()) View.VISIBLE else View.GONE

                for (doc in fichas) {
                    val item = LayoutInflater.from(this)
                        .inflate(R.layout.item_ficha_historico, containerCards, false)

                    val alunoNome = doc.getString("alunoNome") ?: "-"
                    val nomeFicha = doc.getString("nomeFicha")?.ifBlank { null }
                        ?: "Ficha de $alunoNome"
                    val ativa = doc.getBoolean("ativa") ?: false
                    val alterada = doc.getTimestamp("dataAlteracao")

                    item.findViewById<TextView>(R.id.txtNomeFicha).text = nomeFicha
                    item.findViewById<TextView>(R.id.txtAluno).text = "Aluno: $alunoNome"
                    item.findViewById<TextView>(R.id.txtEmail).text =
                        "E-mail: ${doc.getString("alunoEmail") ?: "-"}"
                    item.findViewById<TextView>(R.id.txtCriada).text =
                        "Criada: ${formatar(doc.getTimestamp("dataCriacao"))}"

                    val txtAlterada = item.findViewById<TextView>(R.id.txtAlterada)
                    if (alterada != null) {
                        txtAlterada.text = "Alterada: ${formatar(alterada)}"
                        txtAlterada.visibility = View.VISIBLE
                    } else {
                        txtAlterada.visibility = View.GONE
                    }

                    // Badge ATIVA / INATIVA
                    val badge = item.findViewById<MaterialCardView>(R.id.badgeStatus)
                    val txtStatus = item.findViewById<TextView>(R.id.txtStatus)
                    if (ativa) {
                        txtStatus.text = "ATIVA"
                        txtStatus.setTextColor(Color.parseColor("#1E8E3E"))
                        badge.setCardBackgroundColor(Color.parseColor("#E6F4EA"))
                    } else {
                        txtStatus.text = "INATIVA"
                        txtStatus.setTextColor(Color.parseColor("#555555"))
                        badge.setCardBackgroundColor(Color.parseColor("#F1F3F4"))
                    }

                    // A ficha está dentro do aluno, então enviamos o CAMINHO completo do documento
                    item.findViewById<MaterialCardView>(R.id.cardFicha).setOnClickListener {
                        val intent = Intent(this, DetalhesFichaHistoricoActivity::class.java)
                        intent.putExtra("FICHA_PATH", doc.reference.path)
                        startActivity(intent)
                    }

                    containerCards.addView(item)
                }
            }
            .addOnFailureListener { e ->
                Toast.makeText(this, "Erro ao carregar fichas: ${e.message}", Toast.LENGTH_LONG).show()
            }
    }

    private fun formatar(ts: Timestamp?): String =
        if (ts == null) "-" else formato.format(ts.toDate())
}