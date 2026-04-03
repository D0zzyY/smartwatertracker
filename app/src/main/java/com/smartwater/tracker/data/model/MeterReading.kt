package com.smartwater.tracker.data.model

import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId

data class MeterReading(
    @DocumentId
    val id: String = "",
    val userId: String = "",
    val reading: Double = 0.0,          // Current meter reading (m3 or liters)
    val previousReading: Double = 0.0,  // Previous reading for delta calc
    val consumption: Double = 0.0,      // Calculated usage = reading - previousReading
    val timestamp: Timestamp = Timestamp.now(),
    val date: String = "",              // yyyy-MM-dd for grouping
    val month: String = "",             // yyyy-MM for monthly grouping
    val notes: String = "",
    val source: String = "manual",      // manual or iot
    val deviceId: String = "",          // IoT device ID if applicable
    val unit: String = "liters"         // liters or m3
) {
    constructor() : this(
        id = "",
        userId = "",
        reading = 0.0,
        previousReading = 0.0,
        consumption = 0.0,
        timestamp = Timestamp.now(),
        date = "",
        month = "",
        notes = "",
        source = "manual",
        deviceId = "",
        unit = "liters"
    )
}
