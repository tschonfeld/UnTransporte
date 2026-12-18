package ar.untransporte

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

// Colores inspirados en la bandera: celeste, blanco y el amarillo del sol.
val CELESTE = Color(0xFF4A90C8)
val CELESTE_CLARO = Color(0xFFDCEBF7)
val SOL = Color(0xFFF6B40E)

/** Marcadores: salida en verde, llegada en rojo (como en las apps de mapas). */
val COLOR_ORIGEN = Color(0xFF1E8E3E)
val COLOR_DESTINO = Color(0xFFD93025)

private val CLARO = lightColorScheme(
    primary = Color(0xFF2F78B4), onPrimary = Color.White,
    primaryContainer = CELESTE_CLARO, onPrimaryContainer = Color(0xFF0B3556),
    secondary = SOL, onSecondary = Color(0xFF3A2A00),
    secondaryContainer = Color(0xFFFFEDB8), onSecondaryContainer = Color(0xFF3A2A00),
    background = Color.White, surface = Color.White,
    surfaceVariant = Color(0xFFF1F4F8), onSurfaceVariant = Color(0xFF5F6670),
    outlineVariant = Color(0xFFDDE2E8),
)

private val OSCURO = darkColorScheme(
    primary = Color(0xFF8CC4F0), onPrimary = Color(0xFF00325A),
    primaryContainer = Color(0xFF113E63), onPrimaryContainer = Color(0xFFD3E7F8),
    secondary = SOL, onSecondary = Color(0xFF3A2A00),
    secondaryContainer = Color(0xFF5A4300), onSecondaryContainer = Color(0xFFFFE08A),
    background = Color(0xFF121417), surface = Color(0xFF1C1F23),
    surfaceVariant = Color(0xFF2A2E34), onSurfaceVariant = Color(0xFFB9C0C8),
    outlineVariant = Color(0xFF3A3F46),
)

/** Tema de la app: sigue el modo oscuro del celular. */
@Composable
fun TemaUnTransporte(contenido: @Composable () -> Unit) {
    MaterialTheme(colorScheme = if (isSystemInDarkTheme()) OSCURO else CLARO, content = contenido)
}

val ICONO = mapOf("colectivo" to "🚌", "subte" to "🚇", "tren" to "🚆", "tranvia" to "🚋")
val NOMBRE_MEDIO = mapOf("colectivo" to "Colectivo", "subte" to "Subte", "tren" to "Tren", "tranvia" to "Premetro")
val COLOR_MEDIO = mapOf(
    "colectivo" to Color(0xFF2E7D32), "subte" to Color(0xFFC62828),
    "tren" to Color(0xFF6A1B9A), "tranvia" to Color(0xFFEF6C00),
)

/** Color de la línea, para la insignia y el mapa. */
fun colorDe(r: Recorrido): Color = COLOR_MEDIO[r.tipo] ?: CELESTE
