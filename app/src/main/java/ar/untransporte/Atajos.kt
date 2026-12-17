package ar.untransporte

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch

/** Un chip redondeado que acepta toque y toque largo. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun Chip(texto: String, onClick: () -> Unit, onLargo: () -> Unit = onClick) {
    Surface(
        shape = RoundedCornerShape(50),
        color = MaterialTheme.colorScheme.surface,
        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.combinedClickable(onClick = onClick, onLongClick = onLargo),
    ) {
        Text(texto, Modifier.padding(horizontal = 14.dp, vertical = 8.dp), style = MaterialTheme.typography.labelLarge)
    }
}

/**
 * Chips "Mi ubicación", "Casa" y "Trabajo". Al tocarlos llaman a onElegir con el lugar.
 * Casa o Trabajo sin guardar: se guarda el lugar `actual` (el del campo activo). Toque largo: lo reemplaza.
 */
@Composable
fun FilaAtajos(
    favoritos: Favoritos, actual: Lugar?, onElegir: (Lugar) -> Unit, onAviso: (String) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val alcance = rememberCoroutineScope()
    var buscandoGps by remember { mutableStateOf(false) }
    var version by remember { mutableStateOf(0) }  // para redibujar al guardar Casa o Trabajo

    fun usarGps() {
        if (!Ubicacion.encendida(context)) { onAviso("Prendé la ubicación del teléfono y volvé a tocar."); return }
        buscandoGps = true
        alcance.launch {
            val l = Ubicacion.obtener(context)
            buscandoGps = false
            when {
                l == null -> onAviso("No pude saber dónde estás. Probá de nuevo o tocá el mapa.")
                l.latitude !in -35.3..-34.1 || l.longitude !in -59.3..-57.7 ->
                    onAviso("Estás fuera del AMBA: la app solo tiene líneas de Buenos Aires.")
                else -> onElegir(Lugar("Mi ubicación", l.latitude, l.longitude, "🎯"))
            }
        }
    }
    val pedirPermiso = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { r ->
        if (r.values.any { it }) usarGps()
        else onAviso("Sin permiso de ubicación no puedo saber dónde estás. Podés escribir la dirección o tocar el mapa.")
    }

    fun favorito(clave: String, nombre: String, largo: Boolean) {
        val guardado = favoritos.leer(clave)
        if (guardado != null && !largo) { onElegir(guardado); return }
        if (actual == null) {
            onAviso("Elegí primero una dirección y después tocá $nombre para guardarla.")
            return
        }
        favoritos.guardar(clave, Lugar(actual.nombre, actual.lat, actual.lon, if (clave == Favoritos.CASA) "🏠" else "💼"))
        version++
        Toast.makeText(context, "Guardé \"${actual.nombre}\" como $nombre", Toast.LENGTH_SHORT).show()
    }

    val casa = remember(version) { favoritos.leer(Favoritos.CASA) }
    val trabajo = remember(version) { favoritos.leer(Favoritos.TRABAJO) }
    Row(
        modifier.horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Chip(if (buscandoGps) "🎯 Buscando…" else "🎯 Mi ubicación", {
            if (Ubicacion.tienePermiso(context)) usarGps() else pedirPermiso.launch(Ubicacion.PERMISOS)
        })
        Chip(if (casa == null) "🏠 Guardar casa" else "🏠 Casa",
            { favorito(Favoritos.CASA, "Casa", false) }, { favorito(Favoritos.CASA, "Casa", true) })
        Chip(if (trabajo == null) "💼 Guardar trabajo" else "💼 Trabajo",
            { favorito(Favoritos.TRABAJO, "Trabajo", false) }, { favorito(Favoritos.TRABAJO, "Trabajo", true) })
    }
}

/** Las últimas direcciones elegidas. No muestra nada si no hay. */
@Composable
fun ListaRecientes(favoritos: Favoritos, onElegir: (Lugar) -> Unit) {
    val recientes = favoritos.recientes()
    if (recientes.isEmpty()) return
    Column {
        Text("Recientes", Modifier.padding(top = 12.dp, bottom = 4.dp), fontWeight = FontWeight.Bold)
        recientes.forEach { l ->
            ListItem(
                headlineContent = { Text(l.nombre) },
                leadingContent = { Text("🕘") },
                colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                modifier = Modifier.clickable { onElegir(l) },
            )
            HorizontalDivider()
        }
    }
}
