package com.smartwater.tracker.data.repository

import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.database.ValueEventListener
import com.smartwater.tracker.data.model.IoTDevice

/**
 * Listens to the Firebase Realtime Database path:
 *   /iot_readings/{userId}/{deviceId}/latest
 */
class IoTRealtimeListener(
    private val onNewReading: (deviceId: String, reading: Double, flowRate: Double) -> Unit,
    private val onDeviceStatusChange: (device: IoTDevice) -> Unit
) {
    private val rtdb = FirebaseDatabase.getInstance()
    private val auth = FirebaseAuth.getInstance()
    private val userId get() = auth.currentUser?.uid

    private var activeListeners = mutableMapOf<String, Pair<String, ValueEventListener>>() // deviceId -> (uid, listener)

    fun startListening(deviceId: String) {
        val uid = userId ?: return
        
        // Avoid duplicate listeners for the same device+user
        if (activeListeners.containsKey(deviceId)) return

        val ref = rtdb.getReference("iot_readings/$uid/$deviceId/latest")

        val listener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                if (!snapshot.exists()) return

                // Safe conversion from RTDB which might return Long for integer values
                val reading = when(val v = snapshot.child("reading").value) {
                    is Number -> v.toDouble()
                    else -> 0.0
                }
                val flowRate = when(val v = snapshot.child("flowRate").value) {
                    is Number -> v.toDouble()
                    else -> 0.0
                }
                val isOnline = snapshot.child("online").getValue(Boolean::class.java) ?: true

                onNewReading(deviceId, reading, flowRate)

                onDeviceStatusChange(
                    IoTDevice(
                        id = deviceId,
                        name = snapshot.child("name").getValue(String::class.java) ?: deviceId,
                        location = snapshot.child("location").getValue(String::class.java) ?: "",
                        isOnline = isOnline,
                        lastSeen = snapshot.child("timestamp").value?.toString() ?: "",
                        currentFlowRate = flowRate
                    )
                )
            }

            override fun onCancelled(error: DatabaseError) {}
        }

        ref.addValueEventListener(listener)
        activeListeners[deviceId] = uid to listener
    }

    fun stopAll() {
        activeListeners.forEach { (deviceId, pair) ->
            val (uid, listener) = pair
            rtdb.getReference("iot_readings/$uid/$deviceId/latest")
                .removeEventListener(listener)
        }
        activeListeners.clear()
    }
}
