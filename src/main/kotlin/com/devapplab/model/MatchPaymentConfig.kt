package com.devapplab.model

class MatchPaymentConfig(
    val maxJoinPaymentWindowHours: Long,
    private val captureWindowHoursSource: () -> Long
) {
    /** Read on every access: it follows Firebase Remote Config (see CaptureWindowProvider). */
    val captureWindowHours: Long get() = captureWindowHoursSource()
}
