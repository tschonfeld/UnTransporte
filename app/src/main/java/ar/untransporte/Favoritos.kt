package ar.untransporte

import android.content.Context

/** Casa, Trabajo y búsquedas recientes, guardados solo en el teléfono (SharedPreferences). */
class Favoritos(context: Context) {
    private val prefs = context.getSharedPreferences("favoritos", Context.MODE_PRIVATE)

    fun leer(clave: String): Lugar? = prefs.getString(clave, null)?.let { desarmar(it) }

    fun guardar(clave: String, l: Lugar) = prefs.edit().putString(clave, armar(l)).apply()

    fun recientes(): List<Lugar> =
        prefs.getString("recientes", "")!!.lines().filter { it.isNotBlank() }.mapNotNull { desarmar(it) }

    /** Suma un lugar arriba de la lista de recientes (sin repetir, máximo 6). */
    fun agregarReciente(l: Lugar) {
        val lista = listOf(l) + recientes().filter { it.nombre != l.nombre }
        prefs.edit().putString("recientes", lista.take(6).joinToString("\n") { armar(it) }).apply()
    }

    private fun armar(l: Lugar) = "${l.lat};${l.lon};${l.icono};${l.nombre.replace("\n", " ")}"
    private fun desarmar(s: String): Lugar? {
        val c = s.split(';', limit = 4)
        if (c.size < 4) return null
        return Lugar(c[3], c[0].toDoubleOrNull() ?: return null, c[1].toDoubleOrNull() ?: return null, c[2])
    }

    companion object {
        const val CASA = "casa"
        const val TRABAJO = "trabajo"
    }
}
