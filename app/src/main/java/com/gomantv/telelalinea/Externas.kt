package com.gomantv.telelalinea

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.widget.Toast

/** Abre los canales que solo se ven en la app oficial de la cadena. */
object Externas {
    private val etiquetas = mapOf(
        "atresplayer" to listOf("atresplayer"),
        "mediaset" to listOf("mediaset infinity", "infinity", "mitele"),
        "rtve" to listOf("rtve play", "rtve"),
        "youtube" to listOf("youtube")
    )

    fun nombreDe(app: String) = when (app) {
        "atresplayer" -> "atresplayer"
        "mediaset" -> "Mediaset Infinity"
        "rtve" -> "RTVE Play"
        else -> "YouTube"
    }

    private fun paquete(a: Activity, app: String): String? {
        val pm = a.packageManager
        val apps = listOf(Intent.CATEGORY_LEANBACK_LAUNCHER, Intent.CATEGORY_LAUNCHER).flatMap {
            pm.queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(it), 0)
        }.map { it.loadLabel(pm).toString().lowercase() to it.activityInfo.packageName }
        val buscadas = etiquetas[app] ?: return null
        for (e in buscadas) apps.firstOrNull { it.first == e }?.let { return it.second }
        for (e in buscadas) apps.firstOrNull { it.first.contains(e) }?.let { return it.second }
        return null
    }

    private fun probar(a: Activity, i: Intent?): Boolean {
        if (i == null) return false
        return try {
            a.startActivity(i)
            true
        } catch (_: Exception) {
            false
        }
    }

    fun abrir(a: Activity, c: Canal) {
        val app = c.app ?: return
        val pkg = paquete(a, app)
        if (pkg != null) {
            val pm = a.packageManager
            if (probar(a, Intent(Intent.ACTION_VIEW, Uri.parse(c.url)).setPackage(pkg))) return
            if (probar(a, pm.getLeanbackLaunchIntentForPackage(pkg))) return
            if (probar(a, pm.getLaunchIntentForPackage(pkg))) return
        }
        val n = nombreDe(app)
        Toast.makeText(a, "Para ver ${c.nombre} instala la app $n", Toast.LENGTH_LONG).show()
        val q = Uri.encode(n)
        if (probar(a, Intent(Intent.ACTION_VIEW, Uri.parse("market://search?q=$q&c=apps")))) return
        probar(a, Intent(Intent.ACTION_VIEW, Uri.parse("amzn://apps/android?s=$q")))
    }
}
