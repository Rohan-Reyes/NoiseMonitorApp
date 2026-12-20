package com.project02.noisemonitor.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class NoiseMonitorApiTest {

    @Test
    fun parseStatusJson_parsesFullPayload() {
        val json = """
            {"db":42.3,"level":"QUIET","state":"Monitoring","preset":"Lecture","presetIndex":0,"orange":55,"red":70,"volume":22,"cal":10.0,"vpp":41,"measuring":true,"paused":false,"voiceFault":false,"saved":true}
        """.trimIndent()

        val status = NoiseMonitorApi.parseStatusJson(json)
        assertEquals(42.3, status.db!!, 0.001)
        assertEquals("QUIET", status.level)
        assertEquals("Monitoring", status.state)
        assertEquals("Lecture", status.preset)
        assertEquals(0, status.presetIndex)
        assertEquals(55, status.orange)
        assertEquals(70, status.red)
        assertEquals(22, status.volume)
        assertEquals(10.0, status.cal, 0.001)
        assertEquals(41, status.vpp)
        assertTrue(status.measuring)
        assertFalse(status.paused)
        assertFalse(status.voiceFault)
        assertTrue(status.saved)
    }

    @Test
    fun parseStatusJson_handlesNullDbAndFaultFlags() {
        val json = """
            {"db":null,"level":"QUIET","state":"Settling","preset":"Exam","presetIndex":2,"orange":45,"red":60,"volume":18,"cal":-2.5,"vpp":12,"measuring":false,"paused":true,"voiceFault":true,"saved":false}
        """.trimIndent()

        val status = NoiseMonitorApi.parseStatusJson(json)
        assertNull(status.db)
        assertEquals("PAUSED", status.effectiveLevel)
        assertEquals("Exam", status.preset)
        assertEquals(2, status.presetIndex)
        assertEquals(-2.5, status.cal, 0.001)
        assertTrue(status.paused)
        assertTrue(status.voiceFault)
        assertFalse(status.saved)
    }

    @Test
    fun parseErrorJson_extractsErrorMessage() {
        val error = NoiseMonitorApi.parseErrorJson("""{"error":"red must be >= orange + 5"}""")
        assertEquals("red must be >= orange + 5", error)
    }

    @Test
    fun normalizeBaseUrl_addsHttpAndTrimsTrailingSlash() {
        assertEquals("http://192.168.4.1", NoiseMonitorApi.normalizeBaseUrl("192.168.4.1/"))
        assertEquals("http://192.168.1.42", NoiseMonitorApi.normalizeBaseUrl("  http://192.168.1.42///  "))
        assertEquals("http://192.168.4.1", NoiseMonitorApi.normalizeBaseUrl("   "))
    }

    @Test
    fun parseStatusJson_readsFirmware2BatteryAndSessionFields() {
        // Exact field order and format of firmware 2.0.0 statusJson().
        val raw = """{"fw":"2.0.0","uptime":3725,"db":63.4,"level":"MODERATE","state":"Monitoring","preset":"Custom","presetIndex":3,"orange":60,"red":75,"volume":22,"cal":10.0,"vpp":120,"measuring":true,"paused":false,"voiceFault":false,"saved":true,"battery":"low","batteryV":7.15,"batteryPct":15,"loadMa":182,"voiceCount":4,"buzzerCount":1,"silencedCount":2,"quietS":3000,"moderateS":500,"loudS":125,"peakDb":88.2,"statsS":3720}"""
        val status = NoiseMonitorApi.parseStatusJson(raw)
        assertEquals("2.0.0", status.firmware)
        assertEquals(3725L, status.uptimeS)
        assertEquals(BatteryState.LOW, status.battery)
        assertEquals(7.15, status.batteryV!!, 0.001)
        assertEquals(15, status.batteryPct)
        assertEquals(182, status.loadMa)
        val stats = status.stats!!
        assertEquals(4, stats.voiceWarnings)
        assertEquals(1, stats.buzzerAlerts)
        assertEquals(2, stats.silenced)
        assertEquals(125L, stats.loudS)
        assertEquals(88.2, stats.peakDb!!, 0.001)
        assertEquals(3720L, stats.countingS)
    }

    @Test
    fun parseStatusJson_toleratesFirmware1AndNoBattery() {
        val v1 = NoiseMonitorApi.parseStatusJson(
            """{"db":null,"level":"QUIET","state":"Settling","preset":"Custom","presetIndex":3,"orange":60,"red":75,"volume":22,"cal":10.0,"vpp":0,"measuring":false,"paused":false,"voiceFault":false,"saved":true}"""
        )
        assertNull(v1.firmware)
        assertNull(v1.stats)
        assertEquals(BatteryState.NONE, v1.battery)

        val usb = NoiseMonitorApi.parseStatusJson(
            """{"fw":"2.0.0","uptime":5,"db":null,"level":"QUIET","state":"Settling","preset":"Custom","presetIndex":3,"orange":60,"red":75,"volume":22,"cal":10.0,"vpp":0,"measuring":false,"paused":false,"voiceFault":false,"saved":true,"battery":"none","batteryV":null,"batteryPct":null,"loadMa":null,"voiceCount":0,"buzzerCount":0,"silencedCount":0,"quietS":0,"moderateS":0,"loudS":0,"peakDb":null,"statsS":5}"""
        )
        assertEquals(BatteryState.NONE, usb.battery)
        assertNull(usb.batteryPct)
        assertNull(usb.stats!!.peakDb)
    }
}
