package com.example.moemafit.Professor

import android.annotation.SuppressLint
import android.app.DatePickerDialog
import android.app.Dialog
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.util.Patterns
import android.view.MotionEvent
import android.view.ViewGroup
import android.widget.Button
import android.widget.EditText
import android.widget.ImageButton
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.example.moemafit.R
import com.google.android.material.button.MaterialButton
import com.google.firebase.firestore.FirebaseFirestore
import java.util.Calendar
import kotlin.text.iterator

class PreCadastroAluno : AppCompatActivity() {

    private val db = FirebaseFirestore.getInstance()

    private lateinit var inputNome: EditText
    private lateinit var inputCpf: EditText
    private lateinit var inputEmail: EditText
    private lateinit var inputDataNascimento: EditText

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_pre_cadastro)

        inputNome = findViewById(R.id.edit_nome_completo)
        inputCpf = findViewById(R.id.edit_cpf)
        inputEmail = findViewById(R.id.edit_email)
        inputDataNascimento = findViewById(R.id.edit_data_nasc)

        // 1. Aplicando as máscaras automáticas nos campos
        aplicarMascara(inputCpf, "###.###.###-##")
        aplicarMascara(inputDataNascimento, "##/##/####")

        configurarCampoDataComCalendario()

        val btnSalvar = findViewById<Button>(R.id.btn_salvar_pre_cadastro)
        btnSalvar.setOnClickListener {
            if (validarCampos()) {
                abrirDialogConfirmarCadastro()
            }
        }

        val btnCancelarTela = findViewById<Button>(R.id.btn_cancelar)
        btnCancelarTela.setOnClickListener {
            finish()
        }

        val btnVoltar = findViewById<ImageButton>(R.id.btn_voltar_detalhes_coletiva)
        btnVoltar.setOnClickListener {
            finish()
        }
    }


    @SuppressLint("ClickableViewAccessibility")
    private fun configurarCampoDataComCalendario() {
        inputDataNascimento.setCompoundDrawablesWithIntrinsicBounds(0, 0, android.R.drawable.ic_menu_my_calendar, 0)

        // Verifica onde o usuário clicou
        inputDataNascimento.setOnTouchListener { _, event ->
            if (event.action == MotionEvent.ACTION_UP) {
                val drawableRight = 2
                val icone = inputDataNascimento.compoundDrawables[drawableRight]
                if (icone != null) {
                    // Se o clique foi na área do ícone (margem de 50 pixels por segurança)
                    if (event.rawX >= (inputDataNascimento.right - inputDataNascimento.paddingRight - icone.bounds.width() - 50)) {
                        abrirCalendario()
                        return@setOnTouchListener true
                    }
                }
            }
            false
        }
    }

    private fun abrirCalendario() {
        val calendario = Calendar.getInstance()
        val ano = calendario.get(Calendar.YEAR)
        val mes = calendario.get(Calendar.MONTH)
        val dia = calendario.get(Calendar.DAY_OF_MONTH)

        val datePickerDialog = DatePickerDialog(
            this,
            { _, year, monthOfYear, dayOfMonth ->
                val dataFormatada =
                    String.format("%02d/%02d/%04d", dayOfMonth, monthOfYear + 1, year)
                inputDataNascimento.setText(dataFormatada)
            },
            ano, mes, dia
        )
        datePickerDialog.show()
    }

    private fun aplicarMascara(editText: EditText, mascara: String) {
        editText.addTextChangedListener(object : TextWatcher {
            var isUpdating = false

            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}

            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                if (isUpdating) {
                    isUpdating = false
                    return
                }

                // Remove tudo que não for número antes de aplicar a máscara
                val apenasNumeros = s.toString().replace(Regex("[^0-9]"), "")
                var formatado = ""
                var i = 0

                for (char in mascara) {
                    if (char != '#') {
                        if (i < apenasNumeros.length) {
                            formatado += char
                        } else {
                            break
                        }
                    } else {
                        if (i < apenasNumeros.length) {
                            formatado += apenasNumeros[i]
                            i++
                        } else {
                            break
                        }
                    }
                }

                isUpdating = true
                editText.setText(formatado)
                editText.setSelection(formatado.length)
            }

            override fun afterTextChanged(s: Editable?) {}
        })
    }

    private fun validarCampos(): Boolean {
        val nome = inputNome.text.toString().trim()
        val cpf = inputCpf.text.toString().trim()
        val email = inputEmail.text.toString().trim()
        val dataNascimento = inputDataNascimento.text.toString().trim()

        if (nome.isEmpty()) {
            Toast.makeText(this, "Preencha o nome", Toast.LENGTH_SHORT).show()
            return false
        }

        if (email.isEmpty() || !Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
            Toast.makeText(this, "E-mail inválido", Toast.LENGTH_SHORT).show()
            return false
        }

        val cpfRegex = Regex("^[0-9]{3}\\.?[0-9]{3}\\.?[0-9]{3}\\-?[0-9]{2}\$")
        if (!cpfRegex.matches(cpf)) {
            Toast.makeText(this, "CPF inválido", Toast.LENGTH_SHORT).show()
            return false
        }

        val dataNascimentoRegex = Regex("^(0[1-9]|[12][0-9]|3[01])/(0[1-9]|1[012])/\\d{4}\$")
        if (!dataNascimentoRegex.matches(dataNascimento)) {
            Toast.makeText(this, "Data inválida. Use o formato DD/MM/AAAA", Toast.LENGTH_SHORT).show()
            return false
        }

        return true
    }

    private fun abrirDialogConfirmarCadastro() {
        val dialog = Dialog(this)
        dialog.setContentView(R.layout.dialog_finalizar_cadastro)

        dialog.window?.setBackgroundDrawableResource(android.R.color.transparent)
        dialog.window?.setLayout(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        )

        val btnConfirmar = dialog.findViewById<MaterialButton>(R.id.btnConfirmarPreCadastro)
        val btnCancelar = dialog.findViewById<MaterialButton>(R.id.btnCancelarPreCadastro)

        btnConfirmar?.setOnClickListener {
            dialog.dismiss()
            salvarNoFirebase()
        }

        btnCancelar?.setOnClickListener {
            dialog.dismiss()
        }

        dialog.show()
    }

    private fun salvarNoFirebase() {
        val nome = inputNome.text.toString().trim()
        val cpfDigitado = inputCpf.text.toString().trim()
        val email = inputEmail.text.toString().trim()
        val dataNascimento = inputDataNascimento.text.toString().trim()

        // Remove a pontuação do CPF para salvar apenas os números
        val cpfLimpo = cpfDigitado.replace(Regex("[^0-9]"), "")

        val alunoMap = hashMapOf(
            "Nome" to nome,
            "Cpf" to cpfLimpo,
            "Email" to email,
            "DataNascimento" to dataNascimento
        )

        db.collection("Alunos")
            .add(alunoMap)
            .addOnSuccessListener {
                Toast.makeText(this, "Cadastro finalizado com sucesso!", Toast.LENGTH_SHORT).show()
                finish()
            }
            .addOnFailureListener { e ->
                Toast.makeText(this, "Erro ao salvar: ${e.message}", Toast.LENGTH_SHORT).show()
            }
    }
}