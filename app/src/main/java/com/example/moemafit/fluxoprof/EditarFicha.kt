package com.example.moemafit.fluxoprof

import android.app.Dialog
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.ImageButton
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Spinner
import android.widget.ArrayAdapter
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
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class EditarFichaActivity : AppCompatActivity() {

    private data class ExercicioEdicao(
        var nome: String,
        var series: Int,
        var repeticoes: Int,
        var carga: Double,
        var descanso: String,
        var descansoSegundos: Int
    )

    private val db = FirebaseFirestore.getInstance()
    private var fichaRef: DocumentReference? = null
    private var alunoId: String? = null

    private var nomeFichaAtual: String = ""
    private var objetivoAtual: String = ""
    private var pesoAtual: Double = 0.0
    private var diasSemanaAtual: Int = 0

    private val listaTreinoA = mutableListOf<ExercicioEdicao>()
    private val listaTreinoB = mutableListOf<ExercicioEdicao>()
    private val listaTreinoC = mutableListOf<ExercicioEdicao>()

    private lateinit var txtTitulo: TextView
    private lateinit var txtObjetivo: TextView
    private lateinit var txtPeso: TextView
    private lateinit var txtDiasSemana: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_editar_ficha)

        txtTitulo = findViewById(R.id.txt_titulo_editar)
        txtObjetivo = findViewById(R.id.txt_objetivo_editar)
        txtPeso = findViewById(R.id.txt_peso_editar)
        txtDiasSemana = findViewById(R.id.txt_dias_semana_editar)

        findViewById<ImageButton>(R.id.btn_voltar_detalhes_coletiva).setOnClickListener {
            finish()
        }

        findViewById<MaterialButton>(R.id.btn_cancelar).setOnClickListener {
            finish()
        }

        findViewById<MaterialButton>(R.id.btn_salvar_pre_cadastro).setOnClickListener {
            abrirDialogSalvar()
        }

        findViewById<MaterialCardView>(R.id.card_editar_info_geral).setOnClickListener {
            abrirEdicaoInfoGeral()
        }

        findViewById<MaterialCardView>(R.id.card_editar_treino_a).setOnClickListener {
            abrirEdicaoTreino("Treino A", listaTreinoA, R.id.container_editar_treino_a)
        }
        findViewById<MaterialCardView>(R.id.card_editar_treino_b).setOnClickListener {
            abrirEdicaoTreino("Treino B", listaTreinoB, R.id.container_editar_treino_b)
        }
        findViewById<MaterialCardView>(R.id.card_editar_treino_c).setOnClickListener {
            abrirEdicaoTreino("Treino C", listaTreinoC, R.id.container_editar_treino_c)
        }

        resolverReferenciaFicha()
        carregarDadosDoFirebase()
    }

    private fun resolverReferenciaFicha() {
        val fichaPath = intent.getStringExtra("FICHA_PATH")?.takeIf { it.isNotBlank() }
        alunoId = intent.getStringExtra("ALUNO_ID")?.takeIf { it.isNotBlank() }
        val fichaId = intent.getStringExtra("FICHA_ID")?.takeIf { it.isNotBlank() }

        fichaRef = when {
            fichaPath != null -> {
                val ref = db.document(fichaPath)
                if (alunoId == null) alunoId = ref.parent.parent?.id
                ref
            }
            alunoId != null && fichaId != null -> {
                db.collection("Alunos").document(alunoId!!).collection("Fichas").document(fichaId)
            }
            else -> null
        }

        if (fichaRef == null) {
            Toast.makeText(this, "Não foi possível identificar a ficha para edição.", Toast.LENGTH_SHORT).show()
            finish()
        }
    }

    private fun carregarDadosDoFirebase() {
        val ref = fichaRef ?: return

        ref.get()
            .addOnSuccessListener { doc ->
                if (!doc.exists()) {
                    Toast.makeText(this, "Ficha não encontrada no banco.", Toast.LENGTH_SHORT).show()
                    finish()
                    return@addOnSuccessListener
                }

                nomeFichaAtual = doc.getString("nomeFicha")?.takeIf { it.isNotBlank() } ?: "Ficha"
                objetivoAtual = doc.getString("objetivo")?.trim().orEmpty()
                pesoAtual = (doc.get("pesoAluno") as? Number)?.toDouble() ?: 0.0
                diasSemanaAtual = doc.getLong("diasSemana")?.toInt() ?: 0

                atualizarCabecalhoNaTela()

                listaTreinoA.clear()
                listaTreinoA.addAll(lerListaExercicios(doc.get("treinoA")))

                listaTreinoB.clear()
                listaTreinoB.addAll(lerListaExercicios(doc.get("treinoB")))

                listaTreinoC.clear()
                listaTreinoC.addAll(lerListaExercicios(doc.get("treinoC")))

                renderizarTreino(R.id.container_editar_treino_a, listaTreinoA)
                renderizarTreino(R.id.container_editar_treino_b, listaTreinoB)
                renderizarTreino(R.id.container_editar_treino_c, listaTreinoC)
            }
            .addOnFailureListener { e ->
                Toast.makeText(this, "Erro ao carregar ficha: ${e.message}", Toast.LENGTH_LONG).show()
            }
    }

    private fun lerListaExercicios(raw: Any?): List<ExercicioEdicao> {
        val listaMapas = raw as? List<*> ?: return emptyList()
        return listaMapas.mapNotNull { item ->
            val mapa = item as? Map<*, *> ?: return@mapNotNull null
            val nome = mapa["nome"]?.toString()?.trim().orEmpty()
            if (nome.isEmpty()) return@mapNotNull null

            val series = (mapa["series"] as? Number)?.toInt() ?: 0
            val repeticoes = (mapa["repeticoes"] as? Number)?.toInt() ?: 0
            val carga = (mapa["carga"] as? Number)?.toDouble() ?: 0.0
            val descansoSegundos = (mapa["descansoSegundos"] as? Number)?.toInt() ?: 0
            val descansoTexto = mapa["descanso"]?.toString()?.takeIf { it.isNotBlank() }
                ?: if (descansoSegundos > 0) formatarDescanso(descansoSegundos) else "-"

            ExercicioEdicao(
                nome = nome,
                series = series,
                repeticoes = repeticoes,
                carga = carga,
                descanso = descansoTexto,
                descansoSegundos = descansoSegundos
            )
        }
    }

    private fun atualizarCabecalhoNaTela() {
        txtTitulo.text = "Editando $nomeFichaAtual"
        txtObjetivo.text = "Objetivo: ${objetivoAtual.ifBlank { "-" }}"
        txtPeso.text = if (pesoAtual > 0) {
            val formatado = if (pesoAtual % 1.0 == 0.0) pesoAtual.toInt().toString()
            else pesoAtual.toString().replace('.', ',')
            "Peso: $formatado kg"
        } else {
            "Peso: -"
        }
        txtDiasSemana.text = if (diasSemanaAtual > 0) {
            "Frequência: $diasSemanaAtual ${if (diasSemanaAtual == 1) "dia" else "dias"}/semana"
        } else {
            "Frequência: Não definida (toque para definir)"
        }
    }

    private fun renderizarTreino(containerId: Int, exercicios: List<ExercicioEdicao>) {
        val container = findViewById<LinearLayout>(containerId)
        container.removeAllViews()

        if (exercicios.isEmpty()) {
            val vazio = TextView(this).apply {
                text = "Nenhum exercício cadastrado. Toque para adicionar."
                textSize = 13f
                setTextColor(Color.parseColor("#888888"))
                setPadding(0, dp(4), 0, dp(4))
            }
            container.addView(vazio)
            return
        }

        exercicios.forEachIndexed { index, ex ->
            val linha = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply {
                    if (index < exercicios.lastIndex) bottomMargin = dp(8)
                }
            }

            fun celula(texto: String, peso: Float, centro: Boolean = true) = TextView(this).apply {
                text = texto
                textSize = 14f
                setTextColor(Color.parseColor("#333333"))
                if (centro) textAlignment = View.TEXT_ALIGNMENT_CENTER
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, peso)
            }

            val cargaTxt = if (ex.carga > 0) {
                if (ex.carga % 1.0 == 0.0) "${ex.carga.toInt()}kg"
                else "${ex.carga.toString().replace('.', ',')}kg"
            } else "-"

            linha.addView(celula(ex.nome, 3f, centro = false))
            linha.addView(celula(if (ex.series > 0) ex.series.toString() else "-", 1f))
            linha.addView(celula(if (ex.repeticoes > 0) ex.repeticoes.toString() else "-", 1f))
            linha.addView(celula(cargaTxt, 1f))
            linha.addView(celula(ex.descanso.ifBlank { "-" }, 1.5f))

            container.addView(linha)

            if (index < exercicios.lastIndex) {
                val divisor = View(this).apply {
                    setBackgroundColor(Color.parseColor("#F0F0F0"))
                    layoutParams = LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        dp(1)
                    ).apply { bottomMargin = dp(8) }
                }
                container.addView(divisor)
            }
        }
    }

    private fun abrirEdicaoInfoGeral() {
        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(12), dp(20), dp(8))
        }

        val editObjetivo = EditText(this).apply {
            hint = "Objetivo (Ex: Hipertrofia)"
            setText(objetivoAtual)
            inputType = InputType.TYPE_CLASS_TEXT
        }

        val editPeso = EditText(this).apply {
            hint = "Peso do aluno (Kg)"
            if (pesoAtual > 0) setText(pesoAtual.toString().replace('.', ','))
            inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_DECIMAL
        }

        val opcoesDias = listOf(
            "Não definido",
            "1 dia por semana",
            "2 dias por semana",
            "3 dias por semana",
            "4 dias por semana",
            "5 dias por semana",
            "6 dias por semana",
            "7 dias por semana"
        )
        val spinnerDias = Spinner(this).apply {
            adapter = ArrayAdapter(this@EditarFichaActivity, android.R.layout.simple_spinner_dropdown_item, opcoesDias)
            setSelection(diasSemanaAtual.coerceIn(0, 7))
        }

        layout.addView(editObjetivo)
        layout.addView(editPeso)
        layout.addView(spinnerDias)

        AlertDialog.Builder(this)
            .setTitle("Editar dados da ficha")
            .setView(layout)
            .setPositiveButton("Aplicar") { _, _ ->
                objetivoAtual = editObjetivo.text.toString().trim()
                pesoAtual = editPeso.text.toString().trim().replace(',', '.').toDoubleOrNull() ?: 0.0
                diasSemanaAtual = spinnerDias.selectedItemPosition
                atualizarCabecalhoNaTela()
            }
            .setNegativeButton("Cancelar", null)
            .show()
    }

    private fun abrirEdicaoTreino(
        titulo: String,
        lista: MutableList<ExercicioEdicao>,
        containerId: Int
    ) {
        val form = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(8), dp(20), dp(8))
        }

        val campos = mutableListOf<List<EditText>>()

        fun adicionarBlocoCampos(ex: ExercicioEdicao?) {
            val campoNome = EditText(this).apply {
                hint = "Nome do exercício (deixe vazio para remover)"
                setText(ex?.nome.orEmpty())
                inputType = InputType.TYPE_CLASS_TEXT
            }

            val linhaNumeros = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                setPadding(0, 0, 0, dp(16))
            }

            val campoSeries = EditText(this).apply {
                hint = "Série"
                if ((ex?.series ?: 0) > 0) setText(ex!!.series.toString())
                gravity = Gravity.CENTER
                inputType = InputType.TYPE_CLASS_NUMBER
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            }

            val campoRep = EditText(this).apply {
                hint = "Rep."
                if ((ex?.repeticoes ?: 0) > 0) setText(ex!!.repeticoes.toString())
                gravity = Gravity.CENTER
                inputType = InputType.TYPE_CLASS_NUMBER
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            }

            val campoCarga = EditText(this).apply {
                hint = "Carga"
                if ((ex?.carga ?: 0.0) > 0) setText(ex!!.carga.toString().replace('.', ','))
                gravity = Gravity.CENTER
                inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_DECIMAL
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            }

            val campoDesc = EditText(this).apply {
                hint = "Desc. (ex: 0:45)"
                setText(ex?.descanso?.takeIf { it != "-" }.orEmpty())
                gravity = Gravity.CENTER
                inputType = InputType.TYPE_CLASS_TEXT
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.3f)
            }

            linhaNumeros.addView(campoSeries)
            linhaNumeros.addView(campoRep)
            linhaNumeros.addView(campoCarga)
            linhaNumeros.addView(campoDesc)

            form.addView(campoNome)
            form.addView(linhaNumeros)

            campos.add(listOf(campoNome, campoSeries, campoRep, campoCarga, campoDesc))
        }

        if (lista.isEmpty()) {
            adicionarBlocoCampos(null)
        } else {
            lista.forEach { adicionarBlocoCampos(it) }
        }

        val btnAddMais = MaterialButton(this, null, com.google.android.material.R.attr.borderlessButtonStyle).apply {
            text = "+ Adicionar exercício"
            setTextColor(Color.parseColor("#0A42E4"))
            setOnClickListener { adicionarBlocoCampos(null) }
        }

        val containerDialog = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            addView(form)
            addView(btnAddMais)
        }

        val scroll = ScrollView(this).apply { addView(containerDialog) }

        AlertDialog.Builder(this)
            .setTitle("Editar $titulo")
            .setView(scroll)
            .setPositiveButton("Aplicar") { _, _ ->
                lista.clear()
                campos.forEach { linha ->
                    val nome = linha[0].text.toString().trim()
                    if (nome.isNotEmpty()) {
                        val series = linha[1].text.toString().trim().toIntOrNull() ?: 0
                        val rep = linha[2].text.toString().trim().toIntOrNull() ?: 0
                        val carga = linha[3].text.toString().trim().replace(',', '.').toDoubleOrNull() ?: 0.0
                        val descRaw = linha[4].text.toString().trim()
                        val seg = calcularSegundos(descRaw)
                        val descFormatado = when {
                            seg > 0 -> formatarDescanso(seg)
                            descRaw.isNotEmpty() -> descRaw
                            else -> "-"
                        }
                        lista.add(ExercicioEdicao(nome, series, rep, carga, descFormatado, seg))
                    }
                }
                renderizarTreino(containerId, lista)
            }
            .setNegativeButton("Cancelar", null)
            .show()
    }

    private fun calcularSegundos(texto: String): Int {
        val limpo = texto.trim()
        if (limpo.isEmpty()) return 0
        if (limpo.contains(":")) {
            val partes = limpo.split(":")
            val min = partes.getOrNull(0)?.toIntOrNull() ?: 0
            val seg = partes.getOrNull(1)?.toIntOrNull() ?: 0
            return min * 60 + seg
        }
        return limpo.toIntOrNull() ?: 0
    }

    private fun formatarDescanso(totalSegundos: Int): String {
        val min = totalSegundos / 60
        val seg = totalSegundos % 60
        return when {
            min > 0 && seg > 0 -> "$min min $seg seg"
            min > 0 -> "$min min"
            else -> "$seg seg"
        }
    }

    private fun converterParaMapas(lista: List<ExercicioEdicao>): List<Map<String, Any>> {
        return lista.map { ex ->
            mapOf(
                "nome" to ex.nome,
                "series" to ex.series,
                "repeticoes" to ex.repeticoes,
                "carga" to ex.carga,
                "descanso" to ex.descanso,
                "descansoSegundos" to ex.descansoSegundos
            )
        }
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
            salvarAlteracoesNoFirebase()
        }

        dialog.show()
    }

    private fun salvarAlteracoesNoFirebase() {
        val ref = fichaRef ?: return
        val btnSalvar = findViewById<MaterialButton>(R.id.btn_salvar_pre_cadastro)
        btnSalvar.isEnabled = false
        btnSalvar.text = "Salvando..."

        val atualizacoes = hashMapOf<String, Any>(
            "objetivo" to objetivoAtual,
            "pesoAluno" to pesoAtual,
            "diasSemana" to diasSemanaAtual,
            "treinoA" to converterParaMapas(listaTreinoA),
            "treinoB" to converterParaMapas(listaTreinoB),
            "treinoC" to converterParaMapas(listaTreinoC),
            "dataAlteracao" to FieldValue.serverTimestamp()
        )

        ref.update(atualizacoes)
            .addOnSuccessListener {
                btnSalvar.isEnabled = true
                btnSalvar.text = "Salvar"

                val data = SimpleDateFormat("dd/MM/yyyy", Locale("pt", "BR")).format(Date())
                Toast.makeText(this, "Edição salva com sucesso!", Toast.LENGTH_SHORT).show()

                val intent = Intent(this, PerfilAlunoAchadoActivity::class.java).apply {
                    putExtra("data_alteracao", data)
                    alunoId?.let { putExtra("ALUNO_ID", it) }
                    flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
                }
                startActivity(intent)
                finish()
            }
            .addOnFailureListener { e ->
                btnSalvar.isEnabled = true
                btnSalvar.text = "Salvar"
                Toast.makeText(this, "Erro ao salvar edição: ${e.message}", Toast.LENGTH_LONG).show()
            }
    }

    private fun dp(valor: Int) = (valor * resources.displayMetrics.density).toInt()
}