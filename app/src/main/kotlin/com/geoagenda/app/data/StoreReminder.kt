package com.geoagenda.app.data

import kotlinx.serialization.Serializable
import java.util.UUID

@Serializable
data class StoreReminder(
    val id: String = UUID.randomUUID().toString(),
    val storeName: String,
    val taskDescription: String,
    val address: String = "",
    val latitude: Double,
    val longitude: Double,
    val radiusMeters: Float = 500f,
    val isActive: Boolean = true,
    val isCompleted: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
    val lastTriggeredAt: Long? = null
)
