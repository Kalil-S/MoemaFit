package com.example.moemafit.fluxoaluno

import android.graphics.Color
import android.os.Bundle
import android.widget.EditText
import android.widget.ImageButton
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.example.moemafit.R
import com.google.android.material.card.MaterialCardView
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import java.text.Normalizer
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class ChatBotActivity : AppCompatActivity() {

    private val db = FirebaseFirestore.getInstance()
    private val formatoHora = SimpleDateFormat("HH:mm", Locale("pt", "BR"))

    private val mensagens = mutableListOf<MensagemChat>()
    private lateinit var adapter: ChatAdapter
    private lateinit var recyclerChat: RecyclerView
    private lateinit var editMensagem: EditText

    private var nomeAluno: String = "Aluno"
    private var diasPorSemana: Long = 0L
    private var fichaAtiva: DocumentSnapshot? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_chatbot)

        recyclerChat = findViewById(R.id.recycler_chat)
        editMensagem = findViewById(R.id.edit_mensagem_chat)

        adapter = ChatAdapter(mensagens)
        recyclerChat.layoutManager = LinearLayoutManager(this).apply {
            stackFromEnd = true
        }
        recyclerChat.adapter = adapter

        findViewById<ImageButton>(R.id.btn_voltar_chatbot).setOnClickListener {
            finish()
        }

        findViewById<MaterialCardView>(R.id.btn_enviar_chat).setOnClickListener {
            val texto = editMensagem.text.toString().trim()
            if (texto.isNotEmpty()) {
                editMensagem.setText("")
                processarPerguntaUsuario(texto)
            }
        }

        montarSugestoesRapidas()
        carregarContextoDoAluno()
    }

    private fun montarSugestoesRapidas() {
        val container = findViewById<LinearLayout>(R.id.container_sugestoes)
        val sugestoes = listOf(
            "Resumo da minha ficha",
            "Treino A",
            "Treino B",
            "Treino C",
            "Minha meta semanal",
            "Tempo de descanso",
            "Substituir aparelho",
            "Como ganhar pontos"
        )

        sugestoes.forEach { textoChip ->
            val card = MaterialCardView(this).apply {
                setCardBackgroundColor(Color.WHITE)
                radius = dp(16).toFloat()
                cardElevation = 0f
                strokeColor = Color.parseColor("#0A42E4")
                strokeWidth = dp(1)
                isClickable = true
                isFocusable = true
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply { marginEnd = dp(8) }
                setOnClickListener {
                    processarPerguntaUsuario(textoChip)
                }
            }

            val label = TextView(this).apply {
                text = textoChip
                textSize = 12f
                setTextColor(Color.parseColor("#0A42E4"))
                setPadding(dp(12), dp(8), dp(12), dp(8))
            }

            card.addView(label)
            container.addView(card)
        }
    }

    private fun carregarContextoDoAluno() {
        val prefs = getSharedPreferences("sessao", MODE_PRIVATE)
        val alunoId = intent.getStringExtra("ALUNO_ID")?.takeIf { it.isNotBlank() }
            ?: intent.getStringExtra("alunoId")?.takeIf { it.isNotBlank() }
            ?: prefs.getString("alunoId", null)

        if (alunoId.isNullOrBlank()) {
            adicionarMensagemBot(
                "Olá! Sou o Assistente Moema Fit. Pergunte sobre divisão de treinos, descanso, cargas ou aulas coletivas."
            )
            return
        }

        db.collection("Alunos").document(alunoId).get()
            .addOnSuccessListener { alunoDoc ->
                nomeAluno = alunoDoc.getString("Nome")?.split(" ")?.firstOrNull() ?: "Aluno"
                diasPorSemana = alunoDoc.getLong("diasPorSemana") ?: 0L

                db.collection("Alunos").document(alunoId).collection("Fichas")
                    .whereEqualTo("ativa", true)
                    .get()
                    .addOnSuccessListener { fichas ->
                        fichaAtiva = fichas.documents.maxByOrNull {
                            (it.getTimestamp("dataAlteracao") ?: it.getTimestamp("dataCriacao"))?.seconds ?: 0L
                        }
                        if (diasPorSemana == 0L) {
                            diasPorSemana = fichaAtiva?.getLong("diasPorSemana")
                                ?: fichaAtiva?.getLong("diasSemana")
                                        ?: 0L
                        }

                        val saudacao = if (fichaAtiva != null) {
                            val nomeFicha = fichaAtiva?.getString("nomeFicha") ?: "sua ficha ativa"
                            "Olá, $nomeAluno! Já carreguei $nomeFicha. Como posso ajudar no seu treino hoje?"
                        } else {
                            "Olá, $nomeAluno! Você ainda não possui uma ficha ativa cadastrada pelo professor, mas posso tirar dúvidas sobre treinos, descanso e aulas coletivas."
                        }
                        adicionarMensagemBot(saudacao)
                    }
                    .addOnFailureListener {
                        adicionarMensagemBot("Olá, $nomeAluno! Como posso ajudar no seu treino hoje?")
                    }
            }
            .addOnFailureListener {
                adicionarMensagemBot("Olá! Sou o Assistente Moema Fit. Como posso ajudar hoje?")
            }
    }

    private fun processarPerguntaUsuario(pergunta: String) {
        adicionarMensagemUsuario(pergunta)
        val resposta = gerarResposta(pergunta)
        adicionarMensagemBot(resposta)
    }

    private fun gerarResposta(perguntaOriginal: String): String {
        val p = normalizar(perguntaOriginal)

        return when {
            p.matches(Regex("^(oi|ola|bom dia|boa tarde|boa noite|eai|hey).*")) ->
                "Oi, $nomeAluno! Pode me perguntar sobre seu Treino A, B ou C, meta semanal, tempo de descanso, cargas ou aulas coletivas."

            p.contains("treino a") -> formatarTreino("Treino A", fichaAtiva?.get("treinoA"))
            p.contains("treino b") -> formatarTreino("Treino B", fichaAtiva?.get("treinoB"))
            p.contains("treino c") -> formatarTreino("Treino C", fichaAtiva?.get("treinoC"))

            p.contains("resumo") || p.contains("minha ficha") || p.contains("meu treino") || p.contains("objetivo") ->
                gerarResumoFicha()

            p.contains("meta") || p.contains("frequencia") || p.contains("dias") || p.contains("semana") || p.contains("streak") || p.contains("ofensiva") ->
                gerarInfoMetaSemanal()

            p.contains("descanso") || p.contains("intervalo") || p.contains("tempo") ->
                "Respeite o intervalo indicado na sua ficha (geralmente entre 30s e 1 min). Para exercícios mais pesados, descanse até 90s para manter a execução correta."

            p.contains("carga") || p.contains("peso") || p.contains("aumentar") ->
                "Aumente a carga apenas quando conseguir completar todas as séries e repetições com boa postura e sem falha técnica. Se estiver em dúvida, peça orientação ao professor de salão."

            p.contains("substituir") || p.contains("trocar") || p.contains("ocupado") || p.contains("aparelho") ->
                "Se o aparelho estiver ocupado, você pode usar equivalentes:\n" +
                        "• Cadeira extensora -> Agachamento livre ou Afundo\n" +
                        "• Cadeira flexora -> Stiff com halteres ou Mesa flexora\n" +
                        "• Puxador -> Remada baixa ou Remada unilateral\n" +
                        "• Supino máquina -> Supino reto com halteres"

            p.contains("aula") || p.contains("coletiva") || p.contains("horario") ->
                "Você pode consultar os horários, vagas e confirmar presença nas aulas coletivas acessando a aba de Aulas Coletivas ou o Calendário na tela inicial."

            p.contains("ponto") || p.contains("recompensa") ->
                "Você acumula pontos concluindo seus treinos pelo botão 'Iniciar Treino' na sua ficha e mantendo sua meta semanal de streak em dia!"

            else ->
                "Posso te ajudar com:\n" +
                        "• Detalhes do Treino A, B ou C\n" +
                        "• Resumo da sua ficha ativa\n" +
                        "• Sua meta semanal de dias de treino\n" +
                        "• Tempo de descanso, cargas e substituição de aparelhos\n" +
                        "• Aulas coletivas e sistema de pontos"
        }
    }

    private fun gerarResumoFicha(): String {
        val ficha = fichaAtiva ?: return "Você ainda não tem uma ficha ativa no momento. Fale com seu professor para montar seu plano."

        val nome = ficha.getString("nomeFicha")?.ifBlank { null } ?: "Ficha Ativa"
        val objetivo = ficha.getString("objetivo")?.ifBlank { null } ?: "Não informado"
        val validade = ficha.getString("validade")?.ifBlank { null } ?: "Sem data definida"
        val obs = ficha.getString("observacoes")?.trim().orEmpty()

        val sb = StringBuilder()
        sb.append("📋 $nome\n")
        sb.append("• Objetivo: $objetivo\n")
        if (diasPorSemana > 0L) {
            sb.append("• Meta: $diasPorSemana ${if (diasPorSemana == 1L) "dia" else "dias"} por semana\n")
        }
        sb.append("• Validade: $validade")
        if (obs.isNotEmpty()) {
            sb.append("\n• Obs. do professor: $obs")
        }
        sb.append("\n\nToque em 'Treino A', 'Treino B' ou 'Treino C' abaixo para ver os exercícios.")
        return sb.toString()
    }

    private fun formatarTreino(titulo: String, raw: Any?): String {
        if (fichaAtiva == null) {
            return "Você ainda não possui uma ficha ativa cadastrada."
        }
        val lista = (raw as? List<*>)?.mapNotNull { it as? Map<*, *> } ?: emptyList()
        if (lista.isEmpty()) {
            return "O $titulo não possui exercícios cadastrados na sua ficha atual."
        }

        val sb = StringBuilder("💪 $titulo:\n\n")
        lista.forEachIndexed { idx, ex ->
            val nome = ex["nome"]?.toString() ?: "Exercício"
            val series = (ex["series"] as? Number)?.toInt() ?: 0
            val reps = (ex["repeticoes"] as? Number)?.toInt() ?: 0
            val carga = (ex["carga"] as? Number)?.toDouble() ?: 0.0
            val descanso = ex["descanso"]?.toString()?.takeIf { it.isNotBlank() } ?: "-"

            val cargaTxt = if (carga > 0.0) {
                val c = if (carga % 1.0 == 0.0) carga.toInt().toString() else carga.toString().replace('.', ',')
                " | Carga: ${c}kg"
            } else ""

            sb.append("${idx + 1}. $nome\n")
            sb.append("   ${series}x$reps$cargaTxt | Desc.: $descanso\n")
        }
        return sb.toString().trim()
    }

    private fun gerarInfoMetaSemanal(): String {
        return if (diasPorSemana > 0L) {
            val textoDias = if (diasPorSemana == 1L) "1 dia por semana" else "$diasPorSemana dias por semana"
            "🔥 Sua meta atual definida pelo professor é treinar $textoDias.\nConcluindo essa quantidade dentro da semana, você mantém seu streak ativo e ganha mais pontos!"
        } else {
            "Sua ficha atual não tem uma meta semanal específica definida. Conclua seus treinos regularmente pelo app para manter seu streak ativo."
        }
    }

    private fun adicionarMensagemUsuario(texto: String) {
        mensagens.add(MensagemChat(texto, isUsuario = true, horario = formatoHora.format(Date())))
        adapter.notifyItemInserted(mensagens.lastIndex)
        recyclerChat.scrollToPosition(mensagens.lastIndex)
    }

    private fun adicionarMensagemBot(texto: String) {
        mensagens.add(MensagemChat(texto, isUsuario = false, horario = formatoHora.format(Date())))
        adapter.notifyItemInserted(mensagens.lastIndex)
        recyclerChat.scrollToPosition(mensagens.lastIndex)
    }

    private fun normalizar(texto: String): String {
        val semAcento = Normalizer.normalize(texto.lowercase(Locale("pt", "BR")), Normalizer.Form.NFD)
        return semAcento.replace(Regex("\\p{InCombiningDiacriticalMarks}+"), "").trim()
    }

    private fun dp(valor: Int): Int = (valor * resources.displayMetrics.density).toInt()
}