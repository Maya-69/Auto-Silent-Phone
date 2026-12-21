package com.example.shutup.engine.receivers

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.shutup.ShutUpApplication
import com.google.android.gms.location.Geofence
import com.google.android.gms.location.GeofencingEvent

/**
 * Receives OS-batched building geofence ENTER/EXIT events from Play Services.
 */
class GeofenceBroadcastReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val event = GeofencingEvent.fromIntent(intent) ?: return
        if (event.hasError()) return

        val app = context.applicationContext as? ShutUpApplication ?: return
        val triggering = event.triggeringGeofences ?: return

        for (fence in triggering) {
            val buildingId = fence.requestId.removePrefix("building_").toLongOrNull() ?: continue
            val building = app.repository.getBuildingByIdSync(buildingId)
            when (event.geofenceTransition) {
                Geofence.GEOFENCE_TRANSITION_ENTER -> {
                    if (building != null) {
                        val hasRooms = app.roomRepository.getRoomProfilesForBuildingSync(building.id).isNotEmpty()
                        if (hasRooms) {
                            app.indoorRoomMonitor.startForBuilding(building)
                        } else {
                            app.zoneCoordinator.onBuildingEntered(building)
                        }
                    }
                }
                Geofence.GEOFENCE_TRANSITION_EXIT -> {
                    val activeRoomId = app.indoorRoomMonitor.status.value.confirmedRoomId
                    app.indoorRoomMonitor.stop()
                    if (activeRoomId != null) {
                        app.zoneCoordinator.onRoomExited(activeRoomId)
                    }
                    app.zoneCoordinator.onBuildingExited(
                        buildingId = buildingId,
                        fallbackName = building?.name ?: "Saved location"
                    )
                }
            }
        }
    }
}
