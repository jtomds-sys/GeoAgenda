package com.geoagenda.app.geofence

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import com.geoagenda.app.data.ReminderRepository
import com.google.android.gms.location.Geofence
import com.google.android.gms.location.GeofenceStatusCodes
import com.google.android.gms.location.GeofencingEvent

class GeofenceBroadcastReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val geofencingEvent = GeofencingEvent.fromIntent(intent) ?: return
        if (geofencingEvent.hasError()) {
            val errorMessage = GeofenceStatusCodes.getStatusCodeString(geofencingEvent.errorCode)
            Log.e(TAG, "Erro no Geofencing: $errorMessage")
            return
        }

        if (geofencingEvent.geofenceTransition == Geofence.GEOFENCE_TRANSITION_ENTER) {
            val triggeringGeofences = geofencingEvent.triggeringGeofences ?: return
            val repository = ReminderRepository.getInstance(context)

            for (geofence in triggeringGeofences) {
                val reminder = repository.getReminderById(geofence.requestId)
                if (reminder != null && reminder.isActive && !reminder.isCompleted) {
                    NotificationHelper.showStoreNotification(context, reminder)
                    repository.markTriggered(reminder.id)
                }
            }
        }
    }

    companion object {
        private const val TAG = "GeofenceReceiver"
    }
}
