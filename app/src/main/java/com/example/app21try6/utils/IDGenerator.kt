package com.example.app21try6.utils

import java.util.concurrent.atomic.AtomicLong

/**
 * Unique, increasing Long IDs based on the clock.
 * Two calls in the same millisecond still get different IDs.
 */
object IdGenerator {
    private val last = AtomicLong(0L)

    fun next(): Long {
        while (true) {
            val now = System.currentTimeMillis()
            val prev = last.get()
            val candidate = if (now > prev) now else prev + 1
            if (last.compareAndSet(prev, candidate)) return candidate
        }
    }
}