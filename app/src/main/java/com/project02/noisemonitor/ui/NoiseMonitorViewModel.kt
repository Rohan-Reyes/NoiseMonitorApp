package com.project02.noisemonitor.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.project02.noisemonitor.data.DeviceStatus
import com.project02.noisemonitor.data.NoiseMonitorApi
import com.project02.noisemonitor.data.NoiseMonitorClient
import com.project02.noisemonitor.data.NoisePreset
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

enum class ConnectionState {
    CONNECTING,
    CONNECTED,
    OFFLINE
}

data class NoiseMonitorUiState(
    val baseUrl: String = NoiseMonitorApi.DEFAULT_BASE_URL,
    val connectionState: ConnectionState = ConnectionState.CONNECTING,
    val status: DeviceStatus? = null,
    val draftOrange: Int = 60,
    val draftRed: Int = 75,
    val draftVolume: Int = 22,
    val draftCal: Double = 10.0,
    val draftPresetIndex: Int = 3,
    val isEditingSettings: Boolean = false,
    val isSendingAction: Boolean = false,
    val errorMessage: String? = null,
    val snackbarMessage: String? = null
) {
    val hasLocalEdits: Boolean
        get() {
            val s = status ?: return isEditingSettings
            return isEditingSettings && (
                draftOrange != s.orange ||
                    draftRed != s.red ||
                    draftVolume != s.volume ||
                    abs(draftCal - s.cal) > 0.01 ||
                    draftPresetIndex != s.presetIndex
                )
        }

    val hasUnsavedChanges: Boolean
        get() = hasLocalEdits || (status != null && !status.saved)
}

class NoiseMonitorViewModel(
    private val client: NoiseMonitorClient = NoiseMonitorApi(),
    initialBaseUrl: String = NoiseMonitorApi.DEFAULT_BASE_URL,
    private val onPersistBaseUrl: (String) -> Unit = {},
    private val pollIntervalMs: Long = 1000L,
    autoStartPolling: Boolean = true
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        NoiseMonitorUiState(baseUrl = NoiseMonitorApi.normalizeBaseUrl(initialBaseUrl))
    )
    val uiState: StateFlow<NoiseMonitorUiState> = _uiState.asStateFlow()

    private var pollingJob: Job? = null

    init {
        if (autoStartPolling) {
            startPolling()
        }
    }

    fun startPolling() {
        if (pollingJob?.isActive == true) return
        pollingJob = viewModelScope.launch {
            while (isActive) {
                pollOnce()
                delay(pollIntervalMs)
            }
        }
    }

    fun stopPolling() {
        pollingJob?.cancel()
        pollingJob = null
    }

    suspend fun pollOnce() {
        val url = _uiState.value.baseUrl
        val result = client.getStatus(url)
        result.fold(
            onSuccess = { deviceStatus ->
                applyIncomingStatus(deviceStatus, forceSyncDrafts = false)
            },
            onFailure = { err ->
                _uiState.update { state ->
                    state.copy(
                        connectionState = ConnectionState.OFFLINE,
                        errorMessage = err.message ?: "Unable to reach $url"
                    )
                }
            }
        )
    }

    fun retryNow() {
        _uiState.update { it.copy(connectionState = ConnectionState.CONNECTING, errorMessage = null) }
        viewModelScope.launch { pollOnce() }
    }

    fun updateBaseUrl(rawUrl: String) {
        val normalized = NoiseMonitorApi.normalizeBaseUrl(rawUrl)
        onPersistBaseUrl(normalized)
        _uiState.update {
            it.copy(
                baseUrl = normalized,
                connectionState = ConnectionState.CONNECTING,
                errorMessage = null,
                isEditingSettings = false
            )
        }
        viewModelScope.launch { pollOnce() }
    }

    fun silence() {
        sendQuickAction(
            params = mapOf("silence" to "1"),
            successMessage = "Alarm silenced. It can warn again in 10 seconds."
        )
    }

    fun togglePause() {
        val currentlyPaused = _uiState.value.status?.paused ?: false
        val nextPaused = !currentlyPaused
        sendQuickAction(
            params = mapOf("paused" to if (nextPaused) "1" else "0"),
            successMessage = if (nextPaused) "Paused. Lights and alarms are off." else "Listening again"
        )
    }

    fun testVoice() {
        sendQuickAction(
            params = mapOf("testVoice" to "1"),
            successMessage = "Playing \"Yohoo, Quiet!\""
        )
    }

    fun resetStats() {
        sendQuickAction(
            params = mapOf("resetStats" to "1"),
            successMessage = "Counts reset"
        )
    }

    fun selectPreset(preset: NoisePreset) {
        if (preset == NoisePreset.CUSTOM) {
            _uiState.update {
                it.copy(
                    draftPresetIndex = NoisePreset.CUSTOM.index,
                    isEditingSettings = true
                )
            }
            return
        }

        val orange = preset.orange ?: _uiState.value.draftOrange
        val red = preset.red ?: _uiState.value.draftRed
        _uiState.update {
            it.copy(
                draftPresetIndex = preset.index,
                draftOrange = orange,
                draftRed = red,
                isEditingSettings = false
            )
        }

        sendQuickAction(
            params = mapOf("preset" to preset.index.toString()),
            successMessage = "${preset.label} mode on ($orange / $red dB)",
            forceSyncDrafts = true
        )
    }

    fun updateDraftOrange(value: Int) {
        val clampedOrange = value.coerceIn(MIN_ORANGE, MAX_ORANGE)
        _uiState.update { state ->
            val enforcedRed = state.draftRed.coerceAtLeast(clampedOrange + MIN_GAP).coerceAtMost(MAX_RED)
            val matchedPreset = NoisePreset.matchingThresholds(clampedOrange, enforcedRed)
            state.copy(
                draftOrange = clampedOrange,
                draftRed = enforcedRed,
                draftPresetIndex = matchedPreset.index,
                isEditingSettings = true
            )
        }
    }

    fun updateDraftRed(value: Int) {
        _uiState.update { state ->
            val minAllowedRed = (state.draftOrange + MIN_GAP).coerceAtMost(MAX_RED)
            val clampedRed = value.coerceIn(minAllowedRed, MAX_RED)
            val matchedPreset = NoisePreset.matchingThresholds(state.draftOrange, clampedRed)
            state.copy(
                draftRed = clampedRed,
                draftPresetIndex = matchedPreset.index,
                isEditingSettings = true
            )
        }
    }

    fun updateDraftVolume(value: Int) {
        val clamped = value.coerceIn(MIN_VOLUME, MAX_VOLUME)
        _uiState.update {
            it.copy(
                draftVolume = clamped,
                isEditingSettings = true
            )
        }
    }

    fun updateDraftCal(value: Double) {
        val stepped = ((value * 2.0).roundToInt() / 2.0).coerceIn(MIN_CAL, MAX_CAL)
        _uiState.update {
            it.copy(
                draftCal = stepped,
                isEditingSettings = true
            )
        }
    }

    fun stepDraftCal(delta: Double) {
        updateDraftCal(_uiState.value.draftCal + delta)
    }

    fun discardDraftChanges() {
        val s = _uiState.value.status ?: return
        _uiState.update {
            it.copy(
                draftOrange = s.orange,
                draftRed = s.red,
                draftVolume = s.volume,
                draftCal = s.cal,
                draftPresetIndex = s.presetIndex,
                isEditingSettings = false
            )
        }
    }

    fun applyAndSaveSettings() {
        val state = _uiState.value
        val orange = state.draftOrange.coerceIn(MIN_ORANGE, MAX_ORANGE)
        val red = state.draftRed.coerceIn(orange + MIN_GAP, MAX_RED)
        val volume = state.draftVolume.coerceIn(MIN_VOLUME, MAX_VOLUME)
        val cal = ((state.draftCal * 2.0).roundToInt() / 2.0).coerceIn(MIN_CAL, MAX_CAL)
        val preset = NoisePreset.matchingThresholds(orange, red).index

        val params = linkedMapOf(
            "preset" to preset.toString(),
            "orange" to orange.toString(),
            "red" to red.toString(),
            "volume" to volume.toString(),
            "cal" to String.format(Locale.US, "%.1f", cal)
        )

        sendQuickAction(
            params = params,
            successMessage = "Saved on the device",
            forceSyncDrafts = true
        )
    }

    fun clearSnackbar() {
        _uiState.update { it.copy(snackbarMessage = null) }
    }

    private fun sendQuickAction(
        params: Map<String, String>,
        successMessage: String,
        forceSyncDrafts: Boolean = false
    ) {
        val url = _uiState.value.baseUrl
        viewModelScope.launch {
            _uiState.update { it.copy(isSendingAction = true) }
            val result = client.postSet(url, params)
            result.fold(
                onSuccess = { deviceStatus ->
                    applyIncomingStatus(
                        deviceStatus = deviceStatus,
                        forceSyncDrafts = forceSyncDrafts,
                        snackbar = successMessage
                    )
                },
                onFailure = { err ->
                    _uiState.update {
                        it.copy(
                            isSendingAction = false,
                            snackbarMessage = err.message ?: "Not sent. Check the Wi-Fi connection to the device."
                        )
                    }
                }
            )
        }
    }

    private fun applyIncomingStatus(
        deviceStatus: DeviceStatus,
        forceSyncDrafts: Boolean,
        snackbar: String? = null
    ) {
        _uiState.update { state ->
            val syncDrafts = forceSyncDrafts || !state.isEditingSettings || state.status == null
            state.copy(
                connectionState = ConnectionState.CONNECTED,
                status = deviceStatus,
                draftOrange = if (syncDrafts) deviceStatus.orange.coerceIn(MIN_ORANGE, MAX_ORANGE) else state.draftOrange,
                draftRed = if (syncDrafts) deviceStatus.red.coerceIn(MIN_RED, MAX_RED) else state.draftRed,
                draftVolume = if (syncDrafts) deviceStatus.volume.coerceIn(MIN_VOLUME, MAX_VOLUME) else state.draftVolume,
                draftCal = if (syncDrafts) deviceStatus.cal.coerceIn(MIN_CAL, MAX_CAL) else state.draftCal,
                draftPresetIndex = if (syncDrafts) deviceStatus.presetIndex.coerceIn(0, 3) else state.draftPresetIndex,
                isEditingSettings = if (forceSyncDrafts) false else state.isEditingSettings,
                isSendingAction = false,
                errorMessage = null,
                snackbarMessage = snackbar ?: state.snackbarMessage
            )
        }
    }

    companion object {
        const val MIN_ORANGE = 40
        const val MAX_ORANGE = 95
        const val MIN_RED = 45
        const val MAX_RED = 100
        const val MIN_GAP = 5
        const val MIN_VOLUME = 0
        const val MAX_VOLUME = 30
        const val MIN_CAL = -40.0
        const val MAX_CAL = 80.0

        fun factory(
            initialBaseUrl: String,
            onPersistBaseUrl: (String) -> Unit
        ): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                return NoiseMonitorViewModel(
                    client = NoiseMonitorApi(),
                    initialBaseUrl = initialBaseUrl,
                    onPersistBaseUrl = onPersistBaseUrl
                ) as T
            }
        }
    }
}
