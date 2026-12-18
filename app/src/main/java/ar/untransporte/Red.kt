package ar.untransporte

import java.io.InputStream
import kotlin.math.cos

/** Un recorrido: una línea en un sentido (o ramal), con sus paradas en orden y minutos desde la primera. */
class Recorrido(
    val tipo: String, val linea: String, val destino: String, val paradas: IntArray, val minutos: IntArray,
    val forma: Int = -1,  // dibujo por las calles (índice en Red.formas), -1 si el GTFS no lo trae
)

/** Una opción de viaje: subir en paradas[desde] y bajar en paradas[hasta] del recorrido. */
class Viaje(
    val recorrido: Recorrido, val desde: Int, val hasta: Int,
    val caminata: Int, val espera: Int, val enViaje: Int,
) {
    val total get() = caminata + espera + enViaje
}

/** Cómo ordenar las opciones. */
enum class Orden { TIEMPO, CAMINATA }

class Red(
    val lat: DoubleArray, val lon: DoubleArray, val nombre: Array<String>, val recorridos: List<Recorrido>,
    private val formas: List<String> = emptyList(),
    val fechas: Map<String, String> = emptyMap(),  // de qué fecha son los datos de cada medio
) {

    /** Minutos caminando en línea recta, x1.3 por las cuadras, a 80 m/min (4,8 km/h). */
    fun caminar(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
        val dx = (lon2 - lon1) * 111_320 * cos(Math.toRadians(lat1))
        val dy = (lat2 - lat1) * 110_540
        return Math.sqrt(dx * dx + dy * dy) * 1.3 / 80
    }

    /**
     * Busca viajes de un solo medio entre origen y destino.
     * maxCaminata: minutos máximos a pie en cada punta. tipos: medios permitidos (null = todos).
     */
    fun buscar(
        oLat: Double, oLon: Double, dLat: Double, dLon: Double,
        maxCaminata: Double = 15.0, tipos: Set<String>? = null, orden: Orden = Orden.TIEMPO,
    ): List<Viaje> {
        val n = lat.size
        val aPie = FloatArray(n) { Float.MAX_VALUE }   // minutos desde el origen a cada parada cercana
        val aPieD = FloatArray(n) { Float.MAX_VALUE }  // minutos desde cada parada cercana al destino
        for (i in 0 until n) {
            val o = caminar(oLat, oLon, lat[i], lon[i]); if (o <= maxCaminata) aPie[i] = o.toFloat()
            val d = caminar(lat[i], lon[i], dLat, dLon); if (d <= maxCaminata) aPieD[i] = d.toFloat()
        }
        val criterio = comparador(orden)
        val mejores = HashMap<String, Viaje>()  // el mejor por línea
        for (r in recorridos) {
            if (tipos != null && r.tipo !in tipos) continue
            // Una pasada: la mejor subida hasta acá (caminata - minuto de paso) y probar bajar en cada parada.
            var mejorSubida = Float.MAX_VALUE
            var desde = -1
            for (k in r.paradas.indices) {
                val p = r.paradas[k]
                if (desde >= 0 && aPieD[p] != Float.MAX_VALUE && r.minutos[k] > r.minutos[desde]) {
                    val caminata = (aPie[r.paradas[desde]] + aPieD[p]).toInt()
                    val v = Viaje(r, desde, k, caminata, ESPERA[r.tipo] ?: 8, r.minutos[k] - r.minutos[desde])
                    val clave = r.tipo + r.linea
                    val actual = mejores[clave]
                    if (actual == null || criterio.compare(v, actual) < 0) mejores[clave] = v
                }
                val subida = aPie[p] - r.minutos[k]
                if (aPie[p] != Float.MAX_VALUE && subida < mejorSubida) { mejorSubida = subida; desde = k }
            }
        }
        return mejores.values.sortedWith(criterio).take(30)
    }

    /**
     * Puntos (lat, lon) para dibujar el tramo del viaje siguiendo las calles o vías.
     * Si el recorrido no tiene forma, o no cuadra con las paradas, une las paradas en línea recta.
     */
    fun trazo(v: Viaje): List<Pair<Double, Double>> {
        val r = v.recorrido
        val paradas = (v.desde..v.hasta).map { lat[r.paradas[it]] to lon[r.paradas[it]] }
        val puntos = formas.getOrNull(r.forma)?.let { decodificar(it) } ?: return paradas
        val (sLat, sLon) = paradas.first()
        val (bLat, bLon) = paradas.last()
        val i = puntos.indices.minByOrNull { metros(puntos[it], sLat, sLon) } ?: return paradas
        val j = (i until puntos.size).minByOrNull { metros(puntos[it], bLat, bLon) } ?: return paradas
        // Si la forma pasa a más de 300 m de la subida o la bajada, no es confiable.
        if (j <= i || metros(puntos[i], sLat, sLon) > 300 || metros(puntos[j], bLat, bLon) > 300) return paradas
        return listOf(paradas.first()) + puntos.subList(i, j + 1) + listOf(paradas.last())
    }

    private fun metros(p: Pair<Double, Double>, lat2: Double, lon2: Double) =
        caminar(p.first, p.second, lat2, lon2) * 80 / 1.3

    companion object {
        /** Espera promedio estimada por medio, en minutos (el GTFS no trae frecuencias confiables). */
        val ESPERA = mapOf("colectivo" to 8, "subte" to 4, "tren" to 10)

        fun comparador(orden: Orden): Comparator<Viaje> = when (orden) {
            Orden.TIEMPO -> compareBy<Viaje>({ it.total }, { it.caminata })
            Orden.CAMINATA -> compareBy<Viaje>({ it.caminata }, { it.total })
        }

        /** Forma guardada como enteros en 1/100000 de grado: el primer punto entero y los demás como diferencia. */
        fun decodificar(texto: String): List<Pair<Double, Double>> {
            val v = texto.split(',').map { it.toInt() }
            val res = ArrayList<Pair<Double, Double>>(v.size / 2)
            var a = 0; var b = 0
            for (k in 0 until v.size - 1 step 2) {
                a += v[k]; b += v[k + 1]
                res += a / 1e5 to b / 1e5
            }
            return res
        }

        fun cargar(entrada: InputStream): Red {
            val lat = ArrayList<Double>(); val lon = ArrayList<Double>(); val nombre = ArrayList<String>()
            val recorridos = ArrayList<Recorrido>(); val formas = ArrayList<String>()
            val fechas = HashMap<String, String>()
            entrada.bufferedReader().forEachLine { l ->
                val c = l.split(';')
                when (c[0]) {
                    "S" -> { lat += c[1].toDouble(); lon += c[2].toDouble(); nombre += c[3] }
                    "D" -> formas += c[1]  // se decodifica recién al dibujar
                    "F" -> if (c.size > 2) fechas[c[1]] = c[2]
                    "P" -> recorridos += Recorrido(c[1], c[2], c[3],
                        c[4].split(',').map { it.toInt() }.toIntArray(),
                        c[5].split(',').map { it.toInt() }.toIntArray(),
                        c.getOrNull(6)?.toIntOrNull() ?: -1)
                }
            }
            return Red(lat.toDoubleArray(), lon.toDoubleArray(), nombre.toTypedArray(), recorridos, formas, fechas)
        }
    }
}
