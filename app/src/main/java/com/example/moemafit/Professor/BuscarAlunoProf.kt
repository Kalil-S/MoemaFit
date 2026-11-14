package com.example.moemafit.Professor

import android.app.AlertDialog
import android.content.Intent
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.os.Bundle
import android.text.InputType
import android.view.LayoutInflater
import android.widget.EditText
import android.widget.ImageButton
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.example.moemafit.R
import com.google.android.material.button.MaterialButton
import com.google.firebase.firestore.FirebaseFirestore

class BuscarAlunoActivity : AppCompatActivity() {

    private val db = FirebaseFirestore.getInstance()
    private lateinit var inputBusca: EditText

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_buscar_aluno)

        inputBusca = findViewById(R.id.edit_busca)
        inputBusca.inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS

        val btnVoltar = findViewById<ImageButton>(R.id.btn_voltar_detalhes_coletiva)
        btnVoltar.setOnClickListener {
            finish()
        }

        val btnBuscar = findViewById<MaterialButton>(R.id.btn_buscar)

        btnBuscar.setOnClickListener {
            buscarAlunoNoBanco()
        }
    }

    private fun buscarAlunoNoBanco() {
        val termoBusca = inputBusca.text.toString().trim()

        if (termoBusca.isEmpty()) {
            Toast.makeText(this, "Digite um nome ou email para buscar", Toast.LENGTH_SHORT).show()
            return
        }

        val campoBusca = if (termoBusca.contains("@")) "Email" else "Nome"

        db.collection("Alunos")
            .whereEqualTo(campoBusca, termoBusca)
            .get()
            .addOnSuccessListener { documents ->
                var alunoEncontradoEValido = false

                if (!documents.isEmpty) {
                    val alunoDoc = documents.documents[0]
                    if (alunoDoc.contains("senha") && !alunoDoc.getString("senha").isNullOrEmpty()) {
                        alunoEncontradoEValido = true
                    }
                }

                if (alunoEncontradoEValido) {
                    val intent = Intent(this, PerfilAlunoAchadoActivity::class.java)
                    intent.putExtra("ALUNO_ID", documents.documents[0].id)
                    startActivity(intent)
                } else {
                    abrirDialogAlunoNaoEncontrado()
                }
            }
            .addOnFailureListener { exception ->
                Toast.makeText(this, "Erro na busca: ${exception.message}", Toast.LENGTH_SHORT).show()
            }
    }

    private fun abrirDialogAlunoNaoEncontrado() {
        val view = LayoutInflater.from(this).inflate(R.layout.dialog_aluno_nao_encontrado, null)
        val builder = AlertDialog.Builder(this)
        builder.setView(view)

        val dialog = builder.create()
        dialog.window?.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))

        val btnOk = view.findViewById<MaterialButton>(R.id.btnOkNaoEncontrado)
        btnOk?.setOnClickListener {
            dialog.dismiss()
        }

        dialog.show()
    }
}