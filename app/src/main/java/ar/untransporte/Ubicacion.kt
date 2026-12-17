package ar.untransporte

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationManager
import androidx.core.content.ContextCompat
import androidx.core.location.LocationManagerCompat
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.resume

/** "Mi ubicación" con el GPS del teléfono, sin Google Play Services. */
object Ubicacion {
    val PERMISOS = arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)

    fun tienePermiso(context: Context) = PERMISOS.any {
        ContextCompat.checkSelfPermission(context, it) == PackageManager.PERMISSION_GRANTED
    }

    fun encendida(context: Context): Boolean =
        LocationManagerCompat.isLocationEnabled(context.getSystemService(Context.LOCATION_SERVICE) as LocationManager)

    /** Pide una ubicación nueva (hasta 20 s); si no llega, usa la última conocida. Null si no hay ninguna. */
    @SuppressLint("MissingPermission")
    suspend fun obtener(context: Context): Location? {
        if (!tienePermiso(context)) return null
        val lm = context.getSystemService(Context.LOCATION_SERVICE) as LocationManager
        val proveedores = lm.getProviders(true)
        val proveedor = listOf(LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER, LocationManager.PASSIVE_PROVIDER)
            .firstOrNull { it in proveedores }
        val nueva = proveedor?.let { p ->
            withTimeoutOrNull(20_000) {
                suspendCancellableCoroutine<Location?> { cont ->
                    val cancelar = android.os.CancellationSignal()
                    cont.invokeOnCancellation { cancelar.cancel() }
                    LocationManagerCompat.getCurrentLocation(lm, p, cancelar, ContextCompat.getMainExecutor(context)) {
                        if (cont.isActive) cont.resume(it)
                    }
                }
            }
        }
        return nueva ?: proveedores.mapNotNull { lm.getLastKnownLocation(it) }.maxByOrNull { it.time }
    }
}
