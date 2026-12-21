package com.ghostworker.ghostdeckpro.web

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.InetSocketAddress
import java.net.Socket
import java.net.URL

data class AutoProxyResult(
    val source: String,
    val proxies: List<String>,
    val error: String? = null,
    val isCountryMatch: Boolean = true
)

object AutoProxyStore {
    private const val PREF_NAME = "ghostdeck_auto_proxy"
    private const val KEY_LIST = "proxy_list"
    private const val KEY_INDEX = "proxy_index"
    private const val KEY_COUNTRY = "proxy_country"
    private const val KEY_SOURCE = "proxy_source"
    private const val KEY_MATCH = "proxy_country_match"
    private const val KEY_MODE = "last_vpn_mode"

    var proxies by mutableStateOf<List<String>>(emptyList())
    var index by mutableIntStateOf(0)
    var country by mutableStateOf("")
    var source by mutableStateOf("")
    var isCountryMatch by mutableStateOf(true)
    var lastVpnMode by mutableStateOf("AUTO")

    fun current(): String? = proxies.getOrNull(index)

    fun next(): String? {
        if (proxies.isEmpty()) return null
        index = (index + 1) % proxies.size
        return proxies[index]
    }

    fun clear(context: Context? = null, profileId: String = "default") {
        proxies = emptyList()
        index = 0
        country = ""
        source = ""
        isCountryMatch = true
        if (context != null) save(context, profileId)
    }

    fun save(context: Context, profileId: String = "default") {
        val prefs = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        val suffix = if (profileId == "default") "" else "_$profileId"
        val arr = JSONArray()
        proxies.forEach { arr.put(it) }
        prefs.edit()
            .putString(KEY_LIST + suffix, arr.toString())
            .putInt(KEY_INDEX + suffix, index)
            .putString(KEY_COUNTRY + suffix, country)
            .putString(KEY_SOURCE + suffix, source)
            .putBoolean(KEY_MATCH + suffix, isCountryMatch)
            .putString(KEY_MODE + suffix, lastVpnMode)
            .apply()
    }

    fun load(context: Context, profileId: String = "default") {
        val prefs = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        val suffix = if (profileId == "default") "" else "_$profileId"
        val raw = prefs.getString(KEY_LIST + suffix, "[]") ?: "[]"
        val list = mutableListOf<String>()
        try {
            val arr = JSONArray(raw)
            for (i in 0 until arr.length()) {
                val item = arr.optString(i).trim()
                if (item.isNotEmpty()) list.add(item)
            }
        } catch (_: Exception) { }
        proxies = list
        val savedIdx = prefs.getInt(KEY_INDEX + suffix, 0)
        index = if (list.isNotEmpty()) savedIdx.coerceIn(0, list.lastIndex) else 0
        country = prefs.getString(KEY_COUNTRY + suffix, "") ?: ""
        source = prefs.getString(KEY_SOURCE + suffix, "") ?: ""
        isCountryMatch = prefs.getBoolean(KEY_MATCH + suffix, true)
        lastVpnMode = prefs.getString(KEY_MODE + suffix, "AUTO") ?: "AUTO"
    }
}

object AutoProxyFetcher {

    private val countryCodeMap = mapOf(
        "united states" to "US",
        "usa" to "US",
        "canada" to "CA",
        "mexico" to "MX",
        "australia" to "AU",
        "japan" to "JP",
        "singapore" to "SG",
        "saudi arabia" to "SA",
        "united kingdom" to "GB",
        "germany" to "DE",
        "france" to "FR",
        "netherlands" to "NL",
        "south korea" to "KR",
        "indonesia" to "ID",
        "india" to "IN",
        "brazil" to "BR"
    )

    fun toCountryCode(countryName: String): String {
        val key = countryName.trim().lowercase()
        return countryCodeMap[key] ?: if (key.length == 2) key.uppercase() else "US"
    }

    suspend fun fetchForCountry(countryName: String): AutoProxyResult = withContext(Dispatchers.IO) {
        val code = toCountryCode(countryName)

        // Sumber 1: ProxyScrape (filter negara langsung)
        try {
            val url = "https://api.proxyscrape.com/v2/?request=displayproxies&protocol=http&country=$code&timeout=5000&ssl=all&anonymity=all"
            val body = httpGet(url)
            val candidates = parsePlainIpPort(body).take(25)
            val alive = filterAliveProxies(candidates)
            if (alive.isNotEmpty()) {
                return@withContext AutoProxyResult("ProxyScrape ($code)", alive)
            } else if (candidates.isNotEmpty()) {
                return@withContext AutoProxyResult("ProxyScrape ($code - unchecked)", candidates.take(15))
            }
        } catch (_: Exception) { }

        // Sumber 2: GeoNode JSON (urut lastChecked terbaru)
        try {
            val url = "https://proxylist.geonode.com/api/proxy-list?country=$code&protocols=http&sort_by=lastChecked&sort_type=desc&limit=20"
            val body = httpGet(url)
            val root = JSONObject(body)
            val data = root.optJSONArray("data")
            val candidates = mutableListOf<String>()
            if (data != null) {
                for (i in 0 until data.length()) {
                    val item = data.optJSONObject(i) ?: continue
                    val ip = item.optString("ip").trim()
                    val port = item.optString("port").trim()
                    if (ip.isNotEmpty() && port.isNotEmpty()) {
                        candidates.add("http://$ip:$port")
                    }
                }
            }
            val unique = candidates.distinct()
            val alive = filterAliveProxies(unique)
            if (alive.isNotEmpty()) {
                return@withContext AutoProxyResult("GeoNode ($code)", alive)
            } else if (unique.isNotEmpty()) {
                return@withContext AutoProxyResult("GeoNode ($code - unchecked)", unique.take(15))
            }
        } catch (_: Exception) { }

        // Sumber 3: TheSpeedX Raw GitHub (fallback global, diberi tanda isCountryMatch = false)
        try {
            val url = "https://raw.githubusercontent.com/TheSpeedX/PROXY-List/master/http.txt"
            val body = httpGet(url)
            val candidates = parsePlainIpPort(body).take(30)
            val alive = filterAliveProxies(candidates)
            if (alive.isNotEmpty()) {
                return@withContext AutoProxyResult("TheSpeedX (Global - bukan $code)", alive, isCountryMatch = false)
            } else if (candidates.isNotEmpty()) {
                return@withContext AutoProxyResult("TheSpeedX (Global - bukan $code)", candidates.take(15), isCountryMatch = false)
            }
        } catch (e: Exception) {
            return@withContext AutoProxyResult("Gagal", emptyList(), e.message ?: "Semua sumber gagal", isCountryMatch = false)
        }

        AutoProxyResult("Kosong", emptyList(), "Tidak ada proxy aktif untuk $code", isCountryMatch = false)
    }

    private suspend fun filterAliveProxies(candidates: List<String>, timeoutMs: Int = 1500): List<String> = coroutineScope {
        candidates.map { proxyUrl ->
            async(Dispatchers.IO) {
                val hostPort = proxyUrl.removePrefix("http://").removePrefix("https://").split(":")
                if (hostPort.size != 2) return@async null
                val host = hostPort[0]
                val port = hostPort[1].toIntOrNull() ?: return@async null
                try {
                    Socket().use { socket ->
                        socket.connect(InetSocketAddress(host, port), timeoutMs)
                    }
                    proxyUrl
                } catch (_: Exception) {
                    null
                }
            }
        }.awaitAll().filterNotNull()
    }

    private fun parsePlainIpPort(raw: String): List<String> {
        val regex = Regex("""^\d{1,3}(?:\.\d{1,3}){3}:\d{2,5}$""")
        return raw.lineSequence()
            .map { it.trim() }
            .filter { regex.matches(it) }
            .map { "http://$it" }
            .distinct()
            .toList()
    }

    private fun httpGet(urlStr: String, timeoutMs: Int = 5000): String {
        val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = timeoutMs
            readTimeout = timeoutMs
            setRequestProperty("User-Agent", "GhostDeckPro/1.0")
        }
        return try {
            val code = conn.responseCode
            if (code !in 200..299) throw RuntimeException("HTTP $code")
            BufferedReader(InputStreamReader(conn.inputStream)).use { it.readText() }
        } finally {
            conn.disconnect()
        }
    }

    private fun isHttpsTunnelAlive(host: String, port: Int, timeoutMs: Int = 2500): Boolean {
        return try {
            java.net.Socket().use { s ->
                s.connect(java.net.InetSocketAddress(host, port), timeoutMs)
                s.soTimeout = timeoutMs
                val out = s.getOutputStream()
                val req = "CONNECT www.google.com:443 HTTP/1.1\r\nHost: www.google.com:443\r\nConnection: close\r\n\r\n"
                out.write(req.toByteArray(Charsets.US_ASCII))
                out.flush()
                val buf = ByteArray(64)
                val n = s.getInputStream().read(buf)
                if (n <= 0) return false
                val resp = String(buf, 0, n, Charsets.US_ASCII)
                resp.contains(" 200")
            }
        } catch (_: Exception) {
            false
        }
    }

}
