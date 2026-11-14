package com.example.moemafit.fluxoaluno

import android.content.Intent
import android.graphics.Color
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
import androidx.appcompat.app.AppCompatActivity
import com.example.moemafit.R
import java.util.Calendar

class CalendarioAlunoActivity : AppCompatActivity() {

    private val mesesAno = listOf(
        "Janeiro 2026", "Fevereiro 2026", "Março 2026", "Abril 2026",
        "Maio 2026", "Junho 2026", "Julho 2026", "Agosto 2026",
        "Setembro 2026", "Outubro 2026", "Novembro 2026", "Dezembro 2026"
    )

    private var mesAtualIndex = 10 // Começa em Novembro 2026
    private var diaSelecionadoGlobal: Int = -1

    private lateinit var txtMesAno: TextView
    private lateinit var gridViewCalendario: GridView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_calendario_aluno)

        txtMesAno = findViewById(R.id.txtMesAno)
        gridViewCalendario = findViewById(R.id.gridViewCalendario)

        // Sincroniza com o dia de hoje ao abrir
        sincronizarComDiaDeHoje()

        // --- 1. Menu Hambúrguer (Topo) ---
        findViewById<View>(R.id.imgMenu)?.setOnClickListener {
            val intent = Intent(this, MenuAlunoActivity::class.java)
            startActivity(intent)
        }

        // --- 2. Barra Inferior: Aulas Coletivas ---
        findViewById<View>(R.id.btn_nav_aula_coletiva)?.setOnClickListener {
            val intent = Intent(this, ParticiparAulaColetivaActivity::class.java)
            startActivity(intent)
        }

        // --- 3. Barra Inferior: Minha Ficha ---
        findViewById<View>(R.id.btn_minha_ficha)?.setOnClickListener {
            val intent = Intent(this, MinhaFichaAlunoActivity::class.java)
            startActivity(intent)
        }

        // --- 4. Barra Inferior: Opções ---
        findViewById<View>(R.id.btn_nav_opcoes)?.setOnClickListener {
            val intent = Intent(this, ConfiguracoesAlunoActivity::class.java)
            startActivity(intent)
        }

        // --- 5. Navegação de Meses (< e >) ---
        findViewById<ImageButton>(R.id.btnMesAnterior)?.setOnClickListener {
            if (mesAtualIndex > 0) {
                mesAtualIndex--
                atualizarCalendario()
            }
        }

        findViewById<ImageButton>(R.id.btnMesProximo)?.setOnClickListener {
            if (mesAtualIndex < mesesAno.size - 1) {
                mesAtualIndex++
                atualizarCalendario()
            }
        }

        atualizarCalendario()
    }

    private fun sincronizarComDiaDeHoje() {
        val calendar = Calendar.getInstance()
        val mesSistema = calendar.get(Calendar.MONTH)
        val anoSistema = calendar.get(Calendar.YEAR)
        diaSelecionadoGlobal = calendar.get(Calendar.DAY_OF_MONTH)

        val nomeMesAtual = quandoMesNome(mesSistema)
        val indexEncontrado = mesesAno.indexOf("$nomeMesAtual $anoSistema")
        if (indexEncontrado != -1) {
            mesAtualIndex = indexEncontrado
        }
    }

    private fun quandoMesNome(mes: Int): String {
        return when (mes) {
            Calendar.JANUARY -> "Janeiro"
            Calendar.FEBRUARY -> "Fevereiro"
            Calendar.MARCH -> "Março"
            Calendar.APRIL -> "Abril"
            Calendar.MAY -> "Maio"
            Calendar.JUNE -> "Junho"
            Calendar.JULY -> "Julho"
            Calendar.AUGUST -> "Agosto"
            Calendar.SEPTEMBER -> "Setembro"
            Calendar.OCTOBER -> "Outubro"
            Calendar.NOVEMBER -> "Novembro"
            Calendar.DECEMBER -> "Dezembro"
            else -> "Novembro"
        }
    }

    private fun atualizarCalendario() {
        val mesSelecionado = mesesAno[mesAtualIndex]
        txtMesAno.text = mesSelecionado

        val totalDias = when {
            mesSelecionado.startsWith("Fevereiro") -> 28
            mesSelecionado.startsWith("Abril") || mesSelecionado.startsWith("Junho") ||
                    mesSelecionado.startsWith("Setembro") || mesSelecionado.startsWith("Novembro") -> 30
            else -> 31
        }
        val diasDoMes = (1..totalDias).map { it.toString() }

        val calendarHoje = Calendar.getInstance()
        val mesHojeIndex = calendarHoje.get(Calendar.MONTH)
        val anoHoje = calendarHoje.get(Calendar.YEAR)
        val esMesAtualDoSistema = (mesesAno[mesAtualIndex] == "${quandoMesNome(mesHojeIndex)} $anoHoje")

        val adapter = object : BaseAdapter() {
            override fun getCount(): Int = diasDoMes.size
            override fun getItem(position: Int): Any = diasDoMes[position]
            override fun getItemId(position: Int): Long = position.toLong()

            override fun getView(position: Int, convertView: View?, parent: ViewGroup?): View {
                val view = convertView ?: LayoutInflater.from(this@CalendarioAlunoActivity)
                    .inflate(R.layout.item_dia_calendario, parent, false)

                val layoutContainer = view.findViewById<LinearLayout>(R.id.layoutContainerDia)
                val txtNumeroDia = view.findViewById<TextView>(R.id.txtNumeroDia)
                val imgHalterAula = view.findViewById<ImageView>(R.id.imgHalterAula)

                val diaStr = diasDoMes[position]
                txtNumeroDia.text = diaStr
                val diaInt = diaStr.toIntOrNull() ?: 0

                // Verifica se este dia é o dia selecionado/atual
                val isDiaAtivo = (esMesAtualDoSistema && diaInt == diaSelecionadoGlobal)

                if (isDiaAtivo) {
                    // Estilo idêntico à Home: Círculo Branco, Texto e Ícone Azuis
                    layoutContainer.setBackgroundResource(R.drawable.shape_circulo_branco)
                    txtNumeroDia.setTextColor(Color.parseColor("#0A42E4"))
                    imgHalterAula.visibility = View.VISIBLE
                    imgHalterAula.setColorFilter(Color.parseColor("#0A42E4"))
                } else {
                    // Estilo normal dos outros dias (fundo transparente, texto branco)
                    layoutContainer.background = null
                    txtNumeroDia.setTextColor(Color.WHITE)
                    imgHalterAula.visibility = View.GONE
                }

                return view
            }
        }

        gridViewCalendario.adapter = adapter

        // Permite ao aluno clicar noutro dia para o selecionar interativamente
        gridViewCalendario.setOnItemClickListener { _, _, position, _ ->
            val diaClicado = diasDoMes[position].toIntOrNull()
            if (diaClicado != null) {
                diaSelecionadoGlobal = diaClicado
                adapter.notifyDataSetChanged() // Atualiza o grid para mover o círculo branco para o novo dia

                // Opcional: Redirecionar para a aula coletiva ao clicar
                val intent = Intent(this, ParticiparAulaColetivaActivity::class.java)
                intent.putExtra("DIA_SELECIONADO", diaClicado)
                startActivity(intent)
            }
        }
    }
}