package com.example.app21try6.firebase


import android.util.Log

object SyncLog {
    const val TAG = "SYNC"

    fun d(message: String) = Log.d(TAG, message)
    fun e(message: String, t: Throwable? = null) = Log.e(TAG, message, t)
}