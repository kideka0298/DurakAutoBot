package com.durakautobot

import android.app.Activity
import android.graphics.Typeface
import android.os.Bundle
import android.view.Gravity
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView

class MainActivity : Activity() {
    private var transfer = false
    private var selected: Card? = null
    private lateinit var game: DurakEngine
    private lateinit var root: LinearLayout
    private lateinit var stats: TextView
    private var lastAutoSummary = ""

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        buildUi()
    }

    private fun buildUi() {
        val d = resources.displayMetrics.density
        fun dp(n: Int) = (n * d).toInt()
        val scroll = ScrollView(this)
        root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(18), dp(16), dp(24))
        }
        scroll.addView(root)
        setContentView(scroll)

        root.addView(TextView(this).apply {
            text = "Durak AutoBot"
            textSize = 27f
            setTypeface(typeface, Typeface.BOLD)
            gravity = Gravity.CENTER
        })
        val modes = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        modes.addView(button("Подкидной") { transfer = false; newGame() }, LinearLayout.LayoutParams(0, dp(52), 1f))
        modes.addView(button("Переводной") { transfer = true; newGame() }, LinearLayout.LayoutParams(0, dp(52), 1f))
        root.addView(modes)
        stats = TextView(this).apply { textSize = 13f; setPadding(0, dp(10), 0, dp(8)) }
        root.addView(stats)
        game = DurakEngine(transfer)
        render()
    }

    private fun render() {
        while (root.childCount > 3) root.removeViewAt(3)
        val d = resources.displayMetrics.density
        fun dp(n: Int) = (n * d).toInt()
        val prefs = getSharedPreferences("durak_stats", MODE_PRIVATE)
        stats.text = "Автотренировка (локально): партий ${prefs.getInt("games", 0)}, " +
            "побед ${prefs.getInt("wins", 0)}, поражений ${prefs.getInt("losses", 0)}, " +
            "ничьих ${prefs.getInt("draws", 0)}"

        root.addView(TextView(this).apply {
            textSize = 16f
            setPadding(0, dp(8), 0, dp(8))
            text = "Режим: ${if (transfer) "переводной" else "подкидной"}\n" +
                "Козырь: ${game.trump.mark}    Колода: ${game.deckSize}\n" +
                "Твои карты: ${game.hand.size}    Соперник: ${game.opponentSize}\n" +
                "Известно карт: ${game.seenCardsCount}/36\n\n${game.message}" +
                if (lastAutoSummary.isNotBlank()) "\n\n$lastAutoSummary" else ""
        })
        root.addView(label("Стол"))
        root.addView(TextView(this).apply {
            textSize = 22f
            text = if (game.table.isEmpty()) "Пусто" else game.table.joinToString("     ") {
                "${it.attack.text} → ${it.defense?.text ?: "…"}"
            }
            setPadding(0, dp(5), 0, dp(12))
        })
        root.addView(label("Твои карты — нажми, чтобы выбрать"))
        val cards = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER }
        game.hand.sortedWith(compareBy<Card> { it.suit.ordinal }.thenBy { it.rank }).forEach { card ->
            val b = button(if (selected == card) "[${card.text}]" else card.text) { selected = card; render() }
            b.textSize = 15f
            cards.addView(b, LinearLayout.LayoutParams(0, dp(52), 1f).apply {
                setMargins(dp(1), dp(1), dp(1), dp(1))
            })
        }
        root.addView(cards)
        when (game.phase) {
            Phase.ATTACK -> root.addView(button("Атаковать выбранной картой") {
                selected?.let { if (game.attack(it)) selected = null }
                render()
            })
            Phase.DEFEND -> {
                root.addView(button("Покрыть выбранной картой") {
                    selected?.let { if (game.defend(it)) selected = null }
                    render()
                })
                root.addView(button("Взять карты") { selected = null; game.take(); render() })
                if (transfer) root.addView(button("Перевести выбранной картой") {
                    selected?.let { if (game.translate(it)) selected = null }
                    render()
                })
            }
            Phase.THROW -> {
                root.addView(button("Подкинуть выбранную карту") {
                    selected?.let { if (game.throwIn(it)) selected = null }
                    render()
                })
                root.addView(button("Закончить атаку") { selected = null; game.endAttack(); render() })
            }
            Phase.OVER -> root.addView(label(game.result))
        }
        root.addView(button("Автотренировка: 10 партий") { runAutoBatch() })
        root.addView(button(if (game.phase == Phase.OVER) "Сыграть ещё раз" else "Новая партия") { newGame() })
        root.addView(TextView(this).apply {
            text = "Это локальная тренировка. Автотренировка проверяет стратегию на моделируемых партиях; " +
                "подключения к «Дурак Онлайн» и фарма валюты пока нет."
            textSize = 12f
            setPadding(0, dp(16), 0, 0)
        })
    }

    private fun runAutoBatch() {
        val prefs = getSharedPreferences("durak_stats", MODE_PRIVATE)
        var wins = 0
        var losses = 0
        var draws = 0
        var completed = 0
        var totalMoves = 0
        var last: DurakEngine? = null
        repeat(10) {
            val simulation = DurakEngine(transfer)
            val outcome = simulation.autoPlayToEnd()
            totalMoves += outcome.moves
            when {
                outcome.result.startsWith("Ты победил") -> wins++
                outcome.result.startsWith("Ты проиграл") -> losses++
                outcome.result.startsWith("Ничья") -> draws++
            }
            if (simulation.phase == Phase.OVER) completed++
            last = simulation
        }
        prefs.edit()
            .putInt("games", prefs.getInt("games", 0) + completed)
            .putInt("wins", prefs.getInt("wins", 0) + wins)
            .putInt("losses", prefs.getInt("losses", 0) + losses)
            .putInt("draws", prefs.getInt("draws", 0) + draws)
            .apply()
        game = last ?: DurakEngine(transfer)
        selected = null
        lastAutoSummary = "Автотренировка: завершено $completed/10 партий; побед $wins, поражений $losses, " +
            "ничьих $draws. Среднее число решений: ${if (completed > 0) totalMoves / completed else 0}."
        render()
    }

    private fun newGame() {
        selected = null
        lastAutoSummary = ""
        game = DurakEngine(transfer)
        render()
    }

    private fun label(value: String) = TextView(this).apply {
        text = value
        textSize = 18f
        setTypeface(typeface, Typeface.BOLD)
        setPadding(0, 10, 0, 4)
    }

    private fun button(value: String, action: () -> Unit) = Button(this).apply {
        text = value
        setOnClickListener { action() }
    }
}
