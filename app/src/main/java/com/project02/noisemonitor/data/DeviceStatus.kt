package com.project02.noisemonitor.data

/**
 * Snapshot of the ESP32 Classroom Noise Monitor returned by GET /status and POST /set.
 */
data class DeviceStatus(
    val db: Double?,
    val level: String,
    val state: String,
    val preset: String,
    val presetIndex: Int,
    val orange: Int,
    val red: Int,
    val volume: Int,
    val cal: Double,
    val vpp: Int,
    val measuring: Boolean,
    val paused: Boolean,
    val voiceFault: Boolean,
    val saved: Boolean
) {
    val effectiveLevel: String
        get() = if (paused) "PAUSED" else level.uppercase()
}

enum class NoisePreset(
    val index: Int,
    val label: String,
    val orange: Int?,
    val red: Int?
) {
    LECTURE(0, "Lecture", 55, 70),
    GROUP_WORK(1, "Group work", 65, 80),
    EXAM(2, "Exam", 45, 60),
    CUSTOM(3, "Custom", null, null);

    val thresholdSubtitle: String
        get() = if (orange != null && red != null) "$orange/$red dB" else "Manual"

    companion object {
        fun fromIndex(index: Int): NoisePreset =
            entries.firstOrNull { it.index == index } ?: CUSTOM

        fun matchingThresholds(orange: Int, red: Int): NoisePreset =
            entries.firstOrNull { it.orange == orange && it.red == red } ?: CUSTOM
    }
}
