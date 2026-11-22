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
}
