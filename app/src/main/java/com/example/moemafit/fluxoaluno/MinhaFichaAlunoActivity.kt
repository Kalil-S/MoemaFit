package com.example.moemafit.fluxoaluno

import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.widget.ImageButton
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import com.example.moemafit.R
import com.google.android.material.button.MaterialButton
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore

class MinhaFichaAlunoActivity : AppCompatActivity() {

    private val db = FirebaseFirestore.getInstance()

    private var alunoId: String? = null
    private var fichaId: String? = null

    // Linhas do pill de informações (objetivo, meta, validade, obs) e se a ficha tem meta semanal
    private var linhasInfo: List<String> = emptyList()
    private var temMetaSemanal = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_minha_ficha)

        findViewById<ImageButton>(R.id.btnVoltarFicha)?.setOnClickListener {
            val intent = Intent(this, HomeAlunoActivity::class.java)
            intent.flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            startActivity(intent)
            finish()
        }

        findViewById<MaterialButton>(R.id.btnIniciarTreinoA).setOnClickListener { abrirTreino("A") }
        findViewById<MaterialButton>(R.id.btnIniciarTreinoB).setOnClickListener { abrirTreino("B") }
        findViewById<MaterialButton>(R.id.btnIniciarTreinoC).setOnClickListener { abrirTreino("C") }

        carregarFicha()
    }

    // Atualiza o progresso da semana ao voltar de um treino
    override fun onResume() {
        super.onResume()
        carregarProgresso()
    }

    private fun abrirTreino(treino: String) {
        val intent = Intent(this, EmTreinoAlunoActivity::class.java)
        intent.putExtra("TREINO_SELECIONADO", treino)
        intent.putExtra("ALUNO_ID", alunoId)
        intent.putExtra("FICHA_ID", fichaId)
        startActivity(intent)
    }

    // 1) pega o e-mail salvo no login  2) acha o aluno  3) pega a ficha marcada como ativa  4) monta a tela
    private fun carregarFicha() {
        val emailLogado = intent.getStringExtra("EMAIL")
            ?: getSharedPreferences("sessao", MODE_PRIVATE).getString("email", null)

        if (emailLogado.isNullOrBlank()) {
            mostrarStatus("Não foi possível identificar o aluno. Faça login novamente.")
            return
        }

        db.collection("Alunos")
            .whereEqualTo("Email", emailLogado)
            .get()
            .addOnSuccessListener { alunos ->
                if (alunos.isEmpty) {
                    mostrarStatus("Seu cadastro de aluno não foi encontrado.")
                    return@addOnSuccessListener
                }

                val id = alunos.documents[0].id
                alunoId = id

                db.collection("Alunos")
                    .document(id)
                    .collection("Fichas")
                    .whereEqualTo("ativa", true)
                    .get()
                    .addOnSuccessListener { fichas ->
                        val ficha = fichas.documents.maxByOrNull { doc ->
                            val alteracao = doc.getTimestamp("dataAlteracao")?.seconds ?: 0L
                            val criacao = doc.getTimestamp("dataCriacao")?.seconds ?: 0L
                            maxOf(alteracao, criacao)
                        }

                        if (ficha == null) {
                            mostrarStatus("Você não possui nenhuma ficha ativa no momento.")
                            return@addOnSuccessListener
                        }

                        fichaId = ficha.id
                        preencherTela(ficha)
                    }
                    .addOnFailureListener { e ->
                        mostrarStatus("Erro ao buscar a ficha: ${e.message}")
                    }
            }
            .addOnFailureListener { e ->
                mostrarStatus("Erro ao buscar o aluno: ${e.message}")
            }
    }

    private fun rotuloDias(dias: Long): String =
        if (dias == 1L) "1 dia por semana" else "$dias dias por semana"

    // Mostra as linhas de informação e, se houver, o progresso da semana
    private fun mostrarInfo(progresso: String? = null) {
        val linhas = linhasInfo + listOfNotNull(progresso)
        findViewById<TextView>(R.id.txtInfoFicha).apply {
            text = linhas.joinToString("\n")
            visibility = if (linhas.isEmpty()) View.GONE else View.VISIBLE
        }
    }

    // Quantos treinos o aluno já fez na semana (confere também se o streak foi perdido)
    private fun carregarProgresso() {
        val id = alunoId ?: return
        if (!temMetaSemanal) return

        StreakHelper.verificar(id, aoConcluir = { estado ->
            mostrarInfo("Esta semana: ${estado.treinosNaSemana}/${estado.diasPorSemana} treinos")
        })
    }

    private fun preencherTela(ficha: DocumentSnapshot) {
        findViewById<TextView>(R.id.txtTituloFicha).text =
            ficha.getString("nomeFicha")?.takeIf { it.isNotBlank() } ?: "Minha Ficha"

        val partes = mutableListOf<String>()
        ficha.getString("objetivo")?.takeIf { it.isNotBlank() }?.let { partes.add("Objetivo: $it") }

        val dias = ficha.getLong("diasPorSemana") ?: 0L
        if (dias > 0L) partes.add("Treino: ${rotuloDias(dias)}")

        ficha.getString("validade")?.takeIf { it.isNotBlank() }?.let { partes.add("Válida até $it") }
        ficha.getString("observacoes")?.takeIf { it.isNotBlank() }?.let { partes.add("Obs: $it") }

        linhasInfo = partes
        temMetaSemanal = dias > 0L
        mostrarInfo()

        val temA = montarTreino(ficha, "treinoA", R.id.card_treino_a, R.id.container_treino_a)
        val temB = montarTreino(ficha, "treinoB", R.id.card_treino_b, R.id.container_treino_b)
        val temC = montarTreino(ficha, "treinoC", R.id.card_treino_c, R.id.container_treino_c)

        if (!temA && !temB && !temC) {
            mostrarStatus("Esta ficha ainda não tem exercícios.")
            return
        }
        findViewById<TextView>(R.id.txtStatusFicha).visibility = View.GONE

        carregarProgresso()
    }

    // Retorna true se o treino tem exercícios
    @Suppress("UNCHECKED_CAST")
    private fun montarTreino(ficha: DocumentSnapshot, campo: String, cardId: Int, containerId: Int): Boolean {

        val card = findViewById<View>(cardId)
        val container = findViewById<LinearLayout>(containerId)
        container.removeAllViews()

        val exercicios = ficha.get(campo) as? List<Map<String, Any>>
            ?: emptyList()

        if (exercicios.isEmpty()) {
            card.visibility = View.GONE
            return false
        }

        card.visibility = View.VISIBLE

        val inflater = LayoutInflater.from(this)

        for (ex in exercicios) {
            val linha = inflater.inflate(R.layout.item_exercicio_aluno, container, false)

            val series = (ex["series"] as? Number)?.toInt() ?: 0
            val reps = (ex["repeticoes"] as? Number)?.toInt() ?: 0
            val carga = (ex["carga"] as? Number)?.toDouble() ?: 0.0
            val descanso = ex["descanso"]?.toString().orEmpty()
            val descansoSeg = (ex["descansoSegundos"] as? Number)?.toInt() ?: 0

            linha.findViewById<TextView>(R.id.txtNomeExercicio).text = ex["nome"]?.toString().orEmpty()
            linha.findViewById<TextView>(R.id.txtSeries).text = series.toString()
            linha.findViewById<TextView>(R.id.txtRepeticoes).text = reps.toString()
            linha.findViewById<TextView>(R.id.txtCarga).text =
                if (carga > 0) "${formatarNumero(carga)} kg" else "-"
            linha.findViewById<TextView>(R.id.txtDescanso).text =
                if (descansoSeg > 0) descanso else "-"

            container.addView(linha)
        }
        return true
    }

    private fun formatarNumero(valor: Double): String {
        return if (valor % 1.0 == 0.0) valor.toInt().toString()
        else valor.toString().replace('.', ',')
    }

    private fun mostrarStatus(mensagem: String) {
        findViewById<View>(R.id.card_treino_a).visibility = View.GONE
        findViewById<View>(R.id.card_treino_b).visibility = View.GONE
        findViewById<View>(R.id.card_treino_c).visibility = View.GONE
        findViewById<View>(R.id.txtInfoFicha).visibility = View.GONE
        findViewById<TextView>(R.id.txtStatusFicha).apply {
            text = mensagem
            visibility = View.VISIBLE
        }
    }
}