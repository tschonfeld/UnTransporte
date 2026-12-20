package ar.untransporte

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import org.maplibre.android.camera.CameraPosition
import org.maplibre.android.camera.CameraUpdateFactory
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.geometry.LatLngBounds
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.maps.MapView
import org.maplibre.android.maps.Style
import org.maplibre.android.style.expressions.Expression
import org.maplibre.android.style.layers.CircleLayer
import org.maplibre.android.style.layers.LineLayer
import org.maplibre.android.style.layers.Property
import org.maplibre.android.style.layers.PropertyFactory.visibility
import org.maplibre.android.style.layers.SymbolLayer
import org.maplibre.android.style.layers.PropertyFactory.circleColor
import org.maplibre.android.style.layers.PropertyFactory.circleRadius
import org.maplibre.android.style.layers.PropertyFactory.circleStrokeColor
import org.maplibre.android.style.layers.PropertyFactory.circleStrokeWidth
import org.maplibre.android.style.layers.PropertyFactory.lineCap
import org.maplibre.android.style.layers.PropertyFactory.lineColor
import org.maplibre.android.style.layers.PropertyFactory.lineDasharray
import org.maplibre.android.style.layers.PropertyFactory.lineJoin
import org.maplibre.android.style.layers.PropertyFactory.lineWidth
import org.maplibre.android.style.sources.GeoJsonSource
import org.maplibre.geojson.Feature
import org.maplibre.geojson.FeatureCollection
import org.maplibre.geojson.Geometry
import org.maplibre.geojson.LineString
import org.maplibre.geojson.Point

/** Mapas gratuitos y sin clave de OpenFreeMap (datos de OpenStreetMap). La atribución la muestra MapLibre. */
const val ESTILO_CLARO = "https://tiles.openfreemap.org/styles/liberty"
const val ESTILO_OSCURO = "https://tiles.openfreemap.org/styles/dark"

/**
 * Mapa a pantalla completa con el viaje dibujado: [abajo] y [arriba] son lo que tapan el panel inferior
 * y la tarjeta de búsqueda, para que el viaje quede a la vista.
 */
@Composable
fun Mapa(vista: MapView, estado: EstadoApp, abajo: Dp, arriba: Dp) {
    val oscuro = isSystemInDarkTheme()
    val px = with(LocalDensity.current) { { d: Dp -> d.roundToPx() } }
    var mapa by remember { mutableStateOf<MapLibreMap?>(null) }
    var estilo by remember { mutableStateOf<Style?>(null) }

    LaunchedEffect(vista) {
        vista.getMapAsync { m ->
            m.cameraPosition = CameraPosition.Builder().target(LatLng(-34.6037, -58.3816)).zoom(11.0).build()  // Obelisco
            m.uiSettings.isTiltGesturesEnabled = false
            // Toque largo (como en Google Maps): un toque sin querer no cambia el viaje.
            m.addOnMapLongClickListener { p -> estado.tocarMapa(p); true }
            var reintento = false
            vista.addOnDidFailLoadingMapListener {
                // Si el estilo oscuro no carga, usar el claro.
                if (oscuro && !reintento) { reintento = true; m.setStyle(Style.Builder().fromUri(ESTILO_CLARO)) { estilo = prepararCapas(it) } }
            }
            m.setStyle(Style.Builder().fromUri(if (oscuro) ESTILO_OSCURO else ESTILO_CLARO)) { estilo = prepararCapas(it) }
            mapa = m
        }
    }

    AndroidView({ vista }, Modifier.fillMaxSize())

    // Logo, atribución y brújula, fuera de la tarjeta de búsqueda y del panel.
    LaunchedEffect(mapa, abajo, arriba) {
        val u = mapa?.uiSettings ?: return@LaunchedEffect
        u.setLogoMargins(px(12.dp), 0, 0, px(abajo + 8.dp))
        u.setAttributionMargins(px(96.dp), 0, 0, px(abajo + 8.dp))
        u.setCompassMargins(0, px(arriba + 8.dp), px(12.dp), 0)
    }

    val o = estado.origen; val d = estado.destino; val v = estado.elegido; val r = estado.red
    LaunchedEffect(estilo, o, d, v) {
        val m = mapa ?: return@LaunchedEffect
        val fuente = estilo?.getSourceAs<GeoJsonSource>("ruta") ?: return@LaunchedEffect
        val rasgos = ArrayList<Feature>()
        val enfoque = ArrayList<LatLng>()
        fun punto(p: LatLng) = Point.fromLngLat(p.longitude, p.latitude)
        fun rasgo(g: Geometry, clase: String, color: String? = null) = Feature.fromGeometry(g).also {
            it.addStringProperty("clase", clase); if (color != null) it.addStringProperty("color", color)
        }
        if (v != null && r != null) {
            val rec = v.recorrido
            val color = "#%06X".format(0xFFFFFF and colorDe(rec).toArgb())
            val tramo = (v.desde..v.hasta).map { LatLng(r.lat[rec.paradas[it]], r.lon[rec.paradas[it]]) }
            // Por las calles o vías si el GTFS trae la forma; si no, uniendo paradas.
            val calles = r.trazo(v).map { LatLng(it.first, it.second) }
            rasgos += rasgo(LineString.fromLngLats(calles.map(::punto)), "recorrido", color)
            tramo.drop(1).dropLast(1).forEach { rasgos += rasgo(punto(it), "parada", color) }
            rasgos += rasgo(punto(tramo.first()), "subebaja", color)
            rasgos += rasgo(punto(tramo.last()), "subebaja", color)
            if (o != null) rasgos += rasgo(LineString.fromLngLats(listOf(punto(o), punto(tramo.first()))), "caminata")
            if (d != null) rasgos += rasgo(LineString.fromLngLats(listOf(punto(tramo.last()), punto(d))), "caminata")
            enfoque += calles
        }
        if (o != null) { rasgos += rasgo(punto(o), "origen"); enfoque += o }
        if (d != null) { rasgos += rasgo(punto(d), "destino"); enfoque += d }
        fuente.setGeoJson(FeatureCollection.fromFeatures(rasgos))

        // Encuadrar lo que importa.
        try {
            when {
                enfoque.size >= 2 -> m.animateCamera(
                    CameraUpdateFactory.newLatLngBounds(
                        LatLngBounds.Builder().includes(enfoque).build(),
                        px(48.dp), px(arriba + 24.dp), px(48.dp), px(abajo + 24.dp),
                    ), 700,
                )
                enfoque.size == 1 -> m.animateCamera(CameraUpdateFactory.newLatLngZoom(enfoque[0], 15.0), 700)
            }
        } catch (e: Exception) { /* puntos iguales: dejar la cámara como está */ }
    }
}

/** Fuente "ruta" y sus capas: caminata punteada, recorrido con borde blanco y marcadores de colores. */
private fun prepararCapas(s: Style): Style {
    if (s.getSource("ruta") != null) return s
    // Mapa limpio: sin hospitales, escuelas, negocios, etc. Solo quedan las estaciones (capas "transit").
    s.layers.filterIsInstance<SymbolLayer>()
        .filter { it.sourceLayer == "poi" && "transit" !in it.id }
        .forEach { it.setProperties(visibility(Property.NONE)) }
    s.addSource(GeoJsonSource("ruta"))
    fun clase(c: String) = Expression.eq(Expression.get("clase"), c)
    val colorLinea = Expression.toColor(Expression.get("color"))
    s.addLayer(LineLayer("caminata", "ruta").withProperties(
        lineColor("#8A939E"), lineWidth(5f), lineCap(Property.LINE_CAP_ROUND), lineDasharray(arrayOf(0f, 2f)),
    ).withFilter(clase("caminata")))
    s.addLayer(LineLayer("recorrido-borde", "ruta").withProperties(
        lineColor("#FFFFFF"), lineWidth(10f), lineCap(Property.LINE_CAP_ROUND), lineJoin(Property.LINE_JOIN_ROUND),
    ).withFilter(clase("recorrido")))
    s.addLayer(LineLayer("recorrido", "ruta").withProperties(
        lineColor(colorLinea), lineWidth(6f), lineCap(Property.LINE_CAP_ROUND), lineJoin(Property.LINE_JOIN_ROUND),
    ).withFilter(clase("recorrido")))
    s.addLayer(CircleLayer("paradas", "ruta").withProperties(
        circleRadius(3.5f), circleColor("#FFFFFF"), circleStrokeColor(colorLinea), circleStrokeWidth(2f),
    ).withFilter(clase("parada")))
    s.addLayer(CircleLayer("subebaja", "ruta").withProperties(
        circleRadius(7f), circleColor("#FFFFFF"), circleStrokeColor(colorLinea), circleStrokeWidth(4f),
    ).withFilter(clase("subebaja")))
    s.addLayer(CircleLayer("origen", "ruta").withProperties(
        circleRadius(8f), circleColor("#%06X".format(0xFFFFFF and COLOR_ORIGEN.toArgb())),
        circleStrokeColor("#FFFFFF"), circleStrokeWidth(3f),
    ).withFilter(clase("origen")))
    s.addLayer(CircleLayer("destino", "ruta").withProperties(
        circleRadius(10f), circleColor("#%06X".format(0xFFFFFF and COLOR_DESTINO.toArgb())),
        circleStrokeColor("#FFFFFF"), circleStrokeWidth(3f),
    ).withFilter(clase("destino")))
    return s
}
