package com.example.moemafit.fluxoaluno

import android.app.AlertDialog
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.util.Patterns
import android.view.LayoutInflater
import android.widget.Button
import android.widget.EditText
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.example.moemafit.R
import com.google.android.material.button.MaterialButton
import com.google.firebase.firestore.FirebaseFirestore
import kotlin.text.iterator

class PrimeiroLoginActivity : AppCompatActivity() {

    private val db = FirebaseFirestore.getInstance()

    private lateinit var inputNome: EditText
    private lateinit var inputEmail: EditText
    private lateinit var inputCpf: EditText
    private lateinit var inputSenha: EditText
    private lateinit var inputSenhaRepeat: EditText

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_primeiro_login)

        inputNome = findViewById(R.id.editTextNome)
        inputEmail = findViewById(R.id.editTextEmail)
        inputCpf = findViewById(R.id.editTextCpf)
        inputSenha = findViewById(R.id.editTextSenha)
        inputSenhaRepeat = findViewById(R.id.editTextSenhaRepeat)

        val btnVoltar = findViewById<Button>(R.id.btnVoltarCadas)
        val btnFinalizar = findViewById<Button>(R.id.btnFinalCadas)

        // Adiciona a máscara automática no campo de CPF
        aplicarMascara(inputCpf, "###.###.###-##")

        btnVoltar.setOnClickListener {
            finish()
        }

        btnFinalizar.setOnClickListener {
            verificarEFinalizarCadastro()
        }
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

    private fun verificarEFinalizarCadastro() {
        val nomeDigitado = inputNome.text.toString().trim()
        val emailDigitado = inputEmail.text.toString().trim()
        val cpfDigitado = inputCpf.text.toString().trim()
        val senhaDigitada = inputSenha.text.toString().trim()
        val senhaRepeatDigitada = inputSenhaRepeat.text.toString().trim()

        if (nomeDigitado.isEmpty() || emailDigitado.isEmpty() || cpfDigitado.isEmpty() || senhaDigitada.isEmpty() || senhaRepeatDigitada.isEmpty()) {
            Toast.makeText(this, "Preencha todos os campos", Toast.LENGTH_SHORT).show()
            return
        }

        if (!Patterns.EMAIL_ADDRESS.matcher(emailDigitado).matches()) {
            Toast.makeText(this, "E-mail inválido", Toast.LENGTH_SHORT).show()
            return
        }

        val cpfRegex = Regex("^[0-9]{3}\\.?[0-9]{3}\\.?[0-9]{3}\\-?[0-9]{2}\$")
        if (!cpfRegex.matches(cpfDigitado)) {
            Toast.makeText(this, "CPF inválido", Toast.LENGTH_SHORT).show()
            return
        }

        if (senhaDigitada != senhaRepeatDigitada) {
            Toast.makeText(this, "As senhas não coincidem", Toast.LENGTH_SHORT).show()
            return
        }

        val cpfLimpo = cpfDigitado.replace(Regex("[^0-9]"), "")

        // Busca o aluno no banco de dados
        db.collection("Alunos")
            .whereEqualTo("Nome", nomeDigitado)
            .whereEqualTo("Email", emailDigitado)
            .whereEqualTo("Cpf", cpfLimpo)
            .get()
            .addOnSuccessListener { documents ->
                if (!documents.isEmpty) {
                    val alunoDoc = documents.documents[0]

                    // Verifica se o campo "senha" já existe neste documento
                    if (alunoDoc.contains("senha") && !alunoDoc.getString("senha").isNullOrEmpty()) {
                        // Se já tem senha, significa que a conta já foi ativada. Impede a sobreposição!
                        exibirDialogContaExistente()
                    } else {
                        // Se não tem senha, é o primeiro acesso. Salva a senha e finaliza.
                        val docId = alunoDoc.id
                        db.collection("Alunos").document(docId)
                            .update("senha", senhaDigitada)
                            .addOnSuccessListener {
                                Toast.makeText(this, "Conta criada com sucesso!", Toast.LENGTH_SHORT).show()
                                finish() // Volta para a tela de login
                            }
                            .addOnFailureListener { e ->
                                Toast.makeText(this, "Erro ao criar senha: ${e.message}", Toast.LENGTH_SHORT).show()
                            }
                    }
                } else {
                    exibirDialogErroBusca()
                }
            }
            .addOnFailureListener { e ->
                Toast.makeText(this, "Erro ao buscar dados: ${e.message}", Toast.LENGTH_SHORT).show()
            }
    }

    private fun exibirDialogErroBusca() {
        val view = LayoutInflater.from(this).inflate(R.layout.dialog_pre_cadastro_nao_encontrado, null)
        val builder = AlertDialog.Builder(this)
        builder.setView(view)
        val dialog = builder.create()
        dialog.window?.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))

        val btnTentarNovamente = view.findViewById<MaterialButton>(R.id.btnTentarNovamentePreCadastro)
        btnTentarNovamente?.setOnClickListener {
            dialog.dismiss()
        }

        dialog.show()
    }

    private fun exibirDialogContaExistente() {
        val view = LayoutInflater.from(this).inflate(R.layout.dialog_conta_ja_existente, null)
        val builder = AlertDialog.Builder(this)
        builder.setView(view)
        val dialog = builder.create()
        dialog.window?.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))

        val btnFechar = view.findViewById<MaterialButton>(R.id.btnFecharContaExistente)
        val btnFazerLogin = view.findViewById<MaterialButton>(R.id.btnFazerLoginContaExistente)

        btnFechar?.setOnClickListener {
            dialog.dismiss()
        }

        btnFazerLogin?.setOnClickListener {
            dialog.dismiss()
            finish()
        }

        dialog.show()
    }
}