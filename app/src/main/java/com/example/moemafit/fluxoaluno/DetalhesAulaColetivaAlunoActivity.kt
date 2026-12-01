package com.example.moemafit.fluxoaluno

import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Color
import android.os.Bundle
import android.text.InputType
import android.widget.EditText
import android.widget.ImageButton
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import com.example.moemafit.R
import com.google.android.material.button.MaterialButton
import com.google.android.material.card.MaterialCardView
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

class DetalhesAulaColetivaAlunoActivity : AppCompatActivity() {

    private val db = FirebaseFirestore.getInstance()
    private var aulaListener: ListenerRegistration? = null

    private var aulaIdAtual: String = ""
    private var nomeAulaAtual: String = ""
    private var emailAlunoLogado: String = ""
    private var nomeAlunoLogado: String = ""
    private var idAlunoLogado: String = ""

    private lateinit var cardDetalhes: MaterialCardView
    private lateinit var txtNomeAula: TextView
    private lateinit var txtProfessor: TextView
    private lateinit var txtDataAula: TextView
    private lateinit var txtHorarioAula: TextView
    private lateinit var txtSalaAula: TextView
    private lateinit var txtVagasAula: TextView
    private lateinit var txtDescricao: TextView
    private lateinit var btnParticipar: MaterialButton

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_detalhes_aula_coletiva_aluno)

        aulaIdAtual = intent.getStringExtra("AULA_ID")?.trim().orEmpty()
        carregarDadosAlunoSessao()

        cardDetalhes = findViewById(R.id.cardDetalhesAulaAluno)
        txtNomeAula = findViewById(R.id.txtNomeAula)
        txtProfessor = findViewById(R.id.txtProfessor)
        txtDataAula = findViewById(R.id.txtDataAula)
        txtHorarioAula = findViewById(R.id.txtHorarioAula)
        txtSalaAula = findViewById(R.id.txtSalaAula)
        txtVagasAula = findViewById(R.id.txtVagasAula)
        txtDescricao = findViewById(R.id.txtDescricao)
        btnParticipar = findViewById(R.id.btnParticipar)

        findViewById<ImageButton>(R.id.btn_voltar_detalhes_coletiva)?.setOnClickListener {
            finish()
        }

        if (aulaIdAtual.isEmpty()) {
            Toast.makeText(this, "Não foi possível carregar os detalhes da aula.", Toast.LENGTH_SHORT).show()
            finish()
            return
        }

        observarDetalhesAula()
    }

    override fun onDestroy() {
        super.onDestroy()
        aulaListener?.remove()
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

    private fun observarDetalhesAula() {
        aulaListener = db.collection("AulasColetivas")
            .document(aulaIdAtual)
            .addSnapshotListener { doc, error ->
                if (error != null) {
                    Toast.makeText(this, "Erro ao carregar aula: ${error.message}", Toast.LENGTH_SHORT).show()
                    return@addSnapshotListener
                }

                if (doc != null && doc.exists() && doc.getBoolean("ativa") != false) {
                    atualizarInterface(doc)
                } else {
                    Toast.makeText(this, "Esta aula não está mais disponível.", Toast.LENGTH_SHORT).show()
                    finish()
                }
            }
    }

    private fun atualizarInterface(doc: DocumentSnapshot) {
        nomeAulaAtual = doc.getString("nomeAula") ?: "Aula Coletiva"
        val professor = doc.getString("professor")?.trim().orEmpty()
        val dataAula = doc.getString("data")?.trim().orEmpty()
        val horarioAula = doc.getString("horario")?.trim().orEmpty()
        val sala = doc.getString("sala")?.trim().orEmpty()
        val sobreAula = doc.getString("sobreAula")?.trim().orEmpty()
        val maximoVagas = (doc.getLong("quantidadePessoas") ?: 0L).toInt()

        val participantesBruto = doc.get("participantes") as? List<*>
        val participantes = participantesBruto?.mapNotNull { it?.toString() } ?: emptyList()
        val totalInscritos = participantes.size

        val jaFinalizada = aulaJaPassou(dataAula)
        val jaParticipando = emailAlunoLogado.isNotEmpty() && participantes.contains(emailAlunoLogado)
        val lotada = totalInscritos >= maximoVagas

        txtNomeAula.text = nomeAulaAtual
        txtProfessor.text = if (professor.isNotEmpty()) "Prof. $professor" else "Professor"
        txtDataAula.text = dataAula.ifEmpty { "--/--" }
        txtHorarioAula.text = horarioAula.ifEmpty { "--:--" }

        txtSalaAula.text = when {
            sala.isEmpty() -> "Sala: -"
            sala.startsWith("sala", ignoreCase = true) -> sala
            else -> "Sala: $sala"
        }

        txtVagasAula.text = "$totalInscritos/$maximoVagas"
        txtDescricao.text = sobreAula.ifEmpty { "O professor não adicionou uma descrição para esta aula." }

        if (jaFinalizada) {
            cardDetalhes.alpha = 0.55f
            btnParticipar.text = "Aula Finalizada"
            btnParticipar.isEnabled = false
            btnParticipar.backgroundTintList = ColorStateList.valueOf(Color.parseColor("#9E9E9E"))
            btnParticipar.setTextColor(Color.WHITE)
            btnParticipar.setOnClickListener(null)
        } else {
            cardDetalhes.alpha = 1.0f
            when {
                jaParticipando -> {
                    btnParticipar.text = "Participando ✓"
                    btnParticipar.isEnabled = true
                    btnParticipar.backgroundTintList = ColorStateList.valueOf(Color.parseColor("#16A34A"))
                    btnParticipar.setTextColor(Color.WHITE)
                    btnParticipar.setOnClickListener {
                        sairDaAulaNoBanco()
                    }
                }
                lotada -> {
                    btnParticipar.text = "Vagas esgotadas"
                    btnParticipar.isEnabled = false
                    btnParticipar.backgroundTintList = ColorStateList.valueOf(Color.parseColor("#BDBDBD"))
                    btnParticipar.setTextColor(Color.WHITE)
                    btnParticipar.setOnClickListener(null)
                }
                else -> {
                    btnParticipar.text = "Participar da Aula"
                    btnParticipar.isEnabled = true
                    btnParticipar.backgroundTintList = ColorStateList.valueOf(Color.parseColor("#0A42E4"))
                    btnParticipar.setTextColor(Color.WHITE)
                    btnParticipar.setOnClickListener {
                        verificarEParticipar()
                    }
                }
            }
        }
    }

    private fun verificarEParticipar() {
        if (emailAlunoLogado.isNotEmpty()) {
            registrarParticipacaoNoBanco(emailAlunoLogado, nomeAlunoLogado, idAlunoLogado)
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

                                registrarParticipacaoNoBanco(emailAlunoLogado, nomeAlunoLogado, idAlunoLogado)
                            }
                        }
                }
                .setNegativeButton("Cancelar", null)
                .show()
        }
    }

    private fun registrarParticipacaoNoBanco(
        emailAluno: String,
        nomeAluno: String,
        alunoId: String
    ) {
        btnParticipar.isEnabled = false
        val aulaRef = db.collection("AulasColetivas").document(aulaIdAtual)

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
            Toast.makeText(this, "Participação confirmada em $nomeAulaAtual!", Toast.LENGTH_SHORT).show()
        }.addOnFailureListener { e ->
            btnParticipar.isEnabled = true
            when (e.message) {
                "JA_PARTICIPANDO" -> Toast.makeText(this, "Você já está inscrito nesta aula.", Toast.LENGTH_SHORT).show()
                "LOTADA" -> Toast.makeText(this, "Não há mais vagas disponíveis para esta aula.", Toast.LENGTH_SHORT).show()
                else -> Toast.makeText(this, "Erro ao participar: ${e.message}", Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun sairDaAulaNoBanco() {
        if (emailAlunoLogado.isEmpty()) return

        btnParticipar.isEnabled = false
        btnParticipar.text = "Saindo..."
        btnParticipar.backgroundTintList = ColorStateList.valueOf(Color.parseColor("#DC2626"))
        btnParticipar.setTextColor(Color.WHITE)

        val aulaRef = db.collection("AulasColetivas").document(aulaIdAtual)

        db.runTransaction { transaction ->
            val snapshot = transaction.get(aulaRef)
            val maximo = (snapshot.getLong("quantidadePessoas") ?: 0L).toInt()
            val listaAtual = (snapshot.get("participantes") as? List<*>)
                ?.mapNotNull { it?.toString() }
                ?.toMutableList() ?: mutableListOf()

            listaAtual.remove(emailAlunoLogado)
            val vagasRestantes = (maximo - listaAtual.size).coerceAtLeast(0)

            transaction.update(
                aulaRef,
                mapOf(
                    "participantes" to listaAtual,
                    "vagasDisponiveis" to vagasRestantes
                )
            )

            val participanteRef = aulaRef.collection("Participantes").document(emailAlunoLogado)
            transaction.delete(participanteRef)
        }.addOnSuccessListener {
            Toast.makeText(this, "Você saiu da aula $nomeAulaAtual.", Toast.LENGTH_SHORT).show()
        }.addOnFailureListener { e ->
            btnParticipar.isEnabled = true
            btnParticipar.text = "Participando ✓"
            btnParticipar.backgroundTintList = ColorStateList.valueOf(Color.parseColor("#16A34A"))
            Toast.makeText(this, "Erro ao sair da aula: ${e.message}", Toast.LENGTH_SHORT).show()
        }
    }
}