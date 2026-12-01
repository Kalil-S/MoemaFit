package com.example.moemafit.fluxoprof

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
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import com.example.moemafit.FeedbackRepository
import com.example.moemafit.R
import com.example.moemafit.preencherItemFeedback
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

class HomeProf : AppCompatActivity() {

    private val db = FirebaseFirestore.getInstance()
    private val aulasPorData = mutableMapOf<String, String>()
    private var listenerFeedbacks: ListenerRegistration? = null

    // Pede permissão para notificações (Android 13+), usada nos avisos do professor
    private val pedirPermissaoNotificacoes =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { /* sem ação */ }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_home_prof)

        // Botão do menu superior (hambúrguer)
        findViewById<ImageButton>(R.id.btn_menu).setOnClickListener {
            startActivity(Intent(this, MenuActivity::class.java))
        }

        // Botão do calendário completo no topo do card azul
        findViewById<ImageButton>(R.id.btn_calendario_full).setOnClickListener {
            startActivity(Intent(this, CalendarioProfessor::class.java))
        }

        // Menu inferior: Aula coletiva
        findViewById<LinearLayout>(R.id.btn_nav_aula_coletiva).setOnClickListener {
            startActivity(Intent(this, CriarAulaColetivaActivity::class.java))
        }

        // Ver mais feedbacks
        findViewById<TextView>(R.id.text_veja_mais).setOnClickListener {
            startActivity(Intent(this, ListaFeedbacksActivity::class.java))
        }

        // Menu inferior: Criar ficha
        findViewById<LinearLayout>(R.id.btn_criarFicha).setOnClickListener {
            startActivity(Intent(this, CriarFicha::class.java))
        }

        // Menu inferior: Cadastrar
        findViewById<LinearLayout>(R.id.btn_cadastrar).setOnClickListener {
            startActivity(Intent(this, PreCadastroAluno::class.java))
        }

        // Menu inferior: Buscar
        findViewById<LinearLayout>(R.id.btn_nav_buscar).setOnClickListener {
            startActivity(Intent(this, BuscarAlunoActivity::class.java))
        }

        // Card de Feedbacks: 3 mais recentes, em tempo real (Firestore)
        carregarFeedbacksNaHome()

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
        LembreteProfessorScheduler.iniciar(this) // avisos de feedback e de dia de aula coletiva
    }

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
                // Mesmo sem conexão, mantém os dias atualizados na data de hoje
                atualizarCardSemana()
            }
    }

    private fun atualizarCardSemana() {
        val localePt = Locale("pt", "BR")
        val hoje = Calendar.getInstance()

        // Atualiza o nome do mês no topo do card azul (Ex: "Novembro")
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

        // Deslocamentos em relação a hoje: -2 (anteontem), -1 (ontem), 0 (hoje), +1 (amanhã), +2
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
                // 1. Dia com Aula Coletiva: destaque branco sólido + halter azul + abre detalhes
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
                        val intent = Intent(this, DetalhesAulaColetiva::class.java).apply {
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
                        startActivity(Intent(this, CalendarioProfessor::class.java))
                    }
                }
            }
        }
    }

    private fun criarDestaqueDiaAtual(): GradientDrawable {
        val bordaPx = dp(2)
        val raioPx = dp(20).toFloat()
        return GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = raioPx
            setColor(Color.parseColor("#26FFFFFF")) // Branco translúcido
            setStroke(bordaPx, Color.parseColor("#FFFFFF"))
        }
    }

    private fun dp(valor: Int): Int {
        return (valor * resources.displayMetrics.density).toInt()
    }

    private fun carregarFeedbacksNaHome() {
        val container = findViewById<LinearLayout>(R.id.container_feedbacks_home)
        val vazio = findViewById<TextView>(R.id.tv_feedbacks_home_vazio)

        listenerFeedbacks = FeedbackRepository.observar(
            limite = 3,
            onResultado = { lista ->
                container.removeAllViews()
                vazio.visibility = if (lista.isEmpty()) View.VISIBLE else View.GONE

                for (fb in lista) {
                    val item = LayoutInflater.from(this)
                        .inflate(R.layout.item_feedback_home, container, false)
                    preencherItemFeedback(item, fb)
                    item.setOnClickListener {
                        val intent = Intent(this, DetalhesFeedbackActivity::class.java)
                        intent.putExtra(DetalhesFeedbackActivity.EXTRA_FEEDBACK_ID, fb.id)
                        startActivity(intent)
                    }
                    container.addView(item)
                }
            },
            onErro = {
                vazio.text = "Não foi possível carregar os feedbacks."
                vazio.visibility = View.VISIBLE
            }
        )
    }

    override fun onDestroy() {
        listenerFeedbacks?.remove()
        super.onDestroy()
    }
}
