package com.example.moemafit

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import android.util.Base64
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.Query
import java.io.ByteArrayOutputStream
import java.util.Date
import kotlin.math.max

/** Um feedback enviado por um aluno (sem a imagem, que fica em subcoleção). */
data class Feedback(
    val id: String,
    val alunoId: String,
    val alunoNome: String,
    val titulo: String,
    val descricao: String,
    val temAnexo: Boolean,
    val lido: Boolean,
    val criadoEm: Date?
)

/**
 * Todo o acesso ao Firestore relacionado a feedbacks fica aqui.
 *
 * Estrutura:
 *   feedbacks/{id}                    -> dados do feedback (leve)
 *   feedbacks/{id}/anexos/principal   -> { base64: "<foto em JPEG/Base64>" }
 *
 * A foto fica numa subcoleção para que a lista/home do professor NÃO baixe
 * as imagens: elas só são lidas quando o professor abre os detalhes.
 */
object FeedbackRepository {

    private const val COLECAO = "feedbacks"
    private const val SUBCOLECAO_ANEXOS = "anexos"
    private const val DOC_ANEXO = "principal"

    private val db get() = FirebaseFirestore.getInstance()

    /** Salva o feedback (e a foto, se houver) de forma atômica. */
    fun enviar(
        alunoId: String,
        alunoNome: String,
        titulo: String,
        descricao: String,
        imagemBase64: String?,
        onSucesso: () -> Unit,
        onErro: (Exception) -> Unit
    ) {
        val ref = db.collection(COLECAO).document()
        val batch = db.batch()

        batch.set(
            ref, hashMapOf(
                "alunoId" to alunoId,
                "alunoNome" to alunoNome,
                "titulo" to titulo,
                "descricao" to descricao,
                "temAnexo" to (imagemBase64 != null),
                "lido" to false,
                "criadoEm" to FieldValue.serverTimestamp()
            )
        )
        if (imagemBase64 != null) {
            batch.set(
                ref.collection(SUBCOLECAO_ANEXOS).document(DOC_ANEXO),
                hashMapOf("base64" to imagemBase64)
            )
        }
        batch.commit()
            .addOnSuccessListener { onSucesso() }
            .addOnFailureListener { onErro(it) }
    }

    /** Escuta os feedbacks em tempo real (mais novos primeiro). */
    fun observar(
        limite: Long? = null,
        onResultado: (List<Feedback>) -> Unit,
        onErro: (Exception) -> Unit = {}
    ): ListenerRegistration {
        var consulta: Query = db.collection(COLECAO)
            .orderBy("criadoEm", Query.Direction.DESCENDING)
        if (limite != null) consulta = consulta.limit(limite)

        return consulta.addSnapshotListener { snap, erro ->
            if (erro != null) {
                onErro(erro)
                return@addSnapshotListener
            }
            onResultado(snap?.documents.orEmpty().map { it.paraFeedback() })
        }
    }

    fun buscar(id: String, onResultado: (Feedback?) -> Unit, onErro: (Exception) -> Unit = {}) {
        db.collection(COLECAO).document(id).get()
            .addOnSuccessListener { onResultado(if (it.exists()) it.paraFeedback() else null) }
            .addOnFailureListener { onErro(it) }
    }

    fun buscarImagem(id: String, onResultado: (Bitmap?) -> Unit) {
        db.collection(COLECAO).document(id)
            .collection(SUBCOLECAO_ANEXOS).document(DOC_ANEXO).get()
            .addOnSuccessListener { doc ->
                val b64 = doc.getString("base64")
                onResultado(b64?.let { base64ParaBitmap(it) })
            }
            .addOnFailureListener { onResultado(null) }
    }

    fun marcarComoLido(id: String) {
        db.collection(COLECAO).document(id).update("lido", true)
    }

    private fun DocumentSnapshot.paraFeedback() = Feedback(
        id = id,
        alunoId = getString("alunoId").orEmpty(),
        alunoNome = getString("alunoNome").orEmpty(),
        titulo = getString("titulo").orEmpty(),
        descricao = getString("descricao").orEmpty(),
        temAnexo = getBoolean("temAnexo") ?: false,
        lido = getBoolean("lido") ?: false,
        // ESTIMATE: evita data nula logo após o envio, antes do servidor confirmar o timestamp
        criadoEm = getDate("criadoEm", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
    )

    // ------------------------------------------------------------------
    // Imagem <-> Base64
    // ------------------------------------------------------------------

    /** Limite seguro: o documento do Firestore aceita no máx. ~1 MiB. */
    private const val MAX_CHARS_BASE64 = 900_000

    /**
     * Lê a foto escolhida, corrige a rotação, reduz para no máx. 1024 px
     * e comprime em JPEG até caber no limite do Firestore.
     */
    fun uriParaBase64(context: Context, uri: Uri): String? {
        // 1) lê só as dimensões para decidir o inSampleSize (economiza memória)
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

        var amostra = 1
        while (max(bounds.outWidth, bounds.outHeight) / amostra > 2048) amostra *= 2

        val opcoes = BitmapFactory.Options().apply { inSampleSize = amostra }
        var bmp = context.contentResolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, opcoes)
        } ?: return null

        // 2) corrige a rotação (fotos tiradas em pé costumam vir deitadas)
        val graus = context.contentResolver.openInputStream(uri)?.use {
            when (ExifInterface(it).getAttributeInt(
                ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL
            )) {
                ExifInterface.ORIENTATION_ROTATE_90 -> 90f
                ExifInterface.ORIENTATION_ROTATE_180 -> 180f
                ExifInterface.ORIENTATION_ROTATE_270 -> 270f
                else -> 0f
            }
        } ?: 0f
        if (graus != 0f) {
            val m = Matrix().apply { postRotate(graus) }
            bmp = Bitmap.createBitmap(bmp, 0, 0, bmp.width, bmp.height, m, true)
        }

        // 3) reduz e comprime até caber
        var ladoMax = 1024
        var qualidade = 70
        while (true) {
            val escala = ladoMax.toFloat() / max(bmp.width, bmp.height)
            val reduzida = if (escala < 1f)
                Bitmap.createScaledBitmap(bmp, (bmp.width * escala).toInt(), (bmp.height * escala).toInt(), true)
            else bmp

            val saida = ByteArrayOutputStream()
            reduzida.compress(Bitmap.CompressFormat.JPEG, qualidade, saida)
            val b64 = Base64.encodeToString(saida.toByteArray(), Base64.NO_WRAP)
            if (b64.length <= MAX_CHARS_BASE64) return b64

            if (qualidade > 40) qualidade -= 15 else ladoMax = (ladoMax * 0.75f).toInt()
            if (ladoMax < 320) return null
        }
    }

    fun base64ParaBitmap(base64: String): Bitmap? = try {
        val bytes = Base64.decode(base64, Base64.DEFAULT)
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
    } catch (e: IllegalArgumentException) {
        null
    }
}
