package com.geoagenda.app.geofence

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.geoagenda.app.data.ReminderRepository

class BootCompletedReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == Intent.ACTION_BOOT_COMPLETED) {
            val repository = ReminderRepository.getInstance(context)
            val geofenceManager = GeofenceManager(context)
            geofenceManager.syncGeofences(repository.getActiveReminders())
        }
    }
}
