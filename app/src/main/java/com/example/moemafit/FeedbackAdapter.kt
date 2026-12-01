package com.example.moemafit

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val localeBR = Locale("pt", "BR")

fun formatarDataCurta(data: Date?): String =
    if (data == null) "" else SimpleDateFormat("dd 'de' MMMM, yyyy", localeBR).format(data)

fun formatarDataCompleta(data: Date?): String =
    if (data == null) "" else SimpleDateFormat("dd 'de' MMMM, yyyy 'às' HH:mm", localeBR).format(data)

/**
 * Preenche um item (item_feedback.xml ou item_feedback_home.xml – os dois
 * usam os mesmos ids) com os dados de um feedback.
 */
fun preencherItemFeedback(view: View, fb: Feedback) {
    view.findViewById<TextView>(R.id.tv_fb_data).text = formatarDataCurta(fb.criadoEm)
    view.findViewById<TextView>(R.id.tv_fb_titulo).text = fb.titulo.ifBlank { "(sem assunto)" }
    view.findViewById<TextView>(R.id.tv_fb_autor).text = "Por ${fb.alunoNome}"
    view.findViewById<TextView>(R.id.tv_fb_msg).text = fb.descricao
    view.findViewById<View>(R.id.tag_fb_novo).visibility = if (fb.lido) View.GONE else View.VISIBLE
    view.findViewById<View>(R.id.tag_fb_anexo).visibility = if (fb.temAnexo) View.VISIBLE else View.GONE
}

class FeedbackAdapter(
    private val onClick: (Feedback) -> Unit
) : RecyclerView.Adapter<FeedbackAdapter.VH>() {

    private var itens: List<Feedback> = emptyList()

    fun atualizar(novos: List<Feedback>) {
        itens = novos
        notifyDataSetChanged()
    }

    class VH(view: View) : RecyclerView.ViewHolder(view)

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH =
        VH(LayoutInflater.from(parent.context).inflate(R.layout.item_feedback, parent, false))

    override fun onBindViewHolder(holder: VH, position: Int) {
        val fb = itens[position]
        preencherItemFeedback(holder.itemView, fb)
        holder.itemView.setOnClickListener { onClick(fb) }
    }

    override fun getItemCount() = itens.size
}
