package com.example.rfidspoolman

import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView

/**
 * Фабрика UI-элементов главного экрана.
 * Хранит цветовую тему и общие конструкторы карточек, подписей, полей ввода и спиннеров.
 */
class UiFactory(private val ctx: Context, dark: Boolean) {

    val cBg = if (dark) Color.parseColor("#0B1120") else Color.parseColor("#F1F5F9")
    val cCard = if (dark) Color.parseColor("#1E293B") else Color.WHITE
    val cCardStroke = if (dark) Color.parseColor("#334155") else Color.parseColor("#CBD5E1")
    val cInputBg = if (dark) Color.parseColor("#0F172A") else Color.parseColor("#F8FAFC")
    val cText = if (dark) Color.parseColor("#F8FAFC") else Color.parseColor("#0F172A")
    val cSubText = if (dark) Color.parseColor("#94A3B8") else Color.parseColor("#475569")
    val cLogBg = if (dark) Color.parseColor("#020617") else Color.parseColor("#E2E8F0")
    val cLogText = if (dark) Color.parseColor("#38BDF8") else Color.parseColor("#0F172A")

    val quickColors = listOf(
        "FFFFFF", "D1D5DB", "6B7280", "111827", "EF4444", "F97316", "FACC15", "84CC16",
        "22C55E", "06B6D4", "3B82F6", "6366F1", "A855F7", "EC4899", "92400E", "D4AF37"
    )

    private fun dp(v: Int): Int = (v * ctx.resources.displayMetrics.density).toInt()

    fun makeCard(strokeColor: Int = cCardStroke): LinearLayout {
        return LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(10), dp(8), dp(10), dp(8))
            background = GradientDrawable().apply {
                cornerRadius = dp(12).toFloat()
                setColor(cCard)
                setStroke(dp(1), strokeColor)
            }
        }
    }

    fun makeLabel(text: String): TextView {
        return TextView(ctx).apply {
            this.text = text
            textSize = 11f
            isSingleLine = true
            setTypeface(null, Typeface.BOLD)
            setTextColor(cSubText)
            setPadding(dp(2), 0, 0, dp(3))
        }
    }

    fun styleInputBox(v: View, strokeColor: Int = cCardStroke) {
        v.background = GradientDrawable().apply {
            cornerRadius = dp(8).toFloat()
            setColor(cInputBg)
            setStroke(dp(1), strokeColor)
        }
    }

    fun makeThemedSpinnerAdapter(items: List<String>): ArrayAdapter<String> {
        return object : ArrayAdapter<String>(ctx, android.R.layout.simple_spinner_item, items) {
            override fun getView(position: Int, convertView: View?, parent: ViewGroup): View {
                val v = super.getView(position, convertView, parent) as TextView
                v.setTextColor(cText)
                v.textSize = 13.5f
                v.setPadding(dp(8), 0, dp(24), 0)
                return v
            }
            override fun getDropDownView(position: Int, convertView: View?, parent: ViewGroup): View {
                val v = super.getDropDownView(position, convertView, parent) as TextView
                v.setTextColor(cText)
                v.setBackgroundColor(cCard)
                v.setPadding(dp(12), dp(10), dp(12), dp(10))
                return v
            }
        }
    }

    fun makeTopBtn(title: String): Button {
        return Button(ctx).apply {
            text = title
            textSize = 12f
            isAllCaps = false
            isSingleLine = true
            setTextColor(cText)
            setPadding(dp(4), 0, dp(4), 0)
            background = GradientDrawable().apply {
                cornerRadius = dp(9).toFloat()
                setColor(cCard)
                setStroke(dp(1), cCardStroke)
            }
        }
    }

    fun makeIconBtn(symbol: String): Button {
        return Button(ctx).apply {
            text = symbol
            textSize = 16f
            isAllCaps = false
            isSingleLine = true
            setTextColor(cText)
            gravity = Gravity.CENTER
            setPadding(0, 0, 0, 0)
            minWidth = 0
            minimumWidth = 0
            minHeight = 0
            minimumHeight = 0
            background = GradientDrawable().apply {
                cornerRadius = dp(9).toFloat()
                setColor(cCard)
                setStroke(dp(1), cCardStroke)
            }
        }
    }

    fun makeTempCard(titleText: String, accentColor: Int, outFields: MutableList<EditText>): Pair<LinearLayout, TextView> {
        val card = makeCard(accentColor).apply {
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        val title = TextView(ctx).apply {
            text = titleText
            textSize = 11.5f
            setTypeface(null, Typeface.BOLD)
            setTextColor(accentColor)
            setPadding(0, 0, 0, dp(4))
        }
        card.addView(title)

        val pairRow = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }

        fun makeTempInput(hintStr: String): EditText {
            return EditText(ctx).apply {
                hint = hintStr
                textSize = 13.5f
                gravity = Gravity.CENTER
                inputType = InputType.TYPE_CLASS_NUMBER
                isSingleLine = true
                setTextColor(cText)
                setHintTextColor(cSubText)
                setPadding(0, 0, 0, 0)
                styleInputBox(this)
                layoutParams = LinearLayout.LayoutParams(0, dp(34), 1f)
            }
        }

        val etMin = makeTempInput(AppStrings.hintMin)
        val dash = TextView(ctx).apply {
            text = "\u2013"
            textSize = 14f
            setTextColor(cSubText)
            setPadding(dp(5), 0, dp(5), 0)
        }
        val etMax = makeTempInput(AppStrings.hintMax)

        outFields.add(etMin)
        outFields.add(etMax)

        pairRow.addView(etMin)
        pairRow.addView(dash)
        pairRow.addView(etMax)
        card.addView(pairRow)
        return Pair(card, title)
    }

    fun buildQuickPalette(onColorSelected: (String) -> Unit): LinearLayout {
        val paletteContainer = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        }
        quickColors.chunked(8).forEachIndexed { rowIndex, rowColors ->
            val row = LinearLayout(ctx).apply {
                orientation = LinearLayout.HORIZONTAL
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply {
                    if (rowIndex > 0) topMargin = dp(6)
                }
            }
            rowColors.forEach { hex ->
                val cell = FrameLayout(ctx).apply {
                    layoutParams = LinearLayout.LayoutParams(0, dp(30), 1f)
                }
                val dot = View(ctx).apply {
                    val colorInt = Color.parseColor("#$hex")
                    background = GradientDrawable().apply {
                        shape = GradientDrawable.OVAL
                        setColor(colorInt)
                        setStroke(dp(1), cCardStroke)
                    }
                    layoutParams = FrameLayout.LayoutParams(dp(26), dp(26), Gravity.CENTER)
                    setOnClickListener {
                        onColorSelected(hex)
                    }
                }
                cell.addView(dot)
                row.addView(cell)
            }
            paletteContainer.addView(row)
        }
        return paletteContainer
    }
}
