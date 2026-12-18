package ar.untransporte

import android.content.Context
import android.content.Intent
import android.net.Uri

/** Acciones que salen de la app: compartir el viaje y abrir la caminata en otra app de mapas. */
object Acciones {

    /** Texto del viaje para mandar por WhatsApp u otra app. */
    fun texto(v: Viaje, r: Red): String {
        val rec = v.recorrido
        val sube = rec.paradas[v.desde]
        val baja = rec.paradas[v.hasta]
        return "${ICONO[rec.tipo] ?: ""} ${rec.tipo.replaceFirstChar { it.uppercase() }} ${rec.linea} hacia ${rec.destino}\n" +
            "Subí en ${r.nombre[sube]} y bajá en ${r.nombre[baja]}.\n" +
            "Unos ${v.total} min en total (${v.caminata} a pie, ~${v.espera} de espera, ${v.enViaje} arriba).\n" +
            "Parada para subir: https://maps.google.com/?q=${r.lat[sube]},${r.lon[sube]}\n" +
            "— Un Transporte"
    }

    /** Abre el menú de compartir de Android (WhatsApp, Telegram, mail…). */
    fun compartir(context: Context, v: Viaje, r: Red) {
        val envio = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, texto(v, r))
        context.startActivity(Intent.createChooser(envio, "Compartir viaje"))
    }

    /**
     * Abre la caminata entre dos puntos en Google Maps (o en el navegador si no está instalado).
     * Es un enlace universal de Google Maps: no necesita clave.
     */
    fun caminar(context: Context, deLat: Double, deLon: Double, aLat: Double, aLon: Double) {
        val uri = Uri.parse(
            "https://www.google.com/maps/dir/?api=1&origin=$deLat,$deLon" +
                "&destination=$aLat,$aLon&travelmode=walking"
        )
        try {
            context.startActivity(Intent(Intent.ACTION_VIEW, uri))
        } catch (e: Exception) {
            // Sin Google Maps ni navegador: probá con cualquier app de mapas (geo:).
            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("geo:$aLat,$aLon?q=$aLat,$aLon")))
        }
    }
}
