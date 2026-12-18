package ar.untransporte

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.BottomSheetScaffold
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.rememberBottomSheetScaffoldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import org.maplibre.android.maps.MapView

/**
 * Estructura de la pantalla, como Google Maps: mapa a pantalla completa, búsqueda flotante arriba
 * y un panel que se desliza desde abajo con las opciones (o el detalle de una).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun Pantalla(vista: MapView, estado: EstadoApp) {
    val hoja = rememberBottomSheetScaffoldState()
    val barra = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val visible = when {
        estado.elegido != null -> 300.dp
        estado.viajes.isNotEmpty() -> 260.dp
        else -> 140.dp
    } + barra

    // Al abrir un viaje, bajar el panel para que se vea el recorrido en el mapa.
    LaunchedEffect(estado.elegido) { if (estado.elegido != null) hoja.bottomSheetState.partialExpand() }

    BottomSheetScaffold(
        scaffoldState = hoja,
        sheetPeekHeight = visible,
        sheetContainerColor = MaterialTheme.colorScheme.surface,
        sheetShadowElevation = 8.dp,
        sheetContent = { PanelInferior(estado) },
    ) { _ ->
        Box(Modifier.fillMaxSize()) {
            Mapa(vista, estado, abajo = visible, arriba = 190.dp)
            Column(Modifier.statusBarsPadding().padding(horizontal = 12.dp, vertical = 8.dp)) {
                TarjetaBusqueda(estado)
                ListaSugerencias(estado)
            }
        }
    }
}
