package ar.untransporte

import java.text.Normalizer

/**
 * Busca lugares por nombre sin internet: estaciones de subte, tren y premetro del GTFS
 * y una lista corta de lugares conocidos del AMBA (coordenadas aproximadas, tomadas de OpenStreetMap).
 */
object Lugares {
    private val CONOCIDOS = listOf(
        "Obelisco" to (-34.6037 to -58.3816),
        "Plaza de Mayo, Casa Rosada" to (-34.6083 to -58.3712),
        "Congreso de la Nación" to (-34.6098 to -58.3925),
        "Teatro Colón" to (-34.6011 to -58.3833),
        "Puerto Madero, Puente de la Mujer" to (-34.6081 to -58.3654),
        "Reserva Ecológica Costanera Sur" to (-34.6135 to -58.3578),
        "Luna Park" to (-34.6024 to -58.3686),
        "Galerías Pacífico, calle Florida" to (-34.5990 to -58.3747),
        "Plaza Dorrego, San Telmo" to (-34.6206 to -58.3716),
        "Caminito, La Boca" to (-34.6393 to -58.3627),
        "Estadio La Bombonera (Boca)" to (-34.6356 to -58.3647),
        "Estadio Monumental (River)" to (-34.5453 to -58.4498),
        "Estadio Nuevo Gasómetro (San Lorenzo)" to (-34.6522 to -58.4402),
        "Estadio Tomás Ducó (Huracán)" to (-34.6436 to -58.3966),
        "Estadio José Amalfitani (Vélez)" to (-34.6355 to -58.5206),
        "Estadio Presidente Perón, El Cilindro (Racing)" to (-34.6677 to -58.3685),
        "Estadio Libertadores de América (Independiente)" to (-34.6703 to -58.3711),
        "Cementerio de la Recoleta" to (-34.5875 to -58.3934),
        "Facultad de Derecho (UBA)" to (-34.5830 to -58.3916),
        "Ciudad Universitaria (UBA)" to (-34.5418 to -58.4437),
        "MALBA" to (-34.5772 to -58.4033),
        "Planetario" to (-34.5697 to -58.4116),
        "Jardín Japonés" to (-34.5786 to -58.4093),
        "Rosedal, Bosques de Palermo" to (-34.5717 to -58.4180),
        "Hipódromo de Palermo" to (-34.5683 to -58.4282),
        "Plaza Italia" to (-34.5812 to -58.4210),
        "Plaza Serrano, Palermo Soho" to (-34.5886 to -58.4307),
        "Barrancas de Belgrano" to (-34.5615 to -58.4500),
        "Parque Centenario" to (-34.6067 to -58.4357),
        "Shopping Abasto" to (-34.6036 to -58.4108),
        "Shopping Alto Palermo" to (-34.5886 to -58.4105),
        "Shopping Unicenter" to (-34.5089 to -58.5229),
        "Hospital de Clínicas" to (-34.5990 to -58.4000),
        "Hospital Italiano" to (-34.6066 to -58.4254),
        "Hospital Garrahan" to (-34.6303 to -58.3918),
        "Aeroparque Jorge Newbery" to (-34.5592 to -58.4156),
        "Aeropuerto de Ezeiza" to (-34.8150 to -58.5348),
        "Terminal de Ómnibus de Retiro" to (-34.5893 to -58.3745),
        "Puerto de Frutos, Tigre" to (-34.4185 to -58.5850),
        "Catedral de La Plata" to (-34.9216 to -57.9545),
        "Basílica de Luján" to (-34.5636 to -59.1208),
    ).map { (n, c) -> Lugar(n, c.first, c.second, "⭐") }

    private val NOMBRE_MEDIO = mapOf("subte" to "Subte", "tren" to "Tren", "tranvia" to "Premetro")

    private var redIndexada: Red? = null
    private var estaciones: List<Lugar> = emptyList()

    /** Una entrada por estación (mismo nombre y medio), con las líneas que pasan. */
    private fun estaciones(red: Red): List<Lugar> {
        if (redIndexada === red) return estaciones
        val porClave = LinkedHashMap<String, Triple<Int, String, MutableSet<String>>>()
        for (r in red.recorridos) {
            if (r.tipo == "colectivo") continue
            for (p in r.paradas) {
                val clave = r.tipo + "|" + normalizar(red.nombre[p])
                porClave.getOrPut(clave) { Triple(p, r.tipo, sortedSetOf()) }.third += r.linea
            }
        }
        estaciones = porClave.values.map { (p, tipo, lineas) ->
            Lugar("${red.nombre[p]} · ${NOMBRE_MEDIO[tipo]} ${lineas.joinToString(", ")}",
                red.lat[p], red.lon[p], ICONO[tipo] ?: "🚉")
        }
        redIndexada = red
        return estaciones
    }

    /** Hasta 5 lugares cuyo nombre contiene todas las palabras buscadas (sin importar tildes ni mayúsculas). */
    fun buscar(texto: String, red: Red?): List<Lugar> {
        val palabras = normalizar(texto).split(' ').filter { it.isNotBlank() }
        if (palabras.isEmpty()) return emptyList()
        val candidatos = CONOCIDOS + (red?.let { estaciones(it) } ?: emptyList())
        return candidatos
            .map { it to normalizar(it.nombre) }
            .filter { (_, n) -> palabras.all { it in n } }
            .sortedBy { (_, n) -> if (n.startsWith(palabras[0])) 0 else 1 }
            .take(5).map { it.first }
    }

    fun normalizar(s: String) = Normalizer.normalize(s, Normalizer.Form.NFD)
        .replace(Regex("\\p{Mn}+"), "").lowercase().replace(Regex("[^a-z0-9 ]"), " ")
}
