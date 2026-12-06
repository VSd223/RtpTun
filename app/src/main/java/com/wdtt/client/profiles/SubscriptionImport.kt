package com.wdtt.client

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.util.UUID

data class ParsedRemoteSubscription(
    val profiles: List<ConnectionProfile>,
    val subscriptionName: String? = null,
    val description: String = "",
    val trafficUsedMb: Double = 0.0,
    val trafficLimitMb: Double = 0.0,
    val updatedAt: String = "",
    val version: Int = 0
)

object SubscriptionImport {

    suspend fun fetch(url: String): Result<ParsedRemoteSubscription> = withContext(Dispatchers.IO) {
        try {
            val trimmed = url.trim()
            if (!trimmed.startsWith("http://", ignoreCase = true) && !trimmed.startsWith("https://", ignoreCase = true)) {
                return@withContext Result.failure(IllegalArgumentException("Адрес подписки должен начинаться с http:// или https://"))
            }
            val conn = (URL(trimmed).openConnection() as HttpURLConnection).apply {
                connectTimeout = 20_000
                readTimeout = 20_000
                requestMethod = "GET"
                setRequestProperty("User-Agent", "RTPTun-Core-Engine/2026 (Android; Linux; SecureClient)")
                setRequestProperty("X-Client-Platform", "RTPTun-Android")
                setRequestProperty("Accept", "text/plain, application/json, */*")
            }
            val code = conn.responseCode
            if (code !in 200..299) {
                conn.disconnect()
                return@withContext Result.failure(IllegalStateException("HTTP $code"))
            }
            val body = conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            conn.disconnect()
            val parsed = parsePayload(body)
                ?: return@withContext Result.failure(IllegalArgumentException("Неверный формат подписки"))
            if (parsed.profiles.isEmpty()) {
                return@withContext Result.failure(IllegalArgumentException("В подписке нет профилей"))
            }
            Result.success(parsed)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun parsePayload(rawText: String): ParsedRemoteSubscription? {
        val trimmed = rawText.trim()
        if (trimmed.isEmpty()) return null

        // 1. Проверяем напрямую через ConfigCipher (Зашифрованные Base64 XOR блобы, ссылки ptvb://, rtptun://)
        val directCipherProfiles = ConfigCipher.parseMultipleLines(trimmed)
        if (directCipherProfiles.isNotEmpty()) {
            return ParsedRemoteSubscription(profiles = directCipherProfiles)
        }

        var jsonStr = trimmed
        if (!trimmed.startsWith("[") && !trimmed.startsWith("{") && 
            !trimmed.startsWith("rtptun:") && !trimmed.startsWith("ptvb:") &&
            !trimmed.startsWith("rtptun:") && !trimmed.startsWith("qrtptun:")) {
            try {
                val decoded = android.util.Base64.decode(trimmed, android.util.Base64.DEFAULT)
                val textDecoded = String(decoded, Charsets.UTF_8).trim()
                if (textDecoded.isNotBlank()) {
                    jsonStr = textDecoded
                }
            } catch (_: Exception) {
            }
        }

        // Try ConfigCipher line sequence on decoded text
        val cipherProfiles = ConfigCipher.parseMultipleLines(jsonStr)
        if (cipherProfiles.isNotEmpty()) {
            return ParsedRemoteSubscription(profiles = cipherProfiles)
        }

        if (jsonStr.startsWith("ptvb://config") || jsonStr.startsWith("ptvb:config") ||
            jsonStr.startsWith("wdtt://config") || jsonStr.startsWith("wdtt:config") ||
            jsonStr.startsWith("qwdtt://config") || jsonStr.startsWith("qwdtt:config") ||
            jsonStr.startsWith("rtptun://config") || jsonStr.startsWith("rtptun:config")) {
            val single = ConfigCipher.parseSingleLineConfig(jsonStr) ?: return null
            return ParsedRemoteSubscription(profiles = listOf(single), subscriptionName = single.name)
        }

        var description = ""
        var trafficUsed = 0.0
        var trafficLimit = 0.0
        var updatedAt = ""
        var version = 0
        var suggestedName: String? = null

        if (jsonStr.startsWith("{")) {
            try {
                val root = JSONObject(jsonStr)
                suggestedName = root.optString("subscriptionName", root.optString("groupName", "")).ifBlank { null }
                description = root.optString("description", root.optString("info", ""))
                trafficUsed = root.optDouble("trafficUsedMb", root.optDouble("trafficMb", 0.0))
                trafficLimit = root.optDouble("trafficLimitMb", root.optDouble("trafficLimit", 0.0))
                updatedAt = root.optString("updatedAt", root.optString("updated", ""))
                version = root.optInt("version", 0)

                val array = root.optJSONArray("profiles") ?: root.optJSONArray("servers")
                if (array != null) {
                    val profiles = parseProfileArray(array, suggestedName)
                    if (profiles.isNotEmpty()) {
                        return ParsedRemoteSubscription(
                            profiles = profiles,
                            subscriptionName = suggestedName,
                            description = description,
                            trafficUsedMb = trafficUsed,
                            trafficLimitMb = trafficLimit,
                            updatedAt = updatedAt,
                            version = version
                        )
                    }
                }
            } catch (_: Exception) {
            }
        }

        if (jsonStr.startsWith("[")) {
            try {
                val array = JSONArray(jsonStr)
                if (array.length() > 0) {
                    val first = array.optJSONObject(0)
                    val gName = first?.optString("groupName", "") ?: ""
                    if (gName.isNotBlank()) suggestedName = gName
                }
                val profiles = parseProfileArray(array, suggestedName)
                if (profiles.isNotEmpty()) {
                    return ParsedRemoteSubscription(
                        profiles = profiles,
                        subscriptionName = suggestedName,
                        description = description,
                        trafficUsedMb = trafficUsed,
                        trafficLimitMb = trafficLimit,
                        updatedAt = updatedAt,
                        version = version
                    )
                }
            } catch (_: Exception) {
            }
        }

        return null
    }

    private fun parseProfileArray(array: JSONArray, fallbackGroupName: String?): List<ConnectionProfile> {
        val list = mutableListOf<ConnectionProfile>()
        for (i in 0 until array.length()) {
            val jsonObj = array.optJSONObject(i) ?: continue
            parseProfileObject(jsonObj)?.let { list.add(it) }
        }
        return list
    }

    private fun parseProfileObject(jsonObj: JSONObject): ConnectionProfile? {
        val name = jsonObj.optString("name", "Imported")
        val peer = jsonObj.optString("peer", "")
        if (peer.isBlank()) return null
        val hashes = jsonObj.optString("hashes", jsonObj.optString("vkHashes", ""))
        val workers = jsonObj.optInt("workers", jsonObj.optInt("workersPerHash", 9))
        val port = jsonObj.optInt("port", jsonObj.optInt("listenPort", 9000))
        val pass = jsonObj.optString("password", jsonObj.optString("pass", ""))
        val traffic = jsonObj.optDouble("trafficMb", jsonObj.optDouble("trafficUsedMb", 0.0))
        val rawCookies = jsonObj.optString("vkc", jsonObj.optString("vkCookies", jsonObj.optString("cookies", "")))
        val vkCookies = ConfigCipher.decryptCookiesToken(rawCookies)
        val vkAuthMode = jsonObj.optString("vkAuthMode", jsonObj.optString("vkAuth", ""))
            .ifBlank { if (vkCookies.isNotEmpty()) "cookies" else "" }
        return ConnectionProfile(
            id = UUID.randomUUID().toString(),
            name = name,
            peer = peer,
            vkHashes = hashes,
            workersPerHash = workers,
            listenPort = port,
            password = pass,
            trafficMb = traffic.coerceAtLeast(0.0),
            groupId = "",
            useGlobalHashes = hashes.isBlank() && !vkAuthMode.equals("teams", ignoreCase = true),
            vkCookies = vkCookies,
            vkAuthMode = vkAuthMode
        )
    }

    private fun parseConfigUri(trimmed: String): ConnectionProfile? {
        return try {
            val normalized = trimmed
                .replace("rtptun:config", "rtptun://config")
                .replace("rtptun:config", "rtptun://config")
                .replace("qrtptun:config", "qrtptun://config")
            val uri = android.net.Uri.parse(normalized)
            val name = uri.getQueryParameter("name") ?: "Импортированный профиль"
            val peer = uri.getQueryParameter("peer") ?: return null
            val hashes = uri.getQueryParameter("hashes") ?: ""
            val workers = uri.getQueryParameter("workers")?.toIntOrNull() ?: 9
            val port = uri.getQueryParameter("port")?.toIntOrNull() ?: 9000
            val pass = uri.getQueryParameter("pass") ?: uri.getQueryParameter("password") ?: ""
            val rawVkc = uri.getQueryParameter("vkc") ?: uri.getQueryParameter("vkCookies") ?: ""
            val vkCookies = ConfigCipher.decryptCookiesToken(rawVkc)
            val vkAuthMode = (uri.getQueryParameter("vkAuth") ?: uri.getQueryParameter("vkAuthMode") ?: "")
                .ifBlank { if (vkCookies.isNotEmpty()) "cookies" else "" }
            val locked = uri.getQueryParameter("locked") == "1" || rawVkc.startsWith("vkc1:") || rawVkc.startsWith("vkc2:")
            ConnectionProfile(
                id = UUID.randomUUID().toString(),
                name = name,
                peer = peer,
                vkHashes = hashes,
                workersPerHash = workers,
                listenPort = port,
                password = pass,
                useGlobalHashes = hashes.isBlank() && !vkAuthMode.equals("teams", ignoreCase = true),
                isReadOnly = locked,
                vkCookies = vkCookies,
                vkAuthMode = vkAuthMode
            )
        } catch (_: Exception) {
            null
        }
    }
}
