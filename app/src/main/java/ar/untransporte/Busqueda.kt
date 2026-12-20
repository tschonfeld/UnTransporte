package ar.untransporte

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Tarjeta flotante arriba del mapa: Desde, Hasta y el botón para invertirlos. */
@Composable
fun TarjetaBusqueda(estado: EstadoApp, modifier: Modifier = Modifier) {
    val alcance = rememberCoroutineScope()
    val foco = LocalFocusManager.current
    fun buscar(campo: Campo) {
        val texto = if (campo == Campo.DESDE) estado.textoDesde else estado.textoHasta
        if (texto.isBlank()) return
        foco.clearFocus()
        estado.campoActivo = campo; estado.buscando = true; estado.aviso = null; estado.sugerencias = emptyList()
        alcance.launch {
            try {
                // Primero estaciones y lugares conocidos (sin internet), después direcciones de Georef.
                val locales = Lugares.buscar(texto, estado.red)
                estado.sugerencias = locales
                val direcciones = try {
                    withContext(Dispatchers.IO) { Buscador.buscar(texto) }
                } catch (e: Exception) {
                    if (locales.isEmpty()) throw e else emptyList()
                }
                estado.sugerencias = locales + direcciones
                if (estado.sugerencias.isEmpty())
                    estado.aviso = "No encontré ese lugar en el AMBA. Probá con calle y altura, calle y esquina, o el nombre de una estación."
            } catch (e: Exception) {
                estado.aviso = "No pude buscar (¿hay internet?). También podés mantener apretado el mapa."
            }
            estado.buscando = false
        }
    }

    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 6.dp),
    ) {
        Row(Modifier.padding(start = 12.dp, end = 8.dp, top = 8.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            GuiaPuntos(Modifier.width(20.dp).height(88.dp))
            Column(Modifier.weight(1f).padding(horizontal = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                CampoDireccion("Tu punto de partida", estado.textoDesde,
                    { estado.textoDesde = it }, { buscar(Campo.DESDE) }, { estado.borrar(Campo.DESDE) })
                CampoDireccion("¿A dónde vas?", estado.textoHasta,
                    { estado.textoHasta = it }, { buscar(Campo.HASTA) }, { estado.borrar(Campo.HASTA) })
            }
            FilledTonalIconButton(onClick = { estado.invertir() }, Modifier.semantics { contentDescription = "Invertir salida y llegada" }) {
                Text("⇅", fontSize = 20.sp)
            }
        }
        estado.favoritos?.let { f ->
            FilaAtajos(f, estado.lugarActual, onElegir = { estado.elegirLugar(it) }, onAviso = { estado.aviso = it },
                modifier = Modifier.padding(start = 12.dp, end = 12.dp, bottom = 10.dp))
        }
        if (estado.buscando) LinearProgressIndicator(Modifier.fillMaxWidth(), color = SOL)
    }
}

/** Círculo verde, puntitos y marcador rojo, como la guía de origen y destino de Google Maps. */
@Composable
private fun GuiaPuntos(modifier: Modifier) {
    val gris = MaterialTheme.colorScheme.onSurfaceVariant
    Canvas(modifier) {
        val x = size.width / 2
        val arriba = size.height * 0.25f; val abajo = size.height * 0.75f
        drawCircle(COLOR_ORIGEN, radius = 6.dp.toPx(), center = Offset(x, arriba))
        drawCircle(Color.White, radius = 2.5f.dp.toPx(), center = Offset(x, arriba))
        for (i in 1..3) drawCircle(gris, radius = 1.5f.dp.toPx(), center = Offset(x, arriba + (abajo - arriba) * i / 4))
        drawCircle(COLOR_DESTINO, radius = 6.dp.toPx(), center = Offset(x, abajo))
    }
}

/** Campo de texto compacto (40 dp de alto, en vez de los 56 del TextField de Material). */
@Composable
private fun CampoDireccion(pista: String, texto: String, onTexto: (String) -> Unit, onBuscar: () -> Unit, onBorrar: () -> Unit) {
    val gris = MaterialTheme.colorScheme.onSurfaceVariant
    val estilo = MaterialTheme.typography.bodyLarge.copy(color = MaterialTheme.colorScheme.onSurface)
    BasicTextField(
        value = texto, onValueChange = onTexto,
        singleLine = true,
        textStyle = estilo,
        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        keyboardActions = KeyboardActions(onSearch = { onBuscar() }),
        modifier = Modifier.fillMaxWidth(),
        decorationBox = { campo ->
            Row(
                Modifier.fillMaxWidth().height(40.dp).clip(RoundedCornerShape(10.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant).padding(start = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(Modifier.weight(1f)) {
                    if (texto.isEmpty()) Text(pista, style = estilo, color = gris, maxLines = 1)
                    campo()
                }
                if (texto.isEmpty()) Text("🔎", Modifier.semantics { contentDescription = "Buscar" }.clickable { onBuscar() }.padding(horizontal = 10.dp, vertical = 8.dp))
                else Text("✕", Modifier.semantics { contentDescription = "Borrar" }.clickable { onBorrar() }.padding(horizontal = 12.dp, vertical = 8.dp), color = gris)
            }
        },
    )
}

/** Direcciones encontradas, o un aviso, en una tarjeta debajo de la búsqueda. */
@Composable
fun ListaSugerencias(estado: EstadoApp, modifier: Modifier = Modifier) {
    val aviso = estado.aviso
    if (estado.sugerencias.isEmpty() && aviso == null) return
    Card(
        modifier = modifier.fillMaxWidth().padding(top = 8.dp),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 6.dp),
    ) {
        if (aviso != null) {
            Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(aviso, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                Text("✕", Modifier.semantics { contentDescription = "Cerrar aviso" }.clickable { estado.aviso = null }.padding(8.dp))
            }
            return@Card
        }
        LazyColumn(Modifier.heightIn(max = 320.dp)) {
            items(estado.sugerencias) { l ->
                FilaLugar(l.icono, l.nombre) { estado.elegirLugar(l) }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            }
        }
        Spacer(Modifier.height(4.dp))
    }
}

/** Renglón compacto de un lugar (sugerencias y recientes), alineado con el resto del panel. */
@Composable
fun FilaLugar(icono: String, nombre: String, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(icono, Modifier.width(32.dp))
        Text(nombre, style = MaterialTheme.typography.bodyMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
    }
}
