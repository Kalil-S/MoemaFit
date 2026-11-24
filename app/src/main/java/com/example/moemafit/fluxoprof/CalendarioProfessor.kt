package com.example.moemafit.fluxoprof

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

class CalendarioProfessor : AppCompatActivity() {

    private val db = FirebaseFirestore.getInstance()

    private val calendarAtual = Calendar.getInstance()
    private var calendarioHoje = Calendar.getInstance()

    // Mapa ligando a data ("dd/MM/yyyy") ao ID do documento da aula no Firestore
    private val aulasPorData = mutableMapOf<String, String>()

    private lateinit var txtMesAno: TextView
    private lateinit var gridViewCalendario: GridView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_calendario_professor)

        txtMesAno = findViewById(R.id.txtMesAno)
        gridViewCalendario = findViewById(R.id.gridViewCalendario)

        // Menu do topo
        findViewById<ImageButton>(R.id.imgMenu).setOnClickListener {
            startActivity(Intent(this, MenuActivity::class.java))
        }

        // Menu inferior (ids do XML: menuAulaColetiva, menuCriarFicha, menuCadastrar, menuOpcoes)
        findViewById<View>(R.id.menuAulaColetiva).setOnClickListener {
            startActivity(Intent(this, CriarAulaColetivaActivity::class.java))
        }
        findViewById<View>(R.id.menuCriarFicha).setOnClickListener {
            startActivity(Intent(this, CriarFicha::class.java))
        }
        findViewById<View>(R.id.menuCadastrar).setOnClickListener {
            startActivity(Intent(this, PreCadastroAluno::class.java))
        }
        findViewById<View>(R.id.menuOpcoes).setOnClickListener {
            startActivity(Intent(this, MenuActivity::class.java))
        }
        findViewById<ImageView>(R.id.imgLogoUnifor).setOnClickListener {
            val intent = Intent(this, HomeProf::class.java)
            intent.flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            startActivity(intent)
        }
        findViewById<TextView>(R.id.UniforLogo).setOnClickListener {
            val intent = Intent(this, HomeProf::class.java)
            intent.flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            startActivity(intent)
        }

        // Navegação de meses
        findViewById<ImageButton>(R.id.btnMesAnterior).setOnClickListener {
            calendarAtual.add(Calendar.MONTH, -1)
            atualizarCalendario()
        }
        findViewById<ImageButton>(R.id.btnMesProximo).setOnClickListener {
            calendarAtual.add(Calendar.MONTH, 1)
            atualizarCalendario()
        }

        atualizarCalendario()
    }

    override fun onResume() {
        super.onResume()
        calendarioHoje = Calendar.getInstance()
        carregarAulasColetivas()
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
                val context = parent?.context ?: this@CalendarioProfessor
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
                        // 1. Dia com Aula Coletiva: círculo branco sólido e abre detalhes da aula específica
                        temAulaColetiva -> {
                            container?.setBackgroundResource(R.drawable.shape_circulo_branco)
                            txtNumero?.setTextColor(Color.parseColor("#0A42E4"))
                            imgHalter?.visibility = View.VISIBLE
                            imgHalter?.setColorFilter(Color.parseColor("#0A42E4"))

                            container?.setOnClickListener {
                                val intent = Intent(this@CalendarioProfessor, DetalhesAulaColetiva::class.java).apply {
                                    putExtra("AULA_ID", aulaId)
                                    putExtra("DATA_AULA", dataFormatada)
                                }
                                startActivity(intent)
                            }
                        }

                        // 2. Data atual (Hoje) sem aula coletiva
                        ehHoje -> {
                            container?.background = criarDestaqueDiaAtual()
                            txtNumero?.setTextColor(Color.parseColor("#FFFFFF"))
                            imgHalter?.visibility = View.GONE

                            container?.setOnClickListener {
                                Toast.makeText(
                                    this@CalendarioProfessor,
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
                                    this@CalendarioProfessor,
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
            setColor(Color.parseColor("#26FFFFFF"))
            setStroke(bordaPx, Color.parseColor("#FFFFFF"))
        }
    }
}