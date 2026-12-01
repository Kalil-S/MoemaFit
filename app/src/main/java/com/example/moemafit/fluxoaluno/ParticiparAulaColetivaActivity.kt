package com.example.moemafit.fluxoaluno

import android.content.Context
import android.content.Intent
import android.content.res.ColorStateList
import android.graphics.Color
import android.os.Bundle
import android.text.InputType
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.ImageButton
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.example.moemafit.R
import com.google.android.material.button.MaterialButton
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

class ParticiparAulaColetivaActivity : AppCompatActivity() {

    private val db = FirebaseFirestore.getInstance()
    private var aulasListener: ListenerRegistration? = null

    private lateinit var recyclerAulas: RecyclerView
    private lateinit var txtSemAulas: TextView
    private lateinit var progressBar: ProgressBar
    private lateinit var adapter: AulasColetivasAdapter

    private val listaAulas = mutableListOf<AulaColetiva>()
    private var emailAlunoLogado: String = ""
    private var nomeAlunoLogado: String = ""
    private var idAlunoLogado: String = ""

    data class AulaColetiva(
        val id: String = "",
        val nomeAula: String = "",
        val professor: String = "",
        val data: String = "",
        val horario: String = "",
        val sala: String = "",
        val quantidadePessoas: Int = 0,
        val sobreAula: String = "",
        val participantes: List<String> = emptyList(),
        val finalizada: Boolean = false
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_participar_aula_coletiva)

        carregarDadosAlunoSessao()

        findViewById<ImageButton>(R.id.btn_voltar_detalhes_coletiva)?.setOnClickListener {
            val intent = Intent(this, HomeAlunoActivity::class.java)
            intent.flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            startActivity(intent)
            finish()
        }

        recyclerAulas = findViewById(R.id.recyclerAulasColetivas)
        txtSemAulas = findViewById(R.id.txtSemAulas)
        progressBar = findViewById(R.id.progressBarAulas)

        adapter = AulasColetivasAdapter(
            aulas = listaAulas,
            onParticiparClick = { aula ->
                verificarEParticipar(aula)
            },
            onSairClick = { aula, botao ->
                sairDaAulaNoBanco(aula, emailAlunoLogado, botao)
            }
        )

        recyclerAulas.layoutManager = LinearLayoutManager(this)
        recyclerAulas.adapter = adapter

        observarAulasColetivas()
    }

    override fun onDestroy() {
        super.onDestroy()
        aulasListener?.remove()
    }

    private fun carregarDadosAlunoSessao() {
        emailAlunoLogado = intent.getStringExtra("ALUNO_EMAIL")?.trim().orEmpty()
        nomeAlunoLogado = intent.getStringExtra("ALUNO_NOME")?.trim().orEmpty()
        idAlunoLogado = intent.getStringExtra("ALUNO_ID")?.trim().orEmpty()

        if (emailAlunoLogado.isEmpty()) {
            val nomesPrefs = listOf("sessao", "MoemaFitPrefs", "UserSession", "SessionManager", "app_prefs")
            for (nomePref in nomesPrefs) {
                val prefs = getSharedPreferences(nomePref, Context.MODE_PRIVATE)
                val emailSalvo = prefs.getString("email", null)
                    ?: prefs.getString("Email", null)
                    ?: prefs.getString("alunoEmail", null)

                if (!emailSalvo.isNullOrBlank()) {
                    emailAlunoLogado = emailSalvo.trim()
                    nomeAlunoLogado = prefs.getString("nome", null)
                        ?: prefs.getString("Nome", null)
                                ?: prefs.getString("alunoNome", "")
                                ?: ""
                    idAlunoLogado = prefs.getString("id", null)
                        ?: prefs.getString("alunoId", "")
                                ?: ""
                    break
                }
            }
        }
    }

    /**
     * Retorna true apenas quando o dia da aula já passou (dias anteriores a hoje)
     */
    private fun aulaJaPassou(dataAulaStr: String): Boolean {
        if (dataAulaStr.isBlank()) return false
        return try {
            val formato = SimpleDateFormat("dd/MM/yyyy", Locale("pt", "BR")).apply {
                isLenient = false
            }
            val dataAula = formato.parse(dataAulaStr) ?: return false

            val hojeSemHora = Calendar.getInstance().apply {
                set(Calendar.HOUR_OF_DAY, 0)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }.time

            dataAula.before(hojeSemHora)
        } catch (e: Exception) {
            false
        }
    }

    private fun observarAulasColetivas() {
        progressBar.visibility = View.VISIBLE
        txtSemAulas.visibility = View.GONE

        aulasListener = db.collection("AulasColetivas")
            .whereEqualTo("ativa", true)
            .addSnapshotListener { snapshots, error ->
                progressBar.visibility = View.GONE

                if (error != null) {
                    Toast.makeText(this, "Erro ao carregar aulas: ${error.message}", Toast.LENGTH_SHORT).show()
                    return@addSnapshotListener
                }

                listaAulas.clear()

                if (snapshots != null && !snapshots.isEmpty) {
                    for (doc in snapshots.documents) {
                        val participantesBruto = doc.get("participantes") as? List<*>
                        val participantes = participantesBruto?.mapNotNull { it?.toString() } ?: emptyList()
                        val dataAula = doc.getString("data")?.trim() ?: ""
                        val horarioAula = doc.getString("horario")?.trim() ?: ""
                        val jaFinalizada = aulaJaPassou(dataAula)

                        // Atualiza o campo "status" no Firestore caso a data tenha passado
                        if (jaFinalizada && doc.getString("status") != "Finalizada") {
                            doc.reference.update("status", "Finalizada")
                        }

                        val aula = AulaColetiva(
                            id = doc.id,
                            nomeAula = doc.getString("nomeAula") ?: "Aula Coletiva",
                            professor = doc.getString("professor") ?: "",
                            data = dataAula,
                            horario = horarioAula,
                            sala = doc.getString("sala") ?: "",
                            quantidadePessoas = (doc.getLong("quantidadePessoas") ?: 0L).toInt(),
                            sobreAula = doc.getString("sobreAula") ?: "",
                            participantes = participantes,
                            finalizada = jaFinalizada
                        )
                        listaAulas.add(aula)
                    }

                    // Mantém as aulas disponíveis no topo e joga as finalizadas para o final
                    listaAulas.sortBy { it.finalizada }
                }

                adapter.notifyDataSetChanged()

                if (listaAulas.isEmpty()) {
                    recyclerAulas.visibility = View.GONE
                    txtSemAulas.visibility = View.VISIBLE
                } else {
                    recyclerAulas.visibility = View.VISIBLE
                    txtSemAulas.visibility = View.GONE
                }
            }
    }

    private fun verificarEParticipar(aula: AulaColetiva) {
        if (aula.finalizada) return

        if (emailAlunoLogado.isNotEmpty()) {
            registrarParticipacaoNoBanco(aula, emailAlunoLogado, nomeAlunoLogado, idAlunoLogado)
        } else {
            val inputEmail = EditText(this).apply {
                hint = "Digite seu e-mail cadastrado"
                inputType = InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS
            }

            AlertDialog.Builder(this)
                .setTitle("Confirmar inscrição")
                .setMessage("Informe seu e-mail de aluno para participar da aula:")
                .setView(inputEmail)
                .setPositiveButton("Confirmar") { _, _ ->
                    val emailDigitado = inputEmail.text.toString().trim()
                    if (emailDigitado.isEmpty()) {
                        Toast.makeText(this, "Informe um e-mail válido.", Toast.LENGTH_SHORT).show()
                        return@setPositiveButton
                    }

                    db.collection("Alunos")
                        .whereEqualTo("Email", emailDigitado)
                        .get()
                        .addOnSuccessListener { docs ->
                            if (docs.isEmpty) {
                                Toast.makeText(this, "Aluno não encontrado com este e-mail.", Toast.LENGTH_SHORT).show()
                            } else {
                                val alunoDoc = docs.documents[0]
                                emailAlunoLogado = emailDigitado
                                nomeAlunoLogado = alunoDoc.getString("Nome") ?: ""
                                idAlunoLogado = alunoDoc.id

                                getSharedPreferences("sessao", Context.MODE_PRIVATE)
                                    .edit()
                                    .putString("email", emailAlunoLogado)
                                    .putString("nome", nomeAlunoLogado)
                                    .putString("id", idAlunoLogado)
                                    .apply()

                                adapter.notifyDataSetChanged()
                                registrarParticipacaoNoBanco(aula, emailAlunoLogado, nomeAlunoLogado, idAlunoLogado)
                            }
                        }
                }
                .setNegativeButton("Cancelar", null)
                .show()
        }
    }

    private fun registrarParticipacaoNoBanco(
        aula: AulaColetiva,
        emailAluno: String,
        nomeAluno: String,
        alunoId: String
    ) {
        val aulaRef = db.collection("AulasColetivas").document(aula.id)

        db.runTransaction { transaction ->
            val snapshot = transaction.get(aulaRef)
            val maximo = (snapshot.getLong("quantidadePessoas") ?: 0L).toInt()
            val listaAtual = (snapshot.get("participantes") as? List<*>)
                ?.mapNotNull { it?.toString() }
                ?.toMutableList() ?: mutableListOf()

            if (listaAtual.contains(emailAluno)) {
                throw IllegalStateException("JA_PARTICIPANDO")
            }

            if (listaAtual.size >= maximo) {
                throw IllegalStateException("LOTADA")
            }

            listaAtual.add(emailAluno)
            val vagasRestantes = (maximo - listaAtual.size).coerceAtLeast(0)

            transaction.update(
                aulaRef,
                mapOf(
                    "participantes" to listaAtual,
                    "vagasDisponiveis" to vagasRestantes
                )
            )

            val participanteRef = aulaRef.collection("Participantes").document(emailAluno)
            val dadosParticipante = hashMapOf(
                "alunoId" to alunoId,
                "nome" to nomeAluno,
                "email" to emailAluno,
                "dataInscricao" to FieldValue.serverTimestamp()
            )
            transaction.set(participanteRef, dadosParticipante)
        }.addOnSuccessListener {
            Toast.makeText(this, "Participação confirmada em ${aula.nomeAula}!", Toast.LENGTH_SHORT).show()
        }.addOnFailureListener { e ->
            when (e.message) {
                "JA_PARTICIPANDO" -> Toast.makeText(this, "Você já está inscrito nesta aula.", Toast.LENGTH_SHORT).show()
                "LOTADA" -> Toast.makeText(this, "Não há mais vagas disponíveis para esta aula.", Toast.LENGTH_SHORT).show()
                else -> Toast.makeText(this, "Erro ao participar: ${e.message}", Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun sairDaAulaNoBanco(
        aula: AulaColetiva,
        emailAluno: String,
        botao: MaterialButton
    ) {
        if (aula.finalizada || emailAluno.isEmpty()) return

        botao.isEnabled = false
        botao.text = "Saindo..."
        botao.backgroundTintList = ColorStateList.valueOf(Color.parseColor("#DC2626"))
        botao.setTextColor(Color.WHITE)

        val aulaRef = db.collection("AulasColetivas").document(aula.id)

        db.runTransaction { transaction ->
            val snapshot = transaction.get(aulaRef)
            val maximo = (snapshot.getLong("quantidadePessoas") ?: 0L).toInt()
            val listaAtual = (snapshot.get("participantes") as? List<*>)
                ?.mapNotNull { it?.toString() }
                ?.toMutableList() ?: mutableListOf()

            listaAtual.remove(emailAluno)
            val vagasRestantes = (maximo - listaAtual.size).coerceAtLeast(0)

            transaction.update(
                aulaRef,
                mapOf(
                    "participantes" to listaAtual,
                    "vagasDisponiveis" to vagasRestantes
                )
            )

            val participanteRef = aulaRef.collection("Participantes").document(emailAluno)
            transaction.delete(participanteRef)
        }.addOnSuccessListener {
            Toast.makeText(this, "Você saiu da aula ${aula.nomeAula}.", Toast.LENGTH_SHORT).show()
        }.addOnFailureListener { e ->
            botao.isEnabled = true
            botao.text = "Participando ✓"
            botao.backgroundTintList = ColorStateList.valueOf(Color.parseColor("#16A34A"))
            Toast.makeText(this, "Erro ao sair da aula: ${e.message}", Toast.LENGTH_SHORT).show()
        }
    }

    inner class AulasColetivasAdapter(
        private val aulas: List<AulaColetiva>,
        private val onParticiparClick: (AulaColetiva) -> Unit,
        private val onSairClick: (AulaColetiva, MaterialButton) -> Unit
    ) : RecyclerView.Adapter<AulasColetivasAdapter.AulaViewHolder>() {

        inner class AulaViewHolder(view: View) : RecyclerView.ViewHolder(view) {
            val txtNomeAula: TextView = view.findViewById(R.id.txtItemNomeAula)
            val txtProfessor: TextView = view.findViewById(R.id.txtItemProfessor)
            val txtSobreAula: TextView = view.findViewById(R.id.txtItemSobreAula)
            val txtData: TextView = view.findViewById(R.id.txtItemData)
            val txtHorario: TextView = view.findViewById(R.id.txtItemHorario)
            val txtSala: TextView = view.findViewById(R.id.txtItemSala)
            val txtVagas: TextView = view.findViewById(R.id.txtItemVagas)
            val btnParticipar: MaterialButton = view.findViewById(R.id.btnItemParticipar)
        }

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): AulaViewHolder {
            val view = LayoutInflater.from(parent.context)
                .inflate(R.layout.item_aula_coletiva_aluno, parent, false)
            return AulaViewHolder(view)
        }

        override fun onBindViewHolder(holder: AulaViewHolder, position: Int) {
            val aula = aulas[position]
            val totalInscritos = aula.participantes.size
            val jaParticipando = emailAlunoLogado.isNotEmpty() && aula.participantes.contains(emailAlunoLogado)
            val lotada = totalInscritos >= aula.quantidadePessoas

            holder.txtNomeAula.text = aula.nomeAula
            holder.txtProfessor.text = if (aula.professor.isNotEmpty()) "Prof. ${aula.professor}" else "Professor"
            holder.txtData.text = aula.data
            holder.txtHorario.text = if (aula.horario.isNotBlank()) aula.horario else "--:--"

            val salaLimpa = aula.sala.trim()
            holder.txtSala.text = when {
                salaLimpa.isEmpty() -> "Sala: -"
                salaLimpa.startsWith("sala", ignoreCase = true) -> salaLimpa
                else -> "Sala: $salaLimpa"
            }

            holder.txtVagas.text = "$totalInscritos/${aula.quantidadePessoas}"

            if (aula.sobreAula.isNotBlank()) {
                holder.txtSobreAula.visibility = View.VISIBLE
                holder.txtSobreAula.text = aula.sobreAula
            } else {
                holder.txtSobreAula.visibility = View.GONE
            }

            // Clique no card inteiro abre os detalhes da aula
            holder.itemView.isClickable = true
            holder.itemView.setOnClickListener {
                val intent = Intent(this@ParticiparAulaColetivaActivity, DetalhesAulaColetivaAlunoActivity::class.java).apply {
                    putExtra("AULA_ID", aula.id)
                    putExtra("ALUNO_EMAIL", emailAlunoLogado)
                    putExtra("ALUNO_NOME", nomeAlunoLogado)
                    putExtra("ALUNO_ID", idAlunoLogado)
                }
                startActivity(intent)
            }

            if (aula.finalizada) {
                holder.itemView.alpha = 0.55f
                holder.btnParticipar.text = "Finalizada"
                holder.btnParticipar.isEnabled = false
                holder.btnParticipar.backgroundTintList = ColorStateList.valueOf(Color.parseColor("#9E9E9E"))
                holder.btnParticipar.setTextColor(Color.WHITE)
                holder.btnParticipar.setOnClickListener(null)
            } else {
                holder.itemView.alpha = 1.0f

                when {
                    jaParticipando -> {
                        holder.btnParticipar.text = "Participando ✓"
                        holder.btnParticipar.isEnabled = true
                        holder.btnParticipar.backgroundTintList = ColorStateList.valueOf(Color.parseColor("#16A34A"))
                        holder.btnParticipar.setTextColor(Color.WHITE)
                        holder.btnParticipar.setOnClickListener {
                            onSairClick(aula, holder.btnParticipar)
                        }
                    }
                    lotada -> {
                        holder.btnParticipar.text = "Vagas esgotadas"
                        holder.btnParticipar.isEnabled = false
                        holder.btnParticipar.backgroundTintList = ColorStateList.valueOf(Color.parseColor("#BDBDBD"))
                        holder.btnParticipar.setTextColor(Color.WHITE)
                        holder.btnParticipar.setOnClickListener(null)
                    }
                    else -> {
                        holder.btnParticipar.text = "Participar"
                        holder.btnParticipar.isEnabled = true
                        holder.btnParticipar.backgroundTintList = ColorStateList.valueOf(Color.parseColor("#0A42E4"))
                        holder.btnParticipar.setTextColor(Color.WHITE)
                        holder.btnParticipar.setOnClickListener {
                            onParticiparClick(aula)
                        }
                    }
                }
            }
        }

        override fun getItemCount(): Int = aulas.size
    }
}