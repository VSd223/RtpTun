// ################################################## 
// FILE: ConfigCipher.kt 
// FULL PATH: app/src/main/java/com/wdtt/client/profiles/ConfigCipher.kt 
// ################################################## 

package com.wdtt.client

import android.util.Base64
import java.net.URLDecoder
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.UUID

object ConfigCipher {
    const val SECURE_KEY = "rtptun_secure_shield_key_2026"
    private const val COOKIE_TOKEN_PREFIX_V1 = "vkc1:"
    private const val COOKIE_TOKEN_PREFIX_V2 = "vkc2:"

    fun xorCipher(inputBytes: ByteArray, key: String = SECURE_KEY): ByteArray {
        val keyBytes = key.toByteArray(Charsets.UTF_8)
        val result = ByteArray(inputBytes.size)
        for (i in inputBytes.indices) {
            result[i] = (inputBytes[i].toInt() xor keyBytes[i % keyBytes.size].toInt()).toByte()
        }
        return result
    }

    private fun sha256StreamXor(data: ByteArray, salt: ByteArray, key: String = SECURE_KEY): ByteArray {
        val md = MessageDigest.getInstance("SHA-256")
        val keyBytes = key.toByteArray(Charsets.UTF_8)
        val out = ByteArray(data.size)
        var offset = 0
        var blockIdx = 0
        while (offset < data.size) {
            md.reset()
            md.update(keyBytes)
            md.update(salt)
            md.update(byteArrayOf(
                ((blockIdx ushr 24) and 0xFF).toByte(),
                ((blockIdx ushr 16) and 0xFF).toByte(),
                ((blockIdx ushr 8) and 0xFF).toByte(),
                (blockIdx and 0xFF).toByte(),
            ))
            val ks = md.digest()
            val take = minOf(ks.size, data.size - offset)
            for (i in 0 until take) {
                out[offset + i] = (data[offset + i].toInt() xor ks[i].toInt()).toByte()
            }
            offset += take
            blockIdx++
        }
        return out
    }

    fun encryptCookiesToken(rawCookies: String): String {
        val scoped = VkWebViewCookies.formatCallOnlyPool(rawCookies).ifBlank { rawCookies.trim() }
        if (scoped.isBlank()) return ""
        val salt = ByteArray(4).also { SecureRandom().nextBytes(it) }
        val cipher = sha256StreamXor(scoped.toByteArray(Charsets.UTF_8), salt, SECURE_KEY)
        val payload = ByteArray(salt.size + cipher.size)
        System.arraycopy(salt, 0, payload, 0, salt.size)
        System.arraycopy(cipher, 0, payload, salt.size, cipher.size)
        val b64 = Base64.encodeToString(payload, Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING)
        return COOKIE_TOKEN_PREFIX_V2 + b64
    }

    fun decryptCookiesToken(token: String?): String {
        val trimmed = token?.trim().orEmpty()
        if (trimmed.isEmpty()) return ""
        if (trimmed.startsWith(COOKIE_TOKEN_PREFIX_V2)) {
            return runCatching {
                val b64 = trimmed.removePrefix(COOKIE_TOKEN_PREFIX_V2)
                val payload = Base64.decode(b64, Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING)
                if (payload.size <= 4) return@runCatching ""
                val salt = payload.copyOfRange(0, 4)
                val cipher = payload.copyOfRange(4, payload.size)
                val decrypted = String(sha256StreamXor(cipher, salt, SECURE_KEY), Charsets.UTF_8)
                VkWebViewCookies.formatCallOnlyPool(decrypted).ifBlank { decrypted.trim() }
            }.getOrDefault("")
        }
        if (trimmed.startsWith(COOKIE_TOKEN_PREFIX_V1)) {
            return runCatching {
                val b64 = trimmed.removePrefix(COOKIE_TOKEN_PREFIX_V1)
                val decoded = Base64.decode(b64, Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING)
                val decrypted = String(xorCipher(decoded, SECURE_KEY), Charsets.UTF_8)
                VkWebViewCookies.formatCallOnlyPool(decrypted).ifBlank { decrypted.trim() }
            }.getOrDefault("")
        }
        return VkWebViewCookies.formatCallOnlyPool(trimmed)
    }

    fun encryptProfileToBlob(
        profile: ConnectionProfile,
        countryCode: String = "XX",
        expiresAt: Long = 0L,
        cookiesOverride: String = profile.vkCookies,
        authModeOverride: String = profile.vkAuthMode
    ): String {
        val host = PeerAddress.host(profile.peer)
        val port = PeerAddress.port(profile.peer) ?: 56000
        val encCookies = encryptCookiesToken(cookiesOverride)
        val authMode = if (encCookies.isNotEmpty()) authModeOverride.ifBlank { "cookies" } else authModeOverride
        val base = "$host|$port|${profile.password}|${profile.vkHashes}|${profile.name}|$countryCode|${profile.workersPerHash}|$expiresAt"
        val raw = if (encCookies.isNotEmpty() || authMode.isNotBlank()) "$base|$encCookies|$authMode" else base
        val encrypted = xorCipher(raw.toByteArray(Charsets.UTF_8))
        return Base64.encodeToString(encrypted, Base64.NO_WRAP)
    }

    fun decryptBlobToProfile(blobText: String): ConnectionProfile? {
        val trimmed = blobText.trim()
        if (trimmed.isEmpty()) return null
        return try {
            val decoded = Base64.decode(trimmed, Base64.DEFAULT)
            val decryptedBytes = xorCipher(decoded, SECURE_KEY)
            val raw = String(decryptedBytes, Charsets.UTF_8).trim()
            val parts = if (raw.contains('|')) raw.split('|') else raw.split(Regex("[:;,]"))
            if (parts.size >= 3) {
                val host = parts[0].trim()
                val port = parts[1].toIntOrNull() ?: 56000
                val pass = parts[2].trim()
                val hashes = parts.getOrNull(3)?.trim() ?: ""
                val rawName = parts.getOrNull(4)?.trim() ?: ""
                val country = parts.getOrNull(5)?.trim() ?: "XX"
                val flag = getFlagEmoji(country)
                val displayName = when {
                    rawName.isNotBlank() -> rawName
                    flag.isNotEmpty() -> "$flag Сервер $host"
                    else -> "Сервер $host"
                }
                val workers = parts.getOrNull(6)?.toIntOrNull()?.coerceIn(1, 162) ?: 18
                val cookies = decryptCookiesToken(parts.getOrNull(8))
                val authMode = parts.getOrNull(9)?.trim()?.ifBlank { if (cookies.isNotEmpty()) "cookies" else "" }
                    ?: if (cookies.isNotEmpty()) "cookies" else ""
                if (host.isBlank() || pass.isBlank()) return null

                ConnectionProfile(
                    id = UUID.randomUUID().toString(),
                    name = displayName,
                    peer = "$host:$port",
                    vkHashes = hashes,
                    workersPerHash = workers,
                    listenPort = 9000,
                    password = pass,
                    useGlobalHashes = hashes.isBlank() && !authMode.equals("teams", ignoreCase = true),
                    isReadOnly = true,
                    vkCookies = cookies,
                    vkAuthMode = authMode
                )
            } else null
        } catch (_: Exception) {
            null
        }
    }

    fun parseSingleLineConfig(rawLine: String): ConnectionProfile? {
        var line = rawLine.trim()
        if (line.isEmpty()) return null

        var fragmentName: String? = null
        if (line.contains('#')) {
            runCatching {
                fragmentName = URLDecoder.decode(line.substringAfter('#'), "UTF-8").trim()
            }
            line = line.substringBefore('#')
        }

        // 1. Дешифрование XOR блоба
        decryptBlobToProfile(line)?.let { return it }

        // 2. Ссылки конфигурации: ptvb://, wdtt://, qwdtt://
        if (line.startsWith("ptvb://config") || line.startsWith("ptvb:config") ||
            line.startsWith("wdtt://config") || line.startsWith("wdtt:config") ||
            line.startsWith("qwdtt://config") || line.startsWith("qwdtt:config")
        ) {
            try {
                val normalized = line
                    .replace("ptvb:config", "ptvb://config")
                    .replace("wdtt:config", "wdtt://config")
                    .replace("qwdtt:config", "qwdtt://config")
                val uri = android.net.Uri.parse(normalized)
                val name = fragmentName ?: uri.getQueryParameter("name") ?: "Профиль"
                val peerRaw = uri.getQueryParameter("peer") ?: return null
                val dtlsPortParam = uri.getQueryParameter("dtls_port") ?: uri.getQueryParameter("server_port")
                val peer = if (dtlsPortParam != null) {
                    PeerAddress.ensurePort(peerRaw, dtlsPortParam.toIntOrNull()?.coerceIn(1, 65535) ?: 56000)
                } else {
                    PeerAddress.ensurePort(peerRaw, 56000)
                }
                val hashes = uri.getQueryParameter("hashes") ?: uri.getQueryParameter("vkHashes") ?: ""
                val workers = uri.getQueryParameter("workers")?.toIntOrNull() ?: uri.getQueryParameter("workersPerHash")?.toIntOrNull() ?: 18
                val port = uri.getQueryParameter("port")?.toIntOrNull() ?: 9000
                val pass = uri.getQueryParameter("pass") ?: uri.getQueryParameter("password") ?: ""
                val rawVkc = uri.getQueryParameter("vkc") ?: uri.getQueryParameter("vkCookies") ?: ""
                val cookies = decryptCookiesToken(rawVkc)
                val authMode = (uri.getQueryParameter("vkAuth") ?: uri.getQueryParameter("vkAuthMode") ?: "")
                    .ifBlank { if (cookies.isNotEmpty()) "cookies" else "" }
                val locked = uri.getQueryParameter("locked") == "1" || (rawVkc.startsWith(COOKIE_TOKEN_PREFIX_V1) || rawVkc.startsWith(COOKIE_TOKEN_PREFIX_V2))
                return ConnectionProfile(
                    id = UUID.randomUUID().toString(),
                    name = name,
                    peer = peer,
                    vkHashes = hashes,
                    workersPerHash = workers,
                    listenPort = port,
                    password = pass,
                    useGlobalHashes = hashes.isBlank() && !authMode.equals("teams", ignoreCase = true),
                    isReadOnly = locked,
                    vkCookies = cookies,
                    vkAuthMode = authMode
                )
            } catch (_: Exception) {}
        }

        // 3. Формат через двоеточие: wdtt://, qwdtt://, ptvb://
        if (line.startsWith("ptvb://") || line.startsWith("wdtt://") || line.startsWith("qwdtt://")) {
            try {
                val schemePrefix = line.substringBefore("://") + "://"
                val parts = line.removePrefix(schemePrefix).split(":")
                if (parts.size >= 5) {
                    val ip = parts[0]
                    val dtlsPort = parts[1]
                    val localPort = parts.getOrNull(3)?.toIntOrNull() ?: 9000
                    val pass = parts[4]
                    val hash = parts.drop(5).joinToString(":")
                    val name = fragmentName ?: "Сервер $ip"
                    return ConnectionProfile(
                        id = UUID.randomUUID().toString(),
                        name = name,
                        peer = "$ip:$dtlsPort",
                        vkHashes = hash,
                        workersPerHash = 18,
                        listenPort = localPort,
                        password = pass,
                        useGlobalHashes = hash.isBlank()
                    )
                }
            } catch (_: Exception) {}
        }

        return null
    }

    fun parseMultipleLines(rawText: String): List<ConnectionProfile> {
        val result = mutableListOf<ConnectionProfile>()
        rawText.lineSequence().map { it.trim() }.filter { it.isNotEmpty() }.forEach { line ->
            parseSingleLineConfig(line)?.let { profile ->
                result.add(profile)
            }
        }
        return result
    }

    private fun getFlagEmoji(countryCode: String): String {
        if (countryCode.length != 2 || countryCode.equals("XX", ignoreCase = true)) return ""
        val upper = countryCode.uppercase()
        val firstLetter = Character.codePointAt(upper, 0) - 0x41 + 0x1F1E6
        val secondLetter = Character.codePointAt(upper, 1) - 0x41 + 0x1F1E6
        return String(Character.toChars(firstLetter)) + String(Character.toChars(secondLetter))
    }
}