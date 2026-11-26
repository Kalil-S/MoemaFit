package com.example.moemafit.fluxoprof

import android.app.DatePickerDialog
import android.app.Dialog
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.text.InputType
import android.text.method.DigitsKeyListener
import android.view.Gravity
import android.view.ViewGroup
import android.widget.EditText
import android.widget.ImageButton
import android.widget.LinearLayout
import android.widget.NumberPicker
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import com.example.moemafit.R
import com.google.android.material.button.MaterialButton
import com.google.android.material.textfield.TextInputEditText
import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import java.util.Calendar
import java.util.Locale

class EditarFichaActivity : AppCompatActivity() {

    private lateinit var ref: DocumentReference

    private lateinit var edtNome: TextInputEditText
    private lateinit var edtObjetivo: TextInputEditText
    private lateinit var edtPeso: TextInputEditText
    private lateinit var edtValidade: TextInputEditText
    private lateinit var edtObservacoes: TextInputEditText

    private lateinit var containerA: LinearLayout
    private lateinit var containerB: LinearLayout
    private lateinit var containerC: LinearLayout

    // Só deixa salvar depois que a ficha foi carregada do banco
    private var fichaCarregada = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_editar_ficha)

        val alunoId = intent.getStringExtra("ALUNO_ID")
        val fichaId = intent.getStringExtra("FICHA_ID")
        if (alunoId == null || fichaId == null) {
            Toast.makeText(this, "Ficha não encontrada.", Toast.LENGTH_SHORT).show()
            finish()
            return
        }

        ref = FirebaseFirestore.getInstance()
            .collection("Alunos").document(alunoId)
            .collection("Fichas").document(fichaId)

        edtNome = findViewById(R.id.edt_nome_ficha)
        edtObjetivo = findViewById(R.id.edt_objetivo)
        edtPeso = findViewById(R.id.edt_peso)
        edtValidade = findViewById(R.id.edt_validade)
        edtObservacoes = findViewById(R.id.edt_observacoes)

        containerA = findViewById(R.id.container_editar_a)
        containerB = findViewById(R.id.container_editar_b)
        containerC = findViewById(R.id.container_editar_c)

        edtPeso.keyListener = DigitsKeyListener.getInstance("0123456789.,")
        edtValidade.setOnClickListener { abrirCalendarioValidade() }

        findViewById<ImageButton>(R.id.btn_voltar_detalhes_coletiva).setOnClickListener { finish() }
        findViewById<MaterialButton>(R.id.btn_cancelar).setOnClickListener { finish() }

        findViewById<MaterialButton>(R.id.btn_add_a).setOnClickListener { adicionarLinha(containerA) }
        findViewById<MaterialButton>(R.id.btn_add_b).setOnClickListener { adicionarLinha(containerB) }
        findViewById<MaterialButton>(R.id.btn_add_c).setOnClickListener { adicionarLinha(containerC) }

        findViewById<MaterialButton>(R.id.btn_salvar_pre_cadastro).setOnClickListener {
            if (!fichaCarregada) {
                Toast.makeText(this, "Aguarde a ficha carregar.", Toast.LENGTH_SHORT).show()
            } else if (edtNome.text.toString().trim().isEmpty()) {
                Toast.makeText(this, "Informe o nome da ficha.", Toast.LENGTH_SHORT).show()
            } else {
                abrirDialogSalvar()
            }
        }

        carregarFicha()
    }

    // ---------- Carregar dados reais ----------

    private fun carregarFicha() {
        ref.get()
            .addOnSuccessListener { doc ->
                if (!doc.exists()) {
                    Toast.makeText(this, "Esta ficha não existe mais.", Toast.LENGTH_SHORT).show()
                    finish()
                    return@addOnSuccessListener
                }

                val nome = doc.getString("nomeFicha") ?: ""
                findViewById<TextView>(R.id.txt_titulo_editar).text =
                    if (nome.isBlank()) "Editando ficha" else "Editando $nome"

                edtNome.setText(nome)
                edtObjetivo.setText(doc.getString("objetivo") ?: "")
                edtValidade.setText(doc.getString("validade") ?: "")
                edtObservacoes.setText(doc.getString("observacoes") ?: "")

                val peso = doc.getDouble("pesoAluno") ?: 0.0
                edtPeso.setText(if (peso == 0.0) "" else formatarNumero(peso))

                preencherTreino(containerA, doc.get("treinoA"))
                preencherTreino(containerB, doc.get("treinoB"))
                preencherTreino(containerC, doc.get("treinoC"))

                fichaCarregada = true
            }
            .addOnFailureListener { e ->
                Toast.makeText(this, "Erro ao carregar a ficha: ${e.message}", Toast.LENGTH_LONG).show()
            }
    }

    private fun preencherTreino(container: LinearLayout, dados: Any?) {
        @Suppress("UNCHECKED_CAST")
        val exercicios = dados as? List<Map<String, Any>> ?: emptyList()

        container.removeAllViews()
        exercicios.forEach { ex ->
            val series = (ex["series"] as? Number)?.toInt() ?: 0
            val reps = (ex["repeticoes"] as? Number)?.toInt() ?: 0
            val carga = (ex["carga"] as? Number)?.toDouble() ?: 0.0
            val descansoSeg = (ex["descansoSegundos"] as? Number)?.toInt() ?: 0

            adicionarLinha(
                container,
                nome = ex["nome"] as? String ?: "",
                series = if (series == 0) "" else series.toString(),
                reps = if (reps == 0) "" else reps.toString(),
                carga = if (carga == 0.0) "" else formatarNumero(carga),
                descanso = if (descansoSeg == 0) "" else
                    String.format(Locale.getDefault(), "%d:%02d", descansoSeg / 60, descansoSeg % 60)
            )
        }
    }

    // ---------- Linhas editáveis de exercício ----------

    private fun adicionarLinha(
        container: LinearLayout,
        nome: String = "",
        series: String = "",
        reps: String = "",
        carga: String = "",
        descanso: String = ""
    ) {
        val linha = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(4), dp(2), dp(4), dp(2))
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#F5F7FA"))
                cornerRadius = dp(8).toFloat()
            }
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(8) }
        }

        fun campo(dica: String, peso: Float, tipo: Int, texto: String, centro: Boolean = true) =
            EditText(this).apply {
                hint = dica
                setText(texto)
                inputType = tipo
                textSize = 14f
                setTextColor(Color.parseColor("#333333"))
                gravity = if (centro) Gravity.CENTER else (Gravity.CENTER_VERTICAL or Gravity.START)
                setSingleLine(true)
                background = null
                layoutParams = LinearLayout.LayoutParams(0, dp(44), peso)
            }

        val campoNome = campo("Nome", 3f, InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_SENTENCES, nome, false)
        val campoSeries = campo("0", 1f, InputType.TYPE_CLASS_NUMBER, series)
        val campoReps = campo("0", 1f, InputType.TYPE_CLASS_NUMBER, reps)
        val campoCarga = campo("0.0", 1f, InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_DECIMAL, carga).apply {
            keyListener = DigitsKeyListener.getInstance("0123456789.,")
        }
        val campoDescanso = campo("0:30", 1.5f, InputType.TYPE_NULL, descanso).apply {
            isFocusable = false
            isClickable = true
            setOnClickListener { abrirSeletorDescanso(this) }
        }

        val btnRemover = ImageButton(this).apply {
            setImageResource(android.R.drawable.ic_menu_close_clear_cancel)
            imageTintList = ColorStateList.valueOf(Color.parseColor("#D32F2F"))
            background = null
            contentDescription = "Remover exercício"
            layoutParams = LinearLayout.LayoutParams(dp(36), dp(36))
            setOnClickListener { container.removeView(linha) }
        }

        // A ordem importa: a leitura em extrairTreino usa os índices 0 a 4
        linha.addView(campoNome)
        linha.addView(campoSeries)
        linha.addView(campoReps)
        linha.addView(campoCarga)
        linha.addView(campoDescanso)
        linha.addView(btnRemover)

        container.addView(linha)
    }

    private fun abrirSeletorDescanso(campo: EditText) {
        val atual = calcularSegundos(campo.text.toString())

        val pickerMin = NumberPicker(this).apply {
            minValue = 0
            maxValue = 15
            value = (atual / 60).coerceAtMost(15)
        }
        val pickerSeg = NumberPicker(this).apply {
            minValue = 0
            maxValue = 59
            value = atual % 60
            setFormatter { String.format(Locale.getDefault(), "%02d", it) }
        }

        fun rotulo(texto: String) = TextView(this).apply {
            text = texto
            textSize = 16f
            setPadding(dp(8), 0, dp(16), 0)
        }

        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            setPadding(dp(16), dp(16), dp(16), dp(8))
            addView(pickerMin)
            addView(rotulo("min"))
            addView(pickerSeg)
            addView(rotulo("seg"))
        }

        AlertDialog.Builder(this)
            .setTitle("Tempo de descanso")
            .setView(layout)
            .setPositiveButton("OK") { _, _ ->
                campo.setText(String.format(Locale.getDefault(), "%d:%02d", pickerMin.value, pickerSeg.value))
            }
            .setNegativeButton("Cancelar", null)
            .show()
    }

    // ---------- Validade ----------

    private fun abrirCalendarioValidade() {
        val cal = Calendar.getInstance()
        DatePickerDialog(
            this,
            { _, ano, mes, dia ->
                edtValidade.setText(String.format(Locale.getDefault(), "%02d/%02d/%04d", dia, mes + 1, ano))
            },
            cal.get(Calendar.YEAR),
            cal.get(Calendar.MONTH),
            cal.get(Calendar.DAY_OF_MONTH)
        ).show()
    }

    // ---------- Salvar no banco ----------

    private fun abrirDialogSalvar() {
        val dialog = Dialog(this)
        dialog.setContentView(R.layout.dialog_confirmacao_salvar_edicao_ficha)

        dialog.window?.setBackgroundDrawableResource(android.R.color.transparent)
        dialog.window?.setLayout(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        )

        dialog.findViewById<MaterialButton>(R.id.btn_dialog_nao)?.setOnClickListener {
            dialog.dismiss()
        }

        dialog.findViewById<MaterialButton>(R.id.btn_dialog_sim)?.setOnClickListener {
            dialog.dismiss()
            salvarAlteracoes()
        }

        dialog.show()
    }

    private fun salvarAlteracoes() {
        val btnSalvar = findViewById<MaterialButton>(R.id.btn_salvar_pre_cadastro)
        btnSalvar.isEnabled = false
        btnSalvar.text = "Salvando..."

        val dados = hashMapOf<String, Any>(
            "nomeFicha" to edtNome.text.toString().trim(),
            "objetivo" to edtObjetivo.text.toString().trim(),
            "pesoAluno" to (edtPeso.text.toString().paraDecimal() ?: 0.0),
            "validade" to edtValidade.text.toString().trim(),
            "observacoes" to edtObservacoes.text.toString().trim(),
            "treinoA" to extrairTreino(containerA),
            "treinoB" to extrairTreino(containerB),
            "treinoC" to extrairTreino(containerC),
            "dataAlteracao" to FieldValue.serverTimestamp()
        )

        ref.update(dados)
            .addOnSuccessListener {
                Toast.makeText(this, "Edição salva com sucesso!", Toast.LENGTH_SHORT).show()
                setResult(RESULT_OK)
                finish() // a tela da ficha recarrega no onResume e mostra os dados novos
            }
            .addOnFailureListener { e ->
                btnSalvar.isEnabled = true
                btnSalvar.text = "Salvar"
                Toast.makeText(this, "Erro ao salvar: ${e.message}", Toast.LENGTH_LONG).show()
            }
    }

    // Lê as linhas de um treino e devolve no mesmo formato que o CriarFicha grava
    private fun extrairTreino(container: LinearLayout): List<Map<String, Any>> {
        val lista = mutableListOf<Map<String, Any>>()

        for (i in 0 until container.childCount) {
            val linha = container.getChildAt(i) as? LinearLayout ?: continue
            val c = (0 until 5).map { linha.getChildAt(it) as EditText }

            val nome = c[0].text.toString().trim()
            if (nome.isEmpty()) continue // linha sem nome é ignorada

            val descansoSeg = calcularSegundos(c[4].text.toString())

            lista.add(
                mapOf(
                    "nome" to nome,
                    "series" to (c[1].text.toString().toIntOrNull() ?: 0),
                    "repeticoes" to (c[2].text.toString().toIntOrNull() ?: 0),
                    "carga" to (c[3].text.toString().paraDecimal() ?: 0.0),
                    "descanso" to formatarDescanso(descansoSeg),
                    "descansoSegundos" to descansoSeg
                )
            )
        }
        return lista
    }

    // ---------- Utilitários ----------

    private fun String.paraDecimal(): Double? = trim().replace(',', '.').toDoubleOrNull()

    // 56.8 -> "56,8" | 20.0 -> "20"
    private fun formatarNumero(valor: Double): String =
        if (valor % 1.0 == 0.0) valor.toInt().toString() else valor.toString().replace('.', ',')

    // "1:30" -> 90
    private fun calcularSegundos(texto: String): Int {
        val limpo = texto.trim()
        if (limpo.isEmpty()) return 0

        if (limpo.contains(":")) {
            val partes = limpo.split(":")
            val min = partes.getOrNull(0)?.toIntOrNull() ?: 0
            val seg = partes.getOrNull(1)?.toIntOrNull() ?: 0
            return min * 60 + seg
        }
        return limpo.paraDecimal()?.let { Math.round(it).toInt() } ?: 0
    }

    // 90 -> "1 min 30 seg"
    private fun formatarDescanso(total: Int): String {
        val min = total / 60
        val seg = total % 60
        return when {
            min > 0 && seg > 0 -> "$min min $seg seg"
            min > 0 -> "$min min"
            else -> "$seg seg"
        }
    }

    private fun dp(valor: Int): Int = (valor * resources.displayMetrics.density).toInt()
}