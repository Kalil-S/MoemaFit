package com.example.moemafit.fluxoaluno

import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Transaction
import java.util.TimeZone
import kotlin.random.Random

/**
 * Regras de streak, pontos e itens da loja.
 * Tudo fica no documento Alunos/{id}: streak, pontos, congelamentos, pocoes, ultimoTreinoDia,
 * diasPorSemana (definido pelo professor), semanaAtual, treinosNaSemana e semanaInicioStreak.
 *
 * Regra do streak: cada dia treinado soma +1. Ao fechar uma semana (domingo a sábado), o aluno
 * precisa ter treinado "diasPorSemana" dias. Cada dia que faltou consome 1 congelamento;
 * se não houver congelamentos suficientes, o streak zera.
 */
object StreakHelper {

    const val PRECO_CONGELAR = 20L
    const val PRECO_POCAO = 10L
    const val PRECO_BAU = 14L
    const val PONTOS_POR_STREAK = 2L

    private const val DIAS_POR_SEMANA_PADRAO = 7L

    enum class Item { CONGELAR, POCAO, BAU }

    data class Estado(
        val streak: Long,
        val pontos: Long,
        val congelamentos: Long,
        val pocoes: Long,
        val diasPorSemana: Long,
        val treinosNaSemana: Long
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

    private data class Dados(
        var streak: Long,
        var ultimoDia: Long,
        var congelamentos: Long,
        var pontos: Long,
        var pocoes: Long,
        var semanaAtual: Long,
        var treinosNaSemana: Long,
        var semanaInicio: Long,
        val dias: Long
    )

    private fun referencia(alunoId: String): DocumentReference =
        FirebaseFirestore.getInstance().collection("Alunos").document(alunoId)

    // Número do dia no fuso do aparelho (muda à meia-noite local)
    private fun diaAtual(): Long {
        val agora = System.currentTimeMillis()
        return (agora + TimeZone.getDefault().getOffset(agora)) / 86_400_000L
    }

    // Número da semana (domingo a sábado). O dia 0 (01/01/1970) foi uma quinta-feira.
    private fun semanaDe(dia: Long): Long = (dia + 4L) / 7L

    // Quantas vezes os pontos do próximo treino serão multiplicados (1, 2, 4, 8...)
    fun multiplicador(pocoes: Long): Long = 1L shl pocoes.coerceIn(0L, 30L).toInt()

    private fun ler(snap: DocumentSnapshot) = Dados(
        streak = snap.getLong("streak") ?: 0L,
        ultimoDia = snap.getLong("ultimoTreinoDia") ?: 0L,
        congelamentos = snap.getLong("congelamentos") ?: 0L,
        pontos = snap.getLong("pontos") ?: 0L,
        pocoes = snap.getLong("pocoes") ?: 0L,
        semanaAtual = snap.getLong("semanaAtual") ?: 0L,
        treinosNaSemana = snap.getLong("treinosNaSemana") ?: 0L,
        semanaInicio = snap.getLong("semanaInicioStreak") ?: 0L,
        dias = (snap.getLong("diasPorSemana") ?: DIAS_POR_SEMANA_PADRAO).coerceIn(1L, 7L)
    )

    private fun estado(d: Dados) = Estado(
        streak = d.streak,
        pontos = d.pontos,
        congelamentos = d.congelamentos,
        pocoes = d.pocoes,
        diasPorSemana = d.dias,
        treinosNaSemana = d.treinosNaSemana
    )

    // Fecha as semanas que já terminaram: confere a meta, usa congelamentos ou zera o streak
    private fun aplicarPerda(d: Dados, hoje: Long) {
        val semanaHoje = semanaDe(hoje)

        // Conta que ainda não tem controle semanal
        if (d.semanaAtual <= 0L) {
            if (d.ultimoDia > 0L) {
                d.semanaAtual = semanaDe(d.ultimoDia)
                d.treinosNaSemana = 1L
                d.semanaInicio = d.semanaAtual // tolerância para contas antigas
            } else {
                d.semanaAtual = semanaHoje
                d.treinosNaSemana = 0L
            }
        }

        if (semanaHoje <= d.semanaAtual) return

        if (d.streak > 0L) {
            var faltas = 0L

            // Semana que acabou de fechar (a semana em que o streak começou não é cobrada)
            if (d.semanaAtual != d.semanaInicio) {
                faltas += (d.dias - d.treinosNaSemana).coerceAtLeast(0L)
            }
            // Semanas inteiras sem nenhum treino
            faltas += (semanaHoje - d.semanaAtual - 1L) * d.dias

            if (faltas > 0L) {
                if (d.congelamentos >= faltas) {
                    d.congelamentos -= faltas
                } else {
                    d.streak = 0L
                }
            }
        }

        d.semanaAtual = semanaHoje
        d.treinosNaSemana = 0L
    }

    private fun gravar(t: Transaction, ref: DocumentReference, d: Dados) {
        t.update(
            ref, mapOf(
                "streak" to d.streak,
                "ultimoTreinoDia" to d.ultimoDia,
                "congelamentos" to d.congelamentos,
                "pontos" to d.pontos,
                "pocoes" to d.pocoes,
                "semanaAtual" to d.semanaAtual,
                "treinosNaSemana" to d.treinosNaSemana,
                "semanaInicioStreak" to d.semanaInicio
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
            val antes = d.copy()

            aplicarPerda(d, diaAtual())

            if (d != antes) gravar(t, ref, d)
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
                if (d.streak == 0L) d.semanaInicio = semanaDe(hoje)
                d.streak += 1
                d.treinosNaSemana += 1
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
                "Congelamento comprado! Ele cobre 1 treino da meta semanal que você deixar de fazer."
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