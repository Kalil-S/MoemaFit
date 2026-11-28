package com.example.moemafit.fluxoprof

import android.content.Intent
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.os.Bundle
import android.util.Log
import android.view.LayoutInflater
import android.widget.Button
import android.widget.CheckBox
import android.widget.TextView
import android.widget.Toast
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.edit
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.example.moemafit.R
import com.example.moemafit.fluxoaluno.HomeAlunoActivity
import com.example.moemafit.fluxoaluno.PrimeiroLoginActivity
import com.google.android.material.button.MaterialButton
import com.google.android.material.textfield.TextInputEditText
import com.google.firebase.firestore.FirebaseFirestore

class MainActivity : AppCompatActivity() {

    private val db = FirebaseFirestore.getInstance()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // ===== LEMBRAR DE MIM: se já há login salvo, vai direto para a Home =====
        val sessao = getSharedPreferences("sessao", MODE_PRIVATE)
        if (sessao.getBoolean("lembrar", false)) {
            when (sessao.getString("tipoUsuario", null)) {
                "professor" -> {
                    startActivity(Intent(this, HomeProf::class.java))
                    finish()
                    return
                }
                "aluno" -> {
                    startActivity(Intent(this, HomeAlunoActivity::class.java))
                    finish()
                    return
                }
            }
        }

        enableEdgeToEdge()
        setContentView(R.layout.activity_login)

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main)) { v, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom)
            insets
        }

        // Cria o professor admin ao iniciar o app, caso não exista
        criarProfessorHardcoded()

        val btnEntrar = findViewById<Button>(R.id.button_entrar_login)
        val inputSenha = findViewById<TextInputEditText>(R.id.editTextTextPassword)
        val inputEmail = findViewById<TextInputEditText>(R.id.editTextTextEmailAddress)
        val txtPrimeiroLogin = findViewById<TextView>(R.id.textView)
        val checkLembrar = findViewById<CheckBox>(R.id.checkBox)

        // Ao chegar na tela de login (ex.: depois do logout) o checkbox começa desmarcado
        checkLembrar.isChecked = false

        btnEntrar.setOnClickListener {
            val emailDigitado = inputEmail.text.toString().trim()
            val senhaDigitada = inputSenha.text.toString().trim()
            val lembrar = checkLembrar.isChecked

            if (emailDigitado.isEmpty() || senhaDigitada.isEmpty()) {
                Toast.makeText(this, "Preencha email e senha", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            db.collection("Professor")
                .whereEqualTo("email", emailDigitado)
                .whereEqualTo("senha", senhaDigitada)
                .get()
                .addOnSuccessListener { profDocs ->
                    if (!profDocs.isEmpty) {
                        val professorDoc = profDocs.documents[0]
                        val nomeDoProfessor = professorDoc.getString("Nome") ?: "Professor"

                        Toast.makeText(this, "Bem-vindo, $nomeDoProfessor!", Toast.LENGTH_SHORT).show()

                        // Limpa resíduos anteriores e grava imediatamente a sessão do professor
                        getSharedPreferences("sessao", MODE_PRIVATE).edit(commit = true) {
                            clear()
                            putString("professorId", professorDoc.id)
                            putString("professorEmail", emailDigitado)
                            putBoolean("lembrar", lembrar)
                            putString("tipoUsuario", "professor")
                        }

                        val intent = Intent(this, HomeProf::class.java)
                        startActivity(intent)
                        finish()

                    } else {
                        db.collection("Alunos")
                            .whereEqualTo("Email", emailDigitado)
                            .whereEqualTo("senha", senhaDigitada)
                            .get()
                            .addOnSuccessListener { alunoDocs ->
                                if (!alunoDocs.isEmpty) {
                                    val alunoDoc = alunoDocs.documents[0]
                                    val nomeDoAluno = alunoDoc.getString("Nome") ?: "Aluno"

                                    Toast.makeText(this, "Bem-vindo, $nomeDoAluno!", Toast.LENGTH_SHORT).show()

                                    // Limpa resíduos anteriores e grava imediatamente a sessão do aluno
                                    getSharedPreferences("sessao", MODE_PRIVATE).edit(commit = true) {
                                        clear()
                                        putString("email", emailDigitado)
                                        putString("nome", nomeDoAluno)
                                        putString("id", alunoDoc.id)
                                        putBoolean("lembrar", lembrar)
                                        putString("tipoUsuario", "aluno")
                                    }

                                    val intent = Intent(this, HomeAlunoActivity::class.java)
                                    startActivity(intent)
                                    finish()
                                } else {
                                    exibirDialogErro()
                                }
                            }
                            .addOnFailureListener { exception ->
                                Toast.makeText(this, "Erro de conexão ao buscar aluno: ${exception.message}", Toast.LENGTH_SHORT).show()
                            }
                    }
                }
                .addOnFailureListener { exception ->
                    Toast.makeText(this, "Erro de conexão ao buscar professor: ${exception.message}", Toast.LENGTH_SHORT).show()
                }
        }

        txtPrimeiroLogin.setOnClickListener {
            val intent = Intent(this, PrimeiroLoginActivity::class.java)
            startActivity(intent)
        }
    }

    private fun exibirDialogErro() {
        val view = LayoutInflater.from(this).inflate(R.layout.dialog_erro_login, null)
        val builder = AlertDialog.Builder(this)
        builder.setView(view)
        val dialog = builder.create()
        dialog.window?.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))

        val btnTentarNovamente = view.findViewById<MaterialButton>(R.id.btnTentarNovamenteLogin)
        btnTentarNovamente.setOnClickListener {
            dialog.dismiss()
        }

        dialog.show()
    }

    private fun criarProfessorHardcoded() {
        val professorRef = db.collection("Professor")
        val emailFixo = "admin@gmail.com"

        professorRef.whereEqualTo("email", emailFixo).get()
            .addOnSuccessListener { documents ->
                if (documents.isEmpty) {
                    val novoProfessor = hashMapOf(
                        "Nome" to "Administrador",
                        "email" to emailFixo,
                        "senha" to "12345"
                    )

                    professorRef.add(novoProfessor)
                        .addOnSuccessListener {
                            Log.d("Firestore", "Administrador criado com sucesso!")
                        }
                        .addOnFailureListener { e ->
                            Log.e("Firestore", "Erro ao criar administrador: ", e)
                        }
                } else {
                    Log.d("Firestore", "O administrador já existe no banco de dados.")
                }
            }
            .addOnFailureListener { e ->
                Log.e("Firestore", "Erro ao verificar administrador: ", e)
            }
    }
}