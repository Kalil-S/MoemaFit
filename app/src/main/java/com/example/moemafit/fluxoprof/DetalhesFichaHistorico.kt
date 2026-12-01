package com.example.moemafit.fluxoprof

import android.graphics.Color
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.ImageButton
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import com.example.moemafit.R
import com.google.android.material.button.MaterialButton
import com.google.android.material.card.MaterialCardView
import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import java.util.Locale

class DetalhesFichaHistoricoActivity : AppCompatActivity() {

    private lateinit var ref: DocumentReference

    // Dias de treino por semana da ficha (0 = ficha sem meta definida)
    private var diasPorSemana: Long = 0L

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_detalhes_ficha_historico_prof)

        val caminho = intent.getStringExtra("FICHA_PATH")
        if (caminho == null) {
            Toast.makeText(this, "Ficha não encontrada.", Toast.LENGTH_SHORT).show()
            finish()
            return
        }
        ref = FirebaseFirestore.getInstance().document(caminho)

        findViewById<ImageButton>(R.id.btn_voltar_detalhes_coletiva).setOnClickListener {
            finish()
        }
        findViewById<MaterialButton>(R.id.btn_reativar).setOnClickListener {
            reativarFicha()
        }
        findViewById<MaterialButton>(R.id.btn_excluir).setOnClickListener {
            confirmarExclusao()
        }

        carregarFicha()
    }

    private fun carregarFicha() {
        ref.get()
            .addOnSuccessListener { doc ->
                if (!doc.exists()) {
                    Toast.makeText(this, "Esta ficha não existe mais.", Toast.LENGTH_SHORT).show()
                    finish()
                    return@addOnSuccessListener
                }

                findViewById<TextView>(R.id.txt_titulo_ficha).text =
                    doc.getString("nomeFicha")?.ifBlank { null } ?: "Ficha"

                findViewById<TextView>(R.id.txt_objetivo).text =
                    "Objetivo: ${doc.getString("objetivo")?.ifBlank { null } ?: "-"}"

                val peso = doc.getDouble("pesoAluno") ?: 0.0
                findViewById<TextView>(R.id.txt_peso).text =
                    if (peso == 0.0) "Peso: -"
                    else "Peso: ${String.format(Locale("pt", "BR"), "%.2f", peso)} kg"

                diasPorSemana = doc.getLong("diasPorSemana") ?: 0L
                findViewById<TextView>(R.id.txt_dias_semana).text =
                    "Treino: ${rotuloDias(diasPorSemana)}"

                aplicarStatus(doc.getBoolean("ativa") ?: false)

                preencherTreino(doc.get("treinoA"), R.id.card_treino_a, R.id.container_treino_a)
                preencherTreino(doc.get("treinoB"), R.id.card_treino_b, R.id.container_treino_b)
                preencherTreino(doc.get("treinoC"), R.id.card_treino_c, R.id.container_treino_c)
            }
            .addOnFailureListener { e ->
                android.util.Log.e("HISTORICO", "Erro na consulta", e)
                Toast.makeText(this, "Erro ao carregar fichas. Veja o Logcat.", Toast.LENGTH_LONG).show()
            }
    }

    // 0 -> "-", 1 -> "1 dia por semana", 3 -> "3 dias por semana"
    private fun rotuloDias(dias: Long): String = when {
        dias <= 0L -> "-"
        dias == 1L -> "1 dia por semana"
        else -> "$dias dias por semana"
    }

    // Mostra ATIVA/INATIVA e esconde o botão Reativar quando a ficha já está ativa
    private fun aplicarStatus(ativa: Boolean) {
        val badge = findViewById<MaterialCardView>(R.id.badge_status)
        val txt = findViewById<TextView>(R.id.txt_status)

        if (ativa) {
            txt.text = "ATIVA"
            txt.setTextColor(Color.parseColor("#1E8E3E"))
            badge.setCardBackgroundColor(Color.parseColor("#E6F4EA"))
        } else {
            txt.text = "INATIVA"
            txt.setTextColor(Color.parseColor("#555555"))
            badge.setCardBackgroundColor(Color.parseColor("#F1F3F4"))
        }

        findViewById<MaterialButton>(R.id.btn_reativar).visibility =
            if (ativa) View.GONE else View.VISIBLE
    }

    // Monta as linhas da tabela de um treino. Se o treino estiver vazio, esconde o card.
    private fun preencherTreino(dados: Any?, cardId: Int, containerId: Int) {
        @Suppress("UNCHECKED_CAST")
        val exercicios = dados as? List<Map<String, Any>> ?: emptyList()

        val card = findViewById<MaterialCardView>(cardId)
        val container = findViewById<LinearLayout>(containerId)
        container.removeAllViews()

        if (exercicios.isEmpty()) {
            card.visibility = View.GONE
            return
        }
        card.visibility = View.VISIBLE

        exercicios.forEachIndexed { indice, ex ->
            val nome = ex["nome"] as? String ?: "-"
            val series = (ex["series"] as? Number)?.toInt() ?: 0
            val reps = (ex["repeticoes"] as? Number)?.toInt() ?: 0
            val carga = (ex["carga"] as? Number)?.toDouble() ?: 0.0
            val descanso = ex["descanso"] as? String ?: "-"

            val textos = listOf(
                nome,
                series.toString(),
                reps.toString(),
                formatarCarga(carga),
                descanso
            )
            container.addView(criarLinha(textos))

            // Divisória entre linhas (menos depois da última)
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

    // 0 -> "-", 20.0 -> "20", 12.5 -> "12,5"
    private fun formatarCarga(carga: Double): String = when {
        carga == 0.0 -> "-"
        carga % 1.0 == 0.0 -> carga.toInt().toString()
        else -> carga.toString().replace('.', ',')
    }

    private fun reativarFicha() {
        // ref.parent = Alunos/{id}/Fichas, onde estão todas as fichas desse aluno
        ref.parent
            .whereEqualTo("ativa", true)
            .get()
            .addOnSuccessListener { ativas ->
                val batch = FirebaseFirestore.getInstance().batch()

                for (d in ativas) {
                    if (d.id != ref.id) {
                        batch.update(d.reference, "ativa", false)
                    }
                }
                batch.update(
                    ref,
                    "ativa", true,
                    "dataAlteracao", FieldValue.serverTimestamp()
                )

                // A meta semanal do streak fica no documento do aluno (Alunos/{id}):
                // acompanha a ficha reativada. Sem meta na ficha, volta à regra de treinar todo dia.
                ref.parent.parent?.let { alunoRef ->
                    if (diasPorSemana > 0L) {
                        batch.update(alunoRef, "diasPorSemana", diasPorSemana)
                    } else {
                        batch.update(alunoRef, "diasPorSemana", FieldValue.delete())
                    }
                }

                batch.commit()
                    .addOnSuccessListener {
                        Toast.makeText(this, "Ficha reativada!", Toast.LENGTH_SHORT).show()
                        setResult(RESULT_OK)
                        finish()
                    }
                    .addOnFailureListener { e ->
                        Toast.makeText(this, "Erro ao reativar: ${e.message}", Toast.LENGTH_LONG).show()
                    }
            }
            .addOnFailureListener { e ->
                Toast.makeText(this, "Erro ao reativar: ${e.message}", Toast.LENGTH_LONG).show()
            }
    }

    private fun confirmarExclusao() {
        AlertDialog.Builder(this)
            .setTitle("Excluir ficha?")
            .setMessage("Esta ação não pode ser desfeita.")
            .setPositiveButton("Excluir") { _, _ -> excluirFicha() }
            .setNegativeButton("Cancelar", null)
            .show()
    }

    private fun excluirFicha() {
        ref.delete()
            .addOnSuccessListener {
                Toast.makeText(this, "Ficha removida do histórico.", Toast.LENGTH_SHORT).show()
                setResult(RESULT_OK)
                finish()
            }
            .addOnFailureListener { e ->
                Toast.makeText(this, "Erro ao excluir: ${e.message}", Toast.LENGTH_LONG).show()
            }
    }

    private fun dp(valor: Int): Int = (valor * resources.displayMetrics.density).toInt()
}