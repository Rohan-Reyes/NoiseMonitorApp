package com.project02.noisemonitor.data

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.nio.charset.StandardCharsets

class ApiException(message: String) : IOException(message)

interface NoiseMonitorClient {
    suspend fun getStatus(baseUrl: String): Result<DeviceStatus>
    suspend fun postSet(baseUrl: String, params: Map<String, String>): Result<DeviceStatus>
}

class NoiseMonitorApi(
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
    private val connectTimeoutMs: Int = 2500,
    private val readTimeoutMs: Int = 2500
) : NoiseMonitorClient {

    override suspend fun getStatus(baseUrl: String): Result<DeviceStatus> = withContext(ioDispatcher) {
        runCatching {
            val normalized = normalizeBaseUrl(baseUrl)
            val url = URL("$normalized/status")
            val connection = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = connectTimeoutMs
                readTimeout = readTimeoutMs
                setRequestProperty("Accept", "application/json")
                setRequestProperty("Connection", "close")
            }
            try {
                readDeviceResponse(connection)
            } finally {
                connection.disconnect()
            }
        }
    }

    override suspend fun postSet(
        baseUrl: String,
        params: Map<String, String>
    ): Result<DeviceStatus> = withContext(ioDispatcher) {
        runCatching {
            val normalized = normalizeBaseUrl(baseUrl)
            val url = URL("$normalized/set")
            val body = encodeFormBody(params)
            val bytes = body.toByteArray(StandardCharsets.UTF_8)

            val connection = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = connectTimeoutMs
                readTimeout = readTimeoutMs
                doOutput = true
                setFixedLengthStreamingMode(bytes.size)
                setRequestProperty("Content-Type", "application/x-www-form-urlencoded; charset=UTF-8")
                setRequestProperty("Accept", "application/json")
                setRequestProperty("Connection", "close")
            }
            try {
                connection.outputStream.use { it.write(bytes) }
                readDeviceResponse(connection)
            } finally {
                connection.disconnect()
            }
        }
    }

    private fun readDeviceResponse(connection: HttpURLConnection): DeviceStatus {
        val code = connection.responseCode
        val stream = if (code in 200..299) connection.inputStream else connection.errorStream
        val text = stream?.bufferedReader(StandardCharsets.UTF_8)?.use { it.readText() }.orEmpty()

        if (code in 200..299) {
            return parseStatusJson(text)
        }

        val apiError = parseErrorJson(text)
        throw ApiException(apiError ?: "Device returned HTTP $code")
    }

    companion object {
        const val DEFAULT_BASE_URL = "http://192.168.4.1"

        fun normalizeBaseUrl(raw: String): String {
            val trimmed = raw.trim().trimEnd('/')
            if (trimmed.isEmpty()) return DEFAULT_BASE_URL
            return if (trimmed.startsWith("http://", ignoreCase = true) ||
                trimmed.startsWith("https://", ignoreCase = true)
            ) {
                trimmed
            } else {
                "http://$trimmed"
            }
        }

        fun encodeFormBody(params: Map<String, String>): String =
            params.entries.joinToString("&") { (key, value) ->
                "${URLEncoder.encode(key, "UTF-8")}=${URLEncoder.encode(value, "UTF-8")}"
            }

        /**
         * Lightweight, zero-dependency parser for the flat ESP32 /status JSON payload.
         * Works identically on Android and JVM unit tests.
         */
        fun parseStatusJson(raw: String): DeviceStatus {
            val map = parseFlatJsonObject(raw)
            fun num(key: String) = map[key] as? Double
            return DeviceStatus(
                db = num("db"),
                level = (map["level"] as? String) ?: "QUIET",
                state = (map["state"] as? String) ?: "Monitoring",
                preset = (map["preset"] as? String) ?: "Custom",
                presetIndex = num("presetIndex")?.toInt() ?: 3,
                orange = num("orange")?.toInt() ?: 60,
                red = num("red")?.toInt() ?: 75,
                volume = num("volume")?.toInt() ?: 22,
                cal = num("cal") ?: 10.0,
                vpp = num("vpp")?.toInt() ?: 0,
                measuring = (map["measuring"] as? Boolean) ?: true,
                paused = (map["paused"] as? Boolean) ?: false,
                voiceFault = (map["voiceFault"] as? Boolean) ?: false,
                saved = (map["saved"] as? Boolean) ?: true,
                firmware = map["fw"] as? String,
                uptimeS = num("uptime")?.toLong() ?: 0,
                battery = BatteryState.fromWire(map["battery"] as? String),
                batteryV = num("batteryV"),
                batteryPct = num("batteryPct")?.toInt(),
                loadMa = num("loadMa")?.toInt(),
                stats = if (map.containsKey("voiceCount")) SessionStats(
                    voiceWarnings = num("voiceCount")?.toInt() ?: 0,
                    buzzerAlerts = num("buzzerCount")?.toInt() ?: 0,
                    silenced = num("silencedCount")?.toInt() ?: 0,
                    quietS = num("quietS")?.toLong() ?: 0,
                    moderateS = num("moderateS")?.toLong() ?: 0,
                    loudS = num("loudS")?.toLong() ?: 0,
                    peakDb = num("peakDb"),
                    countingS = num("statsS")?.toLong() ?: 0
                ) else null
            )
        }

        fun parseErrorJson(raw: String): String? {
            if (raw.isBlank()) return null
            return runCatching {
                val map = parseFlatJsonObject(raw)
                map["error"] as? String
            }.getOrNull()
        }

        internal fun parseFlatJsonObject(raw: String): Map<String, Any?> {
            val input = raw.trim()
            if (!input.startsWith("{") || !input.endsWith("}")) {
                throw ApiException("Invalid JSON response from device")
            }

            val result = LinkedHashMap<String, Any?>()
            var i = 1
            val n = input.length - 1

            fun skipWs() {
                while (i < n && input[i].isWhitespace()) i++
            }

            fun readString(): String {
                if (i >= n || input[i] != '"') {
                    throw ApiException("Expected JSON string at index $i")
                }
                i++ // skip opening quote
                val sb = StringBuilder()
                while (i < n) {
                    val c = input[i++]
                    if (c == '"') return sb.toString()
                    if (c == '\\' && i < n) {
                        when (val esc = input[i++]) {
                            '"', '\\', '/' -> sb.append(esc)
                            'b' -> sb.append('\b')
                            'f' -> sb.append('\u000C')
                            'n' -> sb.append('\n')
                            'r' -> sb.append('\r')
                            't' -> sb.append('\t')
                            'u' -> {
                                if (i + 4 <= n) {
                                    val hex = input.substring(i, i + 4)
                                    sb.append(hex.toInt(16).toChar())
                                    i += 4
                                }
                            }
                            else -> sb.append(esc)
                        }
                    } else {
                        sb.append(c)
                    }
                }
                throw ApiException("Unterminated JSON string")
            }

            fun readLiteral(): Any? {
                val start = i
                while (i < n && input[i] != ',' && input[i] != '}' && !input[i].isWhitespace()) {
                    i++
                }
                val token = input.substring(start, i)
                return when (token) {
                    "null" -> null
                    "true" -> true
                    "false" -> false
                    else -> token.toDoubleOrNull()
                        ?: throw ApiException("Unexpected JSON token '$token'")
                }
            }

            skipWs()
            while (i < n) {
                val key = readString()
                skipWs()
                if (i >= n || input[i] != ':') {
                    throw ApiException("Expected ':' after key '$key'")
                }
                i++ // skip ':'
                skipWs()
                val value: Any? = if (i < n && input[i] == '"') {
                    readString()
                } else {
                    readLiteral()
                }
                result[key] = value
                skipWs()
                if (i < n && input[i] == ',') {
                    i++
                    skipWs()
                } else {
                    break
                }
            }
            return result
        }
    }
}
