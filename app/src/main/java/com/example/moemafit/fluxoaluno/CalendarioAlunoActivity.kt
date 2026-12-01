package com.example.moemafit.fluxoaluno

import android.content.Intent
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.BaseAdapter
import android.widget.GridView
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.example.moemafit.R
import com.google.firebase.firestore.FirebaseFirestore
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

class CalendarioAlunoActivity : AppCompatActivity() {

    private val db = FirebaseFirestore.getInstance()

    private val calendarAtual = Calendar.getInstance()
    private var calendarioHoje = Calendar.getInstance()

    // Mapa ligando a data ("dd/MM/yyyy") ao ID do documento da aula no Firestore
    private val aulasPorData = mutableMapOf<String, String>()

    private lateinit var txtMesAno: TextView
    private lateinit var txtStreak: TextView
    private lateinit var gridViewCalendario: GridView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_calendario_aluno)

        txtMesAno = findViewById(R.id.txtMesAno)
        txtStreak = findViewById(R.id.txtStreak)
        gridViewCalendario = findViewById(R.id.gridViewCalendario)

        // 0. Logo e texto "Unifor" (topo) -> volta para a Home do aluno
        findViewById<View>(R.id.headerLogoUnifor)?.setOnClickListener {
            val intent = Intent(this, HomeAlunoActivity::class.java)
            intent.flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            startActivity(intent)
        }

        // 1. Menu Hambúrguer (Topo)
        findViewById<View>(R.id.imgMenu)?.setOnClickListener {
            startActivity(Intent(this, MenuAlunoActivity::class.java))
        }

        // 2. Barra Inferior: Aulas Coletivas
        findViewById<View>(R.id.btn_nav_aula_coletiva)?.setOnClickListener {
            startActivity(Intent(this, ParticiparAulaColetivaActivity::class.java))
        }

        // 3. Barra Inferior: Minha Ficha
        findViewById<View>(R.id.btn_minha_ficha)?.setOnClickListener {
            startActivity(Intent(this, MinhaFichaAlunoActivity::class.java))
        }

        // 4. Barra Inferior: Opções
        findViewById<View>(R.id.btn_nav_opcoes)?.setOnClickListener {
            startActivity(Intent(this, ConfiguracoesAlunoActivity::class.java))
        }

        // 5. Navegação de Meses (< e >)
        findViewById<ImageButton>(R.id.btnMesAnterior)?.setOnClickListener {
            calendarAtual.add(Calendar.MONTH, -1)
            atualizarCalendario()
        }

        findViewById<ImageButton>(R.id.btnMesProximo)?.setOnClickListener {
            calendarAtual.add(Calendar.MONTH, 1)
            atualizarCalendario()
        }

        // 6. Botão da loja de pontos
        findViewById<View>(R.id.btnPontos)?.setOnClickListener {
            startActivity(Intent(this, PontosAlunoActivity::class.java))
        }

        // Desenha imediatamente no mês/ano atual enquanto busca o Firebase
        atualizarCalendario()
    }

    override fun onResume() {
        super.onResume()
        calendarioHoje = Calendar.getInstance()
        carregarAulasColetivas()
        carregarStreak()
    }

    // Confere se o streak foi perdido e mostra o valor atual embaixo do fogo
    private fun carregarStreak() {
        val alunoId = getSharedPreferences("sessao", MODE_PRIVATE).getString("id", null)
        if (alunoId.isNullOrBlank()) {
            txtStreak.text = "Streak: 0"
            return
        }

        StreakHelper.verificar(
            alunoId,
            aoConcluir = { estado -> txtStreak.text = "Streak: ${estado.streak}" },
            aoFalhar = {
                // Mantém o valor que já está na tela se der erro de conexão
            }
        )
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
                atualizarCalendario()
            }
            .addOnFailureListener { e ->
                Toast.makeText(this, "Erro ao carregar aulas: ${e.message}", Toast.LENGTH_SHORT).show()
            }
    }

    private fun atualizarCalendario() {
        val localePt = Locale("pt", "BR")
        val mesAnoFormat = SimpleDateFormat("MMMM yyyy", localePt)
        val textoMes = mesAnoFormat.format(calendarAtual.time)

        txtMesAno.text = textoMes.replaceFirstChar {
            if (it.isLowerCase()) it.titlecase(localePt) else it.toString()
        }

        val diasDoMes = mutableListOf<Int?>()
        val tempCal = calendarAtual.clone() as Calendar
        tempCal.set(Calendar.DAY_OF_MONTH, 1)

        val primeiroDiaSemana = tempCal.get(Calendar.DAY_OF_WEEK) - 1
        val maxDias = tempCal.getActualMaximum(Calendar.DAY_OF_MONTH)

        for (i in 0 until primeiroDiaSemana) {
            diasDoMes.add(null)
        }

        for (i in 1..maxDias) {
            diasDoMes.add(i)
        }

        val mesExibido = calendarAtual.get(Calendar.MONTH) + 1
        val anoExibido = calendarAtual.get(Calendar.YEAR)

        gridViewCalendario.adapter = object : BaseAdapter() {
            override fun getCount(): Int = diasDoMes.size
            override fun getItem(position: Int): Any? = diasDoMes[position]
            override fun getItemId(position: Int): Long = position.toLong()

            override fun getView(position: Int, convertView: View?, parent: ViewGroup?): View {
                val context = parent?.context ?: this@CalendarioAlunoActivity
                val view = convertView ?: LayoutInflater.from(context)
                    .inflate(R.layout.item_dia_calendario, parent, false)

                val dia = diasDoMes[position]
                val container = view.findViewById<LinearLayout>(R.id.layoutContainerDia)
                val txtNumero = view.findViewById<TextView>(R.id.txtNumeroDia)
                val imgHalter = view.findViewById<ImageView>(R.id.imgHalterAula)

                if (dia == null) {
                    txtNumero?.text = ""
                    imgHalter?.visibility = View.GONE
                    container?.background = null
                    container?.isEnabled = false
                } else {
                    txtNumero?.text = dia.toString()
                    container?.isEnabled = true

                    val dataFormatada = String.format(
                        Locale.getDefault(),
                        "%02d/%02d/%04d",
                        dia,
                        mesExibido,
                        anoExibido
                    )

                    val aulaId = aulasPorData[dataFormatada]
                    val temAulaColetiva = aulaId != null

                    val ehHoje = (dia == calendarioHoje.get(Calendar.DAY_OF_MONTH) &&
                            calendarAtual.get(Calendar.MONTH) == calendarioHoje.get(Calendar.MONTH) &&
                            calendarAtual.get(Calendar.YEAR) == calendarioHoje.get(Calendar.YEAR))

                    when {
                        // 1. Dia com Aula Coletiva: círculo branco sólido e halter azul
                        temAulaColetiva -> {
                            container?.setBackgroundResource(R.drawable.shape_circulo_branco)
                            txtNumero?.setTextColor(Color.parseColor("#0A42E4"))
                            imgHalter?.visibility = View.VISIBLE
                            imgHalter?.setColorFilter(Color.parseColor("#0A42E4"))

                            container?.setOnClickListener {
                                val intent = Intent(this@CalendarioAlunoActivity, ParticiparAulaColetivaActivity::class.java).apply {
                                    putExtra("AULA_ID", aulaId)
                                    putExtra("DATA_AULA", dataFormatada)
                                }
                                startActivity(intent)
                            }
                        }

                        // 2. Data atual (Hoje) sem aula coletiva: destaque sutil com borda circular branca
                        ehHoje -> {
                            container?.background = criarDestaqueDiaAtual()
                            txtNumero?.setTextColor(Color.parseColor("#FFFFFF"))
                            imgHalter?.visibility = View.GONE

                            container?.setOnClickListener {
                                Toast.makeText(
                                    this@CalendarioAlunoActivity,
                                    "Hoje ($dataFormatada) - Nenhuma aula coletiva",
                                    Toast.LENGTH_SHORT
                                ).show()
                            }
                        }

                        // 3. Dia comum do mês
                        else -> {
                            container?.background = null
                            txtNumero?.setTextColor(Color.parseColor("#FFFFFF"))
                            imgHalter?.visibility = View.GONE

                            container?.setOnClickListener {
                                Toast.makeText(
                                    this@CalendarioAlunoActivity,
                                    "Dia $dataFormatada selecionado",
                                    Toast.LENGTH_SHORT
                                ).show()
                            }
                        }
                    }
                }
                return view
            }
        }
    }

    private fun criarDestaqueDiaAtual(): GradientDrawable {
        val bordaPx = (2 * resources.displayMetrics.density).toInt()
        return GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(Color.parseColor("#26FFFFFF")) // Branco com 15% de opacidade
            setStroke(bordaPx, Color.parseColor("#FFFFFF"))
        }
    }
}