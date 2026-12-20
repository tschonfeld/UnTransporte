package ar.untransporte

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.AssistChip
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.ui.platform.LocalContext
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.util.Calendar
import kotlin.math.roundToInt

/** Detalle de un viaje: caminar, subir, viajar, bajar, caminar. */
@Composable
fun DetalleViaje(estado: EstadoApp, v: Viaje, r: Red) {
    BackHandler { estado.elegido = null }
    val rec = v.recorrido
    val color = colorDe(rec)
    val gris = MaterialTheme.colorScheme.onSurfaceVariant
    val sube = rec.paradas[v.desde]; val baja = rec.paradas[v.hasta]
    val o = estado.origen; val d = estado.destino
    val ida = if (o != null) r.caminar(o.latitude, o.longitude, r.lat[sube], r.lon[sube]).roundToInt() else 0
    val vuelta = if (d != null) r.caminar(r.lat[baja], r.lon[baja], d.latitude, d.longitude).roundToInt() else 0
    val intermedias = (v.desde + 1 until v.hasta).map { r.nombre[rec.paradas[it]] }
    var verParadas by remember(v) { mutableStateOf(false) }
    val abajo = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(bottom = abajo + 16.dp)) {
        // Encabezado
        Row(Modifier.padding(start = 4.dp, end = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { estado.elegido = null }, Modifier.semantics { contentDescription = "Volver a las opciones" }) {
                Text("←", fontSize = 22.sp)
            }
            Column(Modifier.weight(1f)) {
                Text(formatoMin(v.total), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Text("Llegás cerca de las ${horaDentroDe(v.total)} · sin trasbordo",
                    style = MaterialTheme.typography.bodyMedium, color = gris)
            }
            InsigniaLinea(rec)
        }
        // Acciones: compartir el viaje y abrir las caminatas en Google Maps.
        val context = LocalContext.current
        Row(
            Modifier.padding(horizontal = 16.dp).horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            AssistChip(onClick = { Acciones.compartir(context, v, r) }, label = { Text("📤 Compartir") })
            if (o != null) AssistChip(
                onClick = { Acciones.caminar(context, o.latitude, o.longitude, r.lat[sube], r.lon[sube]) },
                label = { Text("🚶 Ir a la parada") },
            )
            if (d != null) AssistChip(
                onClick = { Acciones.caminar(context, r.lat[baja], r.lon[baja], d.latitude, d.longitude) },
                label = { Text("🚶 De la bajada al destino") },
            )
            AssistChip(onClick = { Acciones.reportar(context, v, r) }, label = { Text("⚠️ Reportar un error") })
        }
        HorizontalDivider(Modifier.padding(vertical = 8.dp), color = MaterialTheme.colorScheme.outlineVariant)

        Paso(punto = COLOR_ORIGEN, abajo = gris, abajoPunteada = true) {
            Text(estado.textoDesde.ifBlank { "Tu punto de partida" }, fontWeight = FontWeight.SemiBold)
        }
        Paso(arriba = gris, abajo = gris, arribaPunteada = true, abajoPunteada = true) {
            Text("🚶 Caminá unos ${formatoMin(ida)}", color = gris, modifier = Modifier.padding(vertical = 10.dp))
        }
        Paso(punto = color, puntoHueco = true, arriba = gris, arribaPunteada = true, abajo = color) {
            Text("Subí en ${r.nombre[sube]}", fontWeight = FontWeight.SemiBold)
            Text("${NOMBRE_MEDIO[rec.tipo] ?: ""} ${rec.linea} hacia ${rec.destino}",
                style = MaterialTheme.typography.bodyMedium)
            Text("Espera estimada: ~${v.espera} min", style = MaterialTheme.typography.bodySmall, color = gris)
        }
        Paso(arriba = color, abajo = color) {
            Column(Modifier.padding(vertical = 10.dp)) {
                Text(
                    "${ICONO[rec.tipo] ?: ""} Viajá ${formatoMin(v.enViaje)} · ${v.hasta - v.desde} paradas " +
                        if (intermedias.isEmpty()) "" else if (verParadas) "▴" else "▾",
                    color = gris,
                    modifier = if (intermedias.isEmpty()) Modifier else Modifier.clickable { verParadas = !verParadas },
                )
                if (verParadas) intermedias.forEach {
                    Text(it, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 4.dp))
                }
            }
        }
        Paso(punto = color, puntoHueco = true, arriba = color, abajo = gris, abajoPunteada = true) {
            Text("Bajá en ${r.nombre[baja]}", fontWeight = FontWeight.SemiBold)
        }
        Paso(arriba = gris, abajo = gris, arribaPunteada = true, abajoPunteada = true) {
            Text("🚶 Caminá unos ${formatoMin(vuelta)}", color = gris, modifier = Modifier.padding(vertical = 10.dp))
        }
        Paso(punto = COLOR_DESTINO, arriba = gris, arribaPunteada = true) {
            Text(estado.textoHasta.ifBlank { "Tu destino" }, fontWeight = FontWeight.SemiBold)
        }
        Text(
            textoFechas(r.fechas) + "Caminata en línea recta y esperas estimadas: tomalo como referencia.",
            Modifier.padding(horizontal = 16.dp, vertical = 16.dp),
            style = MaterialTheme.typography.bodySmall, color = gris,
        )
    }
}

/**
 * Un renglón de la línea de tiempo: a la izquierda un punto opcional y el trazo que lo une con el
 * paso anterior (arriba) y el siguiente (abajo); punteado = a pie.
 */
@Composable
private fun Paso(
    punto: Color? = null, puntoHueco: Boolean = false,
    arriba: Color? = null, abajo: Color? = null,
    arribaPunteada: Boolean = false, abajoPunteada: Boolean = false,
    contenido: @Composable () -> Unit,
) {
    val fondo = MaterialTheme.colorScheme.surface
    Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min).padding(start = 16.dp, end = 16.dp)) {
        Canvas(Modifier.width(24.dp).fillMaxHeight()) {
            val x = size.width / 2
            val y = if (punto != null) 14.dp.toPx() else size.height / 2
            fun trazo(c: Color, desde: Float, hasta: Float, punteada: Boolean) = drawLine(
                c, Offset(x, desde), Offset(x, hasta),
                strokeWidth = if (punteada) 4.dp.toPx() else 6.dp.toPx(),
                cap = if (punteada) StrokeCap.Round else StrokeCap.Butt,
                pathEffect = if (punteada) PathEffect.dashPathEffect(floatArrayOf(0.1f, 8.dp.toPx())) else null,
            )
            arriba?.let { trazo(it, 0f, y, arribaPunteada) }
            abajo?.let { trazo(it, y, size.height, abajoPunteada) }
            if (punto != null) {
                drawCircle(punto, radius = 8.dp.toPx(), center = Offset(x, y))
                drawCircle(if (puntoHueco) fondo else Color.White, radius = if (puntoHueco) 4.5f.dp.toPx() else 3.dp.toPx(), center = Offset(x, y))
            }
        }
        Column(Modifier.weight(1f).padding(start = 12.dp, top = 4.dp, bottom = 4.dp)) { contenido() }
    }
}

/** Hora del reloj dentro de [min] minutos, "21:34". */
private fun horaDentroDe(min: Int): String {
    val c = Calendar.getInstance().apply { add(Calendar.MINUTE, min) }
    return "%02d:%02d".format(c.get(Calendar.HOUR_OF_DAY), c.get(Calendar.MINUTE))
}
