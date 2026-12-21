package com.example.shutup.engine

import android.Manifest
import android.annotation.SuppressLint
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import androidx.core.content.ContextCompat
import com.example.shutup.data.repository.ShutUpRepository
import com.example.shutup.domain.model.BuildingZone
import com.example.shutup.engine.receivers.GeofenceBroadcastReceiver
import com.google.android.gms.location.Geofence
import com.google.android.gms.location.GeofencingRequest
import com.google.android.gms.location.LocationServices

/**
 * Tier 1 Building Gate: registers OS-managed geofences (~0% extra battery).
 * Zero indoor scanning runs outside saved buildings.
 */
class GeofenceManager(
    private val context: Context,
    private val repository: ShutUpRepository
) {
    private val geofencingClient = LocationServices.getGeofencingClient(context.applicationContext)

    private val pendingIntent: PendingIntent by lazy {
        val intent = Intent(context.applicationContext, GeofenceBroadcastReceiver::class.java)
        PendingIntent.getBroadcast(
            context.applicationContext,
            GEOFENCE_REQUEST_CODE,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE
        )
    }

    @SuppressLint("MissingPermission")
    fun syncAllEnabledBuildings(onResult: ((Boolean) -> Unit)? = null) {
        if (!hasRequiredLocationPermissions()) {
            onResult?.invoke(false)
            return
        }

        val enabledBuildings = repository.getBuildingsSync().filter { it.enabled }
        runCatching {
            geofencingClient.removeGeofences(pendingIntent).addOnCompleteListener {
                if (enabledBuildings.isEmpty()) {
                    onResult?.invoke(true)
                    return@addOnCompleteListener
                }
                val geofences = enabledBuildings.map(::toGeofence)
                val request = GeofencingRequest.Builder()
                    .setInitialTrigger(GeofencingRequest.INITIAL_TRIGGER_ENTER)
                    .addGeofences(geofences)
                    .build()

                try {
                    geofencingClient.addGeofences(request, pendingIntent)
                        .addOnSuccessListener { onResult?.invoke(true) }
                        .addOnFailureListener { onResult?.invoke(false) }
                } catch (_: SecurityException) {
                    onResult?.invoke(false)
                }
            }
        }.onFailure {
            onResult?.invoke(false)
        }
    }

    fun removeBuilding(buildingId: Long) {
        runCatching {
            geofencingClient.removeGeofences(listOf("building_$buildingId"))
        }
    }

    private fun toGeofence(zone: BuildingZone): Geofence =
        Geofence.Builder()
            .setRequestId(zone.geofenceRequestId)
            .setCircularRegion(zone.latitude, zone.longitude, zone.radiusMeters)
            .setExpirationDuration(Geofence.NEVER_EXPIRE)
            .setTransitionTypes(
                Geofence.GEOFENCE_TRANSITION_ENTER or Geofence.GEOFENCE_TRANSITION_EXIT
            )
            .build()

    private fun hasRequiredLocationPermissions(): Boolean {
        val fine = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        val bg = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_BACKGROUND_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        return fine && bg
    }

    private companion object {
        const val GEOFENCE_REQUEST_CODE = 4201
    }
}
