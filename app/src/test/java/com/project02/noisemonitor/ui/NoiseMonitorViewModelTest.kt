package com.project02.noisemonitor.ui

import com.project02.noisemonitor.data.DeviceStatus
import com.project02.noisemonitor.data.NoiseMonitorClient
import com.project02.noisemonitor.data.NoisePreset
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class NoiseMonitorViewModelTest {

    private val testDispatcher = StandardTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun sampleStatus(
        db: Double? = 42.3,
        orange: Int = 55,
        red: Int = 70,
        volume: Int = 22,
        cal: Double = 10.0,
        presetIndex: Int = 0,
        paused: Boolean = false
    ) = DeviceStatus(
        db = db,
        level = "QUIET",
        state = "Monitoring",
        preset = NoisePreset.fromIndex(presetIndex).label,
        presetIndex = presetIndex,
        orange = orange,
        red = red,
        volume = volume,
        cal = cal,
        vpp = 41,
        measuring = true,
        paused = paused,
        voiceFault = false,
        saved = true
    )

    private class FakeClient(var nextStatus: DeviceStatus) : NoiseMonitorClient {
        val postedParams = mutableListOf<Map<String, String>>()

        override suspend fun getStatus(baseUrl: String): Result<DeviceStatus> =
            Result.success(nextStatus)

        override suspend fun postSet(baseUrl: String, params: Map<String, String>): Result<DeviceStatus> {
            postedParams.add(params)
            val updated = nextStatus.copy(
                orange = params["orange"]?.toIntOrNull() ?: nextStatus.orange,
                red = params["red"]?.toIntOrNull() ?: nextStatus.red,
                volume = params["volume"]?.toIntOrNull() ?: nextStatus.volume,
                cal = params["cal"]?.toDoubleOrNull() ?: nextStatus.cal,
                presetIndex = params["preset"]?.toIntOrNull() ?: nextStatus.presetIndex,
                paused = params["paused"]?.let { it == "1" } ?: nextStatus.paused
            )
            nextStatus = updated
            return Result.success(updated)
        }
    }

    @Test
    fun pollDoesNotClobberDraftsWhileUserIsEditing() = runTest {
        val client = FakeClient(sampleStatus(db = 42.3, orange = 55, red = 70, volume = 22))
        val vm = NoiseMonitorViewModel(client = client, autoStartPolling = false)

        vm.pollOnce()
        assertEquals(55, vm.uiState.value.draftOrange)

        // User edits slider locally
        vm.updateDraftOrange(62)
        vm.updateDraftVolume(28)
        assertTrue(vm.uiState.value.hasUnsavedChanges)

        // Next poll arrives with updated live dB but old device settings
        client.nextStatus = sampleStatus(db = 64.8, orange = 55, red = 70, volume = 22)
        vm.pollOnce()

        assertEquals(64.8, vm.uiState.value.status?.db!!, 0.001)
        assertEquals(62, vm.uiState.value.draftOrange)
        assertEquals(28, vm.uiState.value.draftVolume)
    }

    @Test
    fun redLimitAlwaysEnforcesAtLeastOrangePlusFive() = runTest {
        val client = FakeClient(sampleStatus(orange = 55, red = 70))
        val vm = NoiseMonitorViewModel(client = client, autoStartPolling = false)
        vm.pollOnce()

        vm.updateDraftOrange(68)
        assertEquals(68, vm.uiState.value.draftOrange)
        assertEquals(73, vm.uiState.value.draftRed)

        vm.updateDraftRed(60)
        assertEquals(73, vm.uiState.value.draftRed)
    }

    @Test
    fun calibrationStepsInHalfDbIncrementsAndClamps() = runTest {
        val client = FakeClient(sampleStatus(cal = 0.0))
        val vm = NoiseMonitorViewModel(client = client, autoStartPolling = false)
        vm.pollOnce()

        vm.stepDraftCal(0.5)
        assertEquals(0.5, vm.uiState.value.draftCal, 0.001)

        vm.updateDraftCal(99.0)
        assertEquals(80.0, vm.uiState.value.draftCal, 0.001)

        vm.updateDraftCal(-99.0)
        assertEquals(-40.0, vm.uiState.value.draftCal, 0.001)
    }

    @Test
    fun applyAndSavePostsValidatedParametersAndClearsEditingFlag() = runTest {
        val client = FakeClient(sampleStatus(orange = 55, red = 70, volume = 22, cal = 10.0))
        val vm = NoiseMonitorViewModel(client = client, autoStartPolling = false)
        vm.pollOnce()

        vm.updateDraftOrange(60)
        vm.updateDraftRed(75)
        vm.updateDraftVolume(25)
        vm.updateDraftCal(12.5)
        vm.applyAndSaveSettings()
        advanceUntilIdle()

        assertFalse(vm.uiState.value.hasLocalEdits)
        val posted = client.postedParams.last()
        assertEquals("3", posted["preset"])
        assertEquals("60", posted["orange"])
        assertEquals("75", posted["red"])
        assertEquals("25", posted["volume"])
        assertEquals("12.5", posted["cal"])
    }

    @Test
    fun resetStatsPostsResetField() = runTest {
        val client = FakeClient(sampleStatus())
        val vm = NoiseMonitorViewModel(client = client, autoStartPolling = false)
        vm.pollOnce()
        vm.resetStats()
        advanceUntilIdle()
        assertEquals(mapOf("resetStats" to "1"), client.postedParams.last())
        assertEquals("Counts reset", vm.uiState.value.snackbarMessage)
    }
}
