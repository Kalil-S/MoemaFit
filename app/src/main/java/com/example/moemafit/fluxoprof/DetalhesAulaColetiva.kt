package com.example.moemafit.fluxoprof

import android.app.Dialog
import android.content.Intent
import android.content.res.ColorStateList
import android.graphics.Color
import android.os.Bundle
import android.text.InputType
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.EditText
import android.widget.ImageButton
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import com.example.moemafit.R
import com.google.android.material.button.MaterialButton
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

class DetalhesAulaColetiva : AppCompatActivity() {

    private val db = FirebaseFirestore.getInstance()
    private var aulaListener: ListenerRegistration? = null

    private var aulaIdAtual: String = ""
    private var dataAulaRecebida: String = ""
    private var aulaJaFinalizada: Boolean = false
    private var excluindoAula: Boolean = false

    // Dados mantidos em memória para registrar junto com a justificativa ao deletar
    private var nomeAulaAtual: String = ""
    private var professorAtual: String = ""
    private var dataAulaAtual: String = ""
    private var horarioAulaAtual: String = ""
    private var salaAulaAtual: String = ""
    private var participantesAtuais: List<String> = emptyList()

    private lateinit var txtNomeAula: TextView
    private lateinit var txtProfessor: TextView
    private lateinit var txtDataAula: TextView
    private lateinit var txtHorarioAula: TextView
    private lateinit var txtSalaAula: TextView
    private lateinit var txtVagasAula: TextView
    private lateinit var txtDescricao: TextView
    private lateinit var btnCancelarAula: MaterialButton

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_detalhes_coletiva_prof)

        aulaIdAtual = intent.getStringExtra("AULA_ID")?.trim().orEmpty()
        dataAulaRecebida = intent.getStringExtra("DATA_AULA")?.trim().orEmpty()

        txtNomeAula = findViewById(R.id.txtNomeAula)
        txtProfessor = findViewById(R.id.txtProfessor)
        txtDataAula = findViewById(R.id.txtDataAula)
        txtHorarioAula = findViewById(R.id.txtHorarioAula)
        txtSalaAula = findViewById(R.id.txtSalaAula)
        txtVagasAula = findViewById(R.id.txtVagasAula)
        txtDescricao = findViewById(R.id.txtDescricao)
        btnCancelarAula = findViewById(R.id.btnCancelarAula)

        val btnVoltar = findViewById<ImageButton>(R.id.btn_voltar_aula_coletiva_prof)
        btnVoltar.setOnClickListener {
            finish()
        }

        btnCancelarAula.setOnClickListener {
            if (!aulaJaFinalizada) {
                abrirDialogCancelamento()
            }
        }

        val btnParticipantes = findViewById<LinearLayout>(R.id.btnVerParticipantes)
        btnParticipantes.setOnClickListener {
            val intent = Intent(this, ListaParticipantesAulaColetiva::class.java).apply {
                putExtra("AULA_ID", aulaIdAtual)
            }
            startActivity(intent)
        }

        carregarDadosDaAula()
    }

    override fun onDestroy() {
        super.onDestroy()
        aulaListener?.remove()
    }

    private fun carregarDadosDaAula() {
        if (aulaIdAtual.isNotEmpty()) {
            observarDocumentoAula(aulaIdAtual)
        } else if (dataAulaRecebida.isNotEmpty()) {
            db.collection("AulasColetivas")
                .whereEqualTo("ativa", true)
                .whereEqualTo("data", dataAulaRecebida)
                .limit(1)
                .get()
                .addOnSuccessListener { docs ->
                    if (docs.isEmpty) {
                        Toast.makeText(this, "Aula não encontrada para esta data.", Toast.LENGTH_SHORT).show()
                        finish()
                    } else {
                        aulaIdAtual = docs.documents[0].id
                        observarDocumentoAula(aulaIdAtual)
                    }
                }
                .addOnFailureListener { e ->
                    Toast.makeText(this, "Erro ao carregar aula: ${e.message}", Toast.LENGTH_SHORT).show()
                }
        } else {
            Toast.makeText(this, "Não foi possível identificar a aula.", Toast.LENGTH_SHORT).show()
            finish()
        }
    }

    private fun observarDocumentoAula(docId: String) {
        aulaListener = db.collection("AulasColetivas")
            .document(docId)
            .addSnapshotListener { doc, error ->
                if (excluindoAula) return@addSnapshotListener

                if (error != null) {
                    Toast.makeText(this, "Erro ao atualizar dados: ${error.message}", Toast.LENGTH_SHORT).show()
                    return@addSnapshotListener
                }

                if (doc != null && doc.exists()) {
                    preencherTela(doc)
                } else {
                    Toast.makeText(this, "Esta aula não está mais disponível.", Toast.LENGTH_SHORT).show()
                    finish()
                }
            }
    }

    private fun preencherTela(doc: DocumentSnapshot) {
        nomeAulaAtual = doc.getString("nomeAula") ?: "Aula Coletiva"
        professorAtual = doc.getString("professor") ?: "Professor"
        dataAulaAtual = doc.getString("data")?.trim().orEmpty()
        horarioAulaAtual = doc.getString("horario")?.trim().orEmpty()
        salaAulaAtual = doc.getString("sala")?.trim().orEmpty()
        val sobreAula = doc.getString("sobreAula")?.trim().orEmpty()
        val maxVagas = (doc.getLong("quantidadePessoas") ?: 0L).toInt()

        val participantesBruto = doc.get("participantes") as? List<*>
        participantesAtuais = participantesBruto?.mapNotNull { it?.toString() } ?: emptyList()

        txtNomeAula.text = nomeAulaAtual
        txtProfessor.text = "Prof. $professorAtual"
        txtDataAula.text = dataAulaAtual.ifEmpty { "--/--" }
        txtHorarioAula.text = horarioAulaAtual.ifEmpty { "--:--" }

        txtSalaAula.text = when {
            salaAulaAtual.isEmpty() -> "Sala: -"
            salaAulaAtual.startsWith("sala", ignoreCase = true) -> salaAulaAtual
            else -> "Sala: $salaAulaAtual"
        }

        txtVagasAula.text = "${participantesAtuais.size}/$maxVagas"
        txtDescricao.text = sobreAula.ifEmpty { "Nenhuma descrição informada para esta aula." }

        // Verifica se o dia da aula já passou em relação à data atual
        aulaJaFinalizada = aulaJaPassou(dataAulaAtual)

        // O card principal é o avô de txtNomeAula na hierarquia do XML
        val cardPrincipal = txtNomeAula.parent?.parent as? View

        if (aulaJaFinalizada) {
            if (doc.getString("status") != "Finalizada") {
                doc.reference.update("status", "Finalizada")
            }

            // Deixa o card semitransparente e bloqueia o botão de cancelar
            cardPrincipal?.alpha = 0.55f
            btnCancelarAula.isEnabled = false
            btnCancelarAula.text = "Aula Finalizada"
            btnCancelarAula.setTextColor(Color.parseColor("#9E9E9E"))
            btnCancelarAula.strokeColor = ColorStateList.valueOf(Color.parseColor("#BDBDBD"))
        } else {
            cardPrincipal?.alpha = 1.0f
            btnCancelarAula.isEnabled = true
            btnCancelarAula.text = "Cancelar Aula"
            btnCancelarAula.setTextColor(Color.parseColor("#D32F2F"))
            btnCancelarAula.strokeColor = ColorStateList.valueOf(Color.parseColor("#D32F2F"))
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

    private fun abrirDialogCancelamento() {
        val dialog = Dialog(this)
        dialog.setContentView(R.layout.dialog_cancelar_aula_coletiva)

        dialog.window?.setBackgroundDrawableResource(android.R.color.transparent)
        dialog.window?.setLayout(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        )

        val btnConfirmar = dialog.findViewById<Button>(R.id.btnConfirmarCancelamentoAula)
        val btnVoltarCancelamento = dialog.findViewById<Button>(R.id.btnVoltarCancelamento)
        val edtJustificativaDialog = encontrarCampoEditText(dialog.window?.decorView)

        btnConfirmar?.setOnClickListener {
            if (aulaIdAtual.isEmpty()) {
                dialog.dismiss()
                finish()
                return@setOnClickListener
            }

            if (edtJustificativaDialog != null) {
                val justificativa = edtJustificativaDialog.text.toString().trim()
                if (justificativa.isEmpty()) {
                    edtJustificativaDialog.error = "Informe a justificativa do cancelamento"
                    edtJustificativaDialog.requestFocus()
                    return@setOnClickListener
                }

                btnConfirmar.isEnabled = false
                btnConfirmar.text = "Cancelando..."
                deletarAulaComJustificativa(justificativa, dialog, btnConfirmar)
            } else {
                // Caso o layout do dialog ainda não possua um EditText de justificativa
                dialog.dismiss()
                solicitarJustificativaFallback()
            }
        }

        btnVoltarCancelamento?.setOnClickListener {
            dialog.dismiss()
        }

        dialog.show()
    }

    private fun solicitarJustificativaFallback() {
        val inputJustificativa = EditText(this).apply {
            hint = "Digite o motivo do cancelamento"
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_SENTENCES or InputType.TYPE_TEXT_FLAG_MULTI_LINE
            minLines = 2
        }

        AlertDialog.Builder(this)
            .setTitle("Justificativa do cancelamento")
            .setMessage("Informe o motivo para cancelar esta aula:")
            .setView(inputJustificativa)
            .setPositiveButton("Confirmar") { _, _ ->
                val justificativa = inputJustificativa.text.toString().trim()
                if (justificativa.isEmpty()) {
                    Toast.makeText(this, "A justificativa é obrigatória.", Toast.LENGTH_SHORT).show()
                } else {
                    deletarAulaComJustificativa(justificativa, null, null)
                }
            }
            .setNegativeButton("Voltar", null)
            .show()
    }

    private fun deletarAulaComJustificativa(
        justificativa: String,
        dialog: Dialog?,
        btnConfirmar: Button?
    ) {
        excluindoAula = true
        val aulaRef = db.collection("AulasColetivas").document(aulaIdAtual)

        // 1. Registra apenas a justificativa na coleção "AulasCanceladas"
        val dadosJustificativa = hashMapOf(
            "aulaId" to aulaIdAtual,
            "nomeAula" to nomeAulaAtual,
            "professor" to professorAtual,
            "data" to dataAulaAtual,
            "horario" to horarioAulaAtual,
            "sala" to salaAulaAtual,
            "justificativa" to justificativa,
            "participantes" to participantesAtuais,
            "dataCancelamento" to FieldValue.serverTimestamp()
        )

        db.collection("AulasCanceladas")
            .document(aulaIdAtual)
            .set(dadosJustificativa)
            .addOnSuccessListener {
                // 2. Busca a subcoleção "Participantes" e deleta tudo junto com o documento da aula
                aulaRef.collection("Participantes")
                    .get()
                    .addOnSuccessListener { participantesDocs ->
                        val batch = db.batch()
                        for (partDoc in participantesDocs.documents) {
                            batch.delete(partDoc.reference)
                        }
                        batch.delete(aulaRef)

                        batch.commit()
                            .addOnSuccessListener {
                                Toast.makeText(
                                    this,
                                    "Aula cancelada e excluída. Justificativa: $justificativa",
                                    Toast.LENGTH_LONG
                                ).show()
                                dialog?.dismiss()
                                finish()
                            }
                            .addOnFailureListener { e ->
                                excluindoAula = false
                                btnConfirmar?.isEnabled = true
                                btnConfirmar?.text = "Confirmar"
                                Toast.makeText(this, "Erro ao excluir aula: ${e.message}", Toast.LENGTH_SHORT).show()
                            }
                    }
                    .addOnFailureListener {
                        // Caso não haja subcoleção acessível, deleta diretamente o documento da aula
                        aulaRef.delete()
                            .addOnSuccessListener {
                                Toast.makeText(
                                    this,
                                    "Aula cancelada e excluída. Justificativa: $justificativa",
                                    Toast.LENGTH_LONG
                                ).show()
                                dialog?.dismiss()
                                finish()
                            }
                            .addOnFailureListener { e ->
                                excluindoAula = false
                                btnConfirmar?.isEnabled = true
                                btnConfirmar?.text = "Confirmar"
                                Toast.makeText(this, "Erro ao excluir aula: ${e.message}", Toast.LENGTH_SHORT).show()
                            }
                    }
            }
            .addOnFailureListener { e ->
                excluindoAula = false
                btnConfirmar?.isEnabled = true
                btnConfirmar?.text = "Confirmar"
                Toast.makeText(this, "Erro ao salvar justificativa: ${e.message}", Toast.LENGTH_SHORT).show()
            }
    }

    private fun encontrarCampoEditText(view: View?): EditText? {
        if (view is EditText) return view
        if (view is ViewGroup) {
            for (i in 0 until view.childCount) {
                val encontrado = encontrarCampoEditText(view.getChildAt(i))
                if (encontrado != null) return encontrado
            }
        }
        return null
    }
}