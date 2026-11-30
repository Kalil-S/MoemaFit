package com.example.moemafit.fluxoprof

import android.app.DatePickerDialog
import android.app.Dialog
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.text.InputType
import android.text.method.DigitsKeyListener
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.Spinner
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.example.moemafit.R
import com.google.android.material.button.MaterialButton
import com.google.android.material.card.MaterialCardView
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import java.util.Calendar
import java.util.Locale
import android.widget.NumberPicker
import androidx.appcompat.app.AlertDialog

class CriarFicha : AppCompatActivity() {

    private val db = FirebaseFirestore.getInstance()

    // Quantos dias por semana o aluno deve treinar (0 = ainda não escolhido)
    private var diasPorSemana = 0

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_criar_ficha)

        // Configura Spinners e campos das linhas fixas do XML (Treinos A, B e C)
        inicializarLinhasExistentes(findViewById(R.id.container_exercicios_a))
        inicializarLinhasExistentes(findViewById(R.id.container_exercicios_b))
        inicializarLinhasExistentes(findViewById(R.id.container_exercicios_c))

        // Peso do aluno aceita vírgula e ponto
        findViewById<EditText>(R.id.edit_peso_aluno).aceitarDecimal()

        // Seletor de dias de treino por semana
        configurarSeletorDias()

        // Botão de voltar no topo
        findViewById<View>(R.id.button_sair_ficha).setOnClickListener {
            finish()
        }

        // Adicionar exercícios
        findViewById<MaterialButton>(R.id.btn_add_exercicio_a).setOnClickListener {
            adicionarExercicio(R.id.container_exercicios_a)
        }
        findViewById<MaterialButton>(R.id.btn_add_exercicio_b).setOnClickListener {
            adicionarExercicio(R.id.container_exercicios_b)
        }
        findViewById<MaterialButton>(R.id.btn_add_exercicio_c).setOnClickListener {
            adicionarExercicio(R.id.container_exercicios_c)
        }

        // Botão Enviar -> Valida, busca o aluno e salva no Firestore
        findViewById<MaterialButton>(R.id.btn_enviar).setOnClickListener {
            salvarFichaNoAluno()
        }

        // Botão Cancelar
        findViewById<MaterialButton>(R.id.btn_cancelar).setOnClickListener {
            finish()
        }

        // Selecionar a data de validade
        val campoValidade = findViewById<EditText>(R.id.edit_validade)
        campoValidade.isFocusable = false
        campoValidade.setOnClickListener {
            val calendario = Calendar.getInstance()
            DatePickerDialog(
                this,
                { _, ano, mes, dia ->
                    campoValidade.setText(
                        String.format(Locale.getDefault(), "%02d/%02d/%04d", dia, mes + 1, ano)
                    )
                },
                calendario.get(Calendar.YEAR),
                calendario.get(Calendar.MONTH),
                calendario.get(Calendar.DAY_OF_MONTH)
            ).show()
        }
    }

    private fun rotuloDias(dias: Int): String =
        if (dias == 1) "1 dia por semana" else "$dias dias por semana"

    // Ao tocar no campo, abre a lista de 1 a 7 dias por semana
    private fun configurarSeletorDias() {
        val campo = findViewById<EditText>(R.id.edit_dias_semana)
        campo.isFocusable = false
        campo.setOnClickListener {
            val opcoes = (1..7).map { rotuloDias(it) }.toTypedArray()
            AlertDialog.Builder(this)
                .setTitle("Dias de treino por semana")
                .setItems(opcoes) { _, indice ->
                    diasPorSemana = indice + 1
                    campo.setText(rotuloDias(diasPorSemana))
                }
                .show()
        }
    }

    // Converte texto em Double aceitando vírgula ou ponto
    private fun String.paraDecimal(): Double? =
        this.trim().replace(',', '.').toDoubleOrNull()

    // Campo numérico que aceita dígitos, vírgula e ponto
    private fun EditText.aceitarDecimal() {
        keyListener = DigitsKeyListener.getInstance("0123456789.,")
        setRawInputType(InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_DECIMAL)
    }

    // Campo de descanso: dígitos, vírgula, ponto e dois-pontos (ex.: 1:30)
    private fun EditText.aceitarTempo() {
        keyListener = DigitsKeyListener.getInstance("0123456789.,:")
        setRawInputType(InputType.TYPE_CLASS_TEXT)
    }
    // Ao tocar no campo, abre um seletor de minutos e segundos
    private fun EditText.configurarSeletorDescanso() {
        isFocusable = false
        isClickable = true
        setOnClickListener {
            val atual = calcularSegundos(text.toString(), "seg")

            val pickerMin = NumberPicker(context).apply {
                minValue = 0
                maxValue = 15
                value = (atual / 60).coerceAtMost(15)
            }
            val pickerSeg = NumberPicker(context).apply {
                minValue = 0
                maxValue = 59
                value = atual % 60
                setFormatter { String.format(Locale.getDefault(), "%02d", it) }
            }

            fun rotulo(texto: String) = TextView(context).apply {
                this.text = texto
                textSize = 16f
                setPadding(dp(8), 0, dp(16), 0)
            }

            val layout = LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER
                setPadding(dp(16), dp(16), dp(16), dp(8))
                addView(pickerMin)
                addView(rotulo("min"))
                addView(pickerSeg)
                addView(rotulo("seg"))
            }

            AlertDialog.Builder(context)
                .setTitle("Tempo de descanso")
                .setView(layout)
                .setPositiveButton("OK") { _, _ ->
                    setText(String.format(Locale.getDefault(), "%d:%02d", pickerMin.value, pickerSeg.value))
                }
                .setNegativeButton("Cancelar", null)
                .show()
        }
    }

    // Converte o que o usuário digitou em segundos
    private fun calcularSegundos(texto: String, unidade: String): Int {
        val limpo = texto.trim()
        if (limpo.isEmpty()) return 0

        if (limpo.contains(":")) {
            val partes = limpo.split(":")
            val minutos = partes.getOrNull(0)?.toIntOrNull() ?: 0
            val segundos = partes.getOrNull(1)?.toIntOrNull() ?: 0
            return minutos * 60 + segundos
        }

        val valor = limpo.paraDecimal() ?: return 0
        return if (unidade == "min") Math.round(valor * 60).toInt() else Math.round(valor).toInt()
    }

    // 90 -> "1 min 30 seg"
    private fun formatarDescanso(totalSegundos: Int): String {
        val min = totalSegundos / 60
        val seg = totalSegundos % 60
        return when {
            min > 0 && seg > 0 -> "$min min $seg seg"
            min > 0 -> "$min min"
            else -> "$seg seg"
        }
    }

    private fun salvarFichaNoAluno() {
        val nomeFicha = findViewById<EditText>(R.id.edit_nome_ficha).text.toString().trim()
        val emailAluno = findViewById<EditText>(R.id.edit_email_aluno).text.toString().trim()
        val objetivo = findViewById<EditText>(R.id.edit_objetivo).text.toString().trim()
        val pesoTexto = findViewById<EditText>(R.id.edit_peso_aluno).text.toString().trim()
        val observacoes = findViewById<EditText>(R.id.edit_observacoes).text.toString().trim()
        val validade = findViewById<EditText>(R.id.edit_validade).text.toString().trim()

        // Exibe o dialog caso o nome, o e-mail ou os dias por semana não tenham sido preenchidos
        if (nomeFicha.isEmpty() || emailAluno.isEmpty() || diasPorSemana == 0) {
            val mensagemCampoFaltando = when {
                nomeFicha.isEmpty() && emailAluno.isEmpty() ->
                    "Informe o nome da ficha e o e-mail do aluno antes de enviar."
                nomeFicha.isEmpty() ->
                    "Informe o nome da ficha antes de enviar."
                emailAluno.isEmpty() ->
                    "Informe o e-mail do aluno antes de enviar."
                else ->
                    "Informe quantos dias por semana o aluno deve treinar antes de enviar."
            }

            mostrarDialogNaoEncontrado(
                titulo = "Dados incompletos",
                mensagem = mensagemCampoFaltando
            )
            return
        }

        val btnEnviar = findViewById<MaterialButton>(R.id.btn_enviar)
        btnEnviar.isEnabled = false
        btnEnviar.text = "Salvando..."

        db.collection("Alunos")
            .whereEqualTo("Email", emailAluno)
            .get()
            .addOnSuccessListener { querySnapshot ->
                if (querySnapshot.isEmpty) {
                    btnEnviar.isEnabled = true
                    btnEnviar.text = "Enviar"

                    // Exibe o dialog padrão de aluno não encontrado
                    mostrarDialogNaoEncontrado()
                    return@addOnSuccessListener
                }

                // Aluno encontrado! Pega o documento e o ID dele
                val alunoDoc = querySnapshot.documents[0]
                val alunoId = alunoDoc.id
                val alunoNome = alunoDoc.getString("Nome") ?: ""

                // Coleta os exercícios preenchidos em cada treino
                val treinoA = extrairExercicios(R.id.container_exercicios_a)
                val treinoB = extrairExercicios(R.id.container_exercicios_b)
                val treinoC = extrairExercicios(R.id.container_exercicios_c)

                val dadosFicha = hashMapOf(
                    "nomeFicha" to nomeFicha,
                    "alunoId" to alunoId,
                    "alunoNome" to alunoNome,
                    "alunoEmail" to emailAluno,
                    "objetivo" to objetivo,
                    "pesoAluno" to (pesoTexto.paraDecimal() ?: 0.0),
                    "observacoes" to observacoes,
                    "validade" to validade,
                    "diasPorSemana" to diasPorSemana,
                    "ativa" to true,
                    "dataCriacao" to FieldValue.serverTimestamp(),
                    "treinoA" to treinoA,
                    "treinoB" to treinoB,
                    "treinoC" to treinoC
                )

                // Salva a ficha na subcoleção "Fichas" e a meta semanal no documento do aluno (usada no streak)
                val alunoRef = db.collection("Alunos").document(alunoId)
                val fichaRef = alunoRef.collection("Fichas").document()
                val lote = db.batch()
                lote.set(fichaRef, dadosFicha)
                lote.update(alunoRef, "diasPorSemana", diasPorSemana)

                lote.commit()
                    .addOnSuccessListener {
                        btnEnviar.isEnabled = true
                        btnEnviar.text = "Enviar"
                        mostrarDialogSucesso()
                    }
                    .addOnFailureListener { e ->
                        btnEnviar.isEnabled = true
                        btnEnviar.text = "Enviar"
                        Toast.makeText(this, "Erro ao salvar ficha: ${e.message}", Toast.LENGTH_LONG).show()
                    }
            }
            .addOnFailureListener { e ->
                btnEnviar.isEnabled = true
                btnEnviar.text = "Enviar"
                Toast.makeText(this, "Erro ao buscar aluno: ${e.message}", Toast.LENGTH_LONG).show()
            }
    }

    // Lê todas as linhas de um container (Treino A, B ou C) e transforma em lista de mapas
    private fun extrairExercicios(containerId: Int): List<Map<String, Any>> {
        val container = findViewById<LinearLayout>(containerId)
        val listaExercicios = mutableListOf<Map<String, Any>>()

        for (i in 0 until container.childCount) {
            val itemView = container.getChildAt(i)
            val editTexts = mutableListOf<EditText>()
            val spinners = mutableListOf<Spinner>()

            coletarCamposRecursivamente(itemView, editTexts, spinners)

            if (editTexts.size >= 5) {
                val nomeExercicio = editTexts[0].text.toString().trim()

                if (nomeExercicio.isNotEmpty()) {
                    val series = editTexts[1].text.toString().toIntOrNull() ?: 0
                    val repeticoes = editTexts[2].text.toString().toIntOrNull() ?: 0
                    val carga = editTexts[3].text.toString().paraDecimal() ?: 0.0

                    val descansoSegundos = calcularSegundos(editTexts[4].text.toString(), "seg")
                    listaExercicios.add(
                        mapOf(
                            "nome" to nomeExercicio,
                            "series" to series,
                            "repeticoes" to repeticoes,
                            "carga" to carga,
                            "descanso" to formatarDescanso(descansoSegundos),
                            "descansoSegundos" to descansoSegundos
                        )
                    )
                }
            }
        }
        return listaExercicios
    }

    private fun coletarCamposRecursivamente(
        view: View,
        editTexts: MutableList<EditText>,
        spinners: MutableList<Spinner>
    ) {
        when (view) {
            is EditText -> editTexts.add(view)
            is Spinner -> spinners.add(view)
            is ViewGroup -> {
                for (i in 0 until view.childCount) {
                    coletarCamposRecursivamente(view.getChildAt(i), editTexts, spinners)
                }
            }
        }
    }

    // Configura as linhas que já existem no XML
    private fun inicializarLinhasExistentes(container: View) {
        val editTexts = mutableListOf<EditText>()
        val spinners = mutableListOf<Spinner>()
        coletarCamposRecursivamente(container, editTexts, spinners)

        editTexts.chunked(5).forEach { linha ->
            if (linha.size == 5) {
                linha[3].aceitarDecimal()
                linha[4].configurarSeletorDescanso()
            }
        }
    }

    private fun adicionarExercicio(containerId: Int) {
        val container = findViewById<LinearLayout>(containerId)

        val card = MaterialCardView(this).apply {
            setCardBackgroundColor(Color.parseColor("#F5F7FA"))
            radius = dp(8).toFloat()
            cardElevation = 0f
            strokeWidth = 0
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply {
                bottomMargin = dp(8)
            }
        }

        val linha = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, dp(4), 0, dp(4))
        }

        fun criarCampo(dica: String, peso: Float, tipo: Int, alinhamentoCentro: Boolean = true): EditText {
            return EditText(this).apply {
                hint = dica
                inputType = tipo
                textSize = 14f
                setTextColor(Color.parseColor("#333333"))
                gravity = if (alinhamentoCentro) Gravity.CENTER else (Gravity.CENTER_VERTICAL or Gravity.START)
                if (!alinhamentoCentro) setPadding(dp(8), 0, dp(8), 0)
                setSingleLine(true)
                background = null
                layoutParams = LinearLayout.LayoutParams(0, dp(40), peso)
            }
        }

        fun criarDivisoria(): View {
            return View(this).apply {
                setBackgroundColor(Color.parseColor("#D0D6E0"))
                layoutParams = LinearLayout.LayoutParams(dp(1), dp(24))
            }
        }

        linha.addView(criarCampo("Nome", 2.5f, InputType.TYPE_CLASS_TEXT, alinhamentoCentro = false))
        linha.addView(criarDivisoria())
        linha.addView(criarCampo("0", 1f, InputType.TYPE_CLASS_NUMBER))
        linha.addView(criarDivisoria())
        linha.addView(criarCampo("0", 1f, InputType.TYPE_CLASS_NUMBER))
        linha.addView(criarDivisoria())

        val campoCarga = criarCampo("0.0", 1f, InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_DECIMAL)
        campoCarga.aceitarDecimal()
        linha.addView(campoCarga)
        linha.addView(criarDivisoria())

        val campoDescanso = criarCampo("0:30", 2f, InputType.TYPE_NULL)
        campoDescanso.configurarSeletorDescanso()
        linha.addView(campoDescanso)

        card.addView(linha)
        container.addView(card)
    }

    private fun mostrarDialogNaoEncontrado(
        titulo: String = "E-mail não encontrado",
        mensagem: String = "Não encontramos nenhum aluno cadastrado com este e-mail. Verifique se o endereço foi digitado corretamente e tente novamente."
    ) {
        val dialog = Dialog(this)
        dialog.setContentView(R.layout.dialog_email_nao_encontrado)
        dialog.window?.setBackgroundDrawableResource(android.R.color.transparent)

        dialog.findViewById<TextView>(R.id.txtTituloEmailNaoEncontrado).text = titulo
        dialog.findViewById<TextView>(R.id.txtMensagemEmailNaoEncontrado).text = mensagem
        dialog.findViewById<MaterialButton>(R.id.btnOkEmailNaoEncontrado).setOnClickListener {
            dialog.dismiss()
        }

        dialog.show()
        dialog.window?.setLayout(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.MATCH_PARENT
        )
    }

    private fun mostrarDialogSucesso() {
        val dialog = Dialog(this)
        dialog.setContentView(R.layout.dialog_sucesso_ficha)
        dialog.window?.setBackgroundDrawableResource(android.R.color.transparent)
        dialog.setCancelable(false)

        dialog.findViewById<MaterialButton>(R.id.btn_dialog_ok).setOnClickListener {
            dialog.dismiss()
            irParaHome()
        }

        dialog.show()
        dialog.window?.setLayout(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.MATCH_PARENT
        )
    }

    private fun irParaHome() {
        val intent = Intent(this, HomeProf::class.java)
        intent.flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
        startActivity(intent)
        finish()
    }

    private fun dp(valor: Int): Int {
        return (valor * resources.displayMetrics.density).toInt()
    }
}