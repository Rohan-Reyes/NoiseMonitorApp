package com.project02.noisemonitor.ui

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import com.github.takahirom.roborazzi.captureRoboImage
import com.project02.noisemonitor.data.ApiException
import com.project02.noisemonitor.data.BatteryState
import com.project02.noisemonitor.data.DeviceStatus
import com.project02.noisemonitor.data.NoiseMonitorClient
import com.project02.noisemonitor.data.SessionStats
import com.project02.noisemonitor.ui.theme.NoiseMonitorTheme
import kotlinx.coroutines.runBlocking
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Renders the main screen in a few device states to docs/screenshots/.
 * Run: gradlew testDebugUnitTest -Pscreenshots --tests "*ScreenshotTest*"
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w400dp-h2050dp-xxhdpi")
class ScreenshotTest {
    @get:Rule
    val compose = createComposeRule()

    @Before
    fun onlyWhenAsked() = assumeTrue(System.getProperty("screenshots") == "true")

    private fun status(
        db: Double? = 63.0,
        level: String = "MODERATE",
        state: String = "Monitoring",
        paused: Boolean = false,
        voiceFault: Boolean = false,
        battery: BatteryState = BatteryState.OK,
        batteryV: Double? = 7.62,
        batteryPct: Int? = 46,
        presetIndex: Int = 0,
        orange: Int = 55,
        red: Int = 70
    ) = DeviceStatus(
        db = db, level = level, state = state, preset = "Lecture", presetIndex = presetIndex,
        orange = orange, red = red, volume = 22, cal = 10.0, vpp = 140, measuring = !state.startsWith("Voice"),
        paused = paused, voiceFault = voiceFault, saved = true, firmware = "2.0.0", uptimeS = 4000,
        battery = battery, batteryV = batteryV, batteryPct = batteryPct, loadMa = 180,
        stats = SessionStats(
            voiceWarnings = 3, buzzerAlerts = 1, silenced = 1, quietS = 2700, moderateS = 760, loudS = 140,
            peakDb = 84.6, countingS = 3600
        )
    )

    private class Fake(val result: Result<DeviceStatus>) : NoiseMonitorClient {
        override suspend fun getStatus(baseUrl: String) = result
        override suspend fun postSet(baseUrl: String, params: Map<String, String>) = result
    }

    private fun shoot(name: String, result: Result<DeviceStatus>) {
        val vm = NoiseMonitorViewModel(client = Fake(result), autoStartPolling = false)
        runBlocking { vm.pollOnce() }
        compose.setContent { NoiseMonitorTheme { NoiseMonitorScreen(vm) } }
        compose.waitForIdle()
        compose.onRoot().captureRoboImage("${System.getProperty("screenshotDir")}/$name.png")
    }

    @Test fun moderate() = shoot("01-moderate", Result.success(status()))

    @Test fun loudLowBattery() = shoot(
        "02-loud-voice-fault-low-battery",
        Result.success(
            status(
                db = 81.0, level = "LOUD", state = "Grace period", voiceFault = true,
                battery = BatteryState.LOW, batteryV = 7.12, batteryPct = 15
            )
        )
    )

    @Test fun paused() = shoot(
        "03-paused-usb",
        Result.success(
            status(
                db = 48.0, level = "QUIET", state = "Paused", paused = true,
                battery = BatteryState.NONE, batteryV = null, batteryPct = null, presetIndex = 2, orange = 45, red = 60
            )
        )
    )

    @Test fun offline() = shoot("04-offline", Result.failure(ApiException("timeout")))
}
