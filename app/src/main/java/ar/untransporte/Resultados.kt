package ar.untransporte

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Contenido del panel que se desliza desde abajo: opciones de viaje o el detalle de una. */
@Composable
fun PanelInferior(estado: EstadoApp) {
    val v = estado.elegido
    val r = estado.red
    if (v != null && r != null) { DetalleViaje(estado, v, r); return }
    val abajo = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    LazyColumn(
        Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(bottom = abajo + 16.dp),
    ) {
        item { EncabezadoResultados(estado) }
        items(estado.viajes) { viaje ->
            FilaViaje(viaje, r!!) { estado.elegido = viaje }
            HorizontalDivider(Modifier.padding(horizontal = 16.dp), color = MaterialTheme.colorScheme.outlineVariant)
        }
        item { PieDatos(r) }
    }
}

@Composable
private fun EncabezadoResultados(estado: EstadoApp) {
    val r = estado.red; val o = estado.origen; val d = estado.destino
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 2.dp)) {
        when {
            estado.errorDatos != null -> Titulo("Ups", estado.errorDatos!!)
            r == null -> Row(verticalAlignment = Alignment.CenterVertically) {
                CircularProgressIndicator(Modifier.padding(end = 12.dp).size(20.dp), strokeWidth = 2.dp)
                Text("Cargando líneas…", style = MaterialTheme.typography.titleMedium)
            }
            o == null || d == null -> {
                Titulo(
                    if (o == null) "¿De dónde salís?" else "¿A dónde vas?",
                    "Escribí la dirección arriba o mantené apretado el mapa. Te mostramos las líneas que te llevan sin trasbordar.",
                )
            }
            estado.viajes.isEmpty() -> {
                Titulo(
                    "No hay una línea directa",
                    "Nada te lleva sin trasbordar con estos filtros (hasta ${estado.maxCaminata} min a pie " +
                        "en cada punta). Probá caminar más o sumar otros medios.",
                )
                Filtros(estado)
            }
            else -> {
                val aPie = r.caminar(o.latitude, o.longitude, d.latitude, d.longitude).toInt()
                Titulo(
                    "Sin trasbordo",
                    "${estado.viajes.size} opciones · a pie todo el camino: ${formatoMin(aPie)}",
                )
                AvisoDatosViejos(r)
                Filtros(estado)
            }
        }
        Spacer(Modifier.height(6.dp))
    }
    // Recientes fuera de la columna con margen: cada renglón ya trae el suyo, así todo queda alineado.
    if (r != null && (o == null || d == null)) estado.favoritos?.let { f -> ListaRecientes(f) { estado.elegirLugar(it) } }
}

@Composable
private fun Titulo(titulo: String, bajada: String) {
    Text(titulo, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
    Text(bajada, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

/** Una opción en la lista, al estilo de las apps de mapas: tiempo total, pasos y dónde subir. */
@Composable
fun FilaViaje(v: Viaje, r: Red, onClick: () -> Unit) {
    val rec = v.recorrido
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 10.dp)
            .clearAndSetSemantics {
                contentDescription = "${NOMBRE_MEDIO[rec.tipo] ?: ""} ${rec.linea} hacia ${rec.destino}, " +
                    "${formatoMin(v.total)} en total. Subí en ${r.nombre[rec.paradas[v.desde]]}. ${v.caminata} minutos a pie."
            },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("🚶", fontSize = 15.sp)
                Text("›", color = MaterialTheme.colorScheme.onSurfaceVariant)
                InsigniaLinea(rec)
                Text("›", color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text("🚶", fontSize = 15.sp)
            }
            Text(
                "Subí en ${r.nombre[rec.paradas[v.desde]]}",
                style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
            Text(
                "🚶 ${v.caminata} min a pie · espera ~${v.espera} min · hacia ${rec.destino}",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
        }
        Column(Modifier.padding(start = 12.dp), horizontalAlignment = Alignment.End) {
            Text(formatoMin(v.total), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Text("aprox.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/** Insignia de color con el ícono del medio y el número de línea. */
@Composable
fun InsigniaLinea(rec: Recorrido) {
    Box(
        Modifier.clip(RoundedCornerShape(8.dp)).background(colorDe(rec)).padding(horizontal = 8.dp, vertical = 3.dp)
            .clearAndSetSemantics { contentDescription = "${NOMBRE_MEDIO[rec.tipo] ?: ""} ${rec.linea}" },
    ) {
        Text("${ICONO[rec.tipo] ?: ""} ${rec.linea}", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp)
    }
}

/** Aclaración de qué tan viejos son los datos (los GTFS públicos no siempre están al día). */
@Composable
private fun PieDatos(r: Red?) {
    if (r == null) return
    Text(
        textoFechas(r.fechas) + "Los tiempos son estimados.",
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

private val MESES = listOf("ene", "feb", "mar", "abr", "may", "jun", "jul", "ago", "sep", "oct", "nov", "dic")
private val PLURAL = mapOf("colectivo" to "colectivos", "subte" to "subte", "tren" to "trenes", "tranvia" to "premetro")

/** "Datos: colectivos mar 2019 · subte jul 2024. " a partir de las líneas F;tipo;AAAAMMDD de lineas.txt. */
fun textoFechas(fechas: Map<String, String>): String {
    val partes = fechas.mapNotNull { (tipo, f) ->
        if (f.length < 6) return@mapNotNull null
        val mes = f.substring(4, 6).toIntOrNull()?.let { MESES.getOrNull(it - 1) } ?: return@mapNotNull null
        "${PLURAL[tipo] ?: tipo} $mes ${f.substring(0, 4)}"
    }
    return if (partes.isEmpty()) "" else "Datos: " + partes.joinToString(" · ") + ". "
}

fun formatoMin(min: Int): String = if (min < 60) "$min min" else "${min / 60} h ${min % 60} min"

/** Chips en una sola fila: medios, minutos a pie (toca y cambia 15 → 5 → 10) y orden. */
@Composable
private fun Filtros(estado: EstadoApp) {
    val chico = Modifier.height(32.dp)
    Row(
        Modifier.padding(top = 8.dp).horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        for (m in listOf("colectivo", "subte", "tren")) {
            FilterChip(
                selected = m in estado.medios, onClick = { estado.alternarMedio(m) }, modifier = chico,
                label = { Text("${ICONO[m]} ${NOMBRE_MEDIO[m]}", fontSize = 13.sp) },
            )
        }
        FilterChip(
            selected = true, modifier = chico,
            onClick = { estado.maxCaminata = when (estado.maxCaminata) { 15 -> 5; 5 -> 10; else -> 15 } },
            label = { Text("🚶 hasta ${estado.maxCaminata} min", fontSize = 13.sp) },
        )
        FilterChip(
            selected = estado.orden == Orden.CAMINATA, modifier = chico,
            onClick = { estado.orden = if (estado.orden == Orden.CAMINATA) Orden.TIEMPO else Orden.CAMINATA },
            label = { Text(if (estado.orden == Orden.CAMINATA) "Menos caminata" else "Más rápido", fontSize = 13.sp) },
        )
    }
}

/** Aviso visible si los datos de colectivos tienen más de 2 años (hoy son de 2019). */
@Composable
private fun AvisoDatosViejos(r: Red) {
    val anio = r.fechas["colectivo"]?.take(4)?.toIntOrNull() ?: return
    if (java.util.Calendar.getInstance().get(java.util.Calendar.YEAR) - anio < 2) return
    Text(
        "⚠️ Recorridos de colectivos de $anio: algunas líneas pueden haber cambiado.",
        Modifier.padding(top = 6.dp),
        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}
