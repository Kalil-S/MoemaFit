package com.example.moemafit.fluxoaluno

import android.content.Intent
import android.content.res.ColorStateList
import android.graphics.Color
import android.os.Bundle
import android.os.CountDownTimer
import android.view.LayoutInflater
import android.view.View
import android.widget.ImageButton
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.example.moemafit.R
import com.google.android.material.button.MaterialButton
import com.google.firebase.firestore.FirebaseFirestore

class EmTreinoAlunoActivity : AppCompatActivity() {

    private data class Exercicio(
        val nome: String,
        val series: Int,
        val repeticoes: Int,
        val carga: Double,
        val descanso: String,
        val descansoSeg: Int
    )

    private val db = FirebaseFirestore.getInstance()

    private var treinoAtualKey = "A"
    private var exercicios: List<Exercicio> = emptyList()
    private var indiceAtual = 0
    private var timer: CountDownTimer? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_em_treino_aluno)

        treinoAtualKey = intent.getStringExtra("TREINO_SELECIONADO") ?: "A"
        findViewById<TextView>(R.id.txtTituloTreinoTopo).text = "Em Treino - Treino $treinoAtualKey"

        // Voltar -> Minha Ficha
        findViewById<ImageButton>(R.id.btnVoltarEmTreino)?.setOnClickListener {
            val intent = Intent(this, MinhaFichaAlunoActivity::class.java)
            intent.flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            startActivity(intent)
            finish()
        }

        // Problemas? -> Feedback
        findViewById<MaterialButton>(R.id.btnProblemas)?.setOnClickListener {
            startActivity(Intent(this, FeedbackAlunoActivity::class.java))
        }

        // Próximo exercício
        findViewById<MaterialButton>(R.id.btnProximoExercicio)?.setOnClickListener {
            if (indiceAtual < exercicios.lastIndex) selecionarExercicio(indiceAtual + 1)
        }

        // Finalizar -> registra streak/pontos e abre a tela de treino concluído
        findViewById<MaterialButton>(R.id.btnFinalizarTreino)?.setOnClickListener { botao ->
            botao.isEnabled = false // evita toque duplo
            timer?.cancel()
            finalizarTreino(botao)
        }

        carregarTreino()
    }

    private fun finalizarTreino(botao: View) {
        val alunoId = intent.getStringExtra("ALUNO_ID")
            ?: getSharedPreferences("sessao", MODE_PRIVATE).getString("id", null)

        if (alunoId.isNullOrBlank()) {
            Toast.makeText(this, "Treino $treinoAtualKey concluído, mas não foi possível registrar o streak.", Toast.LENGTH_LONG).show()
            startActivity(Intent(this, TreinoConcluidoActivity::class.java))
            finish()
            return
        }

        StreakHelper.registrarTreino(
            alunoId,
            aoConcluir = { resultado ->
                val mensagem = if (resultado.jaContadoHoje) {
                    "Treino $treinoAtualKey concluído! O streak de hoje já tinha sido contado."
                } else {
                    "Treino $treinoAtualKey concluído! Streak: ${resultado.estado.streak} (+${resultado.pontosGanhos} pontos)"
                }
                Toast.makeText(this, mensagem, Toast.LENGTH_LONG).show()

                val intent = Intent(this, TreinoConcluidoActivity::class.java).apply {
                    putExtra("PONTOS_GANHOS", resultado.pontosGanhos)
                    putExtra("STREAK", resultado.estado.streak)
                }
                startActivity(intent)
                finish()
            },
            aoFalhar = { e ->
                botao.isEnabled = true
                Toast.makeText(this, "Erro ao registrar o treino: ${e.message}", Toast.LENGTH_LONG).show()
            }
        )
    }

    @Suppress("UNCHECKED_CAST")
    private fun carregarTreino() {
        val alunoId = intent.getStringExtra("ALUNO_ID")
        val fichaId = intent.getStringExtra("FICHA_ID")

        if (alunoId.isNullOrBlank() || fichaId.isNullOrBlank()) {
            mostrarStatus("Não foi possível identificar a ficha. Volte e tente novamente.")
            return
        }

        db.collection("Alunos")
            .document(alunoId)
            .collection("Fichas")
            .document(fichaId)
            .get()
            .addOnSuccessListener { doc ->
                val lista = doc.get("treino$treinoAtualKey") as? List<Map<String, Any>> ?: emptyList()

                exercicios = lista.map { ex ->
                    Exercicio(
                        nome = ex["nome"]?.toString().orEmpty(),
                        series = ((ex["series"] as? Number)?.toInt() ?: 1).coerceAtLeast(1),
                        repeticoes = (ex["repeticoes"] as? Number)?.toInt() ?: 0,
                        carga = (ex["carga"] as? Number)?.toDouble() ?: 0.0,
                        descanso = ex["descanso"]?.toString().orEmpty(),
                        descansoSeg = (ex["descansoSegundos"] as? Number)?.toInt() ?: 0
                    )
                }

                if (exercicios.isEmpty()) {
                    mostrarStatus("Este treino não tem exercícios.")
                    return@addOnSuccessListener
                }

                findViewById<View>(R.id.txtStatusTreino).visibility = View.GONE
                selecionarExercicio(0)
            }
            .addOnFailureListener { e ->
                mostrarStatus("Erro ao carregar o treino: ${e.message}")
            }
    }

    private fun selecionarExercicio(indice: Int) {
        timer?.cancel()
        indiceAtual = indice
        val ex = exercicios[indice]

        findViewById<View>(R.id.cardExercicioAtual).visibility = View.VISIBLE
        findViewById<TextView>(R.id.txtNomeExercicioAtivo).text = ex.nome
        findViewById<TextView>(R.id.txtCargaAtiva).text =
            if (ex.carga > 0) "Carga: ${formatarNumero(ex.carga)} kg" else "Sem carga definida"
        findViewById<TextView>(R.id.txtTimerDescanso).visibility = View.GONE

        findViewById<View>(R.id.btnProximoExercicio).visibility =
            if (indice < exercicios.lastIndex) View.VISIBLE else View.GONE

        montarSeries(ex)
        montarOutrosExercicios()
    }

    // Uma caixa por série. Tocar marca como feita e inicia o descanso.
    private fun montarSeries(ex: Exercicio) {
        val container = findViewById<LinearLayout>(R.id.layoutSeries)
        container.removeAllViews()
        val inflater = LayoutInflater.from(this)

        for (numero in 1..ex.series) {
            val linha = inflater.inflate(R.layout.item_serie_treino, container, false)
            linha.findViewById<TextView>(R.id.txtSerieNumero).text = "${numero}º Série"
            linha.findViewById<TextView>(R.id.txtSerieReps).text = "${ex.repeticoes}x"
            linha.findViewById<TextView>(R.id.txtSerieDescanso).text =
                if (ex.descansoSeg > 0) "Des ${ex.descanso}" else "Sem descanso"

            var feita = false
            linha.setOnClickListener {
                feita = !feita
                linha.backgroundTintList = ColorStateList.valueOf(
                    if (feita) Color.parseColor("#C8E6C9") else Color.WHITE
                )
                if (feita && ex.descansoSeg > 0 && numero < ex.series) {
                    iniciarDescanso(ex.descansoSeg)
                } else {
                    timer?.cancel()
                    findViewById<View>(R.id.txtTimerDescanso).visibility = View.GONE
                }
            }
            container.addView(linha)
        }
    }

    private fun iniciarDescanso(segundos: Int) {
        timer?.cancel()
        val txt = findViewById<TextView>(R.id.txtTimerDescanso)
        txt.visibility = View.VISIBLE

        timer = object : CountDownTimer(segundos * 1000L, 1000L) {
            override fun onTick(restanteMs: Long) {
                val s = (restanteMs / 1000).toInt()
                txt.text = "Descanso: %d:%02d".format(s / 60, s % 60)
            }

            override fun onFinish() {
                txt.text = "Descanso finalizado! Próxima série"
            }
        }.start()
    }

    // Lista os outros exercícios; tocar troca o exercício atual
    private fun montarOutrosExercicios() {
        val card = findViewById<View>(R.id.cardOutrosExercicios)
        val container = findViewById<LinearLayout>(R.id.layoutListaOutrosExercicios)
        container.removeAllViews()

        if (exercicios.size <= 1) {
            card.visibility = View.GONE
            return
        }
        card.visibility = View.VISIBLE

        val inflater = LayoutInflater.from(this)
        exercicios.forEachIndexed { i, ex ->
            if (i == indiceAtual) return@forEachIndexed

            val linha = inflater.inflate(R.layout.item_exercicio_aluno, container, false)
            linha.findViewById<TextView>(R.id.txtNomeExercicio).text = ex.nome
            linha.findViewById<TextView>(R.id.txtSeries).text = ex.series.toString()
            linha.findViewById<TextView>(R.id.txtRepeticoes).text = ex.repeticoes.toString()
            linha.findViewById<TextView>(R.id.txtCarga).text =
                if (ex.carga > 0) "${formatarNumero(ex.carga)} kg" else "-"
            linha.findViewById<TextView>(R.id.txtDescanso).text =
                if (ex.descansoSeg > 0) ex.descanso else "-"

            linha.setOnClickListener { selecionarExercicio(i) }
            container.addView(linha)
        }
    }

    private fun formatarNumero(valor: Double): String {
        return if (valor % 1.0 == 0.0) valor.toInt().toString()
        else valor.toString().replace('.', ',')
    }

    private fun mostrarStatus(mensagem: String) {
        findViewById<View>(R.id.cardExercicioAtual).visibility = View.GONE
        findViewById<View>(R.id.cardOutrosExercicios).visibility = View.GONE
        findViewById<TextView>(R.id.txtStatusTreino).apply {
            text = mensagem
            visibility = View.VISIBLE
        }
    }

    override fun onDestroy() {
        timer?.cancel()
        super.onDestroy()
    }
}