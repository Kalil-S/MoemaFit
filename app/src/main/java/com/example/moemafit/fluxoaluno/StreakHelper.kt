package com.example.moemafit.fluxoaluno

import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Transaction
import java.util.TimeZone
import kotlin.random.Random

/**
 * Regras de streak, pontos e itens da loja.
 * Tudo fica no documento Alunos/{id}: streak, pontos, congelamentos, pocoes, ultimoTreinoDia.
 */
object StreakHelper {

    const val PRECO_CONGELAR = 20L
    const val PRECO_POCAO = 10L
    const val PRECO_BAU = 14L
    const val PONTOS_POR_STREAK = 2L

    enum class Item { CONGELAR, POCAO, BAU }

    data class Estado(
        val streak: Long,
        val pontos: Long,
        val congelamentos: Long,
        val pocoes: Long
    )

    data class ResultadoTreino(
        val estado: Estado,
        val pontosGanhos: Long,
        val jaContadoHoje: Boolean
    )

    data class ResultadoCompra(
        val estado: Estado,
        val comprou: Boolean,
        val mensagem: String
    )

    private class Dados(
        var streak: Long,
        var ultimoDia: Long,
        var congelamentos: Long,
        var pontos: Long,
        var pocoes: Long
    )

    private fun referencia(alunoId: String): DocumentReference =
        FirebaseFirestore.getInstance().collection("Alunos").document(alunoId)

    // Número do dia no fuso do aparelho (muda à meia-noite local)
    private fun diaAtual(): Long {
        val agora = System.currentTimeMillis()
        return (agora + TimeZone.getDefault().getOffset(agora)) / 86_400_000L
    }

    // Quantas vezes os pontos do próximo treino serão multiplicados (1, 2, 4, 8...)
    fun multiplicador(pocoes: Long): Long = 1L shl pocoes.coerceIn(0L, 30L).toInt()

    private fun ler(snap: DocumentSnapshot) = Dados(
        streak = snap.getLong("streak") ?: 0L,
        ultimoDia = snap.getLong("ultimoTreinoDia") ?: 0L,
        congelamentos = snap.getLong("congelamentos") ?: 0L,
        pontos = snap.getLong("pontos") ?: 0L,
        pocoes = snap.getLong("pocoes") ?: 0L
    )

    private fun estado(d: Dados) = Estado(d.streak, d.pontos, d.congelamentos, d.pocoes)

    // Dias inteiros sem treinar: cada congelamento cobre um; se não der, o streak zera
    private fun aplicarPerda(d: Dados, hoje: Long) {
        if (d.streak <= 0L || d.ultimoDia <= 0L) return
        val perdidos = hoje - d.ultimoDia - 1
        if (perdidos <= 0L) return

        if (d.congelamentos >= perdidos) {
            d.congelamentos -= perdidos
            d.ultimoDia = hoje - 1
        } else {
            d.streak = 0L
        }
    }

    private fun gravar(t: Transaction, ref: DocumentReference, d: Dados) {
        t.update(
            ref, mapOf(
                "streak" to d.streak,
                "ultimoTreinoDia" to d.ultimoDia,
                "congelamentos" to d.congelamentos,
                "pontos" to d.pontos,
                "pocoes" to d.pocoes
            )
        )
    }

    /** Confere se o streak foi perdido e devolve o estado atual do aluno. */
    fun verificar(
        alunoId: String,
        aoConcluir: (Estado) -> Unit,
        aoFalhar: (Exception) -> Unit = {}
    ) {
        val ref = referencia(alunoId)
        FirebaseFirestore.getInstance().runTransaction { t ->
            val d = ler(t.get(ref))
            val streakAntes = d.streak
            val diaAntes = d.ultimoDia
            val congAntes = d.congelamentos

            aplicarPerda(d, diaAtual())

            if (d.streak != streakAntes || d.ultimoDia != diaAntes || d.congelamentos != congAntes) {
                gravar(t, ref, d)
            }
            estado(d)
        }
            .addOnSuccessListener { aoConcluir(it) }
            .addOnFailureListener { aoFalhar(it) }
    }

    /** Chamado ao finalizar o treino: soma streak e pontos (só uma vez por dia). */
    fun registrarTreino(
        alunoId: String,
        aoConcluir: (ResultadoTreino) -> Unit,
        aoFalhar: (Exception) -> Unit
    ) {
        val ref = referencia(alunoId)
        FirebaseFirestore.getInstance().runTransaction { t ->
            val hoje = diaAtual()
            val d = ler(t.get(ref))
            aplicarPerda(d, hoje)

            var ganhos = 0L
            val jaContou = d.ultimoDia == hoje

            if (!jaContou) {
                d.streak += 1
                d.ultimoDia = hoje
                ganhos = PONTOS_POR_STREAK * multiplicador(d.pocoes)
                d.pontos += ganhos
                d.pocoes = 0L // as poções são gastas neste treino
            }

            gravar(t, ref, d)
            ResultadoTreino(estado(d), ganhos, jaContou)
        }
            .addOnSuccessListener { aoConcluir(it) }
            .addOnFailureListener { aoFalhar(it) }
    }

    /** Compra um item da loja, descontando os pontos. */
    fun comprar(
        alunoId: String,
        item: Item,
        aoConcluir: (ResultadoCompra) -> Unit,
        aoFalhar: (Exception) -> Unit
    ) {
        val ref = referencia(alunoId)
        val preco = when (item) {
            Item.CONGELAR -> PRECO_CONGELAR
            Item.POCAO -> PRECO_POCAO
            Item.BAU -> PRECO_BAU
        }
        // Sorteio do baú feito fora da transação para o resultado não mudar se ela for repetida
        val sorteado = if (Random.nextBoolean()) Item.CONGELAR else Item.POCAO

        FirebaseFirestore.getInstance().runTransaction { t ->
            val d = ler(t.get(ref))
            aplicarPerda(d, diaAtual())

            if (d.pontos < preco) {
                gravar(t, ref, d)
                return@runTransaction ResultadoCompra(
                    estado(d),
                    false,
                    "Pontos insuficientes. Você precisa de $preco pontos."
                )
            }

            d.pontos -= preco
            val recebido = if (item == Item.BAU) sorteado else item

            when (recebido) {
                Item.CONGELAR -> d.congelamentos += 1
                Item.POCAO -> d.pocoes += 1
                Item.BAU -> {}
            }

            val nomeItem = if (recebido == Item.CONGELAR) "Congelamento de Streak" else "Poção 2x pontos"
            val extraPocao = if (recebido == Item.POCAO) " Próximo treino: pontos x${multiplicador(d.pocoes)}." else ""
            val mensagem = if (item == Item.BAU) {
                "O baú tinha: $nomeItem!$extraPocao"
            } else if (recebido == Item.CONGELAR) {
                "Congelamento comprado! Você pode faltar 1 dia sem perder o streak."
            } else {
                "Poção comprada!$extraPocao"
            }

            gravar(t, ref, d)
            ResultadoCompra(estado(d), true, mensagem)
        }
            .addOnSuccessListener { aoConcluir(it) }
            .addOnFailureListener { aoFalhar(it) }
    }
}