    package com.example.moemafit.fluxoprof

    import android.content.Intent
    import android.content.res.ColorStateList
    import android.graphics.BitmapFactory
    import android.graphics.Color
    import android.os.Bundle
    import android.util.Base64
    import android.view.Gravity
    import android.view.LayoutInflater
    import android.view.View
    import android.view.ViewGroup
    import android.widget.FrameLayout
    import android.widget.ImageButton
    import android.widget.ImageView
    import android.widget.LinearLayout
    import android.widget.TextView
    import android.widget.Toast
    import androidx.appcompat.app.AppCompatActivity
    import com.example.moemafit.R
    import com.google.android.material.button.MaterialButton
    import com.google.android.material.card.MaterialCardView
    import com.google.firebase.firestore.DocumentSnapshot
    import com.google.firebase.firestore.FirebaseFirestore
    import java.text.SimpleDateFormat
    import java.util.Locale

    class PerfilAlunoAchadoActivity : AppCompatActivity() {

        private val db = FirebaseFirestore.getInstance()

        private lateinit var imgFotoPerfil: ImageView
        private lateinit var txtNome: TextView
        private lateinit var txtEmail: TextView
        private lateinit var txtObjetivo: TextView
        private lateinit var txtPeso: TextView
        private lateinit var txtValidade: TextView

        private lateinit var containerFichas: LinearLayout
        private lateinit var cardEmptyState: MaterialCardView
        private lateinit var btnNovaFicha: MaterialButton

        private var alunoId: String? = null
        private var alunoEmailExtra: String? = null

        override fun onCreate(savedInstanceState: Bundle?) {
            super.onCreate(savedInstanceState)
            setContentView(R.layout.activity_aluno_achado)

            imgFotoPerfil = findViewById(R.id.img_foto_perfil_achado)
            txtNome = findViewById(R.id.txt_nome_perfil)
            txtEmail = findViewById(R.id.txt_email_perfil)
            txtObjetivo = findViewById(R.id.txt_objetivo_perfil)
            txtPeso = findViewById(R.id.txt_peso_perfil)
            txtValidade = findViewById(R.id.txt_validade_perfil)

            containerFichas = findViewById(R.id.container_fichas)
            cardEmptyState = findViewById(R.id.card_empty_state_fichas)
            btnNovaFicha = findViewById(R.id.btn_nova_ficha)

            findViewById<ImageButton>(R.id.btn_voltar_detalhes_coletiva)?.setOnClickListener {
                finish()
            }

            findViewById<MaterialButton>(R.id.btn_criar_ficha_empty)?.setOnClickListener {
                abrirCriarFicha()
            }
            btnNovaFicha.setOnClickListener {
                abrirCriarFicha()
            }

            alunoId = intent.getStringExtra("ALUNO_ID")?.takeIf { it.isNotBlank() }
                ?: intent.getStringExtra("id")?.takeIf { it.isNotBlank() }
            alunoEmailExtra = intent.getStringExtra("ALUNO_EMAIL")?.takeIf { it.isNotBlank() }
                ?: intent.getStringExtra("EMAIL")?.takeIf { it.isNotBlank() }

            if (alunoId == null && alunoEmailExtra == null) {
                Toast.makeText(this, "Erro ao recuperar dados do aluno.", Toast.LENGTH_SHORT).show()
                finish()
                return
            }
        }

        override fun onResume() {
            super.onResume()
            val idAtual = alunoId
            val emailAtual = alunoEmailExtra

            if (!idAtual.isNullOrBlank()) {
                carregarDadosDoAluno(idAtual)
                carregarFichas(idAtual)
            } else if (!emailAtual.isNullOrBlank()) {
                buscarAlunoPorEmail(emailAtual)
            }
        }

        private fun abrirCriarFicha() {
            val intent = Intent(this, CriarFicha::class.java).apply {
                val email = txtEmail.text.toString().trim()
                if (email.contains("@")) {
                    putExtra("ALUNO_EMAIL", email)
                }
            }
            startActivity(intent)
        }

        private fun buscarAlunoPorEmail(email: String) {
            db.collection("Alunos")
                .whereEqualTo("Email", email)
                .limit(1)
                .get()
                .addOnSuccessListener { docs ->
                    val doc = docs.documents.firstOrNull()
                    if (doc != null) {
                        alunoId = doc.id
                        txtNome.text = doc.getString("Nome")?.takeIf { it.isNotBlank() } ?: "Nome não informado"
                        txtEmail.text = doc.getString("Email")?.takeIf { it.isNotBlank() } ?: email
                        exibirFotoAluno(doc.getString("fotoPerfil"))
                        carregarFichas(doc.id)
                    } else {
                        Toast.makeText(this, "Aluno não encontrado no banco de dados.", Toast.LENGTH_SHORT).show()
                    }
                }
                .addOnFailureListener { e ->
                    Toast.makeText(this, "Erro ao buscar aluno: ${e.message}", Toast.LENGTH_SHORT).show()
                }
        }

        private fun carregarDadosDoAluno(id: String) {
            db.collection("Alunos")
                .document(id)
                .get()
                .addOnSuccessListener { document ->
                    if (document != null && document.exists()) {
                        txtNome.text = document.getString("Nome")?.takeIf { it.isNotBlank() } ?: "Nome não informado"
                        txtEmail.text = document.getString("Email")?.takeIf { it.isNotBlank() } ?: "Email não informado"
                        exibirFotoAluno(document.getString("fotoPerfil"))
                    } else {
                        Toast.makeText(this, "Cadastro do aluno não encontrado.", Toast.LENGTH_SHORT).show()
                    }
                }
                .addOnFailureListener { e ->
                    Toast.makeText(this, "Erro ao conectar com o banco: ${e.message}", Toast.LENGTH_SHORT).show()
                }
        }

        private fun exibirFotoAluno(fotoBase64: String?) {
            if (!fotoBase64.isNullOrBlank()) {
                try {
                    val base64Limpo = fotoBase64.substringAfter("base64,", fotoBase64)
                    val bytes = Base64.decode(base64Limpo, Base64.DEFAULT)
                    val bitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                    if (bitmap != null) {
                        imgFotoPerfil.layoutParams = FrameLayout.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.MATCH_PARENT
                        )
                        imgFotoPerfil.imageTintList = null
                        imgFotoPerfil.scaleType = ImageView.ScaleType.CENTER_CROP
                        imgFotoPerfil.setImageBitmap(bitmap)
                        return
                    }
                } catch (_: Exception) {
                    // Caso a foto esteja inválida ou corrompida, mantém o ícone padrão
                }
            }

            val tamanhoIcone = (32 * resources.displayMetrics.density).toInt()
            imgFotoPerfil.layoutParams = FrameLayout.LayoutParams(tamanhoIcone, tamanhoIcone).apply {
                gravity = Gravity.CENTER
            }
            imgFotoPerfil.scaleType = ImageView.ScaleType.FIT_CENTER
            imgFotoPerfil.imageTintList = ColorStateList.valueOf(Color.parseColor("#0A42E4"))
            imgFotoPerfil.setImageResource(R.drawable.ic_person)
        }

        private fun carregarFichas(id: String) {
            db.collection("Alunos")
                .document(id)
                .collection("Fichas")
                .get()
                .addOnSuccessListener { resultado ->
                    containerFichas.removeAllViews()

                    if (resultado.isEmpty) {
                        preencherResumo(null)
                        containerFichas.visibility = View.GONE
                        btnNovaFicha.visibility = View.GONE
                        cardEmptyState.visibility = View.VISIBLE
                        return@addOnSuccessListener
                    }

                    val fichasOrdenadas = resultado.documents.sortedByDescending {
                        it.getTimestamp("dataCriacao")?.seconds ?: 0L
                    }

                    containerFichas.visibility = View.VISIBLE
                    btnNovaFicha.visibility = View.VISIBLE
                    cardEmptyState.visibility = View.GONE

                    val fichaAtiva = fichasOrdenadas
                        .filter { it.getBoolean("ativa") == true }
                        .maxByOrNull {
                            (it.getTimestamp("dataAlteracao") ?: it.getTimestamp("dataCriacao"))?.seconds ?: 0L
                        }

                    preencherResumo(fichaAtiva)

                    val inflater = LayoutInflater.from(this)
                    val formato = SimpleDateFormat("dd/MM/yyyy", Locale("pt", "BR"))

                    fichasOrdenadas.forEach { ficha ->
                        val ativa = ficha.id == fichaAtiva?.id
                        val item = inflater.inflate(R.layout.item_ficha_professor, containerFichas, false)

                        item.findViewById<TextView>(R.id.txtNomeFichaItem).text =
                            ficha.getString("nomeFicha")?.takeIf { it.isNotBlank() } ?: "Ficha sem nome"

                        val criada = ficha.getTimestamp("dataCriacao")?.toDate()?.let { formato.format(it) } ?: "--"
                        val validade = ficha.getString("validade")?.takeIf { it.isNotBlank() } ?: "--"
                        val alterada = ficha.getTimestamp("dataAlteracao")?.toDate()?.let { formato.format(it) }
                        val diasSemana = ficha.getLong("diasSemana")?.toInt() ?: 0

                        val textoDias = if (diasSemana > 0) {
                            "  •  $diasSemana ${if (diasSemana == 1) "dia" else "dias"}/sem"
                        } else {
                            ""
                        }

                        item.findViewById<TextView>(R.id.txtDatasFichaItem).text =
                            "Criada em $criada  •  Validade: $validade$textoDias" +
                                    (alterada?.let { "\nAlterada em $it" } ?: "")

                        item.findViewById<TextView>(R.id.txtStatusFichaItem).apply {
                            text = if (ativa) "Ativa" else "Inativa"
                            backgroundTintList = ColorStateList.valueOf(
                                Color.parseColor(if (ativa) "#1E8E3E" else "#9E9E9E")
                            )
                        }

                        item.setOnClickListener {
                            val intent = Intent(this, FichaAlunoAchadoActivity::class.java).apply {
                                putExtra("ALUNO_ID", id)
                                putExtra("FICHA_ID", ficha.id)
                            }
                            startActivity(intent)
                        }

                        containerFichas.addView(item)
                    }
                }
                .addOnFailureListener { e ->
                    Toast.makeText(this, "Erro ao buscar fichas: ${e.message}", Toast.LENGTH_SHORT).show()
                }
        }

        private fun preencherResumo(fichaAtiva: DocumentSnapshot?) {
            if (fichaAtiva == null) {
                txtObjetivo.text = "--"
                txtPeso.text = "--"
                txtValidade.text = "--"
                return
            }

            val objetivoBase = fichaAtiva.getString("objetivo")?.takeIf { it.isNotBlank() }
            val diasSemana = fichaAtiva.getLong("diasSemana")?.toInt() ?: 0

            txtObjetivo.text = when {
                objetivoBase != null && diasSemana > 0 ->
                    "$objetivoBase  •  $diasSemana ${if (diasSemana == 1) "dia" else "dias"}/sem"
                objetivoBase != null -> objetivoBase
                diasSemana > 0 -> "$diasSemana ${if (diasSemana == 1) "dia" else "dias"}/sem"
                else -> "--"
            }

            txtValidade.text = fichaAtiva.getString("validade")?.takeIf { it.isNotBlank() } ?: "--"

            val peso = (fichaAtiva.get("pesoAluno") as? Number)?.toDouble() ?: 0.0
            txtPeso.text = if (peso > 0) {
                val texto = if (peso % 1.0 == 0.0) peso.toInt().toString() else peso.toString().replace('.', ',')
                "$texto kg"
            } else {
                "--"
            }
        }
    }