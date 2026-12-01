package com.example.moemafit.fluxoaluno

import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.Button
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.example.moemafit.R

class PontosAlunoActivity : AppCompatActivity() {

    private lateinit var txtPontosTotal: TextView
    private lateinit var txtInventario: TextView
    private var alunoId: String? = null
    private var comprando = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_pontos_aluno)

        txtPontosTotal = findViewById(R.id.txtPontosTotal)
        txtInventario = findViewById(R.id.txtInventario)
        alunoId = getSharedPreferences("sessao", MODE_PRIVATE).getString("id", null)

        // Botão voltar tradicional da tela de pontos (caso exista no layout)
        val btnVoltar = findViewById<Button>(R.id.btnVoltar)
        btnVoltar?.setOnClickListener {
            finish() // Fecha a tela de pontos e retorna ao calendário
        }

        // Clique no Logotipo da Unifor (Volta para a Home do Aluno)
        val irParaHome = View.OnClickListener {
            val intent = Intent(this, HomeAlunoActivity::class.java)
            intent.flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            startActivity(intent)
        }
        findViewById<View>(R.id.imgLogoUnifor)?.setOnClickListener(irParaHome)
        findViewById<View>(R.id.txtUnifor)?.setOnClickListener(irParaHome) // texto "Unifor" também

        // Clique no Menu Hambúrguer (Abre o Menu do Aluno)
        findViewById<View>(R.id.imgMenu)?.setOnClickListener {
            val intent = Intent(this, MenuAlunoActivity::class.java)
            startActivity(intent)
        }

        // Loja: tanto o botão do nome quanto o do preço compram o item
        val comprarCongelar = View.OnClickListener { comprar(StreakHelper.Item.CONGELAR) }
        findViewById<View>(R.id.btnCongelarStreak)?.setOnClickListener(comprarCongelar)
        findViewById<View>(R.id.btnPrecoCongelar)?.setOnClickListener(comprarCongelar)

        val comprarPocao = View.OnClickListener { comprar(StreakHelper.Item.POCAO) }
        findViewById<View>(R.id.btnPocao)?.setOnClickListener(comprarPocao)
        findViewById<View>(R.id.btnPrecoPocao)?.setOnClickListener(comprarPocao)

        val comprarBau = View.OnClickListener { comprar(StreakHelper.Item.BAU) }
        findViewById<View>(R.id.btnBau)?.setOnClickListener(comprarBau)
        findViewById<View>(R.id.btnPrecoBau)?.setOnClickListener(comprarBau)
    }

    override fun onResume() {
        super.onResume()
        val id = alunoId ?: return
        StreakHelper.verificar(id, aoConcluir = { atualizarTela(it) })
    }

    private fun atualizarTela(estado: StreakHelper.Estado) {
        txtPontosTotal.text = "Pontos: ${estado.pontos}"
        txtInventario.text =
            "Congelamentos: ${estado.congelamentos}  •  Poções: ${estado.pocoes} (próximo treino x${StreakHelper.multiplicador(estado.pocoes)})"
    }

    private fun comprar(item: StreakHelper.Item) {
        val id = alunoId
        if (id.isNullOrBlank()) {
            Toast.makeText(this, "Não foi possível identificar o aluno. Faça login novamente.", Toast.LENGTH_SHORT).show()
            return
        }
        if (comprando) return
        comprando = true

        StreakHelper.comprar(
            id,
            item,
            aoConcluir = { resultado ->
                comprando = false
                atualizarTela(resultado.estado)
                Toast.makeText(this, resultado.mensagem, Toast.LENGTH_LONG).show()
            },
            aoFalhar = { e ->
                comprando = false
                Toast.makeText(this, "Erro na compra: ${e.message}", Toast.LENGTH_LONG).show()
            }
        )
    }
}