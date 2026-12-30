package com.gomantv.telelalinea

import android.content.Context
import android.graphics.Color
import android.graphics.Outline
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.ViewOutlineProvider
import android.view.animation.DecelerateInterpolator
import android.widget.FrameLayout
import android.widget.TextView

fun Context.dp(v: Int): Int = (v * resources.displayMetrics.density + 0.5f).toInt()

fun texto(ctx: Context, sp: Float, color: Int = Color.WHITE, fuente: String = "sans-serif-medium") =
    TextView(ctx).apply {
        setTextSize(TypedValue.COMPLEX_UNIT_SP, sp)
        setTextColor(color)
        typeface = Typeface.create(fuente, Typeface.NORMAL)
        includeFontPadding = false
    }

fun mezclar(c: Int, con: Int, t: Float): Int = Color.rgb(
    (Color.red(c) * (1 - t) + Color.red(con) * t).toInt(),
    (Color.green(c) * (1 - t) + Color.green(con) * t).toInt(),
    (Color.blue(c) * (1 - t) + Color.blue(con) * t).toInt()
)

/** Tarjeta de canal: al enfocarla crece, se eleva y recibe un brillo. */
class Tarjeta(ctx: Context) : FrameLayout(ctx) {
    private val nombre = texto(ctx, 19f, fuente = "sans-serif-black")
    private val pie = texto(ctx, 10f, 0xCCFFFFFF.toInt())
    private val estrella = texto(ctx, 14f)
    private val brillo = View(ctx)
    private val fondo = GradientDrawable()

    init {
        layoutParams = ViewGroup.LayoutParams(ctx.dp(ANCHO), ctx.dp(ALTO))
        isFocusable = true
        isClickable = true
        isLongClickable = true
        if (android.os.Build.VERSION.SDK_INT >= 26) defaultFocusHighlightEnabled = false
        fondo.orientation = GradientDrawable.Orientation.TL_BR
        background = fondo
        val r = ctx.dp(12).toFloat()
        outlineProvider = object : ViewOutlineProvider() {
            override fun getOutline(v: View, o: Outline) = o.setRoundRect(0, 0, v.width, v.height, r)
        }
        clipToOutline = true

        nombre.gravity = Gravity.CENTER
        nombre.maxLines = 2
        nombre.setShadowLayer(6f, 0f, 2f, 0x55000000)
        val m = ctx.dp(12)
        addView(nombre, LayoutParams(-1, -1).apply { setMargins(m, m, m, ctx.dp(18)) })
        addView(pie, LayoutParams(-2, -2, Gravity.BOTTOM or Gravity.START).apply { setMargins(m, 0, 0, ctx.dp(9)) })
        estrella.text = "★"
        addView(estrella, LayoutParams(-2, -2, Gravity.TOP or Gravity.END).apply { setMargins(0, ctx.dp(7), ctx.dp(9), 0) })
        brillo.background = GradientDrawable().apply {
            gradientType = GradientDrawable.RADIAL_GRADIENT
            gradientRadius = ctx.dp(150).toFloat()
            setGradientCenter(0.3f, 0f)
            colors = intArrayOf(0x66FFFFFF, 0x00FFFFFF)
        }
        brillo.alpha = 0f
        addView(brillo, LayoutParams(-1, -1))
    }

    fun poner(c: Canal, favorito: Boolean) {
        nombre.text = c.nombre
        contentDescription = c.nombre
        pie.text = if (c.app != null) "↗ " + Externas.nombreDe(c.app) else "● En directo"
        estrella.visibility = if (favorito) View.VISIBLE else View.GONE
        fondo.colors = intArrayOf(mezclar(c.color, Color.WHITE, 0.12f), mezclar(c.color, Color.BLACK, 0.45f))
    }

    override fun onFocusChanged(gana: Boolean, direccion: Int, previo: android.graphics.Rect?) {
        super.onFocusChanged(gana, direccion, previo)
        val e = if (gana) 1.12f else 1f
        animate().scaleX(e).scaleY(e).translationZ(if (gana) context.dp(14).toFloat() else 0f)
            .setDuration(180).setInterpolator(DecelerateInterpolator()).start()
        brillo.animate().alpha(if (gana) 1f else 0f).setDuration(180).start()
    }

    companion object {
        const val ANCHO = 184
        const val ALTO = 104
    }
}
