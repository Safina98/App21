package com.example.app21try6.firebase

import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.database.ValueEventListener
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

object FirebaseConnection {

   val db: FirebaseDatabase by lazy { FirebaseDatabase.getInstance("https://onlineapp21-2679d-default-rtdb.asia-southeast1.firebasedatabase.app/") }

    private val _isConnected = MutableStateFlow(false)
    val isConnected: StateFlow<Boolean> = _isConnected

    private var started = false

    /** Call once from Application.onCreate. */
    fun start() {
        if (started) return
        started = true

        SyncLog.d("Starting Firebase connection listener")

        // ".info/connected" is a special path Firebase maintains by itself.
        // It is true while this device has a live connection to the server.
        db.getReference(".info/connected")
            .addValueEventListener(object : ValueEventListener {
                override fun onDataChange(snapshot: DataSnapshot) {
                    val connected = snapshot.getValue(Boolean::class.java) ?: false
                    _isConnected.value = connected
                    SyncLog.d("Connection state changed: connected=$connected")
                }

                override fun onCancelled(error: DatabaseError) {
                    SyncLog.e("Connection listener cancelled: ${error.message}")
                }
            })
    }

    /**
     * Writes a small value, then reads it back.
     * Proves that your database URL, google-services.json and security rules are OK.
     */
    fun runTest() {
        SyncLog.d("Running connection test")
        val ref = db.getReference("connection_test/ping")

        ref.setValue(System.currentTimeMillis())
            .addOnSuccessListener {
                SyncLog.d("Test write OK")
                ref.get()
                    .addOnSuccessListener { SyncLog.d("Test read OK: value=${it.value}") }
                    .addOnFailureListener { SyncLog.e("Test read FAILED", it) }
            }
            .addOnFailureListener { SyncLog.e("Test write FAILED", it) }
    }
}