package ar.untransporte

import android.graphics.Color as ColorAndroid
import androidx.compose.ui.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.sp
import androidx.compose.ui.platform.LocalFocusManager
import kotlinx.coroutines.launch
import org.maplibre.android.camera.CameraUpdateFactory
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
        setContent { MaterialTheme(colorScheme = COLORES) { Surface { Pantalla(vista) } } }
    }
}
// Colores inspirados en la bandera: celeste, blanco y el amarillo del sol.
val CELESTE = Color(0xFF4A90C8)
val CELESTE_CLARO = Color(0xFFDCEBF7)
val SOL = Color(0xFFF6B40E)
val COLORES = lightColorScheme(
    primary = CELESTE, onPrimary = Color.White,
    primaryContainer = CELESTE_CLARO, onPrimaryContainer = Color(0xFF0B3556),
    secondary = SOL, onSecondary = Color(0xFF3A2A00),
    background = Color.White, surface = Color.White,
)

val ICONO = mapOf("colectivo" to "🚌", "subte" to "🚇", "tren" to "🚆", "tranvia" to "🚋")
val COLOR_MEDIO = mapOf(
    "colectivo" to Color(0xFF2E7D32), "subte" to Color(0xFFC62828),
    "tren" to Color(0xFF6A1B9A), "tranvia" to Color(0xFFEF6C00),
)

/** Un campo de dirección (Desde / Hasta) con su búsqueda. */
@Composable
fun CampoDireccion(
    etiqueta: String, texto: String, onTexto: (String) -> Unit,
    onBuscar: () -> Unit, activo: Boolean,
) {
    OutlinedTextField(
        value = texto, onValueChange = onTexto,
        label = { Text(etiqueta) },
        placeholder = { Text("Ej.: Corrientes 1000 o Corrientes y Callao") },
        singleLine = true,
        shape = RoundedCornerShape(14.dp),
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        keyboardActions = KeyboardActions(onSearch = { onBuscar() }),
        trailingIcon = { Text("🔎", Modifier.clickable { onBuscar() }.padding(12.dp)) },
        modifier = Modifier.fillMaxWidth(),
    )
}

@Composable
fun Pantalla(vista: MapView) {
    val context = LocalContext.current
    val alcance = rememberCoroutineScope()
    val foco = LocalFocusManager.current
    var red by remember { mutableStateOf<Red?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(Unit) {
        try {
            red = withContext(Dispatchers.IO) { context.assets.open("lineas.txt").use { Red.cargar(it) } }
        } catch (e: Exception) {
            error = "No pude leer los datos de líneas."
        }
    }
    var origen by remember { mutableStateOf<LatLng?>(null) }
    var destino by remember { mutableStateOf<LatLng?>(null) }
    var elegido by remember { mutableStateOf<Viaje?>(null) }
    var textoDesde by remember { mutableStateOf("") }
    var textoHasta by remember { mutableStateOf("") }
    var buscandoPara by remember { mutableStateOf<String?>(null) }   // "desde" o "hasta"
    var sugerencias by remember { mutableStateOf<List<Lugar>>(emptyList()) }
    var cargando by remember { mutableStateOf(false) }
    var aviso by remember { mutableStateOf<String?>(null) }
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
                if (origen == null || destino != null) {
                    origen = p; destino = null; textoDesde = "Punto en el mapa"; textoHasta = ""
                } else { destino = p; textoHasta = "Punto en el mapa" }
                elegido = null; sugerencias = emptyList(); aviso = null
                true
            }
            mapa = m
        }
    }
    fun punto(p: Int) = LatLng(r!!.lat[p], r.lon[p])
    fun buscar(campo: String) {
        val texto = if (campo == "desde") textoDesde else textoHasta
        if (texto.isBlank()) return
        foco.clearFocus()
        buscandoPara = campo; cargando = true; aviso = null; sugerencias = emptyList()
        alcance.launch {
            try {
                sugerencias = withContext(Dispatchers.IO) { Buscador.buscar(texto) }
                if (sugerencias.isEmpty()) aviso = "No encontré esa dirección en el AMBA. Probá con calle y altura, o calle y esquina."
            } catch (e: Exception) {
                aviso = "No pude buscar (¿hay internet?). También podés tocar el mapa."
            }
            cargando = false
        }
    }
    fun elegirLugar(l: Lugar) {
        val p = LatLng(l.lat, l.lon)
        if (buscandoPara == "desde") { origen = p; textoDesde = l.nombre } else { destino = p; textoHasta = l.nombre }
        sugerencias = emptyList(); elegido = null; aviso = null
        mapa?.animateCamera(CameraUpdateFactory.newLatLngZoom(p, 14.0))
    }

    Column(Modifier.fillMaxSize().safeDrawingPadding()) {
        // Encabezado con los dos buscadores
        Column(
            Modifier.fillMaxWidth().background(CELESTE_CLARO).padding(horizontal = 12.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text("Un Transporte", fontWeight = FontWeight.Bold, fontSize = 20.sp, color = Color(0xFF0B3556))
            CampoDireccion("Desde", textoDesde, { textoDesde = it }, { buscar("desde") }, buscandoPara == "desde")
            CampoDireccion("Hasta", textoHasta, { textoHasta = it }, { buscar("hasta") }, buscandoPara == "hasta")
        }
        if (cargando) LinearProgressIndicator(Modifier.fillMaxWidth(), color = SOL)

        AndroidView({ vista }, Modifier.weight(1f).fillMaxWidth())
        LaunchedEffect(mapa, o, d, elegido) {
            val m = mapa ?: return@LaunchedEffect
            m.clear()
            o?.let { m.addMarker(MarkerOptions().position(it).title("Desde")) }
            d?.let { m.addMarker(MarkerOptions().position(it).title("Hasta")) }
            elegido?.let { v ->
                val tramo = (v.desde..v.hasta).map { punto(v.recorrido.paradas[it]) }
                m.addPolyline(PolylineOptions().addAll(tramo).color(ColorAndroid.rgb(0x4A, 0x90, 0xC8)).width(6f))
                m.addPolyline(PolylineOptions().add(o!!, tramo.first()).color(ColorAndroid.GRAY).width(2f))
                m.addPolyline(PolylineOptions().add(tramo.last(), d!!).color(ColorAndroid.GRAY).width(2f))
            }
        }

        // Parte de abajo: sugerencias de direcciones o resultados
        Column(Modifier.weight(1f)) {
            if (sugerencias.isNotEmpty()) {
                Text("Elegí la dirección:", Modifier.padding(12.dp, 8.dp), fontWeight = FontWeight.Bold)
                LazyColumn {
                    items(sugerencias) { l ->
                        ListItem(
                            headlineContent = { Text(l.nombre) },
                            leadingContent = { Text("📍") },
                            modifier = Modifier.clickable { elegirLugar(l) },
                        )
                        HorizontalDivider()
                    }
                }
                return@Column
            }
            val texto = when {
                aviso != null -> aviso!!
                error != null -> error!!
                r == null -> "Cargando líneas…"
                o == null -> "Escribí de dónde salís o tocá el mapa."
                d == null -> "Ahora escribí a dónde vas o tocá el mapa."
                viajes.isEmpty() -> "No encontré una sola línea que te lleve (caminando hasta 15 min en cada punta)."
                else -> "${viajes.size} opciones sin trasbordo · a pie directo: " +
                    "${r.caminar(o.latitude, o.longitude, d.latitude, d.longitude).toInt()} min"
            }
            Text(texto, Modifier.padding(12.dp, 8.dp), style = MaterialTheme.typography.bodyMedium)
            LazyColumn(
                contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(viajes) { v -> TarjetaViaje(v, r!!, v == elegido) { elegido = v } }
            }
        }
    }
}

@Composable
fun TarjetaViaje(v: Viaje, r: Red, marcada: Boolean, onClick: () -> Unit) {
    val rec = v.recorrido
    Card(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = if (marcada) CELESTE_CLARO else Color(0xFFF7F9FB)),
        elevation = CardDefaults.cardElevation(defaultElevation = if (marcada) 4.dp else 1.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.clip(RoundedCornerShape(10.dp)).background(COLOR_MEDIO[rec.tipo] ?: CELESTE)
                    .padding(horizontal = 10.dp, vertical = 6.dp),
            ) {
                Text("${ICONO[rec.tipo] ?: ""} ${rec.linea}", color = Color.White, fontWeight = FontWeight.Bold)
            }
            Column(Modifier.weight(1f).padding(horizontal = 10.dp)) {
                Text("hacia ${rec.destino}", maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.Medium)
                Text("Subí en ${r.nombre[rec.paradas[v.desde]]}", maxLines = 1, overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.bodySmall)
                Text("Bajá en ${r.nombre[rec.paradas[v.hasta]]}", maxLines = 1, overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.bodySmall)
                Text("🚶 ${v.caminata} · ⏳ ~${v.espera} · ${ICONO[rec.tipo] ?: ""} ${v.enViaje} min",
                    style = MaterialTheme.typography.bodySmall, color = Color.Gray)
            }
            Box(Modifier.size(56.dp).clip(CircleShape).background(SOL), contentAlignment = Alignment.Center) {
                Text("${v.total}\nmin", fontWeight = FontWeight.Bold, fontSize = 13.sp, lineHeight = 14.sp,
                    color = Color(0xFF3A2A00), textAlign = androidx.compose.ui.text.style.TextAlign.Center)
            }
        }
    }
}
