package ar.untransporte

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.material3.Surface
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.maplibre.android.MapLibre
import org.maplibre.android.maps.MapView

/**
 * Arma la pantalla. La interfaz está repartida en archivos: Pantalla (estructura), Busqueda,
 * Resultados, Detalle, Mapa, Bienvenida y Tema; el estado compartido vive en Estado.kt.
 */
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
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
        val estado = EstadoApp()
        estado.favoritos = Favoritos(this)
        val prefs = getSharedPreferences("untransporte", MODE_PRIVATE)
        setContent {
            TemaUnTransporte {
                LaunchedEffect(Unit) {
                    try {
                        estado.red = withContext(Dispatchers.IO) { assets.open("lineas.txt").use { Red.cargar(it) } }
                    } catch (e: Exception) {
                        estado.errorDatos = "No pude leer los datos de líneas."
                    }
                }
                var bienvenida by remember { mutableStateOf(!prefs.getBoolean("bienvenida_vista", false)) }
                Surface {
                    Pantalla(vista, estado)
                    if (bienvenida) Bienvenida {
                        prefs.edit().putBoolean("bienvenida_vista", true).apply()
                        bienvenida = false
                    }
                }
            }
        }
    }
}
