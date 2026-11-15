package com.example.moemafit.fluxoaluno

import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.View
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import com.example.moemafit.R
import com.google.firebase.firestore.FirebaseFirestore
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

class HomeAlunoActivity : AppCompatActivity() {

    private val db = FirebaseFirestore.getInstance()
    private val aulasPorData = mutableMapOf<String, String>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_home_aluno)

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

        // Preenche imediatamente os 5 dias com a data atual enquanto busca o Firestore
        atualizarCardSemana()
    }

    override fun onResume() {
        super.onResume()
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
        dp(20).toFloat()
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