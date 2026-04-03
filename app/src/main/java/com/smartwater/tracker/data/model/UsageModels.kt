package com.smartwater.tracker.data.model

data class DailyUsage(
    val date: String = "",        // "yyyy-MM-dd"
    val dayLabel: String = "",    // "Mon", "15 Jan", etc.
    val totalLiters: Double = 0.0,
    val readingCount: Int = 0
)

data class MonthlyUsage(
    val month: String = "",       // "yyyy-MM"
    val monthLabel: String = "",  // "Jan 2024"
    val totalLiters: Double = 0.0,
    val avgDailyLiters: Double = 0.0,
    val readingCount: Int = 0
)

data class UsageSummary(
    val todayUsage: Double = 0.0,
    val weekUsage: Double = 0.0,
    val monthUsage: Double = 0.0,
    val lastReading: Double = 0.0,
    val lastReadingDate: String = "",
    val avgDailyUsage: Double = 0.0,
    val usageStatus: UsageStatus = UsageStatus.NORMAL
)

enum class UsageStatus {
    LOW, NORMAL, HIGH, CRITICAL
}

data class IoTDevice(
    val id: String = "",
    val name: String = "",
    val location: String = "",
    val isOnline: Boolean = false,
    val lastSeen: String = "",
    val currentFlowRate: Double = 0.0  // liters/min
)
