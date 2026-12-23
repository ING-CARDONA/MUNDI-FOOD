package com.example.core.data

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Geocoder
import android.os.Build
import androidx.core.content.ContextCompat
import com.example.core.model.UserLocationState
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.util.Locale
import kotlin.coroutines.resume

object LocationHelper {

    fun hasLocationPermission(context: Context): Boolean {
        val coarse = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        val fine = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        return coarse || fine
    }

    @SuppressLint("MissingPermission")
    suspend fun detectCurrentLocation(context: Context): UserLocationState {
        val hasPerm = hasLocationPermission(context)
        if (!hasPerm) {
            return UserLocationState(permissionGranted = false, isGpsActive = false)
        }
        return try {
            val client = LocationServices.getFusedLocationProviderClient(context)
            val cts = CancellationTokenSource()
            val location = client.getCurrentLocation(Priority.PRIORITY_BALANCED_POWER_ACCURACY, cts.token).await()
                ?: client.lastLocation.await()
            if (location != null) {
                val label = resolveCityLabel(context, location.latitude, location.longitude)
                UserLocationState(
                    latitude = location.latitude,
                    longitude = location.longitude,
                    locationLabel = label,
                    isGpsActive = true,
                    permissionGranted = true
                )
            } else {
                UserLocationState(permissionGranted = true, isGpsActive = false)
            }
        } catch (_: Exception) {
            UserLocationState(permissionGranted = true, isGpsActive = false)
        }
    }

    private suspend fun resolveCityLabel(context: Context, lat: Double, lon: Double): String =
        withContext(Dispatchers.IO) {
            try {
                val geocoder = Geocoder(context, Locale.forLanguageTag("es-CO"))
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    suspendCancellableCoroutine { cont ->
                        geocoder.getFromLocation(lat, lon, 1) { addresses ->
                            val addr = addresses.firstOrNull()
                            val label = listOfNotNull(addr?.subLocality, addr?.locality)
                                .distinct()
                                .joinToString(", ")
                                .ifBlank { "Ubicación actual" }
                            if (cont.isActive) cont.resume(label)
                        }
                    }
                } else {
                    @Suppress("DEPRECATION")
                    val addr = geocoder.getFromLocation(lat, lon, 1)?.firstOrNull()
                    listOfNotNull(addr?.subLocality, addr?.locality)
                        .distinct()
                        .joinToString(", ")
                        .ifBlank { "Ubicación actual" }
                }
            } catch (_: Exception) {
                "Ubicación actual"
            }
        }
}
