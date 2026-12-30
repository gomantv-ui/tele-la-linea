package com.gomantv.telelalinea

import android.content.Context
import android.graphics.Color
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

/** Un canal. Si [app] tiene valor, se abre en la app oficial; si no, en nuestro reproductor. */
class Canal(val nombre: String, val url: String, val app: String?, val color: Int)

class Fila(val titulo: String, val canales: List<Canal>)

/** Lista por la que se cambia de canal con arriba y abajo. */
object Sesion {
    var lista: List<Canal> = emptyList()
    var pos = 0
}

object Datos {
    private const val REMOTO =
        "https://raw.githubusercontent.com/gomantv-ui/tele-la-linea/main/app/src/main/assets/canales.json"
    private const val COPIA = "canales.json"

    private fun leer(texto: String): List<Fila> {
        val filas = JSONObject(texto).getJSONArray("filas")
        return (0 until filas.length()).map { i ->
            val f = filas.getJSONObject(i)
            val cs = f.getJSONArray("canales")
            Fila(f.getString("titulo"), (0 until cs.length()).map { k ->
                val c = cs.getJSONObject(k)
                val nombre = c.getString("n")
                val color = if (c.has("c")) Color.parseColor(c.getString("c")) else colorDe(nombre)
                Canal(nombre, c.getString("u"), if (c.has("app")) c.getString("app") else null, color)
            })
        }.filter { it.canales.isNotEmpty() }
    }

    private fun colorDe(nombre: String): Int {
        val h = ((nombre.hashCode() % 360) + 360) % 360
        return Color.HSVToColor(floatArrayOf(h.toFloat(), 0.62f, 0.62f))
    }

    fun cargar(ctx: Context): List<Fila> {
        try {
            val f = File(ctx.filesDir, COPIA)
            // Tras actualizar la app manda la lista que trae dentro.
            val instalada = ctx.packageManager.getPackageInfo(ctx.packageName, 0).lastUpdateTime
            if (f.exists() && f.lastModified() > instalada) return leer(f.readText())
        } catch (_: Exception) {
        }
        return leer(ctx.assets.open(COPIA).bufferedReader().use { it.readText() })
    }

    /** Baja la lista del repositorio. Devuelve null si no hay cambios o falla. */
    fun actualizar(ctx: Context): List<Fila>? = try {
        val con = URL(REMOTO).openConnection() as HttpURLConnection
        con.connectTimeout = 8000
        con.readTimeout = 8000
        val texto = con.inputStream.bufferedReader().use { it.readText() }
        val filas = leer(texto)
        val f = File(ctx.filesDir, COPIA)
        val antes = if (f.exists()) f.readText()
        else ctx.assets.open(COPIA).bufferedReader().use { it.readText() }
        if (filas.isEmpty() || texto == antes) null
        else {
            f.writeText(texto)
            filas
        }
    } catch (_: Exception) {
        null
    }

    private fun prefs(ctx: Context) = ctx.getSharedPreferences("tele", Context.MODE_PRIVATE)

    fun nombres(ctx: Context, clave: String): List<String> = try {
        val a = JSONArray(prefs(ctx).getString(clave, "[]"))
        (0 until a.length()).map { a.getString(it) }
    } catch (_: Exception) {
        emptyList()
    }

    private fun guardar(ctx: Context, clave: String, l: List<String>) {
        prefs(ctx).edit().putString(clave, JSONArray(l).toString()).apply()
    }

    fun esFavorito(ctx: Context, c: Canal) = nombres(ctx, "favoritos").contains(c.nombre)

    fun cambiarFavorito(ctx: Context, c: Canal): Boolean {
        val l = nombres(ctx, "favoritos").toMutableList()
        val nuevo = !l.remove(c.nombre)
        if (nuevo) l.add(c.nombre)
        guardar(ctx, "favoritos", l)
        return nuevo
    }

    fun visto(ctx: Context, c: Canal) {
        val l = nombres(ctx, "vistos").toMutableList()
        l.remove(c.nombre)
        l.add(0, c.nombre)
        guardar(ctx, "vistos", l.take(10))
    }

    /** Pone delante las filas personales: Favoritos y Vistos hace poco. */
    fun conPersonales(ctx: Context, base: List<Fila>): List<Fila> {
        val todos = base.flatMap { it.canales }.associateBy { it.nombre }
        val out = ArrayList<Fila>()
        val fav = nombres(ctx, "favoritos").mapNotNull { todos[it] }
        val vis = nombres(ctx, "vistos").mapNotNull { todos[it] }
        if (fav.isNotEmpty()) out.add(Fila("Favoritos", fav))
        if (vis.isNotEmpty()) out.add(Fila("Vistos hace poco", vis))
        out.addAll(base)
        return out
    }
}
