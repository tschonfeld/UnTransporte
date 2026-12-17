package ar.untransporte

import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import org.json.JSONObject

/** Una dirección, estación o lugar conocido. El ícono se muestra en las listas. */
class Lugar(val nombre: String, val lat: Double, val lon: Double, val icono: String = "📍")

/**
 * Busca direcciones del AMBA con la API Georef del Estado argentino (gratis, sin clave):
 * https://www.argentina.gob.ar/georef . Acepta "Corrientes 1000" o "Corrientes y Callao".
 * Llamar fuera del hilo principal.
 */
object Buscador {
    private const val API = "https://apis.datos.gob.ar/georef/api/v2.0/direcciones"

    fun buscar(texto: String): List<Lugar> {
        val q = URLEncoder.encode(texto.trim(), "UTF-8")
        // 02 = Ciudad de Buenos Aires, 06 = Provincia de Buenos Aires
        return listOf("02", "06").flatMap { prov ->
            val url = URL("$API?direccion=$q&provincia=$prov&max=10&campos=nomenclatura,ubicacion")
            val con = url.openConnection() as HttpURLConnection
            con.setRequestProperty("User-Agent", "UnTransporte (github.com/tschonfeld/UnTransporte)")
            con.connectTimeout = 10_000; con.readTimeout = 15_000
            val json = JSONObject(con.inputStream.bufferedReader().use { it.readText() })
            val dirs = json.getJSONArray("direcciones")
            (0 until dirs.length()).mapNotNull { i ->
                val d = dirs.getJSONObject(i)
                val u = d.getJSONObject("ubicacion")
                if (u.isNull("lat")) return@mapNotNull null
                val lat = u.getDouble("lat"); val lon = u.getDouble("lon")
                if (lat !in -35.3..-34.1 || lon !in -59.3..-57.7) return@mapNotNull null  // fuera del AMBA
                Lugar(d.getString("nomenclatura").replace("Ciudad Autónoma de Buenos Aires", "CABA"), lat, lon)
            }
        }.take(6)
    }
}
