package com.example.moemafit

import android.content.Intent
import android.os.Bundle
import android.util.Log
import android.view.LayoutInflater
import android.view.View
import android.widget.ImageButton
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import java.text.SimpleDateFormat
import java.util.Locale

class ListaFeedbacksActivity : AppCompatActivity() {

    private val db = FirebaseFirestore.getInstance()
    private lateinit var container: LinearLayout
    private lateinit var tvSemFeedbacks: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_feedback_prof)

        findViewById<ImageButton>(R.id.btn_fechar).setOnClickListener { finish() }

        container = findViewById(R.id.containerFeedbacks)
        tvSemFeedbacks = findViewById(R.id.tvSemFeedbacks)
    }

    // Recarrega sempre que a tela volta a aparecer
    override fun onResume() {
        super.onResume()
        carregarFeedbacks()
    }

    private fun carregarFeedbacks() {
        db.collection("Feedbacks")
            .orderBy("data", Query.Direction.DESCENDING) // mais recentes primeiro
            .get()
            .addOnSuccessListener { snapshot ->
                container.removeAllViews()
                tvSemFeedbacks.visibility = if (snapshot.isEmpty) View.VISIBLE else View.GONE

                val formatoLista = SimpleDateFormat("dd/MM/yyyy", Locale("pt", "BR"))
                val formatoDetalhe = SimpleDateFormat("dd 'de' MMMM 'de' yyyy 'às' HH:mm", Locale("pt", "BR"))

                for (doc in snapshot.documents) {
                    val texto = doc.getString("texto") ?: ""
                    val autor = doc.getString("nomeAluno") ?: "Aluno"
                    val data = doc.getTimestamp("data")?.toDate()

                    val dataLista = data?.let { formatoLista.format(it) } ?: ""
                    val dataDetalhe = data?.let { formatoDetalhe.format(it) } ?: ""

                    val item = LayoutInflater.from(this)
                        .inflate(R.layout.item_feedback_prof, container, false)

                    item.findViewById<TextView>(R.id.tvDataFeedback).text = dataLista
                    item.findViewById<TextView>(R.id.tvAutorFeedback).text = autor
                    item.findViewById<TextView>(R.id.tvTextoFeedback).text = texto

                    item.findViewById<View>(R.id.itemFeedback).setOnClickListener {
                        val intent = Intent(this, DetalhesFeedbackActivity::class.java)
                        intent.putExtra("data", dataDetalhe)
                        intent.putExtra("autor", autor)
                        intent.putExtra("texto", texto)
                        startActivity(intent)
                    }

                    container.addView(item)
                }
            }
            .addOnFailureListener { e ->
                Log.e("MoemaFit", "Erro ao carregar feedbacks", e)
                Toast.makeText(this, "Erro ao carregar feedbacks: ${e.message}", Toast.LENGTH_LONG).show()
            }
    }
}