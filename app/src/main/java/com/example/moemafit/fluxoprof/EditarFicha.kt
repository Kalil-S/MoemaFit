package com.example.moemafit.fluxoprof

import android.app.Dialog
import android.content.Intent
import android.os.Bundle
import android.text.InputType
import android.view.Gravity
import android.view.ViewGroup
import android.widget.EditText
import android.widget.ImageButton
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import com.example.moemafit.R
import com.google.android.material.button.MaterialButton
import com.google.android.material.card.MaterialCardView
import com.google.firebase.firestore.FirebaseFirestore
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class EditarFichaActivity : AppCompatActivity() {

    private val db = FirebaseFirestore.getInstance()

    // Enviados por quem abre esta tela (ex.: PerfilAlunoAchadoActivity) para salvar no Firestore
    private var alunoId: String? = null
    private var fichaId: String? = null

    // Dias de treino por semana (0 = ainda não definido)
    private var diasPorSemana = 0

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_editar_ficha)

        alunoId = intent.getStringExtra("ALUNO_ID")
        fichaId = intent.getStringExtra("FICHA_ID")

        findViewById<ImageButton>(R.id.btn_voltar_detalhes_coletiva).setOnClickListener {
            finish()
        }

        findViewById<MaterialButton>(R.id.btn_cancelar).setOnClickListener {
            finish()
        }

        findViewById<MaterialButton>(R.id.btn_salvar_pre_cadastro).setOnClickListener {
            abrirDialogSalvar()
        }

        // Dias de treino por semana
        findViewById<MaterialCardView>(R.id.card_dias_semana).setOnClickListener {
            abrirSeletorDias()
        }
        carregarDiasPorSemana()

        val cardTreinoA = findViewById<MaterialCardView>(R.id.card_editar_treino_a)
        val cardTreinoB = findViewById<MaterialCardView>(R.id.card_editar_treino_b)
        val cardTreinoC = findViewById<MaterialCardView>(R.id.card_editar_treino_c)

        cardTreinoA.setOnClickListener { abrirEdicaoTreino(cardTreinoA, "Treino A") }
        cardTreinoB.setOnClickListener { abrirEdicaoTreino(cardTreinoB, "Treino B") }
        cardTreinoC.setOnClickListener { abrirEdicaoTreino(cardTreinoC, "Treino C") }
    }

    private fun dp(valor: Int) = (valor * resources.displayMetrics.density).toInt()

    private fun rotuloDias(dias: Int): String =
        if (dias == 1) "1 dia por semana" else "$dias dias por semana"

    private fun atualizarTextoDias() {
        findViewById<TextView>(R.id.txt_dias_semana_editar).text =
            if (diasPorSemana == 0) "Toque para definir" else rotuloDias(diasPorSemana)
    }

    // Se a tela recebeu a ficha, mostra a meta que já está salva
    private fun carregarDiasPorSemana() {
        val aId = alunoId
        val fId = fichaId
        if (aId.isNullOrBlank() || fId.isNullOrBlank()) {
            atualizarTextoDias()
            return
        }

        db.collection("Alunos").document(aId).collection("Fichas").document(fId).get()
            .addOnSuccessListener { doc ->
                diasPorSemana = (doc.getLong("diasPorSemana") ?: 0L).toInt()
                atualizarTextoDias()
            }
            .addOnFailureListener { atualizarTextoDias() }
    }

    private fun abrirSeletorDias() {
        val opcoes = (1..7).map { rotuloDias(it) }.toTypedArray()
        AlertDialog.Builder(this)
            .setTitle("Dias de treino por semana")
            .setItems(opcoes) { _, indice ->
                diasPorSemana = indice + 1
                atualizarTextoDias()
            }
            .show()
    }

    private fun abrirEdicaoTreino(card: MaterialCardView, titulo: String) {
        val conteudo = card.getChildAt(0) as LinearLayout

        // Pega só as linhas de exercício (5 colunas, ignorando o cabeçalho da tabela)
        val linhas = mutableListOf<LinearLayout>()
        for (i in 0 until conteudo.childCount) {
            val filho = conteudo.getChildAt(i)
            if (filho is LinearLayout &&
                filho.orientation == LinearLayout.HORIZONTAL &&
                filho.childCount == 5
            ) {
                val primeiro = filho.getChildAt(0)
                if (primeiro is TextView && primeiro.text.toString() != "Exercício") {
                    linhas.add(filho)
                }
            }
        }

        val form = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(8), dp(20), dp(8))
        }

        val dicas = listOf("Série", "Rep.", "Carga", "Desc.")
        val campos = mutableListOf<List<EditText>>()

        linhas.forEach { linha ->
            val textos = (0 until 5).map { linha.getChildAt(it) as TextView }

            val campoNome = EditText(this).apply {
                hint = "Exercício"
                setText(textos[0].text)
                inputType = InputType.TYPE_CLASS_TEXT
            }

            val linhaNumeros = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                setPadding(0, 0, 0, dp(16))
            }

            val camposNumeros = (1..4).map { indice ->
                EditText(this).apply {
                    hint = dicas[indice - 1]
                    setText(textos[indice].text)
                    gravity = Gravity.CENTER
                    inputType = if (indice <= 2) {
                        InputType.TYPE_CLASS_NUMBER
                    } else {
                        InputType.TYPE_CLASS_TEXT
                    }
                    layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                }
            }

            camposNumeros.forEach { linhaNumeros.addView(it) }
            form.addView(campoNome)
            form.addView(linhaNumeros)

            campos.add(listOf(campoNome) + camposNumeros)
        }

        val scroll = ScrollView(this).apply { addView(form) }

        AlertDialog.Builder(this)
            .setTitle("Editar $titulo")
            .setView(scroll)
            .setPositiveButton("Aplicar") { _, _ ->
                linhas.forEachIndexed { i, linha ->
                    campos[i].forEachIndexed { j, campo ->
                        val novoTexto = campo.text.toString().trim().ifEmpty { "-" }
                        (linha.getChildAt(j) as TextView).text = novoTexto
                    }
                }
            }
            .setNegativeButton("Cancelar", null)
            .show()
    }

    // Salva os dias por semana na ficha e no aluno (usado no streak). Sem ficha recebida, só segue.
    private fun salvarDiasPorSemana(aoConcluir: () -> Unit) {
        val aId = alunoId
        val fId = fichaId
        if (aId.isNullOrBlank() || fId.isNullOrBlank() || diasPorSemana == 0) {
            aoConcluir()
            return
        }

        val alunoRef = db.collection("Alunos").document(aId)
        val fichaRef = alunoRef.collection("Fichas").document(fId)

        val lote = db.batch()
        lote.update(fichaRef, "diasPorSemana", diasPorSemana)
        lote.update(alunoRef, "diasPorSemana", diasPorSemana)

        lote.commit()
            .addOnSuccessListener { aoConcluir() }
            .addOnFailureListener { e ->
                Toast.makeText(this, "Erro ao salvar os dias por semana: ${e.message}", Toast.LENGTH_LONG).show()
            }
    }

    private fun concluirEdicao() {
        val data = SimpleDateFormat("dd/MM/yyyy", Locale("pt", "BR")).format(Date())
        Toast.makeText(this, "Edição salva com sucesso!", Toast.LENGTH_SHORT).show()

        val intent = Intent(this, PerfilAlunoAchadoActivity::class.java)
        intent.putExtra("data_alteracao", data)
        intent.flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
        startActivity(intent)
        finish()
    }

    private fun abrirDialogSalvar() {
        val dialog = Dialog(this)
        dialog.setContentView(R.layout.dialog_confirmacao_salvar_edicao_ficha)

        dialog.window?.setBackgroundDrawableResource(android.R.color.transparent)
        dialog.window?.setLayout(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        )

        val btnNao = dialog.findViewById<MaterialButton>(R.id.btn_dialog_nao)
        val btnSim = dialog.findViewById<MaterialButton>(R.id.btn_dialog_sim)

        btnNao?.setOnClickListener {
            dialog.dismiss()
        }

        btnSim?.setOnClickListener {
            dialog.dismiss()
            salvarDiasPorSemana { concluirEdicao() }
        }

        dialog.show()
    }
}