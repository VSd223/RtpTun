package com.wdtt.client

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import java.io.BufferedReader
import java.io.File
import java.io.InputStreamReader

object PingHelper {
    val pingResults = androidx.compose.runtime.mutableStateMapOf<String, Long>()
    val pingingState = androidx.compose.runtime.mutableStateMapOf<String, Boolean>()

    /**
     * Executes a ping command via the Go binary in -ping-only mode,
     * respecting the active auth mode (teams / cookies / anonymous) and TURN transport.
     * Returns the latency in milliseconds, or -1 if it fails or times out.
     */
    suspend fun measurePing(context: android.content.Context, profile: ConnectionProfile): Long = withContext(Dispatchers.IO) {
        android.util.Log.d("PingHelper", "=== Starting ping for profile: ${profile.id} peer=${profile.peer} ===")
        var process: Process? = null
        try {
            val binaryPath = context.applicationInfo.nativeLibraryDir + "/libclient.so"
            val binaryFile = File(binaryPath)
            if (!binaryFile.exists()) {
                android.util.Log.e("PingHelper", "Binary not found at $binaryPath")
                return@withContext -1L
            }
            if (!binaryFile.canExecute()) {
                runCatching { binaryFile.setExecutable(true, false) }
            }

            val store = SettingsStore(context)
            val rawAuthMode = profile.vkAuthMode.ifBlank { store.vkAuthMode.first() }.lowercase().trim()
            var effectiveAuthMode = when (rawAuthMode) {
                "teams", "cookies", "anonymous" -> rawAuthMode
                "account" -> "anonymous" // account requires interactive WebView, use anonymous for background ping
                else -> "anonymous"
            }

            val firstHash = if (effectiveAuthMode == "teams") {
                ""
            } else {
                val rawHashes = profile.vkHashes.ifBlank {
                    if (profile.useGlobalHashes) store.globalVkHashes.first().ifBlank { store.vkHashes.first() }
                    else store.vkHashes.first()
                }
                val parsed = rawHashes.split(Regex("[,\\s\\n]+")).firstOrNull { it.isNotBlank() } ?: ""
                if (parsed.isBlank()) {
                    android.util.Log.e("PingHelper", "No valid hash found for mode=$effectiveAuthMode")
                    return@withContext -1L
                }
                parsed
            }

            val manualPorts = store.manualPortsEnabled.first()
            val defaultPort = if (manualPorts) store.serverDtlsPort.first() else 56000
            val peerWithPort = PeerAddress.ensurePort(profile.peer, defaultPort)
            val goDnsArg = store.resolveGoDnsArg()
            val turnTransport = SettingsStore.normalizeTurnTransport(store.turnTransportMode.first())
            val vkAnonPath = SettingsStore.normalizeVkAnonPath(store.vkAnonPath.first())

            val cmd = mutableListOf(
                binaryPath,
                "-ping-only",
                "-peer", peerWithPort,
                "-password", profile.password,
                "-go-dns", goDnsArg,
                "-turn-transport", turnTransport
            )
            if (turnTransport == "tcp") {
                cmd.add("-turn-tcp")
            }
            if (firstHash.isNotEmpty()) {
                cmd.add("-vk")
                cmd.add(firstHash)
            }

            if (effectiveAuthMode == "cookies") {
                val rawCookies = profile.vkCookies.ifBlank { store.vkCookies.first() }
                val scopedPool = VkWebViewCookies.formatCallOnlyPool(rawCookies)
                if (scopedPool.isNotBlank()) {
                    val pingCookiesFile = File(context.filesDir, "vk_ping_cookies.txt")
                    pingCookiesFile.writeText(scopedPool, Charsets.UTF_8)
                    cmd.add("-vk-cookies-file")
                    cmd.add(pingCookiesFile.absolutePath)
                } else {
                    effectiveAuthMode = "anonymous"
                }
            }

            cmd.add("-vk-auth")
            cmd.add(effectiveAuthMode)
            if (effectiveAuthMode == "anonymous") {
                cmd.add("-vk-anon-path")
                cmd.add(vkAnonPath)
            }

            android.util.Log.d(
                "PingHelper",
                "Command: ${cmd.joinToString(" ") { if (it == profile.password) "***" else it }}"
            )

            val processBuilder = ProcessBuilder(cmd)
            processBuilder.directory(context.filesDir)
            processBuilder.redirectErrorStream(true)
            val env = processBuilder.environment()
            env["LD_LIBRARY_PATH"] = context.applicationInfo.nativeLibraryDir

            val pingProcess = processBuilder.start()
            process = pingProcess

            var timeMs = -1L
            val reader = BufferedReader(InputStreamReader(pingProcess.inputStream))
            val readerJob = launch(Dispatchers.IO) {
                try {
                    reader.forEachLine { line ->
                        android.util.Log.d("PingHelper", "OUTPUT: $line")
                        if (line.startsWith("PING_RESULT|")) {
                            val timeStr = line.substringAfter("PING_RESULT|").trim()
                            timeMs = timeStr.toLongOrNull() ?: -1L
                        } else if (line.startsWith("PING_ERROR|")) {
                            android.util.Log.e("PingHelper", "PING_ERROR: $line")
                        }
                    }
                } catch (e: Exception) {
                    android.util.Log.e("PingHelper", "Error reading output", e)
                }
            }

            var exitVal = -1
            try {
                withTimeout(20000L) {
                    while (pingProcess.isAlive) {
                        delay(100)
                    }
                }
                exitVal = pingProcess.exitValue()
                delay(150)
            } catch (_: TimeoutCancellationException) {
                pingProcess.destroyForcibly()
                android.util.Log.e("PingHelper", "Ping process timed out after 20s")
            } finally {
                readerJob.cancel()
            }

            android.util.Log.d("PingHelper", "Process finished: exitVal=$exitVal timeMs=$timeMs")
            if (timeMs != -1L) {
                return@withContext timeMs
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            android.util.Log.e("PingHelper", "Exception during ping", e)
        } finally {
            process?.takeIf { it.isAlive }?.destroyForcibly()
        }
        return@withContext -1L
    }
}
