package com.example.moemafit.fluxoaluno

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import com.example.moemafit.R
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

class HomeAlunoActivity : AppCompatActivity() {

    private val db = FirebaseFirestore.getInstance()
    private val aulasPorData = mutableMapOf<String, String>()
    private var alunoIdAtual: String? = null

    // Pede permissão para notificações (Android 13+), usada nos avisos de aula coletiva
    private val pedirPermissaoNotificacoes =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { /* sem ação */ }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_home_aluno)

        alunoIdAtual = getSharedPreferences("sessao", MODE_PRIVATE).getString("id", null)

        // Botão do calendário no card azul da home do aluno
        findViewById<ImageButton>(R.id.btn_calendario_full)?.setOnClickListener {
            startActivity(Intent(this, CalendarioAlunoActivity::class.java))
        }

        // Clique no Menu Hambúrguer (Abre o Menu do Aluno)
        findViewById<View>(R.id.btn_menu)?.setOnClickListener {
            startActivity(Intent(this, MenuAlunoActivity::class.java))
        }

        // Botão de Aulas Coletivas (barra inferior)
        findViewById<View>(R.id.btn_nav_aula_coletiva)?.setOnClickListener {
            startActivity(Intent(this, ParticiparAulaColetivaActivity::class.java))
        }

        // Botão "Minha Ficha" (barra inferior)
        findViewById<View>(R.id.btn_minha_ficha)?.setOnClickListener {
            startActivity(Intent(this, MinhaFichaAlunoActivity::class.java))
        }

        // Botão de Opções / Configurações (barra inferior)
        findViewById<View>(R.id.btn_nav_opcoes)?.setOnClickListener {
            startActivity(Intent(this, ConfiguracoesAlunoActivity::class.java))
        }

        // Card de treino: leva para a ficha completa
        findViewById<View>(R.id.card_treino_dia).setOnClickListener {
            startActivity(Intent(this, MinhaFichaAlunoActivity::class.java))
        }

        // Botão flutuante do Chatbot
        findViewById<View>(R.id.fab_chatbot_aluno).setOnClickListener {
            val intent = Intent(this, ChatBotActivity::class.java).apply {
                putExtra("ALUNO_ID", alunoIdAtual)
            }
            startActivity(intent)
        }

        // Preenche imediatamente os 5 dias com a data atual enquanto busca o Firestore
        atualizarCardSemana()

        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
            != PackageManager.PERMISSION_GRANTED
        ) {
            pedirPermissaoNotificacoes.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    override fun onResume() {
        super.onResume()
        carregarAulasColetivas()
        LembreteAulaScheduler.iniciar(this) // avisos de aula nova e do dia da aula
        carregarTreinoDoDia() // recarrega ao voltar (ex.: o professor editou ou reativou a ficha)
    }

    // ---------- Card de treino (dados reais da ficha ativa) ----------

    private fun carregarTreinoDoDia() {
        mostrarStatusTreino("Carregando seu treino...")

        val sessao = getSharedPreferences("sessao", MODE_PRIVATE)
        val alunoId = sessao.getString("id", null)
        val email = sessao.getString("email", null)

        when {
            !alunoId.isNullOrBlank() -> {
                alunoIdAtual = alunoId
                buscarFichaAtiva(alunoId)
            }

            // Sessões antigas podem não ter o id: acha o aluno pelo e-mail
            !email.isNullOrBlank() -> {
                db.collection("Alunos").whereEqualTo("Email", email).limit(1).get()
                    .addOnSuccessListener { alunos ->
                        val id = alunos.documents.firstOrNull()?.id
                        if (id != null) {
                            alunoIdAtual = id
                            buscarFichaAtiva(id)
                        } else {
                            mostrarStatusTreino("Seu cadastro de aluno não foi encontrado.")
                        }
                    }
                    .addOnFailureListener {
                        mostrarStatusTreino("Não foi possível carregar seu treino.")
                    }
            }

            else -> mostrarStatusTreino("Faça login novamente para ver seu treino.")
        }
    }

    private fun buscarFichaAtiva(alunoId: String) {
        db.collection("Alunos")
            .document(alunoId)
            .collection("Fichas")
            .whereEqualTo("ativa", true)
            .get()
            .addOnSuccessListener { fichas ->
                // Se houver mais de uma ativa, vale a alterada ou criada mais recentemente
                val ficha = fichas.documents.maxByOrNull { doc ->
                    val alteracao = doc.getTimestamp("dataAlteracao")?.seconds ?: 0L
                    val criacao = doc.getTimestamp("dataCriacao")?.seconds ?: 0L
                    maxOf(alteracao, criacao)
                }

                if (ficha == null) {
                    mostrarStatusTreino("Você não possui nenhuma ficha ativa no momento.")
                } else {
                    preencherTreinos(ficha)
                }
            }
            .addOnFailureListener {
                mostrarStatusTreino("Não foi possível carregar seu treino.")
            }
    }

    // Mostra TODOS os treinos (A, B e C) que a ficha tiver, cada um com seus exercícios.
    // Treinos sem exercícios não aparecem.
    @Suppress("UNCHECKED_CAST")
    private fun preencherTreinos(ficha: DocumentSnapshot) {

        val treinos: List<Pair<String, List<Map<String, Any>>>> =
            listOf("A", "B", "C").mapNotNull { letra ->

                val lista = ficha.get("treino$letra") as? List<Map<String, Any>>

                if (lista.isNullOrEmpty()) {
                    null
                } else {
                    letra to lista
                }
            }

        if (treinos.isEmpty()) {
            mostrarStatusTreino("Sua ficha ainda não tem exercícios.")
            return
        }

        val nomeFicha = ficha.getString("nomeFicha")
            ?.takeIf { it.isNotBlank() }
            ?: "Minha ficha"

        findViewById<TextView>(R.id.txt_titulo_treino_dia).text = "Meu Treino"

        findViewById<TextView>(R.id.txt_subtitulo_treino_dia).text = nomeFicha

        findViewById<TextView>(R.id.txt_status_treino_dia).visibility = View.GONE

        findViewById<TextView>(R.id.txt_mais_exercicios).visibility = View.GONE

        val container = findViewById<LinearLayout>(R.id.container_exercicios_dia)

        container.removeAllViews()
        container.visibility = View.VISIBLE

        treinos.forEachIndexed { indice, (letra, exercicios) ->

            container.addView(criarTituloTreino(letra, indice > 0))

            exercicios.forEach { ex ->
                container.addView(criarLinhaExercicio(container, ex))
            }
        }
    }

    private fun criarTituloTreino(letra: String, comEspacoAcima: Boolean): TextView =
        TextView(this).apply {
            text = "Treino $letra"
            textSize = 15f
            setTypeface(null, Typeface.BOLD)
            setTextColor(Color.parseColor("#0A42E4"))
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply {
                topMargin = if (comEspacoAcima) dp(12) else 0
                bottomMargin = dp(12)
            }
        }

    private fun criarLinhaExercicio(container: LinearLayout, ex: Map<String, Any>): View {
        val linha = LayoutInflater.from(this).inflate(R.layout.item_exercicio_home, container, false)

        val series = (ex["series"] as? Number)?.toInt() ?: 0
        val reps = (ex["repeticoes"] as? Number)?.toInt() ?: 0
        val carga = (ex["carga"] as? Number)?.toDouble() ?: 0.0

        linha.findViewById<TextView>(R.id.txtNomeExercicioHome).text =
            ex["nome"]?.toString().orEmpty()

        val textoSeries = if (series == 1) "1 série" else "$series séries"
        val textoReps = if (reps == 1) "1 repetição" else "$reps repetições"
        linha.findViewById<TextView>(R.id.txtDetalheExercicioHome).text =
            "$textoSeries • $textoReps"

        val chipCarga = linha.findViewById<TextView>(R.id.txtCargaExercicioHome)
        if (carga > 0) {
            chipCarga.text = "${formatarNumero(carga)}kg"
            chipCarga.visibility = View.VISIBLE
        } else {
            chipCarga.visibility = View.GONE
        }

        return linha
    }

    private fun mostrarStatusTreino(mensagem: String) {
        findViewById<TextView>(R.id.txt_subtitulo_treino_dia).text = "Sua ficha de treino"
        findViewById<LinearLayout>(R.id.container_exercicios_dia).visibility = View.GONE
        findViewById<TextView>(R.id.txt_mais_exercicios).visibility = View.GONE
        findViewById<TextView>(R.id.txt_status_treino_dia).apply {
            text = mensagem
            visibility = View.VISIBLE
        }
    }

    // 14.0 -> "14" | 12.5 -> "12,5"
    private fun formatarNumero(valor: Double): String =
        if (valor % 1.0 == 0.0) valor.toInt().toString() else valor.toString().replace('.', ',')

    // ---------- Aulas coletivas e card da semana ----------

    private fun carregarAulasColetivas() {
        db.collection("AulasColetivas")
            .whereEqualTo("ativa", true)
            .get()
            .addOnSuccessListener { documents ->
                aulasPorData.clear()
                for (doc in documents) {
                    val dataAula = doc.getString("data")?.trim()
                    if (!dataAula.isNullOrEmpty()) {
                        aulasPorData[dataAula] = doc.id
                    }
                }
                atualizarCardSemana()
            }
            .addOnFailureListener {
                atualizarCardSemana()
            }
    }

    private fun atualizarCardSemana() {
        val localePt = Locale("pt", "BR")
        val hoje = Calendar.getInstance()

        // Atualiza o nome do mês no topo do card azul
        val txtMes = findViewById<TextView>(R.id.text_mes)
        val nomeMes = SimpleDateFormat("MMMM", localePt).format(hoje.time)
        txtMes.text = nomeMes.replaceFirstChar {
            if (it.isLowerCase()) it.titlecase(localePt) else it.toString()
        }

        val diasSemanaAbrev = arrayOf("Dom", "Seg", "Ter", "Qua", "Qui", "Sex", "Sáb")
        val formatoDataBanco = SimpleDateFormat("dd/MM/yyyy", Locale.getDefault())

        val slotsIds = listOf(
            R.id.dia_slot_0,
            R.id.dia_slot_1,
            R.id.dia_slot_2,
            R.id.dia_slot_3,
            R.id.dia_slot_4
        )
        val textosSemanaIds = listOf(
            R.id.txt_dia_semana_0,
            R.id.txt_dia_semana_1,
            R.id.txt_dia_semana_2,
            R.id.txt_dia_semana_3,
            R.id.txt_dia_semana_4
        )
        val textosNumeroIds = listOf(
            R.id.txt_dia_numero_0,
            R.id.txt_dia_numero_1,
            R.id.txt_dia_numero_2,
            R.id.txt_dia_numero_3,
            R.id.txt_dia_numero_4
        )
        val iconesIds = listOf(
            R.id.img_dia_icone_0,
            R.id.img_dia_icone_1,
            R.id.img_dia_icone_2,
            R.id.img_dia_icone_3,
            R.id.img_dia_icone_4
        )

        val deslocamentos = listOf(-2, -1, 0, 1, 2)

        for (i in 0 until 5) {
            val calSlot = (hoje.clone() as Calendar).apply {
                add(Calendar.DAY_OF_MONTH, deslocamentos[i])
            }

            val dataFormatada = formatoDataBanco.format(calSlot.time)
            val diaNumero = calSlot.get(Calendar.DAY_OF_MONTH).toString()
            val diaSemana = diasSemanaAbrev[calSlot.get(Calendar.DAY_OF_WEEK) - 1]
            val ehHoje = deslocamentos[i] == 0

            val aulaId = aulasPorData[dataFormatada]
            val temAulaColetiva = aulaId != null

            val slotContainer = findViewById<LinearLayout>(slotsIds[i])
            val txtSemana = findViewById<TextView>(textosSemanaIds[i])
            val txtNumero = findViewById<TextView>(textosNumeroIds[i])
            val imgIcone = findViewById<ImageView>(iconesIds[i])

            txtSemana.text = diaSemana
            txtNumero.text = diaNumero

            when {
                // 1. Dia com Aula Coletiva: destaque branco sólido + halter azul + abre aulas coletivas
                temAulaColetiva -> {
                    slotContainer.setBackgroundResource(R.drawable.shape_circulo_branco)
                    slotContainer.backgroundTintList = ContextCompat.getColorStateList(this, android.R.color.white)

                    txtSemana.setTextColor(Color.parseColor("#0A42E4"))
                    txtSemana.setTypeface(null, Typeface.BOLD)
                    txtNumero.setTextColor(Color.parseColor("#0A42E4"))

                    imgIcone.setImageResource(R.drawable.haltere)
                    imgIcone.setColorFilter(Color.parseColor("#0A42E4"))
                    imgIcone.layoutParams = imgIcone.layoutParams.apply {
                        width = dp(14)
                        height = dp(14)
                    }

                    slotContainer.setOnClickListener {
                        val intent = Intent(this, ParticiparAulaColetivaActivity::class.java).apply {
                            putExtra("AULA_ID", aulaId)
                            putExtra("DATA_AULA", dataFormatada)
                        }
                        startActivity(intent)
                    }
                }

                // 2. Dia Atual (Hoje) sem aula coletiva: borda circular branca sutil
                ehHoje -> {
                    slotContainer.backgroundTintList = null
                    slotContainer.background = criarDestaqueDiaAtual()

                    txtSemana.setTextColor(Color.parseColor("#FFFFFF"))
                    txtSemana.setTypeface(null, Typeface.BOLD)
                    txtNumero.setTextColor(Color.parseColor("#FFFFFF"))

                    imgIcone.setImageResource(R.drawable.shape_circulo_branco)
                    imgIcone.setColorFilter(Color.parseColor("#FFFFFF"))
                    imgIcone.layoutParams = imgIcone.layoutParams.apply {
                        width = dp(8)
                        height = dp(8)
                    }

                    slotContainer.setOnClickListener {
                        Toast.makeText(this, "Hoje ($dataFormatada) - Sem aula coletiva", Toast.LENGTH_SHORT).show()
                    }
                }

                // 3. Dia comum
                else -> {
                    slotContainer.backgroundTintList = null
                    slotContainer.background = null

                    txtSemana.setTextColor(Color.parseColor("#B3FFFFFF"))
                    txtSemana.setTypeface(null, Typeface.NORMAL)
                    txtNumero.setTextColor(Color.parseColor("#FFFFFF"))

                    imgIcone.setImageResource(R.drawable.shape_circulo_branco)
                    imgIcone.setColorFilter(Color.parseColor("#88FFFFFF"))
                    imgIcone.layoutParams = imgIcone.layoutParams.apply {
                        width = dp(8)
                        height = dp(8)
                    }

                    slotContainer.setOnClickListener {
                        startActivity(Intent(this, CalendarioAlunoActivity::class.java))
                    }
                }
            }
        }
    }

    private fun criarDestaqueDiaAtual(): GradientDrawable {
        val bordaPx = dp(2)
        return GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(Color.parseColor("#26FFFFFF"))
            setStroke(bordaPx, Color.parseColor("#FFFFFF"))
        }
    }

    private fun dp(valor: Int): Int {
        return (valor * resources.displayMetrics.density).toInt()
    }
}