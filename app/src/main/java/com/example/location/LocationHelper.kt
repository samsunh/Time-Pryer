package com.example.location

import android.annotation.SuppressLint
import android.content.Context
import android.location.Geocoder
import android.location.Location
import android.os.Build
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import java.util.Locale

object LocationHelper {
    interface LocationCallback {
        fun onSuccess(latitude: Double, longitude: Double, cityName: String)
        fun onFailure(errorMessage: String)
    }

    @SuppressLint("MissingPermission")
    fun getCurrentLocation(context: Context, callback: LocationCallback) {
        val fusedLocationClient = LocationServices.getFusedLocationProviderClient(context)
        val cancellationTokenSource = CancellationTokenSource()

        fusedLocationClient.getCurrentLocation(
            Priority.PRIORITY_HIGH_ACCURACY,
            cancellationTokenSource.token
        ).addOnSuccessListener { location: Location? ->
            if (location != null) {
                val cityName = getCityNameFromCoordinates(context, location.latitude, location.longitude)
                callback.onSuccess(location.latitude, location.longitude, cityName)
            } else {
                // Try last known location as fallback
                fusedLocationClient.lastLocation.addOnSuccessListener { lastLoc: Location? ->
                    if (lastLoc != null) {
                        val cityName = getCityNameFromCoordinates(context, lastLoc.latitude, lastLoc.longitude)
                        callback.onSuccess(lastLoc.latitude, lastLoc.longitude, cityName)
                    } else {
                        callback.onFailure("Gagal mendapatkan lokasi. Pastikan GPS aktif.")
                    }
                }.addOnFailureListener {
                    callback.onFailure("Gagal mendapatkan lokasi: ${it.localizedMessage}")
                }
            }
        }.addOnFailureListener {
            callback.onFailure("Gagal mendapatkan lokasi: ${it.localizedMessage}")
        }
    }

    fun getCityNameFromCoordinates(context: Context, latitude: Double, longitude: Double): String {
        return try {
            val geocoder = Geocoder(context, Locale.getDefault())
            if (Build.VERSION.SDK_INT >= 33) {
                // On newer APIs, geocoding should be done asynchronously, but synchronous for offline fallback is OK
                val addresses = geocoder.getFromLocation(latitude, longitude, 1)
                if (!addresses.isNullOrEmpty()) {
                    val address = addresses[0]
                    address.locality ?: address.subAdminArea ?: address.adminArea ?: "Koordinat Manual"
                } else {
                    "Lokasi Anda ($latitude, $longitude)"
                }
            } else {
                @Suppress("DEPRECATION")
                val addresses = geocoder.getFromLocation(latitude, longitude, 1)
                if (!addresses.isNullOrEmpty()) {
                    val address = addresses[0]
                    address.locality ?: address.subAdminArea ?: address.adminArea ?: "Koordinat Manual"
                } else {
                    "Lokasi Anda"
                }
            }
        } catch (e: Exception) {
            "Koordinat ($latitude, $longitude)"
        }
    }
}
