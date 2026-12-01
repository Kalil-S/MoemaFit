package com.example.moemafit.fluxoprof

import android.app.Dialog
import android.os.Bundle
import android.util.Patterns
import android.view.View
import android.view.ViewGroup
import android.widget.ImageButton
import android.widget.ScrollView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.widget.doAfterTextChanged
import com.example.moemafit.R
import com.google.android.material.button.MaterialButton
import com.google.android.material.datepicker.MaterialDatePicker
import com.google.android.material.textfield.TextInputEditText
import com.google.android.material.textfield.TextInputLayout
import com.google.android.material.timepicker.MaterialTimePicker
import com.google.android.material.timepicker.TimeFormat
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

class CriarAulaColetivaActivity : AppCompatActivity() {

    private val db = FirebaseFirestore.getInstance()

    private lateinit var scrollViewAula: ScrollView

    private lateinit var layoutNomeAula: TextInputLayout
    private lateinit var layoutEmailContato: TextInputLayout
    private lateinit var layoutProfessor: TextInputLayout
    private lateinit var layoutData: TextInputLayout
    private lateinit var layoutHorario: TextInputLayout
    private lateinit var layoutSala: TextInputLayout
    private lateinit var layoutQuantidadePessoas: TextInputLayout
    private lateinit var layoutSobreAula: TextInputLayout

    private lateinit var edtNomeAula: TextInputEditText
    private lateinit var edtEmailContato: TextInputEditText
    private lateinit var edtProfessor: TextInputEditText
    private lateinit var edtData: TextInputEditText
    private lateinit var edtHorario: TextInputEditText
    private lateinit var edtSala: TextInputEditText
    private lateinit var edtQuantidadePessoas: TextInputEditText
    private lateinit var edtSobreAula: TextInputEditText

    private lateinit var btnSalvar: MaterialButton

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_criar_aula_coletiva)

        findViewById<ImageButton>(R.id.btn_voltar).setOnClickListener {
            finish()
        }

        // Mapeamento do ScrollView e dos TextInputLayouts
        scrollViewAula = findViewById(R.id.scrollViewAula)

        layoutNomeAula = findViewById(R.id.layoutNomeAula)
        layoutEmailContato = findViewById(R.id.layoutEmailContato)
        layoutProfessor = findViewById(R.id.layoutProfessor)
        layoutData = findViewById(R.id.layoutData)
        layoutHorario = findViewById(R.id.layoutHorario)
        layoutSala = findViewById(R.id.layoutSala)
        layoutQuantidadePessoas = findViewById(R.id.layoutQuantidadePessoas)
        layoutSobreAula = findViewById(R.id.layoutSobreAula)

        // Mapeamento dos EditTexts
        edtNomeAula = findViewById(R.id.edtNomeAula)
        edtEmailContato = findViewById(R.id.edtEmailContato)
        edtProfessor = findViewById(R.id.edtProfessor)
        edtData = findViewById(R.id.edtData)
        edtHorario = findViewById(R.id.edtHorario)
        edtSala = findViewById(R.id.edtSala)
        edtQuantidadePessoas = findViewById(R.id.edtQuantidadePessoas)
        edtSobreAula = findViewById(R.id.edtSobreAula)

        btnSalvar = findViewById(R.id.btnSalvar)

        // Remove o destaque vermelho assim que o usuário começa a preencher o campo
        configurarLimpezaDeErro(edtNomeAula, layoutNomeAula)
        configurarLimpezaDeErro(edtEmailContato, layoutEmailContato)
        configurarLimpezaDeErro(edtProfessor, layoutProfessor)
        configurarLimpezaDeErro(edtSala, layoutSala)
        configurarLimpezaDeErro(edtQuantidadePessoas, layoutQuantidadePessoas)

        layoutData.setEndIconOnClickListener {
            abrirCalendario()
        }

        edtData.setOnClickListener {
            abrirCalendario()
        }

        layoutHorario.setEndIconOnClickListener {
            abrirSeletorHorario()
        }

        edtHorario.setOnClickListener {
            abrirSeletorHorario()
        }

        btnSalvar.setOnClickListener {
            validarESalvarAula()
        }
    }

    private fun configurarLimpezaDeErro(editText: TextInputEditText, layout: TextInputLayout) {
        editText.doAfterTextChanged {
            if (!it.isNullOrBlank()) {
                layout.error = null
                layout.isErrorEnabled = false
            }
        }
    }

    private fun abrirCalendario() {
        val picker = MaterialDatePicker.Builder.datePicker()
            .setTitleText("Selecione a data da aula")
            .setSelection(MaterialDatePicker.todayInUtcMilliseconds())
            .build()

        picker.addOnPositiveButtonClickListener { selecao ->
            val formato = SimpleDateFormat("dd/MM/yyyy", Locale("pt", "BR"))
            formato.timeZone = TimeZone.getTimeZone("UTC")
            edtData.setText(formato.format(Date(selecao)))

            layoutData.error = null
            layoutData.isErrorEnabled = false
        }

        picker.show(supportFragmentManager, "date_picker")
    }

    private fun abrirSeletorHorario() {
        val picker = MaterialTimePicker.Builder()
            .setTimeFormat(TimeFormat.CLOCK_24H)
            .setHour(8)
            .setMinute(0)
            .setTitleText("Selecione o horário de início")
            .build()

        picker.addOnPositiveButtonClickListener {
            val horarioFormatado = String.format(
                Locale("pt", "BR"),
                "%02d:%02d",
                picker.hour,
                picker.minute
            )
            edtHorario.setText(horarioFormatado)

            layoutHorario.error = null
            layoutHorario.isErrorEnabled = false
        }

        picker.show(supportFragmentManager, "time_picker")
    }

    private fun validarESalvarAula() {
        val nomeAula = edtNomeAula.text.toString().trim()
        val emailContato = edtEmailContato.text.toString().trim()
        val professor = edtProfessor.text.toString().trim()
        val data = edtData.text.toString().trim()
        val horario = edtHorario.text.toString().trim()
        val sala = edtSala.text.toString().trim()
        val qtdTexto = edtQuantidadePessoas.text.toString().trim()
        val sobreAula = edtSobreAula.text.toString().trim() // Pode ficar vazio

        var primeiroLayoutComErro: TextInputLayout? = null
        var primeiroCampoComErro: TextInputEditText? = null

        fun marcarErro(layout: TextInputLayout, editText: TextInputEditText, mensagem: String) {
            layout.isErrorEnabled = true
            layout.error = mensagem
            if (primeiroLayoutComErro == null) {
                primeiroLayoutComErro = layout
                primeiroCampoComErro = editText
            }
        }

        if (nomeAula.isEmpty()) {
            marcarErro(layoutNomeAula, edtNomeAula, "Informe o nome da aula")
        }

        if (emailContato.isEmpty()) {
            marcarErro(layoutEmailContato, edtEmailContato, "Informe o e-mail de contato")
        } else if (!Patterns.EMAIL_ADDRESS.matcher(emailContato).matches()) {
            marcarErro(layoutEmailContato, edtEmailContato, "Digite um e-mail válido")
        }

        if (professor.isEmpty()) {
            marcarErro(layoutProfessor, edtProfessor, "Informe o nome do professor")
        }

        if (data.isEmpty()) {
            marcarErro(layoutData, edtData, "Selecione a data da aula")
        }

        if (horario.isEmpty()) {
            marcarErro(layoutHorario, edtHorario, "Selecione o horário de início")
        }

        if (sala.isEmpty()) {
            marcarErro(layoutSala, edtSala, "Informe a sala")
        }

        val quantidadePessoas = qtdTexto.toIntOrNull()
        if (qtdTexto.isEmpty()) {
            marcarErro(layoutQuantidadePessoas, edtQuantidadePessoas, "Informe a quantidade de vagas")
        } else if (quantidadePessoas == null || quantidadePessoas <= 0) {
            marcarErro(layoutQuantidadePessoas, edtQuantidadePessoas, "A quantidade deve ser maior que zero")
        }

        if (primeiroLayoutComErro != null) {
            rolarAteCampo(scrollViewAula, primeiroLayoutComErro!!)
            primeiroCampoComErro?.requestFocus()
            return
        }

        btnSalvar.isEnabled = false
        btnSalvar.text = "Salvando..."

        val dadosAula = hashMapOf(
            "nomeAula" to nomeAula,
            "emailContato" to emailContato,
            "professor" to professor,
            "data" to data,
            "horario" to horario,
            "sala" to sala,
            "quantidadePessoas" to quantidadePessoas!!,
            "vagasDisponiveis" to quantidadePessoas,
            "sobreAula" to sobreAula,
            "participantes" to emptyList<String>(),
            "ativa" to true,
            "dataCriacao" to FieldValue.serverTimestamp()
        )

        db.collection("AulasColetivas")
            .add(dadosAula)
            .addOnSuccessListener {
                btnSalvar.isEnabled = true
                btnSalvar.text = "Salvar"
                abrirDialogSucesso()
            }
            .addOnFailureListener { e ->
                btnSalvar.isEnabled = true
                btnSalvar.text = "Salvar"
                Toast.makeText(this, "Erro ao cadastrar aula: ${e.message}", Toast.LENGTH_LONG).show()
            }
    }

    private fun rolarAteCampo(scrollView: ScrollView, targetView: View) {
        var distanciaTopo = 0
        var viewAtual: View? = targetView

        while (viewAtual != null && viewAtual != scrollView) {
            distanciaTopo += viewAtual.top
            viewAtual = viewAtual.parent as? View
        }

        val margemSuperior = (16 * resources.displayMetrics.density).toInt()
        scrollView.post {
            scrollView.smoothScrollTo(0, (distanciaTopo - margemSuperior).coerceAtLeast(0))
        }
    }

    private fun abrirDialogSucesso() {
        val dialog = Dialog(this)
        dialog.setContentView(R.layout.dialog_sucesso_criacao_aula_coletiva)

        dialog.window?.setBackgroundDrawableResource(android.R.color.transparent)
        dialog.window?.setLayout(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        )

        dialog.setCancelable(false)

        val btnOk = dialog.findViewById<MaterialButton>(R.id.btnOkSucesso)
        btnOk?.setOnClickListener {
            dialog.dismiss()
            finish()
        }

        dialog.show()
    }
}