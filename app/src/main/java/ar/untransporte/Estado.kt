package ar.untransporte

import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import org.maplibre.android.geometry.LatLng

enum class Campo { DESDE, HASTA }

/**
 * Todo lo que la pantalla muestra, en un solo lugar. Los composables leen y cambian esto;
 * así cada parte de la interfaz (búsqueda, resultados, detalle, mapa) vive en su propio archivo.
 */
class EstadoApp {
    var red by mutableStateOf<Red?>(null)
    var errorDatos by mutableStateOf<String?>(null)

    var origen by mutableStateOf<LatLng?>(null)
    var destino by mutableStateOf<LatLng?>(null)
    var textoDesde by mutableStateOf("")
    var textoHasta by mutableStateOf("")

    /** Campo para el que se muestran sugerencias de dirección. */
    var campoActivo by mutableStateOf<Campo?>(null)
    var sugerencias by mutableStateOf<List<Lugar>>(emptyList())
    var buscando by mutableStateOf(false)
    var aviso by mutableStateOf<String?>(null)

    /** Casa, Trabajo y recientes (Favoritos.kt). */
    var favoritos: Favoritos? = null

    /** Campo que completan los atajos y los recientes: el activo, o el primero vacío. */
    val campoAtajos get() = campoActivo ?: if (origen == null) Campo.DESDE else Campo.HASTA

    /** Lugar del último campo completado, para guardarlo como Casa o Trabajo. */
    val lugarActual: Lugar? get() = destino?.let { Lugar(textoHasta, it.latitude, it.longitude) }
        ?: origen?.let { Lugar(textoDesde, it.latitude, it.longitude) }

    /** Viaje abierto en detalle (null = lista de opciones). */
    var elegido by mutableStateOf<Viaje?>(null)

    /** Filtros de los resultados: medios permitidos, minutos máximos a pie por punta y orden. */
    var medios by mutableStateOf(MEDIOS)
    var maxCaminata by mutableStateOf(15)
    var orden by mutableStateOf(Orden.TIEMPO)

    val viajes: List<Viaje> by derivedStateOf {
        val r = red; val o = origen; val d = destino
        // El premetro (tranvía) va con el chip de subte.
        val tipos = if ("subte" in medios) medios + "tranvia" else medios
        if (r != null && o != null && d != null)
            r.buscar(o.latitude, o.longitude, d.latitude, d.longitude, maxCaminata.toDouble(), tipos, orden)
        else emptyList()
    }

    fun alternarMedio(m: String) {
        val nuevo = if (m in medios) medios - m else medios + m
        if (nuevo.isNotEmpty()) medios = nuevo  // al menos uno queda prendido
    }

    companion object {
        val MEDIOS = setOf("colectivo", "subte", "tren")
    }

    fun poner(campo: Campo, punto: LatLng, nombre: String) {
        if (campo == Campo.DESDE) { origen = punto; textoDesde = nombre } else { destino = punto; textoHasta = nombre }
        sugerencias = emptyList(); campoActivo = null; elegido = null; aviso = null
    }

    fun elegirLugar(l: Lugar) {
        if (l.icono !in listOf("🎯", "🏠", "💼")) favoritos?.agregarReciente(l)
        poner(campoAtajos, LatLng(l.lat, l.lon), l.nombre)
    }

    /** Mantener apretado el mapa: primero completa "Desde", después "Hasta"; si ya estaban los dos, cambia "Hasta". */
    fun tocarMapa(p: LatLng) = poner(if (origen == null) Campo.DESDE else Campo.HASTA, p, "Punto en el mapa")

    /** Botón ⇅: da vuelta el viaje. */
    fun invertir() {
        val o = origen; origen = destino; destino = o
        val t = textoDesde; textoDesde = textoHasta; textoHasta = t
        elegido = null; sugerencias = emptyList()
    }

    fun borrar(campo: Campo) {
        if (campo == Campo.DESDE) { origen = null; textoDesde = "" } else { destino = null; textoHasta = "" }
        elegido = null; sugerencias = emptyList(); aviso = null
    }
}
