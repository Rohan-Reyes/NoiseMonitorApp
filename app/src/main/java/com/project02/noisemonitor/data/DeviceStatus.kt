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
    val saved: Boolean,
    // Firmware 2.0+ fields. Older firmware leaves them at these defaults.
    val firmware: String? = null,
    val uptimeS: Long = 0,
    val battery: BatteryState = BatteryState.NONE,
    val batteryV: Double? = null,
    val batteryPct: Int? = null,
    val loadMa: Int? = null,
    val stats: SessionStats? = null
) {
    val effectiveLevel: String
        get() = if (paused) "PAUSED" else level.uppercase()
}

enum class BatteryState(val wire: String) {
    NONE("none"), OK("ok"), FULL("full"), LOW("low"), CRITICAL("critical");

    companion object {
        fun fromWire(value: String?): BatteryState =
            entries.firstOrNull { it.wire == value } ?: NONE
    }
}

/** Counts since the device started or since the last reset. */
data class SessionStats(
    val voiceWarnings: Int,
    val buzzerAlerts: Int,
    val silenced: Int,
    val quietS: Long,
    val moderateS: Long,
    val loudS: Long,
    val peakDb: Double?,
    val countingS: Long
)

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
