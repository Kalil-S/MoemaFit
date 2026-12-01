package com.example.moemafit.fluxoprof

import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.ImageButton
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import com.example.moemafit.FeedbackAdapter
import com.example.moemafit.FeedbackRepository
import com.example.moemafit.R
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.firebase.firestore.ListenerRegistration

class ListaFeedbacksActivity : AppCompatActivity() {

    private var listener: ListenerRegistration? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_feedback_prof)

        findViewById<ImageButton>(R.id.btn_fechar).setOnClickListener { finish() }

        // Logo e texto "Unifor" (topo) -> volta para a Home do professor
        findViewById<View>(R.id.headerLogoUnifor)?.setOnClickListener {
            val intent = Intent(this, HomeProf::class.java)
            intent.flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            startActivity(intent)
        }

        val rv = findViewById<RecyclerView>(R.id.rv_feedbacks)
        val vazio = findViewById<TextView>(R.id.tv_feedbacks_vazio)

        val adapter = FeedbackAdapter { fb ->
            val intent = Intent(this, DetalhesFeedbackActivity::class.java)
            intent.putExtra(DetalhesFeedbackActivity.EXTRA_FEEDBACK_ID, fb.id)
            startActivity(intent)
        }
        rv.layoutManager = LinearLayoutManager(this)
        rv.adapter = adapter

        // Atualiza sozinho quando chega feedback novo ou quando um é marcado como lido
        listener = FeedbackRepository.observar(
            onResultado = { lista ->
                adapter.atualizar(lista)
                vazio.visibility = if (lista.isEmpty()) View.VISIBLE else View.GONE
            },
            onErro = {
                vazio.text = "Não foi possível carregar os feedbacks."
                vazio.visibility = View.VISIBLE
            }
        )
    }

    override fun onDestroy() {
        listener?.remove()
        super.onDestroy()
    }
}
