package ar.untransporte

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.maplibre.android.MapLibre
import org.maplibre.android.annotations.MarkerOptions
import org.maplibre.android.annotations.PolylineOptions
import org.maplibre.android.camera.CameraPosition
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.maps.MapView

/** Mapa gratuito y sin clave: OpenFreeMap (datos de OpenStreetMap). La atribución la muestra MapLibre. */
const val ESTILO = "https://tiles.openfreemap.org/styles/liberty"

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        MapLibre.getInstance(this)
        val vista = MapView(this)
        vista.onCreate(savedInstanceState)
        lifecycle.addObserver(LifecycleEventObserver { _, e ->
            when (e) {
                Lifecycle.Event.ON_START -> vista.onStart()
                Lifecycle.Event.ON_RESUME -> vista.onResume()
                Lifecycle.Event.ON_PAUSE -> vista.onPause()
                Lifecycle.Event.ON_STOP -> vista.onStop()
                Lifecycle.Event.ON_DESTROY -> vista.onDestroy()
                else -> {}
            }
        })
        setContent { MaterialTheme { Surface { Pantalla(vista) } } }
    }
}
val ICONO = mapOf("colectivo" to "🚌", "subte" to "🚇", "tren" to "🚆", "tranvia" to "🚋")

@Composable
fun Pantalla(vista: MapView) {
    val context = LocalContext.current
    var red by remember { mutableStateOf<Red?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(Unit) {
        try {
            red = withContext(Dispatchers.IO) { context.assets.open("lineas.txt").use { Red.cargar(it) } }
        } catch (e: Exception) {
            error = "No pude leer assets/lineas.txt. Corré herramientas/preparar_datos.py (ver LEEME.md)."
        }
    }
    var origen by remember { mutableStateOf<LatLng?>(null) }
    var destino by remember { mutableStateOf<LatLng?>(null) }
    var elegido by remember { mutableStateOf<Viaje?>(null) }
    val r = red
    val o = origen
    val d = destino
    val viajes = remember(r, o, d) {
        if (r != null && o != null && d != null) r.buscar(o.latitude, o.longitude, d.latitude, d.longitude) else emptyList()
    }
    var mapa by remember { mutableStateOf<MapLibreMap?>(null) }
    LaunchedEffect(vista) {
        vista.getMapAsync { m ->
            m.setStyle(ESTILO)
            m.cameraPosition = CameraPosition.Builder().target(LatLng(-34.6037, -58.3816)).zoom(11.0).build()  // Obelisco
            m.addOnMapClickListener { p ->
                if (origen == null || destino != null) { origen = p; destino = null } else destino = p
                elegido = null
                true
            }
            mapa = m
        }
    }
    fun punto(p: Int) = LatLng(r!!.lat[p], r.lon[p])

    Column(Modifier.fillMaxSize().safeDrawingPadding()) {
        AndroidView({ vista }, Modifier.weight(1f).fillMaxWidth())
        LaunchedEffect(mapa, o, d, elegido) {
            val m = mapa ?: return@LaunchedEffect
            m.clear()
            o?.let { m.addMarker(MarkerOptions().position(it).title("Origen")) }
            d?.let { m.addMarker(MarkerOptions().position(it).title("Destino")) }
            elegido?.let { v ->
                val tramo = (v.desde..v.hasta).map { punto(v.recorrido.paradas[it]) }
                m.addPolyline(PolylineOptions().addAll(tramo).color(Color.rgb(0x15, 0x65, 0xC0)).width(6f))
                m.addPolyline(PolylineOptions().add(o!!, tramo.first()).color(Color.GRAY).width(2f))
                m.addPolyline(PolylineOptions().add(tramo.last(), d!!).color(Color.GRAY).width(2f))
            }
        }
        val texto = when {
            error != null -> error!!
            r == null -> "Cargando líneas…"
            o == null -> "Tocá el mapa para marcar el origen."
            d == null -> "Ahora tocá el destino."
            viajes.isEmpty() -> "No encontré una sola línea que te lleve (caminando hasta 15 min en cada punta)."
            else -> "A pie directo: ${r.caminar(o.latitude, o.longitude, d.latitude, d.longitude).toInt()} min. " +
                "Tocá una opción para verla. Tocá el mapa para empezar de nuevo."
        }
        Text(texto, Modifier.padding(12.dp), style = MaterialTheme.typography.bodyMedium)
        LazyColumn(Modifier.weight(1f)) {
            items(viajes) { v ->
                val rec = v.recorrido
                ListItem(
                    headlineContent = { Text("${ICONO[rec.tipo] ?: ""} ${rec.linea}  →  ${rec.destino}") },
                    supportingContent = {
                        Text("${v.total} min: caminás ${v.caminata}, esperás ~${v.espera}, viajás ${v.enViaje}\n" +
                            "Subí en ${r!!.nombre[rec.paradas[v.desde]]}, bajá en ${r.nombre[rec.paradas[v.hasta]]}")
                    },
                    modifier = Modifier.clickable { elegido = v },
                )
            }
        }
    }
}
