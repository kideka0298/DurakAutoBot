package com.durakautobot

enum class Suit(val mark: String) { SPADES("♠"), CLUBS("♣"), DIAMONDS("♦"), HEARTS("♥") }

data class Card(val rank: Int, val suit: Suit) {
    val text: String get() = (when (rank) { 11 -> "В"; 12 -> "Д"; 13 -> "К"; 14 -> "Т"; else -> rank.toString() }) + suit.mark
}

data class PairOnTable(val attack: Card, var defense: Card? = null)
enum class Phase { ATTACK, DEFEND, THROW, OVER }

data class AutoPlayResult(val result: String, val moves: Int, val seenCards: Int)

/** Локальный движок подкидного/переводного дурака. Не подключается к сторонним серверам. */
class DurakEngine(val transfer: Boolean) {
    val hand = mutableListOf<Card>()
    private val ai = mutableListOf<Card>()
    private val deck = mutableListOf<Card>()
    val table = mutableListOf<PairOnTable>()
    private val seen = linkedSetOf<Card>()

    var trump = Suit.SPADES
        private set
    var phase = Phase.ATTACK
        private set
    var message = ""
        private set
    var result = ""
        private set
    private var attacker = 0 // 0 — игрок, 1 — компьютер
    val deckSize get() = deck.size
    val opponentSize get() = ai.size
    val seenCardsCount get() = seen.size
    val unseenCardsCount get() = 36 - seen.size

    init { reset() }

    fun reset() {
        hand.clear(); ai.clear(); deck.clear(); table.clear(); seen.clear()
        result = ""; message = ""
        deck.addAll(Suit.values().flatMap { s -> (6..14).map { Card(it, s) } }.shuffled())
        trump = deck.last().suit
        repeat(6) {
            if (deck.isNotEmpty()) hand.add(deck.removeAt(0))
            if (deck.isNotEmpty()) ai.add(deck.removeAt(0))
        }
        val playerTrump = hand.filter { it.suit == trump }.minOfOrNull { it.rank }
        val aiTrump = ai.filter { it.suit == trump }.minOfOrNull { it.rank }
        attacker = if (playerTrump == null) 1 else if (aiTrump == null || playerTrump <= aiTrump) 0 else 1
        if (attacker == 0) {
            phase = Phase.ATTACK
            message = "Твой ход: выбери карту для атаки."
        } else aiAttack()
    }

    fun attack(c: Card): Boolean {
        if (phase != Phase.ATTACK || c !in hand || !canAdd(c)) return false
        hand.remove(c); table.add(PairOnTable(c)); message = "Ты атаковал ${c.text}."
        aiCoverLatest()
        return true
    }

    fun throwIn(c: Card): Boolean {
        if (phase != Phase.THROW || c !in hand || table.size >= 6 || !canAdd(c)) return false
        hand.remove(c); table.add(PairOnTable(c)); message = "Ты подкинул ${c.text}."
        aiCoverLatest()
        return true
    }

    fun endAttack() {
        if (phase == Phase.THROW) finish(false)
    }

    fun defend(c: Card): Boolean {
        if (phase != Phase.DEFEND || c !in hand) return false
        val pair = table.lastOrNull { it.defense == null } ?: return false
        if (!beats(c, pair.attack)) {
            message = "Этой картой нельзя покрыть ${pair.attack.text}."
            return false
        }
        hand.remove(c); pair.defense = c; seen.add(pair.attack); seen.add(c)
        message = "Покрыто картой ${c.text}."
        finish(false)
        return true
    }

    fun take() {
        if (phase != Phase.DEFEND) return
        val picked = table.flatMap { listOfNotNull(it.attack, it.defense) }
        hand.addAll(picked); seen.addAll(picked)
        message = "Ты взял карты со стола."
        finish(true)
    }

    fun translate(c: Card): Boolean {
        if (!transfer || phase != Phase.DEFEND || c !in hand || table.any { it.defense != null }) return false
        val rank = table.firstOrNull()?.attack?.rank ?: return false
        if (c.rank != rank || table.size >= 6 || ai.size < table.size + 1) {
            message = "Для перевода нужна карта того же достоинства."
            return false
        }
        hand.remove(c); table.add(PairOnTable(c)); seen.add(c); attacker = 0
        message = "Перевод на соперника картой ${c.text}."
        aiCoverLatest()
        return true
    }

    /** Один полный локальный автопрогон: решения за игрока принимает та же стратегия. */
    fun autoPlayToEnd(maxMoves: Int = 500): AutoPlayResult {
        var moves = 0
        while (phase != Phase.OVER && moves < maxMoves) {
            when (phase) {
                Phase.ATTACK -> {
                    val c = chooseAttack(hand, table)
                    if (c == null || !attack(c)) break
                }
                Phase.DEFEND -> {
                    val attackCard = table.lastOrNull { it.defense == null }?.attack
                    if (attackCard == null) {
                        take()
                    } else {
                        val c = chooseDefense(hand, attackCard)
                        if (c != null && shouldCover(c, attackCard, hand.size)) defend(c) else take()
                    }
                }
                Phase.THROW -> {
                    val c = chooseThrowIn(hand, table)
                    if (c != null) throwIn(c) else endAttack()
                }
                Phase.OVER -> Unit
            }
            moves++
        }
        if (phase != Phase.OVER) {
            result = "Автопрогон остановлен: превышен лимит ходов."
            message = result
        }
        return AutoPlayResult(result.ifBlank { message }, moves, seen.size)
    }

    private fun canAdd(c: Card): Boolean {
        if (table.isEmpty()) return true
        val ranks = table.flatMap { listOf(it.attack.rank) + listOfNotNull(it.defense?.rank) }.toSet()
        return c.rank in ranks
    }

    private fun beats(defense: Card, attack: Card): Boolean =
        if (defense.suit == attack.suit) defense.rank > attack.rank
        else defense.suit == trump && attack.suit != trump

    private fun cardCost(c: Card): Int = (c.rank - 6) + if (c.suit == trump) 12 else 0

    private fun chooseAttack(cards: List<Card>, currentTable: List<PairOnTable>): Card? {
        val legal = cards.filter { currentTable.isEmpty() || it.rank in currentTable.flatMap { p -> listOf(p.attack.rank) + listOfNotNull(p.defense?.rank) } }
        return legal.minWithOrNull(compareBy<Card> { cardCost(it) }.thenBy { it.suit.ordinal })
    }

    private fun chooseThrowIn(cards: List<Card>, currentTable: List<PairOnTable>): Card? {
        if (currentTable.size >= 6) return null
        val ranks = currentTable.flatMap { listOf(it.attack.rank) + listOfNotNull(it.defense?.rank) }.toSet()
        return cards.filter { it.rank in ranks }.minWithOrNull(compareBy<Card> { cardCost(it) }.thenBy { it.suit.ordinal })
    }

    private fun chooseDefense(cards: List<Card>, attack: Card): Card? =
        cards.filter { beats(it, attack) }.minWithOrNull(compareBy<Card> { cardCost(it) }.thenBy { it.rank })

    private fun shouldCover(card: Card, attack: Card, handSize: Int): Boolean {
        // Беречь козыри: не тратить высокий козырь на младшую некозырную карту без необходимости.
        val cost = cardCost(card)
        val attackValue = (attack.rank - 6) + if (attack.suit == trump) 10 else 0
        return card.suit != trump || attack.suit == trump || attackValue >= 6 || cost <= 4 || handSize <= 2
    }

    private fun aiCoverLatest() {
        val pair = table.lastOrNull { it.defense == null } ?: run { phase = Phase.THROW; return }
        val c = chooseDefense(ai, pair.attack)
        if (c == null || !shouldCover(c, pair.attack, ai.size)) {
            val picked = table.flatMap { listOfNotNull(it.attack, it.defense) }
            ai.addAll(picked); seen.addAll(picked)
            message += "\nСоперник решил взять карты."
            finish(true)
        } else {
            ai.remove(c); pair.defense = c; seen.add(pair.attack); seen.add(c)
            message += "\nСоперник покрыл ${pair.attack.text} картой ${c.text}."
            phase = Phase.THROW
        }
    }

    private fun aiAttack() {
        val c = chooseAttack(ai, emptyList())
        if (c == null) {
            phase = Phase.ATTACK; attacker = 0; message = "Твой ход."
            return
        }
        ai.remove(c); table.clear(); table.add(PairOnTable(c))
        phase = Phase.DEFEND
        message = "Соперник атакует ${c.text}. Покрой карту или возьми."
    }

    private fun finish(took: Boolean) {
        table.clear()
        if (!took) attacker = 1 - attacker
        val first = if (attacker == 0) hand else ai
        val second = if (attacker == 0) ai else hand
        while (first.size < 6 && deck.isNotEmpty()) first.add(deck.removeAt(0))
        while (second.size < 6 && deck.isNotEmpty()) second.add(deck.removeAt(0))
        if (deck.isEmpty() && (hand.isEmpty() || ai.isEmpty())) {
            phase = Phase.OVER
            result = when {
                hand.isEmpty() && ai.isEmpty() -> "Ничья!"
                hand.isEmpty() -> "Ты победил!"
                else -> "Ты проиграл — дурак."
            }
            message = result
            return
        }
        if (attacker == 0) {
            phase = Phase.ATTACK
            message += "\nТвой ход: атакуй."
        } else aiAttack()
    }
}
