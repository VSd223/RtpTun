package com.wdtt.client

import android.webkit.CookieManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import java.util.concurrent.TimeUnit
import kotlin.random.Random

/** Очистка cookies VK-капчи и фильтрация cookies только для звонков VK. */
object VkWebViewCookies {

    private val CAPTCHA_HOSTS = listOf(
        "https://id.vk.ru",
        "https://id.vk.com",
        "https://vk.ru",
        "https://vk.com",
    )

    private val CALL_AUTH_HOSTS = listOf(
        "https://vk.com",
        "https://vk.ru",
        "https://m.vk.com",
        "https://m.vk.ru",
        "https://login.vk.com",
        "https://login.vk.ru",
        "https://id.vk.com",
        "https://id.vk.ru",
        "https://oauth.vk.com",
    )

    private val ALLOWED_VK_DOMAINS = setOf(
        "vk.com", "vk.ru", "vk.me",
        "login.vk.com", "login.vk.ru",
        "id.vk.com", "id.vk.ru",
        "oauth.vk.com",
        "api.vk.com", "api.vk.ru", "api.vk.me",
        "calls.vk.com", "m.vk.com", "m.vk.ru",
    )

    private val ALLOWED_COOKIE_NAMES = setOf(
        "remixsid", "remixnsid", "remixdsid", "remixstid",
        "remixlang", "remixlhk", "remixb3k", "remixsuc",
        "remixmdevice", "remixua", "remixdt", "remixgp",
        "remixrt", "remixsts", "remixluas2", "remixflash",
        "remixscreen_depth", "p", "l", "s", "h",
    )

    private val EXCLUDED_PREFIXES = listOf(
        "_ym_", "_ga", "_gid", "tmr_", "_fbp", "remixad", "remix_stats",
    )

    private fun isAllowedDomain(domain: String): Boolean {
        val clean = domain.trim().lowercase().trimStart('.')
        if (clean.isEmpty()) return false
        return ALLOWED_VK_DOMAINS.any { clean == it || clean.endsWith(".$it") }
    }

    private fun isCallRelevantName(name: String): Boolean {
        val low = name.trim().lowercase()
        if (low.isEmpty()) return false
        if (EXCLUDED_PREFIXES.any { low.startsWith(it) }) return false
        if (low in ALLOWED_COOKIE_NAMES) return true
        return low.startsWith("remix")
    }

    fun filterCallOnlyCookies(raw: String): Map<String, String> {
        var trimmed = raw.trim()
        if (trimmed.contains("::") && !trimmed.startsWith("[")) {
            trimmed = trimmed.substringAfter("::").trim()
        }
        if (trimmed.isEmpty()) return emptyMap()
        val result = linkedMapOf<String, String>()

        if (trimmed.startsWith("[")) {
            runCatching {
                val arr = JSONArray(trimmed)
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val name = obj.optString("name", "").trim()
                    val value = obj.optString("value", "").trim()
                    val domain = obj.optString("domain", "").trim()
                    if (name.isEmpty() || value.isEmpty()) continue
                    if (domain.isNotEmpty() && !isAllowedDomain(domain)) continue
                    if (!isCallRelevantName(name)) continue
                    result[name] = value
                }
            }
        }

        if (result.isEmpty()) {
            val cleaned = trimmed
                .removePrefix("Cookie:")
                .removePrefix("cookie:")
                .trim()
            for (part in cleaned.split(";")) {
                val item = part.trim()
                val idx = item.indexOf('=')
                if (idx <= 0) continue
                val name = item.substring(0, idx).trim()
                val value = item.substring(idx + 1).trim()
                if (name.isEmpty() || value.isEmpty()) continue
                if (!isCallRelevantName(name)) continue
                result[name] = value
            }
        }
        return result
    }

    fun formatCallOnlyHeader(raw: String): String {
        val map = filterCallOnlyCookies(raw)
        if (map.isEmpty()) return ""
        return map.entries
            .sortedWith(compareBy({ if (it.key == "remixsid" || it.key == "remixnsid") 0 else 1 }, { it.key }))
            .joinToString("; ") { "${it.key}=${it.value}" }
    }

    data class AccountCheckResult(
        val index: Int,
        val cookieCount: Int,
        val hasSession: Boolean,
        val isAlive: Boolean,
        val message: String,
    )

    private data class PoolEntry(
        val header: String,
        val hasSession: Boolean,
        var cooldownUntilMs: Long = 0L,
    )

    private const val ACCOUNT_COOLDOWN_MS = 10 * 60 * 1000L
    private val poolLock = Any()
    private val activePool = mutableListOf<PoolEntry>()
    private var activePoolIndex = 0

    fun splitAccountEntries(raw: String): List<String> {
        val normalized = raw.replace("\r\n", "\n").replace("|||", "\n").trim()
        if (normalized.isEmpty()) return emptyList()
        if (normalized.startsWith("[")) return listOf(normalized)
        return normalized.split('\n').map { it.trim() }.filter { it.isNotEmpty() }
    }

    fun parseBoundGroups(raw: String): List<Pair<String, String>> {
        return splitAccountEntries(raw).mapNotNull { entry ->
            val hasBind = entry.contains("::") && !entry.startsWith("[")
            val hash = if (hasBind) stripVkUrlStatic(entry.substringBefore("::").trim()) else ""
            val cookiesPart = if (hasBind) entry.substringAfter("::").trim() else entry
            val formatted = formatCallOnlyHeader(cookiesPart)
            if (formatted.isBlank()) null else hash to formatted
        }
    }

    fun cookiesForHash(raw: String, hash: String): String {
        val cleanHash = stripVkUrlStatic(hash)
        val pairs = parseBoundGroups(raw)
        return pairs.firstOrNull { it.first == cleanHash }?.second
            ?: pairs.firstOrNull { it.first.isEmpty() }?.second
            ?: ""
    }

    fun formatCallOnlyPool(raw: String): String {
        val entries = splitAccountEntries(raw)
        if (entries.isEmpty()) return ""
        return entries.mapNotNull { entry ->
            val hasBind = entry.contains("::") && !entry.startsWith("[")
            val hash = if (hasBind) stripVkUrlStatic(entry.substringBefore("::").trim()) else ""
            val cookiesPart = if (hasBind) entry.substringAfter("::").trim() else entry
            val formatted = formatCallOnlyHeader(cookiesPart)
            if (formatted.isBlank()) null
            else if (hash.isNotBlank()) "$hash::$formatted"
            else formatted
        }.joinToString("\n")
    }

    fun countCallAccounts(raw: String): Int =
        splitAccountEntries(raw).count { filterCallOnlyCookies(it).isNotEmpty() }

    fun hasCallSession(raw: String): Boolean {
        val entries = splitAccountEntries(raw)
        return entries.any { entry ->
            val map = filterCallOnlyCookies(entry)
            (map["remixsid"]?.length ?: 0) >= 8 || (map["remixnsid"]?.length ?: 0) >= 8
        }
    }

    fun initPool(raw: String): String {
        val entries = splitAccountEntries(raw).mapNotNull { entry ->
            val header = formatCallOnlyHeader(entry)
            if (header.isBlank()) null
            else {
                val map = filterCallOnlyCookies(header)
                val hasSid = (map["remixsid"]?.length ?: 0) >= 8 || (map["remixnsid"]?.length ?: 0) >= 8
                PoolEntry(header = header, hasSession = hasSid)
            }
        }
        synchronized(poolLock) {
            activePool.clear()
            activePool.addAll(entries)
            if (activePool.isEmpty()) {
                activePoolIndex = 0
                return ""
            }
            val ready = activePool.indices.filter { activePool[it].hasSession }
            activePoolIndex = if (ready.isNotEmpty()) {
                ready[Random.nextInt(ready.size)]
            } else {
                Random.nextInt(activePool.size)
            }
            return activePool[activePoolIndex].header
        }
    }

    fun poolSize(): Int = synchronized(poolLock) { activePool.size }

    fun currentPoolIndex(): Int = synchronized(poolLock) { activePoolIndex }

    fun markCurrentFailedAndRotate(): String? {
        val nextHeader = synchronized(poolLock) {
            if (activePool.size <= 1) return null
            val now = System.currentTimeMillis()
            if (activePoolIndex in activePool.indices) {
                activePool[activePoolIndex].cooldownUntilMs = now + ACCOUNT_COOLDOWN_MS
            }
            val available = activePool.indices.filter { idx ->
                idx != activePoolIndex && activePool[idx].cooldownUntilMs <= now
            }
            val nextIdx = if (available.isNotEmpty()) {
                available[Random.nextInt(available.size)]
            } else {
                activePool.indices
                    .filter { it != activePoolIndex }
                    .minByOrNull { activePool[it].cooldownUntilMs }
                    ?: return null
            }
            activePoolIndex = nextIdx
            activePool[nextIdx].header
        } ?: return null
        injectCallOnlyCookiesIntoWebView(nextHeader)
        return nextHeader
    }

    fun injectCallOnlyCookiesIntoWebView(raw: String): Boolean {
        val target = splitAccountEntries(raw).firstOrNull().orEmpty()
        val map = filterCallOnlyCookies(target)
        if (map.isEmpty()) return false
        val cm = CookieManager.getInstance()
        cm.setAcceptCookie(true)
        for (host in CALL_AUTH_HOSTS) {
            for ((name, value) in map) {
                cm.setCookie(host, "$name=$value; Path=/; Secure")
            }
        }
        cm.flush()
        return true
    }

    suspend fun checkAccountsStatus(raw: String): List<AccountCheckResult> = withContext(Dispatchers.IO) {
        val entries = splitAccountEntries(raw)
        if (entries.isEmpty()) return@withContext emptyList()

        val client = OkHttpClient.Builder()
            .followRedirects(false)
            .connectTimeout(8, TimeUnit.SECONDS)
            .readTimeout(8, TimeUnit.SECONDS)
            .build()

        entries.mapIndexed { idx, entry ->
            val map = filterCallOnlyCookies(entry)
            val header = formatCallOnlyHeader(entry)
            val hasSid = (map["remixsid"]?.length ?: 0) >= 8 || (map["remixnsid"]?.length ?: 0) >= 8
            if (!hasSid || header.isBlank()) {
                AccountCheckResult(
                    index = idx + 1,
                    cookieCount = map.size,
                    hasSession = false,
                    isAlive = false,
                    message = "Нет remixsid"
                )
            } else {
                runCatching {
                    val endpoints = listOf("https://m.vk.ru/call", "https://vk.com/call")
                    var active = false
                    var expired = false
                    var lastCode = 0
                    for (endpoint in endpoints) {
                        val req = Request.Builder()
                            .url(endpoint)
                            .header("Cookie", header)
                            .header("User-Agent", "Mozilla/5.0 (Linux; Android 14; Mobile) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/146.0.0.0 Mobile Safari/537.36")
                            .header("Accept", "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8")
                            .get()
                            .build()
                        val outcome = client.newCall(req).execute().use { resp ->
                            lastCode = resp.code
                            val loc = resp.header("Location").orEmpty().lowercase()
                            val isAuthRedirect = loc.contains("login.vk") ||
                                loc.contains("id.vk.com/auth") ||
                                loc.contains("id.vk.ru/auth") ||
                                loc.contains("act=auth")
                            if (isAuthRedirect) {
                                "expired"
                            } else if (resp.code in 200..399) {
                                val body = resp.body?.string().orEmpty()
                                val hasGuestOnly = body.contains("id.vk.com/auth") && !body.contains("remixsid") && body.length < 15000
                                if (hasGuestOnly) "expired" else "active"
                            } else {
                                "retry"
                            }
                        }
                        if (outcome == "active") {
                            active = true
                            break
                        }
                        if (outcome == "expired") {
                            expired = true
                            break
                        }
                    }
                    when {
                        active -> AccountCheckResult(idx + 1, map.size, true, true, "Активен (звонки OK)")
                        expired -> AccountCheckResult(idx + 1, map.size, true, false, "Сессия истекла")
                        else -> AccountCheckResult(idx + 1, map.size, true, false, "Нет ответа VK (HTTP $lastCode)")
                    }
                }.getOrElse { err ->
                    AccountCheckResult(idx + 1, map.size, true, false, "Ошибка сети: ${err.javaClass.simpleName}")
                }
            }
        }
    }

    fun clearCaptchaCookies() {
        val cm = CookieManager.getInstance()
        cm.setAcceptCookie(true)
        for (host in CAPTCHA_HOSTS) {
            val cookies = cm.getCookie(host) ?: continue
            for (part in cookies.split(";")) {
                val name = part.trim().substringBefore("=").trim()
                if (name.isNotEmpty()) {
                    cm.setCookie(host, "$name=; Max-Age=0; Path=/")
                }
            }
        }
        cm.flush()
    }
}
