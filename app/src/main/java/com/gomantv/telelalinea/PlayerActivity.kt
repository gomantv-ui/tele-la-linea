package com.gomantv.telelalinea

import android.app.Activity
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.KeyEvent
import android.view.View
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.VideoSize
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView

/** Reproductor a pantalla completa. Arriba/abajo cambia de canal. */
class PlayerActivity : Activity() {
    private lateinit var vista: PlayerView
    private lateinit var panel: LinearLayout
    private lateinit var nombre: TextView
    private lateinit var detalle: TextView
    private lateinit var aviso: TextView
    private lateinit var rueda: ProgressBar
    private var player: ExoPlayer? = null
    private val mano = Handler(Looper.getMainLooper())
    private var intentos = 0
    private var calidad = ""
    private val ocultar = Runnable { panel.animate().alpha(0f).setDuration(300).start() }
    private val reintentar = Runnable { poner() }

    private val canal get() = Sesion.lista[Sesion.pos]

    override fun onCreate(estado: Bundle?) {
        super.onCreate(estado)
        if (Sesion.lista.isEmpty()) {
            finish()
            return
        }
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        window.decorView.systemUiVisibility = View.SYSTEM_UI_FLAG_FULLSCREEN or
            View.SYSTEM_UI_FLAG_HIDE_NAVIGATION or View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY

        val raiz = FrameLayout(this)
        raiz.setBackgroundColor(Color.BLACK)
        vista = PlayerView(this)
        vista.useController = false
        vista.isFocusable = false
        raiz.addView(vista, FrameLayout.LayoutParams(-1, -1))

        rueda = ProgressBar(this)
        raiz.addView(rueda, FrameLayout.LayoutParams(dp(54), dp(54), Gravity.CENTER))
        aviso = texto(this, 18f)
        aviso.gravity = Gravity.CENTER
        raiz.addView(aviso, FrameLayout.LayoutParams(-2, -2, Gravity.CENTER))

        panel = LinearLayout(this)
        panel.orientation = LinearLayout.VERTICAL
        panel.background = GradientDrawable().apply {
            cornerRadius = dp(22).toFloat()
            setColor(0xCC1C1C1E.toInt())
            setStroke(dp(1), 0x26FFFFFF)
        }
        panel.setPadding(dp(26), dp(20), dp(26), dp(20))
        nombre = texto(this, 28f, fuente = "sans-serif-black")
        detalle = texto(this, 13f, 0xB3FFFFFF.toInt(), "sans-serif")
        panel.addView(nombre)
        panel.addView(detalle, LinearLayout.LayoutParams(-2, -2).apply { topMargin = dp(8) })
        raiz.addView(panel, FrameLayout.LayoutParams(-2, -2, Gravity.BOTTOM or Gravity.START).apply {
            leftMargin = dp(48)
            bottomMargin = dp(40)
        })
        raiz.setOnClickListener { mostrar() }
        setContentView(raiz)
    }

    override fun onStart() {
        super.onStart()
        if (Sesion.lista.isEmpty()) return
        val p = Video.crear(this)
        player = p
        p.setAudioAttributes(
            AudioAttributes.Builder().setUsage(C.USAGE_MEDIA).setContentType(C.AUDIO_CONTENT_TYPE_MOVIE).build(), true
        )
        vista.player = p
        p.addListener(object : Player.Listener {
            override fun onPlaybackStateChanged(e: Int) {
                rueda.visibility = if (e == Player.STATE_BUFFERING) View.VISIBLE else View.GONE
                if (e == Player.STATE_READY) {
                    intentos = 0
                    aviso.text = ""
                }
                if (e == Player.STATE_ENDED) fallo()
            }

            override fun onVideoSizeChanged(t: VideoSize) {
                calidad = when {
                    t.height >= 2160 -> "4K"
                    t.height >= 1080 -> "Full HD"
                    t.height >= 720 -> "HD"
                    t.height > 0 -> "SD"
                    else -> ""
                }
                rotular()
            }

            override fun onPlayerError(error: PlaybackException) {
                if (error.errorCode == PlaybackException.ERROR_CODE_BEHIND_LIVE_WINDOW) {
                    p.seekToDefaultPosition()
                    p.prepare()
                } else fallo()
            }
        })
        intentos = 0
        poner()
        mostrar()
    }

    private fun poner() {
        val p = player ?: return
        aviso.text = ""
        rueda.visibility = View.VISIBLE
        p.setMediaItem(Video.item(canal))
        p.prepare()
        p.playWhenReady = true
    }

    private fun fallo() {
        intentos++
        if (intentos <= 2) mano.postDelayed(reintentar, 1500)
        else {
            rueda.visibility = View.GONE
            aviso.text = "${canal.nombre} no está disponible ahora.\nPulsa arriba o abajo para cambiar de canal."
        }
    }

    private fun rotular() {
        nombre.text = canal.nombre
        val partes = listOf("● En directo", calidad, "${Sesion.pos + 1} de ${Sesion.lista.size}", "▲▼ Cambiar de canal")
        detalle.text = partes.filter { it.isNotEmpty() }.joinToString("   ·   ")
    }

    private fun mostrar() {
        rotular()
        mano.removeCallbacks(ocultar)
        panel.animate().cancel()
        panel.alpha = 1f
        mano.postDelayed(ocultar, 4500)
    }

    private fun cambiar(d: Int) {
        val n = Sesion.lista.size
        Sesion.pos = (Sesion.pos + d + n) % n
        mano.removeCallbacks(reintentar)
        intentos = 0
        calidad = ""
        Datos.visto(this, canal)
        poner()
        mostrar()
    }

    override fun dispatchKeyEvent(e: KeyEvent): Boolean {
        val d = e.action == KeyEvent.ACTION_DOWN && e.repeatCount == 0
        when (e.keyCode) {
            KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_CHANNEL_UP -> if (d) cambiar(1)
            KeyEvent.KEYCODE_DPAD_DOWN, KeyEvent.KEYCODE_CHANNEL_DOWN -> if (d) cambiar(-1)
            KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER,
            KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.KEYCODE_DPAD_RIGHT -> if (d) mostrar()
            KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE, KeyEvent.KEYCODE_MEDIA_PLAY, KeyEvent.KEYCODE_MEDIA_PAUSE -> if (d) {
                player?.let { it.playWhenReady = !it.playWhenReady }
                mostrar()
            }
            else -> return super.dispatchKeyEvent(e)
        }
        return true
    }

    override fun onStop() {
        mano.removeCallbacksAndMessages(null)
        if (player != null) vista.player = null
        player?.release()
        player = null
        super.onStop()
    }
}
