package com.example.moemafit.fluxoaluno

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import com.example.moemafit.R

class ChatAdapter(
    private val mensagens: List<MensagemChat>
) : RecyclerView.Adapter<RecyclerView.ViewHolder>() {

    companion object {
        private const val TIPO_USUARIO = 1
        private const val TIPO_BOT = 2
    }

    override fun getItemViewType(position: Int): Int =
        if (mensagens[position].isUsuario) TIPO_USUARIO else TIPO_BOT

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RecyclerView.ViewHolder {
        val inflater = LayoutInflater.from(parent.context)
        return if (viewType == TIPO_USUARIO) {
            val view = inflater.inflate(R.layout.item_mensagem_usuario, parent, false)
            UsuarioViewHolder(view)
        } else {
            val view = inflater.inflate(R.layout.item_mensagem_bot, parent, false)
            BotViewHolder(view)
        }
    }

    override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int) {
        val msg = mensagens[position]
        if (holder is UsuarioViewHolder) {
            holder.txtMensagem.text = msg.texto
            holder.txtHora.text = msg.horario
        } else if (holder is BotViewHolder) {
            holder.txtMensagem.text = msg.texto
            holder.txtHora.text = msg.horario
        }
    }

    override fun getItemCount(): Int = mensagens.size

    class UsuarioViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        val txtMensagem: TextView = view.findViewById(R.id.txt_mensagem_usuario)
        val txtHora: TextView = view.findViewById(R.id.txt_hora_usuario)
    }

    class BotViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        val txtMensagem: TextView = view.findViewById(R.id.txt_mensagem_bot)
        val txtHora: TextView = view.findViewById(R.id.txt_hora_bot)
    }
}