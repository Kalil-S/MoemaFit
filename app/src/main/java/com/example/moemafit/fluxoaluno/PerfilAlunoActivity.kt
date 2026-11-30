package com.example.moemafit.fluxoaluno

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
import com.google.android.material.card.MaterialCardView
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.SetOptions
import java.io.ByteArrayOutputStream
import java.text.SimpleDateFormat
import java.util.Locale

class PerfilAlunoActivity : AppCompatActivity() {

    private val db = FirebaseFirestore.getInstance()

    private lateinit var fotoAluno: ImageView
    private var alunoId: String? = null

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
        setContentView(R.layout.activity_perfil_aluno)

        fotoAluno = findViewById(R.id.img_perfil_aluno)

        // ID do aluno que fez login (gravado no MainActivity)
        alunoId = getSharedPreferences("sessao", MODE_PRIVATE).getString("id", null)

        findViewById<ImageButton>(R.id.btn_voltar_perfil)?.setOnClickListener { finish() }

        findViewById<FrameLayout>(R.id.btn_alterar_foto_aluno).setOnClickListener {
            mostrarBottomSheetFoto()
        }

        findViewById<MaterialCardView>(R.id.cardFichaPerfil)?.setOnClickListener {
            startActivity(Intent(this, MinhaFichaAlunoActivity::class.java))
        }

        carregarDadosDoAluno()
    }

    // Recarrega ao voltar da tela da ficha
    override fun onResume() {
        super.onResume()
        alunoId?.let { carregarFichaAtiva(it) }
    }

    private fun carregarDadosDoAluno() {
        val id = alunoId ?: return

        db.collection("Alunos").document(id).get()
            .addOnSuccessListener { doc ->
                if (!doc.exists()) return@addOnSuccessListener

                doc.getString("Nome")?.takeIf { it.isNotBlank() }?.let {
                    findViewById<TextView>(R.id.txt_nome_aluno_perfil).text = it
                }
                doc.getString("Email")?.takeIf { it.isNotBlank() }?.let {
                    findViewById<TextView>(R.id.txt_email_aluno_perfil).text = it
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

    // Objetivo, peso, validade, dias por semana e card da ficha vêm da ficha mais recente
    private fun carregarFichaAtiva(id: String) {
        db.collection("Alunos")
            .document(id)
            .collection("Fichas")
            .orderBy("dataCriacao", Query.Direction.DESCENDING)
            .limit(1)
            .get()
            .addOnSuccessListener { fichas ->
                preencherResumo(fichas.documents.firstOrNull())
            }
    }

    private fun preencherResumo(ficha: DocumentSnapshot?) {
        val txtObjetivo = findViewById<TextView>(R.id.txt_objetivo_aluno_perfil)
        val txtPeso = findViewById<TextView>(R.id.txt_peso_aluno_perfil)
        val txtValidade = findViewById<TextView>(R.id.txt_validade_aluno_perfil)
        val txtDiasSemana = findViewById<TextView>(R.id.txt_dias_semana_aluno_perfil)
        val txtNomeFicha = findViewById<TextView>(R.id.txt_nome_ficha_perfil)
        val txtDataFicha = findViewById<TextView>(R.id.txt_data_ficha_perfil)
        val cardFicha = findViewById<MaterialCardView>(R.id.cardFichaPerfil)

        if (ficha == null) {
            txtObjetivo.text = "--"
            txtPeso.text = "--"
            txtValidade.text = "--"
            txtDiasSemana.text = "--"
            cardFicha.visibility = android.view.View.GONE
            return
        }

        cardFicha.visibility = android.view.View.VISIBLE

        txtObjetivo.text = ficha.getString("objetivo")?.takeIf { it.isNotBlank() } ?: "--"
        txtValidade.text = ficha.getString("validade")?.takeIf { it.isNotBlank() } ?: "--"

        val dias = ficha.getLong("diasPorSemana") ?: 0L
        txtDiasSemana.text = when {
            dias <= 0L -> "--"
            dias == 1L -> "1 dia por semana"
            else -> "$dias dias por semana"
        }

        val peso = ficha.getDouble("pesoAluno") ?: 0.0
        txtPeso.text = if (peso > 0) {
            val texto = if (peso % 1.0 == 0.0) peso.toInt().toString() else peso.toString().replace('.', ',')
            "$texto kg"
        } else "--"

        txtNomeFicha.text = ficha.getString("nomeFicha")?.takeIf { it.isNotBlank() } ?: "Minha ficha"

        val criada = ficha.getTimestamp("dataCriacao")?.toDate()
            ?.let { SimpleDateFormat("dd/MM/yyyy", Locale.getDefault()).format(it) } ?: "--"
        txtDataFicha.text = "Data: $criada"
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

    // ---------- Salvar no documento do aluno logado ----------

    private fun salvarFoto(recortada: Bitmap) {
        val id = alunoId
        if (id == null) {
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

        db.collection("Alunos").document(id)
            .set(mapOf("fotoPerfil" to base64), SetOptions.merge())
            .addOnSuccessListener {
                mostrarFotoNoCirculo(reduzida)
                Toast.makeText(this, "Foto de perfil atualizada!", Toast.LENGTH_SHORT).show()
            }
            .addOnFailureListener { e ->
                Toast.makeText(this, "Erro ao salvar a foto: ${e.message}", Toast.LENGTH_LONG).show()
            }
    }

    private fun mostrarFotoNoCirculo(bitmap: Bitmap) {
        fotoAluno.imageTintList = null
        fotoAluno.scaleType = ImageView.ScaleType.CENTER_CROP
        fotoAluno.setImageBitmap(bitmap)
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