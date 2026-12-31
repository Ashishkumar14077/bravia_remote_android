package com.ashish.braviaremote.protocol

import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

/**
 * Optional Sony BRAVIA IP Control (IRCC over HTTP) client.
 * When the user enables IP Control + Pre-Shared Key (PSK) on the TV:
 *   Settings -> Network & Internet -> Home network -> IP control
 * this sends Sony's exact physical-remote codes for Input, HDMI 1-4, Settings, Action Menu, etc.
 */
class SonyIrccClient {
    @Volatile
    private var cachedHost: String = ""
    @Volatile
    private var codeMap: Map<String, String> = emptyMap()

    // Well-known fallback IRCC codes used across Sony BRAVIA Android/Google TV models.
    private val fallbackCodes = mapOf(
        "Input" to "AAAAAQAAAAEAAAAlAw==",
        "Hdmi1" to "AAAAAgAAABoAAABaAw==",
        "Hdmi2" to "AAAAAgAAABoAAABbAw==",
        "Hdmi3" to "AAAAAgAAABoAAABcAw==",
        "Hdmi4" to "AAAAAgAAABoAAABdAw==",
        "Options" to "AAAAAgAAAJcAAAA2Aw==",
        "ActionMenu" to "AAAAAgAAAMQAAABLAw==",
        "Settings" to "AAAAAgAAAJcAAAA2Aw==",
        "Tv" to "AAAAAQAAAAEAAAAkAw==",
    )

    private fun ensureCodes(host: String, psk: String) {
        if (host == cachedHost && codeMap.isNotEmpty()) return
        runCatching {
            val conn = (URL("http://$host/sony/system").openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 2500
                readTimeout = 2500
                doOutput = true
                setRequestProperty("Content-Type", "application/json")
                setRequestProperty("X-Auth-PSK", psk)
            }
            val body = """{"method":"getRemoteControllerInfo","id":1,"params":[],"version":"1.0"}"""
            conn.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
            if (conn.responseCode == 200) {
                val resp = conn.inputStream.bufferedReader().readText()
                val json = JSONObject(resp)
                val result = json.optJSONArray("result")
                if (result != null && result.length() >= 2) {
                    val arr: JSONArray = result.getJSONArray(1)
                    val parsed = HashMap<String, String>(arr.length())
                    for (i in 0 until arr.length()) {
                        val obj = arr.getJSONObject(i)
                        val name = obj.optString("name")
                        val value = obj.optString("value")
                        if (name.isNotEmpty() && value.isNotEmpty()) {
                            parsed[name] = value
                        }
                    }
                    if (parsed.isNotEmpty()) {
                        codeMap = parsed
                        cachedHost = host
                    }
                }
            }
            conn.disconnect()
        }
    }

    fun sendCommand(host: String, psk: String, vararg names: String): Result<String> = runCatching {
        require(psk.isNotBlank()) { "Sony IP Control PSK is empty" }
        ensureCodes(host, psk)
        var chosenName = ""
        var ircc = ""
        for (n in names) {
            val c = codeMap[n] ?: fallbackCodes[n]
            if (!c.isNullOrEmpty()) {
                chosenName = n
                ircc = c
                break
            }
        }
        require(ircc.isNotEmpty()) { "IRCC code not found for ${names.joinToString()}" }

        val xml = """
            <?xml version="1.0"?>
            <s:Envelope xmlns:s="http://schemas.xmlsoap.org/soap/envelope/" s:encodingStyle="http://schemas.xmlsoap.org/soap/encoding/">
              <s:Body>
                <u:X_SendIRCC xmlns:u="urn:schemas-sony-com:service:IRCC:1">
                  <IRCCCode>$ircc</IRCCCode>
                </u:X_SendIRCC>
              </s:Body>
            </s:Envelope>
        """.trimIndent()

        val conn = (URL("http://$host/sony/ircc").openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = 2500
            readTimeout = 2500
            doOutput = true
            setRequestProperty("Content-Type", "text/xml; charset=UTF-8")
            setRequestProperty("SOAPACTION", "\"urn:schemas-sony-com:service:IRCC:1#X_SendIRCC\"")
            setRequestProperty("X-Auth-PSK", psk)
        }
        conn.outputStream.use { it.write(xml.toByteArray(Charsets.UTF_8)) }
        val status = conn.responseCode
        conn.disconnect()
        if (status !in 200..299) {
            error("Sony IRCC HTTP $status — check IP Control & PSK on TV")
        }
        chosenName
    }

    /** Queries Sony /sony/avContent for the currently active input / Live TV program title (if available). */
    fun getPlayingContentInfo(host: String, psk: String): String? {
        if (psk.isBlank()) return null
        return runCatching {
            val conn = (URL("http://$host/sony/avContent").openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 2000
                readTimeout = 2000
                doOutput = true
                setRequestProperty("Content-Type", "application/json")
                setRequestProperty("X-Auth-PSK", psk)
            }
            val body = """{"method":"getPlayingContentInfo","id":1,"params":[],"version":"1.0"}"""
            conn.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
            if (conn.responseCode != 200) {
                conn.disconnect()
                return null
            }
            val resp = conn.inputStream.bufferedReader().readText()
            conn.disconnect()
            val result = JSONObject(resp).optJSONArray("result") ?: return null
            if (result.length() == 0) return null
            val info = result.getJSONObject(0)
            val title = info.optString("title").ifEmpty { info.optString("uri") }
            val prog = info.optString("programTitle")
            when {
                title.isNotBlank() && prog.isNotBlank() -> "$title · $prog"
                title.isNotBlank() -> title
                else -> null
            }
        }.getOrNull()
    }
}
