package com.example.moemafit.fluxoprof

import android.app.Dialog
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.ImageButton
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.example.moemafit.R
import com.google.android.material.button.MaterialButton
import com.google.android.material.card.MaterialCardView
import com.google.firebase.firestore.CollectionReference
import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import java.util.Locale

class FichaAlunoAchadoActivity : AppCompatActivity() {

    private lateinit var fichasRef: CollectionReference
    private lateinit var ref: DocumentReference

    private var alunoId = ""
    private var fichaId = ""
    private var fichaEstaAtiva = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_ficha_aluno_achado)

        val aluno = intent.getStringExtra("ALUNO_ID").orEmpty()
        val ficha = intent.getStringExtra("FICHA_ID").orEmpty()
        if (aluno.isBlank() || ficha.isBlank()) {
            Toast.makeText(this, "Ficha não encontrada.", Toast.LENGTH_SHORT).show()
            finish()
            return
        }
        alunoId = aluno
        fichaId = ficha

        fichasRef = FirebaseFirestore.getInstance()
            .collection("Alunos").document(alunoId).collection("Fichas")
        ref = fichasRef.document(fichaId)

        findViewById<ImageButton>(R.id.btn_voltar_detalhes_coletiva)?.setOnClickListener {
            finish()
        }

        findViewById<MaterialButton>(R.id.btn_editar)?.setOnClickListener {
            val intent = Intent(this, EditarFichaActivity::class.java).apply {
                putExtra("ALUNO_ID", alunoId)
                putExtra("FICHA_ID", fichaId)
            }
            startActivity(intent)
        }

        findViewById<MaterialButton>(R.id.btn_excluir)?.setOnClickListener {
            abrirDialogExcluir()
        }
    }

    override fun onResume() {
        super.onResume()
        if (::ref.isInitialized) carregarFicha()
    }

    private fun carregarFicha() {
        ref.get()
            .addOnSuccessListener { doc ->
                if (!doc.exists()) {
                    Toast.makeText(this, "Esta ficha não existe mais.", Toast.LENGTH_SHORT).show()
                    finish()
                    return@addOnSuccessListener
                }

                try {
                    findViewById<TextView>(R.id.txt_titulo_ficha)?.text =
                        doc.get("nomeFicha")?.toString()?.takeIf { it.isNotBlank() } ?: "Ficha"

                    findViewById<TextView>(R.id.txt_objetivo)?.text =
                        "Objetivo: ${doc.get("objetivo")?.toString()?.takeIf { it.isNotBlank() } ?: "-"}"

                    val peso = (doc.get("pesoAluno") as? Number)?.toDouble()
                        ?: doc.get("pesoAluno")?.toString()?.replace(',', '.')?.toDoubleOrNull()
                        ?: 0.0
                    findViewById<TextView>(R.id.txt_peso)?.text =
                        if (peso == 0.0) "Peso: -"
                        else "Peso: ${String.format(Locale("pt", "BR"), "%.2f", peso)} kg"

                    val diasSemana = (doc.get("diasSemana") as? Number)?.toInt()
                        ?: doc.get("diasSemana")?.toString()?.toIntOrNull()
                        ?: 0
                    findViewById<TextView>(R.id.txt_dias_semana)?.apply {
                        if (diasSemana > 0) {
                            text = "Frequência: $diasSemana ${if (diasSemana == 1) "dia" else "dias"} por semana"
                            visibility = View.VISIBLE
                        } else {
                            visibility = View.GONE
                        }
                    }

                    val ativaRaw = doc.get("ativa")
                    fichaEstaAtiva = when (ativaRaw) {
                        is Boolean -> ativaRaw
                        is String -> ativaRaw.equals("true", ignoreCase = true)
                        is Number -> ativaRaw.toInt() != 0
                        else -> false
                    }
                    aplicarStatus(fichaEstaAtiva)

                    preencherTreino(doc.get("treinoA"), R.id.card_treino_a, R.id.container_treino_a)
                    preencherTreino(doc.get("treinoB"), R.id.card_treino_b, R.id.container_treino_b)
                    preencherTreino(doc.get("treinoC"), R.id.card_treino_c, R.id.container_treino_c)
                } catch (e: Exception) {
                    Toast.makeText(this, "Erro ao exibir ficha: ${e.message}", Toast.LENGTH_LONG).show()
                }
            }
            .addOnFailureListener { e ->
                Toast.makeText(this, "Erro ao carregar a ficha: ${e.message}", Toast.LENGTH_LONG).show()
            }
    }

    private fun aplicarStatus(ativa: Boolean) {
        val badge = findViewById<MaterialCardView>(R.id.badge_status) ?: return
        val txt = findViewById<TextView>(R.id.txt_status) ?: return

        if (ativa) {
            txt.text = "ATIVA"
            txt.setTextColor(Color.parseColor("#1E8E3E"))
            badge.setCardBackgroundColor(Color.parseColor("#E6F4EA"))
        } else {
            txt.text = "INATIVA"
            txt.setTextColor(Color.parseColor("#555555"))
            badge.setCardBackgroundColor(Color.parseColor("#F1F3F4"))
        }
    }

    private fun preencherTreino(dados: Any?, cardId: Int, containerId: Int) {
        val listaBruta = dados as? List<*> ?: emptyList<Any>()
        val exercicios = listaBruta.mapNotNull { it as? Map<*, *> }

        val card = findViewById<MaterialCardView>(cardId) ?: return
        val container = findViewById<LinearLayout>(containerId) ?: return
        container.removeAllViews()

        if (exercicios.isEmpty()) {
            card.visibility = View.GONE
            return
        }
        card.visibility = View.VISIBLE

        exercicios.forEachIndexed { indice, ex ->
            val nome = ex["nome"]?.toString()?.takeIf { it.isNotBlank() } ?: "-"
            val series = (ex["series"] as? Number)?.toInt()
                ?: ex["series"]?.toString()?.toIntOrNull() ?: 0
            val reps = (ex["repeticoes"] as? Number)?.toInt()
                ?: ex["repeticoes"]?.toString()?.toIntOrNull() ?: 0
            val carga = (ex["carga"] as? Number)?.toDouble()
                ?: ex["carga"]?.toString()?.replace(',', '.')?.toDoubleOrNull() ?: 0.0
            val descanso = ex["descanso"]?.toString()?.takeIf { it.isNotBlank() } ?: "-"

            container.addView(
                criarLinha(listOf(nome, series.toString(), reps.toString(), formatarCarga(carga), descanso))
            )

            if (indice < exercicios.size - 1) {
                container.addView(criarDivisoria())
            }
        }
    }

    private fun criarLinha(textos: List<String>): LinearLayout {
        val pesos = listOf(3f, 1f, 1f, 1f, 1.5f)

        return LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(8) }

            textos.forEachIndexed { i, texto ->
                addView(TextView(context).apply {
                    text = texto
                    textSize = 14f
                    setTextColor(Color.parseColor("#333333"))
                    if (i > 0) gravity = Gravity.CENTER
                    layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, pesos[i])
                })
            }
        }
    }

    private fun criarDivisoria(): View = View(this).apply {
        setBackgroundColor(Color.parseColor("#F0F0F0"))
        layoutParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            dp(1)
        ).apply { bottomMargin = dp(8) }
    }

    private fun formatarCarga(carga: Double): String = when {
        carga == 0.0 -> "-"
        carga % 1.0 == 0.0 -> carga.toInt().toString()
        else -> carga.toString().replace('.', ',')
    }

    private fun abrirDialogExcluir() {
        val dialog = Dialog(this)
        dialog.setContentView(R.layout.dialog_confirmacao_excluir_ficha)

        dialog.window?.setBackgroundDrawableResource(android.R.color.transparent)
        dialog.window?.setLayout(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        )

        dialog.findViewById<MaterialButton>(R.id.btn_dialog_cancelar)?.setOnClickListener {
            dialog.dismiss()
        }

        dialog.findViewById<MaterialButton>(R.id.btn_dialog_excluir)?.setOnClickListener {
            dialog.dismiss()
            excluirFicha()
        }

        dialog.show()
    }

    private fun excluirFicha() {
        fichasRef.orderBy("dataCriacao", Query.Direction.DESCENDING)
            .get()
            .addOnSuccessListener { todas ->
                val batch = FirebaseFirestore.getInstance().batch()
                batch.delete(ref)

                if (fichaEstaAtiva) {
                    val anterior = todas.documents.firstOrNull { it.id != fichaId }
                    if (anterior != null) {
                        batch.update(anterior.reference, "ativa", true)
                    }
                }

                batch.commit()
                    .addOnSuccessListener {
                        Toast.makeText(this, "Ficha excluída com sucesso!", Toast.LENGTH_SHORT).show()
                        finish()
                    }
                    .addOnFailureListener { e ->
                        Toast.makeText(this, "Erro ao excluir: ${e.message}", Toast.LENGTH_LONG).show()
                    }
            }
            .addOnFailureListener { e ->
                Toast.makeText(this, "Erro ao excluir: ${e.message}", Toast.LENGTH_LONG).show()
            }
    }

    private fun dp(valor: Int): Int = (valor * resources.displayMetrics.density).toInt()
}