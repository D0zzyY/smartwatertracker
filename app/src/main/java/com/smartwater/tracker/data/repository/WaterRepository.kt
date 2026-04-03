package com.smartwater.tracker.data.repository

import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.smartwater.tracker.data.model.*
import kotlinx.coroutines.tasks.await
import java.text.SimpleDateFormat
import java.util.*

class WaterRepository {

    private val db = FirebaseFirestore.getInstance()
    private val auth = FirebaseAuth.getInstance()

    private val userId get() = auth.currentUser?.uid ?: "anonymous"

    private val readingsCollection
        get() = db.collection("users").document(userId).collection("meter_readings")

    private val devicesCollection
        get() = db.collection("users").document(userId).collection("iot_devices")

    // ─── Meter Readings ────────────────────────────────────────────────────────

    suspend fun addMeterReading(
        currentReading: Double,
        notes: String = "",
        unit: String = "liters"
    ): Result<MeterReading> = try {
        val dateFormat = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())
        val monthFormat = SimpleDateFormat("yyyy-MM", Locale.getDefault())
        val now = Date()

        // Get last reading to calculate consumption
        val lastReading = getLastReading()
        val previous = lastReading?.reading ?: 0.0
        val consumption = if (currentReading >= previous) currentReading - previous else currentReading

        val reading = MeterReading(
            userId = userId,
            reading = currentReading,
            previousReading = previous,
            consumption = consumption,
            timestamp = Timestamp.now(),
            date = dateFormat.format(now),
            month = monthFormat.format(now),
            notes = notes,
            source = "manual",
            unit = unit
        )

        val docRef = readingsCollection.add(reading).await()
        Result.success(reading.copy(id = docRef.id))
    } catch (e: Exception) {
        Result.failure(e)
    }

    suspend fun addIoTReading(
        currentReading: Double,
        deviceId: String,
        unit: String = "liters"
    ): Result<MeterReading> = try {
        val dateFormat = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())
        val monthFormat = SimpleDateFormat("yyyy-MM", Locale.getDefault())
        val now = Date()

        val lastReading = getLastReading()
        val previous = lastReading?.reading ?: 0.0
        val consumption = if (currentReading >= previous) currentReading - previous else currentReading

        val reading = MeterReading(
            userId = userId,
            reading = currentReading,
            previousReading = previous,
            consumption = consumption,
            timestamp = Timestamp.now(),
            date = dateFormat.format(now),
            month = monthFormat.format(now),
            source = "iot",
            deviceId = deviceId,
            unit = unit
        )

        val docRef = readingsCollection.add(reading).await()
        Result.success(reading.copy(id = docRef.id))
    } catch (e: Exception) {
        Result.failure(e)
    }

    private suspend fun getLastReading(): MeterReading? = try {
        val snapshot = readingsCollection
            .orderBy("timestamp", Query.Direction.DESCENDING)
            .limit(1)
            .get()
            .await()
        snapshot.documents.firstOrNull()?.toObject(MeterReading::class.java)
    } catch (e: Exception) { null }

    suspend fun getRecentReadings(limit: Long = 50): Result<List<MeterReading>> = try {
        val snapshot = readingsCollection
            .orderBy("timestamp", Query.Direction.DESCENDING)
            .limit(limit)
            .get()
            .await()
        val readings = snapshot.documents.mapNotNull { it.toObject(MeterReading::class.java)?.copy(id = it.id) }
        Result.success(readings)
    } catch (e: Exception) {
        Result.failure(e)
    }

    suspend fun getReadingsByMonth(month: String): Result<List<MeterReading>> = try {
        val snapshot = readingsCollection
            .whereEqualTo("month", month)
            .orderBy("timestamp", Query.Direction.ASCENDING)
            .get()
            .await()
        val readings = snapshot.documents.mapNotNull { it.toObject(MeterReading::class.java)?.copy(id = it.id) }
        Result.success(readings)
    } catch (e: Exception) {
        Result.failure(e)
    }

    suspend fun deleteReading(readingId: String): Result<Unit> = try {
        readingsCollection.document(readingId).delete().await()
        Result.success(Unit)
    } catch (e: Exception) {
        Result.failure(e)
    }

    // ─── Analytics ─────────────────────────────────────────────────────────────

    suspend fun getUsageSummary(): Result<UsageSummary> = try {
        val allReadings = getRecentReadings(100).getOrThrow()

        val dateFormat = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())
        val today = dateFormat.format(Date())
        val cal = Calendar.getInstance()

        // Today
        val todayUsage = allReadings.filter { it.date == today }.sumOf { it.consumption }

        // This week
        cal.set(Calendar.DAY_OF_WEEK, cal.firstDayOfWeek)
        val weekStart = dateFormat.format(cal.time)
        val weekUsage = allReadings.filter { it.date >= weekStart }.sumOf { it.consumption }

        // This month
        val monthFormat = SimpleDateFormat("yyyy-MM", Locale.getDefault())
        val thisMonth = monthFormat.format(Date())
        val monthUsage = allReadings.filter { it.month == thisMonth }.sumOf { it.consumption }

        val lastReading = allReadings.firstOrNull()
        val avgDaily = if (allReadings.isNotEmpty()) {
            allReadings.sumOf { it.consumption } / maxOf(allReadings.map { it.date }.toSet().size, 1)
        } else 0.0

        val status = when {
            monthUsage > 15000 -> UsageStatus.CRITICAL
            monthUsage > 10000 -> UsageStatus.HIGH
            monthUsage < 2000  -> UsageStatus.LOW
            else               -> UsageStatus.NORMAL
        }

        Result.success(
            UsageSummary(
                todayUsage = todayUsage,
                weekUsage = weekUsage,
                monthUsage = monthUsage,
                lastReading = lastReading?.reading ?: 0.0,
                lastReadingDate = lastReading?.date ?: "",
                avgDailyUsage = avgDaily,
                usageStatus = status
            )
        )
    } catch (e: Exception) {
        Result.failure(e)
    }

    suspend fun getDailyUsageForWeek(): Result<List<DailyUsage>> = try {
        val readings = getRecentReadings(200).getOrThrow()
        val dateFormat = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())
        val dayFormat = SimpleDateFormat("EEE", Locale.getDefault())

        // Last 7 days
        val grouped = readings.groupBy { it.date }
        val result = mutableListOf<DailyUsage>()
        val cal = Calendar.getInstance()

        for (i in 6 downTo 0) {
            cal.time = Date()
            cal.add(Calendar.DAY_OF_YEAR, -i)
            val dateStr = dateFormat.format(cal.time)
            val dayLabel = dayFormat.format(cal.time)
            val dayReadings = grouped[dateStr] ?: emptyList()
            result.add(
                DailyUsage(
                    date = dateStr,
                    dayLabel = dayLabel,
                    totalLiters = dayReadings.sumOf { it.consumption },
                    readingCount = dayReadings.size
                )
            )
        }
        Result.success(result)
    } catch (e: Exception) {
        Result.failure(e)
    }

    suspend fun getMonthlyUsage(months: Int = 6): Result<List<MonthlyUsage>> = try {
        val readings = getRecentReadings(500).getOrThrow()
        val monthFormat = SimpleDateFormat("yyyy-MM", Locale.getDefault())
        val labelFormat = SimpleDateFormat("MMM yyyy", Locale.getDefault())

        val grouped = readings.groupBy { it.month }
        val result = mutableListOf<MonthlyUsage>()
        val cal = Calendar.getInstance()

        for (i in (months - 1) downTo 0) {
            cal.time = Date()
            cal.set(Calendar.DAY_OF_MONTH, 1)
            cal.add(Calendar.MONTH, -i)
            val monthStr = monthFormat.format(cal.time)
            val label = labelFormat.format(cal.time)
            val monthReadings = grouped[monthStr] ?: emptyList()
            val total = monthReadings.sumOf { it.consumption }
            val days = monthReadings.map { it.date }.toSet().size
            result.add(
                MonthlyUsage(
                    month = monthStr,
                    monthLabel = label,
                    totalLiters = total,
                    avgDailyLiters = if (days > 0) total / days else 0.0,
                    readingCount = monthReadings.size
                )
            )
        }
        Result.success(result)
    } catch (e: Exception) {
        Result.failure(e)
    }

    // ─── IoT Devices ───────────────────────────────────────────────────────────

    suspend fun getIoTDevices(): Result<List<IoTDevice>> = try {
        val snapshot = devicesCollection.get().await()
        val devices = snapshot.documents.mapNotNull { it.toObject(IoTDevice::class.java)?.copy(id = it.id) }
        Result.success(devices)
    } catch (e: Exception) {
        Result.failure(e)
    }

    suspend fun registerIoTDevice(device: IoTDevice): Result<Unit> = try {
        devicesCollection.document(device.id).set(device).await()
        Result.success(Unit)
    } catch (e: Exception) {
        Result.failure(e)
    }
}
