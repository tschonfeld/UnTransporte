package ar.untransporte

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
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
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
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
                estado.aviso = "No pude buscar (¿hay internet?). También podés tocar el mapa."
            }
            estado.buscando = false
        }
    }

    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 6.dp),
    ) {
        Row(Modifier.padding(start = 12.dp, end = 8.dp, top = 10.dp, bottom = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            GuiaPuntos(Modifier.width(20.dp).height(96.dp))
            Column(Modifier.weight(1f).padding(horizontal = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                CampoDireccion("Tu punto de partida", estado.textoDesde,
                    { estado.textoDesde = it }, { buscar(Campo.DESDE) }, { estado.borrar(Campo.DESDE) })
                CampoDireccion("¿A dónde vas?", estado.textoHasta,
                    { estado.textoHasta = it }, { buscar(Campo.HASTA) }, { estado.borrar(Campo.HASTA) })
            }
            FilledTonalIconButton(onClick = { estado.invertir() }) { Text("⇅", fontSize = 20.sp) }
        }
        estado.favoritos?.let { f ->
            FilaAtajos(f, estado.lugarActual, onElegir = { estado.elegirLugar(it) }, onAviso = { estado.aviso = it },
                modifier = Modifier.padding(start = 12.dp, end = 12.dp, bottom = 8.dp))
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

@Composable
private fun CampoDireccion(pista: String, texto: String, onTexto: (String) -> Unit, onBuscar: () -> Unit, onBorrar: () -> Unit) {
    TextField(
        value = texto, onValueChange = onTexto,
        placeholder = { Text(pista, maxLines = 1) },
        singleLine = true,
        shape = RoundedCornerShape(12.dp),
        colors = TextFieldDefaults.colors(
            focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant,
            unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant,
            focusedIndicatorColor = Color.Transparent, unfocusedIndicatorColor = Color.Transparent,
        ),
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        keyboardActions = KeyboardActions(onSearch = { onBuscar() }),
        trailingIcon = {
            if (texto.isEmpty()) Text("🔎", Modifier.clickable { onBuscar() }.padding(10.dp))
            else Text("✕", Modifier.clickable { onBorrar() }.padding(12.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
        },
        modifier = Modifier.fillMaxWidth().heightIn(min = 44.dp),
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
                Text("✕", Modifier.clickable { estado.aviso = null }.padding(8.dp))
            }
            return@Card
        }
        LazyColumn(Modifier.heightIn(max = 320.dp)) {
            items(estado.sugerencias) { l ->
                ListItem(
                    headlineContent = { Text(l.nombre, maxLines = 2, overflow = TextOverflow.Ellipsis) },
                    leadingContent = {
                        Text(l.icono, Modifier.size(36.dp).padding(6.dp))
                    },
                    colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                    modifier = Modifier.clickable { estado.elegirLugar(l) },
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            }
        }
        Spacer(Modifier.height(4.dp))
    }
}
