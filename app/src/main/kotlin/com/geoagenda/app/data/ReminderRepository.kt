package com.geoagenda.app.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

class ReminderRepository private constructor(context: Context) {

    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val json = Json { ignoreUnknownKeys = true }

    private val _reminders = MutableStateFlow(loadFromPrefs())
    val reminders: StateFlow<List<StoreReminder>> = _reminders.asStateFlow()

    private fun loadFromPrefs(): List<StoreReminder> {
        val raw = prefs.getString(KEY_REMINDERS, null) ?: return emptyList()
        return try {
            json.decodeFromString<List<StoreReminder>>(raw)
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun saveToPrefs(list: List<StoreReminder>) {
        prefs.edit().putString(KEY_REMINDERS, json.encodeToString(list)).apply()
    }

    fun addReminder(reminder: StoreReminder) {
        val updated = listOf(reminder) + _reminders.value
        _reminders.value = updated
        saveToPrefs(updated)
    }

    fun toggleActive(id: String) {
        val updated = _reminders.value.map {
            if (it.id == id) it.copy(isActive = !it.isActive) else it
        }
        _reminders.value = updated
        saveToPrefs(updated)
    }

    fun toggleCompleted(id: String) {
        val updated = _reminders.value.map {
            if (it.id == id) {
                val nextCompleted = !it.isCompleted
                it.copy(isCompleted = nextCompleted, isActive = if (nextCompleted) false else true)
            } else {
                it
            }
        }
        _reminders.value = updated
        saveToPrefs(updated)
    }

    fun deleteReminder(id: String) {
        val updated = _reminders.value.filterNot { it.id == id }
        _reminders.value = updated
        saveToPrefs(updated)
    }

    fun markTriggered(id: String) {
        val updated = _reminders.value.map {
            if (it.id == id) it.copy(lastTriggeredAt = System.currentTimeMillis()) else it
        }
        _reminders.value = updated
        saveToPrefs(updated)
    }

    fun getReminderById(id: String): StoreReminder? = _reminders.value.find { it.id == id }

    fun getActiveReminders(): List<StoreReminder> = _reminders.value.filter { it.isActive && !it.isCompleted }

    companion object {
        private const val PREFS_NAME = "geo_agenda_prefs"
        private const val KEY_REMINDERS = "reminders_json"

        @Volatile
        private var instance: ReminderRepository? = null

        fun getInstance(context: Context): ReminderRepository {
            return instance ?: synchronized(this) {
                instance ?: ReminderRepository(context).also { instance = it }
            }
        }
    }
}
