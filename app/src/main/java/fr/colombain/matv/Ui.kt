package fr.colombain.matv

import android.content.Context
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.TextView

// Couleurs et petits éléments d'interface communs (thème des maquettes)
object Ui {
    val BG = Color.parseColor("#0E1116")
    val SURFACE = Color.parseColor("#171B22")
    val SURFACE2 = Color.parseColor("#232935")
    val TEXT = Color.parseColor("#F2F4F8")
    val MUTED = Color.parseColor("#8A93A3")
    val ACCENT = Color.parseColor("#5B8CFF")

    fun dp(c: Context, v: Float) = (v * c.resources.displayMetrics.density).toInt()

    fun rounded(color: Int, radius: Float) = GradientDrawable().apply {
        setColor(color); cornerRadius = radius
    }

    fun text(c: Context, s: String, size: Float, color: Int = TEXT) = TextView(c).apply {
        text = s; textSize = size; setTextColor(color)
    }

    fun button(c: Context, label: String, bg: Int = SURFACE2, fg: Int = TEXT, onClick: () -> Unit) =
        Button(c).apply {
            text = label
            isAllCaps = false
            textSize = 17f
            setTextColor(fg)
            gravity = Gravity.CENTER
            minHeight = dp(c, 52f)
            setPadding(dp(c, 22f), 0, dp(c, 22f), 0)
            background = rounded(bg, dp(c, 12f).toFloat())
            stateListAnimator = null
            setOnClickListener { onClick() }
            // Contour blanc quand le bouton a le focus télécommande
            onFocusChangeListener = View.OnFocusChangeListener { v, has ->
                (v.background as GradientDrawable).setStroke(if (has) dp(c, 3f) else 0, Color.WHITE)
            }
        }

    fun field(c: Context, hint: String, value: String, password: Boolean = false) = EditText(c).apply {
        setText(value)
        this.hint = hint
        setHintTextColor(Color.parseColor("#4B5466"))
        setTextColor(TEXT)
        textSize = 17f
        setSingleLine()
        inputType = if (password) InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
        else InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_URI
        val bg = rounded(SURFACE, dp(c, 12f).toFloat())
        background = bg
        setPadding(dp(c, 18f), dp(c, 14f), dp(c, 18f), dp(c, 14f))
        onFocusChangeListener = View.OnFocusChangeListener { _, has ->
            bg.setStroke(if (has) dp(c, 2f) else 0, ACCENT)
        }
    }
}
