package id.sch.smkn2subang.absensi.location

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationManager
import android.os.Build
import androidx.core.content.ContextCompat
import com.google.android.gms.location.FusedLocationProviderClient
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import com.google.android.gms.tasks.Task
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull

/** Hasil pengambilan lokasi satu kali saat absensi (bukan pelacakan). */
data class LocationFix(
    val latitude: Double,
    val longitude: Double,
    val accuracyMeters: Float,
    val ageSeconds: Long,
    val isMock: Boolean,
    val fromLastKnown: Boolean,
)

class LocationException(message: String) : Exception(message)

object LocationPermissions {
    val required: Array<String> = arrayOf(
        Manifest.permission.ACCESS_FINE_LOCATION,
        Manifest.permission.ACCESS_COARSE_LOCATION,
    )

    fun hasAny(context: Context): Boolean = required.any { permission ->
        ContextCompat.checkSelfPermission(context, permission) ==
            PackageManager.PERMISSION_GRANTED
    }

    fun hasFine(context: Context): Boolean =
        ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_FINE_LOCATION,
        ) == PackageManager.PERMISSION_GRANTED
}

/**
 * Ambil lokasi terbaru sekali saja memakai Fused Location Provider.
 * Lokasi terakhir yang masih segar (<= 2 menit) dipakai sebagai cadangan
 * bila lokasi baru tidak didapat dalam batas waktu.
 */
class LocationProvider(context: Context) {
    private val appContext = context.applicationContext
    private val client: FusedLocationProviderClient =
        LocationServices.getFusedLocationProviderClient(appContext)

    fun isLocationEnabled(): Boolean {
        val manager = appContext.getSystemService(LocationManager::class.java)
        return manager?.isLocationEnabled == true
    }

    @SuppressLint("MissingPermission")
    suspend fun currentLocation(timeoutMillis: Long = 15_000): LocationFix {
        if (!LocationPermissions.hasAny(appContext)) {
            throw LocationException(
                "Izin lokasi belum diberikan. Izinkan akses lokasi agar absensi dapat diperiksa.",
            )
        }
        if (!isLocationEnabled()) {
            throw LocationException(
                "GPS/layanan lokasi perangkat mati. Nyalakan lokasi lalu coba lagi.",
            )
        }

        val cancellation = CancellationTokenSource()
        val fresh = try {
            withTimeoutOrNull(timeoutMillis) {
                client.getCurrentLocation(
                    Priority.PRIORITY_HIGH_ACCURACY,
                    cancellation.token,
                ).awaitTask()
            }
        } catch (e: Exception) {
            null
        } finally {
            cancellation.cancel()
        }
        if (fresh != null) return fresh.toFix(fromLastKnown = false)

        val last = try {
            client.lastLocation.awaitTask()
        } catch (e: Exception) {
            null
        }
        if (last != null) {
            val fix = last.toFix(fromLastKnown = true)
            if (fix.ageSeconds <= MAX_LAST_KNOWN_AGE_SECONDS) return fix
        }

        throw LocationException(
            "Lokasi belum didapat. Pindah ke area terbuka, pastikan GPS menyala, lalu coba lagi.",
        )
    }

    private fun Location.toFix(fromLastKnown: Boolean): LocationFix {
        val ageMillis = (System.currentTimeMillis() - time).coerceAtLeast(0)
        val mock = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            isMock
        } else {
            @Suppress("DEPRECATION")
            isFromMockProvider
        }
        return LocationFix(
            latitude = latitude,
            longitude = longitude,
            accuracyMeters = if (hasAccuracy()) accuracy else Float.MAX_VALUE,
            ageSeconds = ageMillis / 1000,
            isMock = mock,
            fromLastKnown = fromLastKnown,
        )
    }

    private companion object {
        const val MAX_LAST_KNOWN_AGE_SECONDS = 120L
    }
}

private suspend fun <T> Task<T>.awaitTask(): T =
    suspendCancellableCoroutine { continuation ->
        addOnSuccessListener { value ->
            if (continuation.isActive) continuation.resume(value)
        }
        addOnFailureListener { error ->
            if (continuation.isActive) continuation.resumeWithException(error)
        }
        addOnCanceledListener {
            if (continuation.isActive) {
                continuation.resumeWithException(
                    LocationException("Pengambilan lokasi dibatalkan."),
                )
            }
        }
    }
