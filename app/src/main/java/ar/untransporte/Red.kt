package ar.untransporte

import java.io.InputStream
import kotlin.math.cos

/** Un recorrido: una línea en un sentido (o ramal), con sus paradas en orden y minutos desde la primera. */
class Recorrido(val tipo: String, val linea: String, val destino: String, val paradas: IntArray, val minutos: IntArray)

/** Una opción de viaje: subir en paradas[desde] y bajar en paradas[hasta] del recorrido. */
class Viaje(
    val recorrido: Recorrido, val desde: Int, val hasta: Int,
    val caminata: Int, val espera: Int, val enViaje: Int,
) {
    val total get() = caminata + espera + enViaje
}

class Red(
    val lat: DoubleArray, val lon: DoubleArray, val nombre: Array<String>, val recorridos: List<Recorrido>,
    /** Fecha de los datos por medio ("colectivo" -> "20190301"), de las líneas F de lineas.txt. */
    val fechas: Map<String, String> = emptyMap(),
) {

    /** Minutos caminando en línea recta, x1.3 por las cuadras, a 80 m/min (4,8 km/h). */
    fun caminar(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
        val dx = (lon2 - lon1) * 111_320 * cos(Math.toRadians(lat1))
        val dy = (lat2 - lat1) * 110_540
        return Math.sqrt(dx * dx + dy * dy) * 1.3 / 80
    }

    /** Busca viajes de un solo medio entre origen y destino, ordenados por tiempo total. */
    fun buscar(oLat: Double, oLon: Double, dLat: Double, dLon: Double, maxCaminata: Double = 15.0): List<Viaje> {
        val n = lat.size
        val aPie = FloatArray(n) { Float.MAX_VALUE }   // minutos desde el origen a cada parada cercana
        val aPieD = FloatArray(n) { Float.MAX_VALUE }  // minutos desde cada parada cercana al destino
        for (i in 0 until n) {
            val o = caminar(oLat, oLon, lat[i], lon[i]); if (o <= maxCaminata) aPie[i] = o.toFloat()
            val d = caminar(lat[i], lon[i], dLat, dLon); if (d <= maxCaminata) aPieD[i] = d.toFloat()
        }
        val mejores = HashMap<String, Viaje>()  // el mejor por línea
        for (r in recorridos) {
            // Una pasada: la mejor subida hasta acá (caminata - minuto de paso) y probar bajar en cada parada.
            var mejorSubida = Float.MAX_VALUE
            var desde = -1
            for (k in r.paradas.indices) {
                val p = r.paradas[k]
                if (desde >= 0 && aPieD[p] != Float.MAX_VALUE && r.minutos[k] > r.minutos[desde]) {
                    val caminata = (aPie[r.paradas[desde]] + aPieD[p]).toInt()
                    val v = Viaje(r, desde, k, caminata, ESPERA[r.tipo] ?: 8, r.minutos[k] - r.minutos[desde])
                    val clave = r.tipo + r.linea
                    if (v.total < (mejores[clave]?.total ?: Int.MAX_VALUE)) mejores[clave] = v
                }
                val subida = aPie[p] - r.minutos[k]
                if (aPie[p] != Float.MAX_VALUE && subida < mejorSubida) { mejorSubida = subida; desde = k }
            }
        }
        return mejores.values.sortedBy { it.total }.take(30)
    }

    companion object {
        /** Espera promedio estimada por medio, en minutos (el GTFS no trae frecuencias confiables). */
        val ESPERA = mapOf("colectivo" to 8, "subte" to 4, "tren" to 10)

        fun cargar(entrada: InputStream): Red {
            val lat = ArrayList<Double>(); val lon = ArrayList<Double>(); val nombre = ArrayList<String>()
            val recorridos = ArrayList<Recorrido>()
            val fechas = HashMap<String, String>()
            entrada.bufferedReader().forEachLine { l ->
                val c = l.split(';')
                when (c[0]) {
                    "F" -> fechas[c[1]] = c[2]
                    "S" -> { lat += c[1].toDouble(); lon += c[2].toDouble(); nombre += c[3] }
                    "P" -> recorridos += Recorrido(c[1], c[2], c[3],
                        c[4].split(',').map { it.toInt() }.toIntArray(),
                        c[5].split(',').map { it.toInt() }.toIntArray())
                }
            }
            return Red(lat.toDoubleArray(), lon.toDoubleArray(), nombre.toTypedArray(), recorridos, fechas)
        }
    }
}
