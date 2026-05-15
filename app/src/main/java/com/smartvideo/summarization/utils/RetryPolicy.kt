package com.smartvideo.summarization.utils

import kotlinx.coroutines.delay
import timber.log.Timber
import kotlin.math.min
import kotlin.math.pow

/**
 * Generic exponential-backoff retry helper for suspend blocks.
 *
 * @param times max attempts (including the first).
 * @param initialDelayMs starting delay.
 * @param factor backoff multiplier.
 * @param maxDelayMs cap.
 * @param shouldRetry predicate to decide whether to retry for a given throwable.
 */
suspend fun <T> retryWithBackoff(
    times: Int = 3,
    initialDelayMs: Long = 500L,
    factor: Double = 2.0,
    maxDelayMs: Long = 8000L,
    shouldRetry: (Throwable) -> Boolean = { true },
    block: suspend () -> T
): T {
    var delayMs = initialDelayMs
    repeat(times - 1) { attempt ->
        try {
            return block()
        } catch (t: Throwable) {
            Timber.w(t, "retryWithBackoff attempt ${attempt + 1} failed")
            if (!shouldRetry(t)) throw t
            delay(delayMs)
            delayMs = min((delayMs * factor).toLong(), maxDelayMs)
        }
    }
    return block() // final attempt — throw if fails
}
