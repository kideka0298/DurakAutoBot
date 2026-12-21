package com.durakautobot

import android.app.Activity
import android.os.Bundle
import android.graphics.Typeface
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView

class MainActivity : Activity() {
    private var selectedMode = "Подкидной"
    private lateinit var status: TextView
    private lateinit var modeLabel: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        render()
    }

    private fun render() {
        val density = resources.displayMetrics.density
        fun dp(v: Int) = (v * density).toInt()

        val scroll = ScrollView(this)
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(22), dp(28), dp(22), dp(24))
            gravity = Gravity.CENTER_HORIZONTAL
        }
        scroll.addView(root)

        val title = TextView(this).apply {
            text = "Durak AutoBot"
            textSize = 28f
            setTypeface(typeface, Typeface.BOLD)
            gravity = Gravity.CENTER
        }
        root.addView(title, matchWrap())

        val subtitle = TextView(this).apply {
            text = "Автономный помощник для тренировки игры в дурака"
            textSize = 14f
            gravity = Gravity.CENTER
            setPadding(0, dp(8), 0, dp(24))
        }
        root.addView(subtitle, matchWrap())

        modeLabel = TextView(this).apply {
            text = "Выбранный режим: $selectedMode"
            textSize = 18f
            setTypeface(typeface, Typeface.BOLD)
            setPadding(0, dp(12), 0, dp(12))
        }
        root.addView(modeLabel, matchWrap())

        val modeRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        val throwButton = Button(this).apply {
            text = "Подкидной"
            setOnClickListener { selectMode("Подкидной") }
        }
        val transferButton = Button(this).apply {
            text = "Переводной"
            setOnClickListener { selectMode("Переводной") }
        }
        modeRow.addView(throwButton, LinearLayout.LayoutParams(0, dp(56), 1f))
        modeRow.addView(transferButton, LinearLayout.LayoutParams(0, dp(56), 1f))
        root.addView(modeRow, matchWrap())

        val info = TextView(this).apply {
            text = "Этап 1\n\nПриложение установлено как отдельная оболочка. Следующий этап — игровой движок: колода, раздача, проверка правил и выбор хода. Сейчас приложение не подключается к «Дурак Онлайн» и не выполняет автоматические действия."
            textSize = 16f
            setPadding(0, dp(22), 0, dp(18))
        }
        root.addView(info, matchWrap())

        val testButton = Button(this).apply {
            text = "Проверить приложение"
            setOnClickListener {
                status.text = "Приложение работает. Режим: $selectedMode"
            }
        }
        root.addView(testButton, matchWrap())

        status = TextView(this).apply {
            text = "Статус: ожидание"
            textSize = 15f
            setPadding(0, dp(16), 0, 0)
        }
        root.addView(status, matchWrap())

        setContentView(scroll)
    }

    private fun selectMode(mode: String) {
        selectedMode = mode
        modeLabel.text = "Выбранный режим: $selectedMode"
        status.text = "Выбран режим: $selectedMode"
    }

    private fun matchWrap() = LinearLayout.LayoutParams(
        LinearLayout.LayoutParams.MATCH_PARENT,
        LinearLayout.LayoutParams.WRAP_CONTENT
    )
}
