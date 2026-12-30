package com.gomantv.telelalinea

import android.animation.ArgbEvaluator
import android.animation.ValueAnimator
import android.app.Activity
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.TextureView
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextClock
import android.widget.TextView
import android.widget.Toast
import android.content.Intent
import android.graphics.Typeface
import androidx.leanback.widget.BaseGridView
import androidx.leanback.widget.HorizontalGridView
import androidx.leanback.widget.VerticalGridView
import androidx.media3.common.C
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.recyclerview.widget.RecyclerView

class MainActivity : Activity() {
    private var base: List<Fila> = emptyList()
    private var filas: List<Fila> = emptyList()
    private lateinit var rejilla: VerticalGridView
    private lateinit var fondo: View
    private lateinit var video: TextureView
    private lateinit var hero: LinearLayout
    private lateinit var heroFila: TextView
    private lateinit var heroNombre: TextView
    private lateinit var heroTexto: TextView
    private val degradado = GradientDrawable()
    private var colorFondo = Color.BLACK
    private var animFondo: ValueAnimator? = null
    private val mano = Handler(Looper.getMainLooper())
    private var previa: ExoPlayer? = null
    private var enfocado: Canal? = null
    private var filaEnfocada = ""
    private var columna = 0
    private var visible = false

    override fun onCreate(estado: Bundle?) {
        super.onCreate(estado)
        base = Datos.cargar(this)
        filas = Datos.conPersonales(this, base)
        setContentView(pantalla())
        rejilla.requestFocus()
        Thread {
            val nuevas = Datos.actualizar(applicationContext)
            if (nuevas != null) runOnUiThread {
                if (!isFinishing) {
                    base = nuevas
                    refrescar()
                }
            }
        }.start()
    }

    private fun pantalla(): View {
        val raiz = FrameLayout(this)
        raiz.clipChildren = false
        fondo = View(this)
        degradado.gradientType = GradientDrawable.RADIAL_GRADIENT
        degradado.setGradientCenter(0.78f, 0.25f)
        degradado.gradientRadius = resources.displayMetrics.widthPixels * 0.75f
        degradado.colors = intArrayOf(Color.BLACK, Color.BLACK)
        fondo.background = degradado
        raiz.addView(fondo, FrameLayout.LayoutParams(-1, -1))

        video = TextureView(this)
        video.alpha = 0f
        raiz.addView(video, FrameLayout.LayoutParams(-1, -1))

        val izquierda = View(this)
        izquierda.background = GradientDrawable(
            GradientDrawable.Orientation.LEFT_RIGHT, intArrayOf(0xD9000000.toInt(), 0x66000000, 0x00000000)
        )
        raiz.addView(izquierda, FrameLayout.LayoutParams(-1, -1))
        val abajo = View(this)
        abajo.background = GradientDrawable(
            GradientDrawable.Orientation.TOP_BOTTOM,
            intArrayOf(0x00000000, 0x00000000, 0xB3000000.toInt(), 0xF2000000.toInt())
        )
        raiz.addView(abajo, FrameLayout.LayoutParams(-1, -1))

        val alto = resources.displayMetrics.heightPixels
        val margen = dp(48)

        // Canal destacado
        hero = LinearLayout(this)
        hero.orientation = LinearLayout.VERTICAL
        heroFila = texto(this, 13f, 0xB3FFFFFF.toInt())
        heroNombre = texto(this, 46f, fuente = "sans-serif-black")
        heroNombre.maxLines = 2
        heroTexto = texto(this, 14f, 0xD9FFFFFF.toInt(), "sans-serif")
        hero.addView(heroFila)
        hero.addView(heroNombre, LinearLayout.LayoutParams(-2, -2).apply { topMargin = dp(8) })
        hero.addView(heroTexto, LinearLayout.LayoutParams(-2, -2).apply { topMargin = dp(12) })
        raiz.addView(hero, FrameLayout.LayoutParams(dp(520), -2, Gravity.BOTTOM or Gravity.START).apply {
            leftMargin = margen
            bottomMargin = (alto * 0.52f).toInt()
        })

        // Filas de canales
        rejilla = VerticalGridView(this)
        rejilla.clipChildren = false
        rejilla.clipToPadding = false
        rejilla.setWindowAlignment(BaseGridView.WINDOW_ALIGN_LOW_EDGE)
        rejilla.setWindowAlignmentOffset(0)
        rejilla.setWindowAlignmentOffsetPercent(BaseGridView.WINDOW_ALIGN_OFFSET_PERCENT_DISABLED)
        rejilla.setItemAlignmentOffset(0)
        rejilla.setItemAlignmentOffsetPercent(BaseGridView.ITEM_ALIGN_OFFSET_PERCENT_DISABLED)
        rejilla.setPadding(0, 0, 0, dp(160))
        rejilla.adapter = Filas()
        val caja = FrameLayout(this)
        caja.addView(rejilla, FrameLayout.LayoutParams(-1, -1))
        raiz.addView(caja, FrameLayout.LayoutParams(-1, (alto * 0.48f).toInt(), Gravity.BOTTOM))

        // Cabecera
        val marca = texto(this, 15f)
        marca.text = "Tele La Línea"
        raiz.addView(marca, FrameLayout.LayoutParams(-2, -2, Gravity.TOP or Gravity.START).apply {
            leftMargin = margen
            topMargin = dp(28)
        })
        val hora = TextClock(this)
        hora.format24Hour = "H:mm"
        hora.format12Hour = "H:mm"
        hora.textSize = 15f
        hora.setTextColor(Color.WHITE)
        hora.typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        hora.includeFontPadding = false
        raiz.addView(hora, FrameLayout.LayoutParams(-2, -2, Gravity.TOP or Gravity.END).apply {
            rightMargin = margen
            topMargin = dp(28)
        })
        return raiz
    }

    private fun alEnfocar(c: Canal, fila: String, col: Int) {
        filaEnfocada = fila
        columna = col
        val mismo = enfocado === c && previa != null
        enfocado = c
        heroFila.text = fila.uppercase()
        heroNombre.text = c.nombre
        ponerTexto(c)
        if (mismo) return
        hero.animate().cancel()
        hero.alpha = 0.3f
        hero.animate().alpha(1f).setDuration(220).start()
        tenir(mezclar(c.color, Color.BLACK, 0.25f))
        pararPrevia()
        if (c.app == null) mano.postDelayed(lanzarPrevia, 1100)
    }

    private fun ponerTexto(c: Canal) {
        val que = if (c.app != null) "Se abre en ${Externas.nombreDe(c.app)}" else "En directo"
        val fav = if (Datos.esFavorito(this, c)) "quitar de Favoritos" else "añadir a Favoritos"
        heroTexto.text = "$que   ·   Mantén OK para $fav"
    }

    private fun tenir(hasta: Int) {
        animFondo?.cancel()
        animFondo = ValueAnimator.ofObject(ArgbEvaluator(), colorFondo, hasta).apply {
            duration = 350
            addUpdateListener {
                colorFondo = it.animatedValue as Int
                degradado.colors = intArrayOf(colorFondo, mezclar(colorFondo, Color.BLACK, 0.88f))
            }
            start()
        }
    }

    // Vista previa sin sonido detrás del título
    private val lanzarPrevia = Runnable {
        val c = enfocado
        if (visible && c != null && c.app == null) {
            val p = Video.crear(this)
            previa = p
            p.trackSelectionParameters = p.trackSelectionParameters.buildUpon()
                .setMaxVideoSize(1280, 720)
                .setTrackTypeDisabled(C.TRACK_TYPE_AUDIO, true)
                .build()
            p.setVideoTextureView(video)
            p.addListener(object : Player.Listener {
                override fun onRenderedFirstFrame() {
                    if (previa === p) video.animate().alpha(1f).setDuration(500).start()
                }

                override fun onPlayerError(error: PlaybackException) {
                    if (previa === p) mano.post { pararPrevia() }
                }
            })
            p.setMediaItem(Video.item(c))
            p.prepare()
            p.playWhenReady = true
        }
    }

    private fun pararPrevia() {
        mano.removeCallbacks(lanzarPrevia)
        video.animate().cancel()
        video.alpha = 0f
        previa?.release()
        previa = null
    }

    private fun abrir(c: Canal, fila: Fila) {
        Datos.visto(this, c)
        if (c.app != null) {
            Externas.abrir(this, c)
            return
        }
        pararPrevia()
        Sesion.lista = fila.canales.filter { it.app == null }
        Sesion.pos = Sesion.lista.indexOf(c).coerceAtLeast(0)
        startActivity(Intent(this, PlayerActivity::class.java))
    }

    private fun favorito(c: Canal) {
        val puesto = Datos.cambiarFavorito(this, c)
        Toast.makeText(
            this, if (puesto) "${c.nombre} añadido a Favoritos" else "${c.nombre} quitado de Favoritos",
            Toast.LENGTH_SHORT
        ).show()
        refrescar()
        ponerTexto(c)
    }

    /** Rehace las filas y deja el foco donde estaba. */
    private fun refrescar() {
        val titulo = filaEnfocada
        val nombre = enfocado?.nombre
        filas = Datos.conPersonales(this, base)
        rejilla.adapter?.notifyDataSetChanged()
        val i = filas.indexOfFirst { it.titulo == titulo }.coerceAtLeast(0)
        val buscado = filas[i].canales.indexOfFirst { it.nombre == nombre }
        val col = if (buscado >= 0) buscado else columna.coerceIn(0, filas[i].canales.size - 1)
        rejilla.setSelectedPosition(i)
        rejilla.post {
            val h = rejilla.findViewHolderForAdapterPosition(i) as? FilaVH ?: return@post
            h.grid.setSelectedPosition(col)
            h.grid.requestFocus()
        }
    }

    override fun onStart() {
        super.onStart()
        val vuelve = enfocado != null
        visible = true
        if (vuelve) {
            refrescar()
            pararPrevia()
            if (enfocado?.app == null) mano.postDelayed(lanzarPrevia, 1500)
        }
    }

    override fun onStop() {
        visible = false
        pararPrevia()
        super.onStop()
    }

    class FilaVH(v: View, val titulo: TextView, val grid: HorizontalGridView) : RecyclerView.ViewHolder(v)
    class CanalVH(val t: Tarjeta) : RecyclerView.ViewHolder(t)

    inner class Filas : RecyclerView.Adapter<FilaVH>() {
        override fun getItemCount() = filas.size

        override fun onCreateViewHolder(p: ViewGroup, tipo: Int): FilaVH {
            val caja = LinearLayout(this@MainActivity)
            caja.orientation = LinearLayout.VERTICAL
            caja.clipChildren = false
            caja.clipToPadding = false
            caja.layoutParams = ViewGroup.LayoutParams(-1, -2)
            val t = texto(this@MainActivity, 16f, 0xE6FFFFFF.toInt())
            t.setPadding(dp(48), dp(6), 0, 0)
            caja.addView(t, LinearLayout.LayoutParams(-1, -2))
            val g = HorizontalGridView(this@MainActivity)
            g.clipChildren = false
            g.clipToPadding = false
            g.setPadding(dp(48), dp(14), dp(48), dp(16))
            g.setHorizontalSpacing(dp(20))
            g.setWindowAlignment(BaseGridView.WINDOW_ALIGN_BOTH_EDGE)
            g.setWindowAlignmentOffset(dp(48))
            g.setWindowAlignmentOffsetPercent(BaseGridView.WINDOW_ALIGN_OFFSET_PERCENT_DISABLED)
            g.setItemAlignmentOffset(0)
            g.setItemAlignmentOffsetPercent(BaseGridView.ITEM_ALIGN_OFFSET_PERCENT_DISABLED)
            caja.addView(g, LinearLayout.LayoutParams(-1, dp(Tarjeta.ALTO + 30)))
            return FilaVH(caja, t, g)
        }

        override fun onBindViewHolder(h: FilaVH, pos: Int) {
            h.titulo.text = filas[pos].titulo
            h.grid.adapter = Canales(filas[pos])
        }
    }

    inner class Canales(private val fila: Fila) : RecyclerView.Adapter<CanalVH>() {
        private val favs = Datos.nombres(this@MainActivity, "favoritos")
        override fun getItemCount() = fila.canales.size
        override fun onCreateViewHolder(p: ViewGroup, tipo: Int) = CanalVH(Tarjeta(this@MainActivity))
        override fun onBindViewHolder(h: CanalVH, pos: Int) {
            val c = fila.canales[pos]
            h.t.poner(c, favs.contains(c.nombre))
            h.t.setOnFocusChangeListener { _, f -> if (f) alEnfocar(c, fila.titulo, pos) }
            h.t.setOnClickListener { abrir(c, fila) }
            h.t.setOnLongClickListener {
                favorito(c)
                true
            }
        }
    }
}
