package com.example.moemafit.fluxoprof

import android.app.Dialog
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.PointF
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.media.ExifInterface
import android.net.Uri
import android.os.Bundle
import android.util.Base64
import android.view.LayoutInflater
import android.view.MotionEvent
import android.widget.FrameLayout
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import com.example.moemafit.R
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.google.android.material.button.MaterialButton
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import java.io.ByteArrayOutputStream

class PerfilProfessorActivity : AppCompatActivity() {

    private val db = FirebaseFirestore.getInstance()

    private lateinit var fotoProfessor: ImageView
    private var professorId: String? = null

    private val tirarFotoLauncher =
        registerForActivityResult(ActivityResultContracts.TakePicturePreview()) { bitmap: Bitmap? ->
            if (bitmap != null) {
                abrirEditor(bitmap)
            } else {
                Toast.makeText(this, "Nenhuma foto foi capturada.", Toast.LENGTH_SHORT).show()
            }
        }

    private val galeriaLauncher =
        registerForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
            if (uri != null) {
                val bitmap = carregarBitmapDaGaleria(uri)
                if (bitmap != null) abrirEditor(bitmap)
                else Toast.makeText(this, "Não foi possível abrir a imagem.", Toast.LENGTH_SHORT).show()
            }
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_perfil_professor)

        fotoProfessor = findViewById(R.id.img_perfil_professor)

        // ID do professor que fez login (gravado no MainActivity)
        professorId = getSharedPreferences("sessao", MODE_PRIVATE).getString("professorId", null)

        findViewById<ImageButton>(R.id.btn_voltar_detalhes_coletiva).setOnClickListener { finish() }
        findViewById<FrameLayout>(R.id.btn_alterar_foto).setOnClickListener { mostrarBottomSheetFoto() }

        findViewById<LinearLayout>(R.id.btn_historico_fichas).setOnClickListener {
            startActivity(Intent(this, HistoricoFichasProfessorActivity::class.java))
        }
        findViewById<LinearLayout>(R.id.btn_redefinir_senha).setOnClickListener {
            startActivity(Intent(this, RedefinirSenhaActivity::class.java))
        }

        carregarDadosDoProfessor()
    }

    // Carrega nome e foto salvos do professor logado
    private fun carregarDadosDoProfessor() {
        val id = professorId ?: return

        db.collection("Professor").document(id).get()
            .addOnSuccessListener { doc ->
                if (!doc.exists()) return@addOnSuccessListener

                doc.getString("Nome")?.takeIf { it.isNotBlank() }?.let {
                    findViewById<TextView>(R.id.txt_nome_professor).text = it
                }

                val fotoBase64 = doc.getString("fotoPerfil")
                if (!fotoBase64.isNullOrBlank()) {
                    try {
                        val bytes = Base64.decode(fotoBase64, Base64.DEFAULT)
                        val bitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                        if (bitmap != null) mostrarFotoNoCirculo(bitmap)
                    } catch (e: IllegalArgumentException) {
                        // foto corrompida: mantém o ícone padrão
                    }
                }
            }
            .addOnFailureListener {
                Toast.makeText(this, "Erro ao carregar o perfil.", Toast.LENGTH_SHORT).show()
            }
    }

    // ---------- Leitura da galeria com correção de orientação ----------

    private fun carregarBitmapDaGaleria(uri: Uri): Bitmap? {
        return try {
            val opcoes = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opcoes) }

            var amostra = 1
            while (opcoes.outWidth / amostra > 2000 || opcoes.outHeight / amostra > 2000) amostra *= 2

            val leitura = BitmapFactory.Options().apply { inSampleSize = amostra }
            val bitmap = contentResolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, leitura)
            } ?: return null

            val graus = contentResolver.openInputStream(uri)?.use {
                when (ExifInterface(it).getAttributeInt(
                    ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL
                )) {
                    ExifInterface.ORIENTATION_ROTATE_90 -> 90f
                    ExifInterface.ORIENTATION_ROTATE_180 -> 180f
                    ExifInterface.ORIENTATION_ROTATE_270 -> 270f
                    else -> 0f
                }
            } ?: 0f

            if (graus == 0f) bitmap
            else Bitmap.createBitmap(
                bitmap, 0, 0, bitmap.width, bitmap.height,
                Matrix().apply { postRotate(graus) }, true
            )
        } catch (e: Exception) {
            null
        }
    }

    // ---------- Editor: girar, espelhar e arrastar ----------

    private fun abrirEditor(original: Bitmap) {
        var bitmap = original

        val dialog = Dialog(this, android.R.style.Theme_Black_NoTitleBar_Fullscreen)
        dialog.setContentView(R.layout.dialog_editar_foto)

        val editor = dialog.findViewById<ImageView>(R.id.img_editor_foto)
        val mascara = dialog.findViewById<ImageView>(R.id.img_mascara_circulo)
        val matriz = Matrix()
        val tamanhoCaixa = (300 * resources.displayMetrics.density)

        mascara.setImageBitmap(criarMascaraCircular(tamanhoCaixa.toInt()))

        fun reenquadrar() {
            val escala = maxOf(tamanhoCaixa / bitmap.width, tamanhoCaixa / bitmap.height)
            matriz.reset()
            matriz.postScale(escala, escala)
            matriz.postTranslate(
                (tamanhoCaixa - bitmap.width * escala) / 2f,
                (tamanhoCaixa - bitmap.height * escala) / 2f
            )
            editor.setImageBitmap(bitmap)
            editor.imageMatrix = matriz
        }
        reenquadrar()

        var ultimo = PointF()
        editor.setOnTouchListener { _, evento ->
            when (evento.action) {
                MotionEvent.ACTION_DOWN -> ultimo = PointF(evento.x, evento.y)
                MotionEvent.ACTION_MOVE -> {
                    matriz.postTranslate(evento.x - ultimo.x, evento.y - ultimo.y)
                    limitarMovimento(matriz, bitmap, tamanhoCaixa)
                    editor.imageMatrix = matriz
                    ultimo = PointF(evento.x, evento.y)
                }
            }
            true
        }

        dialog.findViewById<MaterialButton>(R.id.btn_girar_esquerda).setOnClickListener {
            bitmap = Bitmap.createBitmap(
                bitmap, 0, 0, bitmap.width, bitmap.height,
                Matrix().apply { postRotate(-90f) }, true
            )
            reenquadrar()
        }

        dialog.findViewById<MaterialButton>(R.id.btn_girar_direita).setOnClickListener {
            bitmap = Bitmap.createBitmap(
                bitmap, 0, 0, bitmap.width, bitmap.height,
                Matrix().apply { postRotate(90f) }, true
            )
            reenquadrar()
        }

        dialog.findViewById<MaterialButton>(R.id.btn_espelhar).setOnClickListener {
            bitmap = Bitmap.createBitmap(
                bitmap, 0, 0, bitmap.width, bitmap.height,
                Matrix().apply { postScale(-1f, 1f) }, true
            )
            reenquadrar()
        }

        dialog.findViewById<MaterialButton>(R.id.btn_cancelar_edicao).setOnClickListener {
            dialog.dismiss()
        }

        dialog.findViewById<MaterialButton>(R.id.btn_salvar_edicao).setOnClickListener {
            val recortado = recortarAreaVisivel(bitmap, matriz, tamanhoCaixa.toInt())
            dialog.dismiss()
            salvarFoto(recortado)
        }

        dialog.show()
    }

    private fun limitarMovimento(matriz: Matrix, bitmap: Bitmap, caixa: Float) {
        val v = FloatArray(9)
        matriz.getValues(v)
        val escala = v[Matrix.MSCALE_X]
        val largura = bitmap.width * escala
        val altura = bitmap.height * escala

        v[Matrix.MTRANS_X] = v[Matrix.MTRANS_X].coerceIn(caixa - largura, 0f)
        v[Matrix.MTRANS_Y] = v[Matrix.MTRANS_Y].coerceIn(caixa - altura, 0f)
        matriz.setValues(v)
    }

    private fun recortarAreaVisivel(bitmap: Bitmap, matriz: Matrix, caixa: Int): Bitmap {
        val resultado = Bitmap.createBitmap(caixa, caixa, Bitmap.Config.ARGB_8888)
        Canvas(resultado).drawBitmap(bitmap, matriz, Paint(Paint.FILTER_BITMAP_FLAG))
        return resultado
    }

    private fun criarMascaraCircular(tamanho: Int): Bitmap {
        val mascara = Bitmap.createBitmap(tamanho, tamanho, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(mascara)
        canvas.drawColor(Color.parseColor("#B3000000"))

        val furo = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            xfermode = PorterDuffXfermode(PorterDuff.Mode.CLEAR)
        }
        canvas.drawCircle(tamanho / 2f, tamanho / 2f, tamanho / 2f, furo)
        return mascara
    }

    // ---------- Salvar no documento do professor logado ----------

    private fun salvarFoto(recortada: Bitmap) {
        val id = professorId
        if (id == null) {
            // Sessão criada antes desta atualização: sem ID não dá para saber de quem é a foto
            Toast.makeText(
                this,
                "Sessão antiga. Saia e entre novamente uma vez para salvar a foto.",
                Toast.LENGTH_LONG
            ).show()
            return
        }

        val reduzida = Bitmap.createScaledBitmap(recortada, 400, 400, true)

        val saida = ByteArrayOutputStream()
        reduzida.compress(Bitmap.CompressFormat.JPEG, 80, saida)
        val base64 = Base64.encodeToString(saida.toByteArray(), Base64.NO_WRAP)

        db.collection("Professor").document(id)
            .set(mapOf("fotoPerfil" to base64), SetOptions.merge())
            .addOnSuccessListener {
                // Só mostra no círculo depois de confirmar que gravou
                mostrarFotoNoCirculo(reduzida)
                Toast.makeText(this, "Foto de perfil atualizada!", Toast.LENGTH_SHORT).show()
            }
            .addOnFailureListener { e ->
                Toast.makeText(this, "Erro ao salvar a foto: ${e.message}", Toast.LENGTH_LONG).show()
            }
    }

    private fun mostrarFotoNoCirculo(bitmap: Bitmap) {
        fotoProfessor.imageTintList = null
        fotoProfessor.scaleType = ImageView.ScaleType.CENTER_CROP
        fotoProfessor.setImageBitmap(bitmap)
    }

    private fun mostrarBottomSheetFoto() {
        val bottomSheet = BottomSheetDialog(this)
        val view = LayoutInflater.from(this).inflate(R.layout.bottom_sheet_escolher_foto, null)
        bottomSheet.setContentView(view)

        view.findViewById<LinearLayout>(R.id.btn_tirar_foto).setOnClickListener {
            bottomSheet.dismiss()
            tirarFotoLauncher.launch(null)
        }
        view.findViewById<LinearLayout>(R.id.btn_buscar_galeria).setOnClickListener {
            bottomSheet.dismiss()
            galeriaLauncher.launch("image/*")
        }

        bottomSheet.show()
    }
}