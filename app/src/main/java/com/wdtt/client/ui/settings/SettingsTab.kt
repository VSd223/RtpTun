package com.wdtt.client.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.Brush
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PowerSettingsNew
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Tag
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.draw.clip
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.wdtt.client.PeerAddress
import com.wdtt.client.BypassRoutes
import com.wdtt.client.SettingsStore
import com.wdtt.client.TunnelManager
import com.wdtt.client.TunnelService
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import android.content.Intent
import android.net.VpnService
import android.os.Build
import android.widget.Toast
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.wdtt.client.VkAuthWebViewManager
import com.rtptun.client.BuildConfig
import com.wdtt.client.ManlCaptchaWebViewManager
import kotlin.math.roundToInt
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.net.Uri
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.material3.Switch
import androidx.compose.material3.HorizontalDivider
import androidx.compose.ui.draw.scale
import com.wdtt.client.NotificationHelper
import com.wdtt.client.isNewerVersion
import com.wdtt.client.stripVkUrlStatic

private const val WORKERS_PER_GROUP = 9

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsTab(
    themeMode: String,
    onThemeChange: (String) -> Unit,
    isDynamicColor: Boolean,
    onDynamicColorChange: (Boolean) -> Unit,
    currentPalette: String,
    onPaletteChange: (String) -> Unit,
    onConnectRequested: () -> Unit = {},
    onOpenProfiles: () -> Unit = {},
    onOpenSettings: () -> Unit = {},
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val settingsStore = remember { SettingsStore(context) }

    val currentDensity = LocalDensity.current
    CompositionLocalProvider(
        LocalDensity provides Density(currentDensity.density, fontScale = 1f)
    ) {
        SettingsTabContent(
            context = context,
            scope = scope,
            settingsStore = settingsStore,
            themeMode = themeMode,
            onThemeChange = onThemeChange,
            isDynamicColor = isDynamicColor,
            onDynamicColorChange = onDynamicColorChange,
            currentPalette = currentPalette,
            onPaletteChange = onPaletteChange,
            onConnectRequested = onConnectRequested,
            onOpenProfiles = onOpenProfiles,
            onOpenSettings = onOpenSettings,
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsTabContent(
    context: Context,
    scope: kotlinx.coroutines.CoroutineScope,
    settingsStore: SettingsStore,
    themeMode: String,
    onThemeChange: (String) -> Unit,
    isDynamicColor: Boolean,
    onDynamicColorChange: (Boolean) -> Unit,
    currentPalette: String,
    onPaletteChange: (String) -> Unit,
    onConnectRequested: () -> Unit = {},
    onOpenProfiles: () -> Unit = {},
    onOpenSettings: () -> Unit = {},
) {
    val savedConnectionPassword by settingsStore.connectionPassword.collectAsStateWithLifecycle(initialValue = "")
    val savedManualPortsEnabled by settingsStore.manualPortsEnabled.collectAsStateWithLifecycle(initialValue = false)
    val savedServerDtlsPort by settingsStore.serverDtlsPort.collectAsStateWithLifecycle(initialValue = 56000)
    val savedServerWgPort by settingsStore.serverWgPort.collectAsStateWithLifecycle(initialValue = 56001)
    val savedListenPort by settingsStore.listenPort.collectAsStateWithLifecycle(initialValue = 9000)

    val tunnelRunning by TunnelManager.running.collectAsStateWithLifecycle()
    val tunnelConnecting by TunnelManager.isConnecting.collectAsStateWithLifecycle()
    val tunnelReconnecting by TunnelManager.isReconnecting.collectAsStateWithLifecycle()
    tunnelRunning || tunnelConnecting
    var connectCancelArmed by remember { mutableStateOf(false) }
    LaunchedEffect(tunnelConnecting, tunnelRunning) {
        connectCancelArmed = false
        if (tunnelConnecting && !tunnelRunning) {
            delay(2_500)
            if (TunnelManager.isConnecting.value && !TunnelManager.running.value) {
                connectCancelArmed = true
            }
        }
    }
    val autoSwitchToLogs by settingsStore.autoSwitchToLogs.collectAsStateWithLifecycle(initialValue = true)
    val stopOnWifi by settingsStore.stopOnWifi.collectAsStateWithLifecycle(initialValue = false)
    val bypassAutoRefresh by settingsStore.bypassAutoRefresh.collectAsStateWithLifecycle(initialValue = true)
    val connectionPipelineEnabled by settingsStore.connectionPipelineEnabled.collectAsStateWithLifecycle(initialValue = true)
    val connectionMode by settingsStore.connectionMode.collectAsStateWithLifecycle(
        initialValue = SettingsStore.CONNECTION_MODE_VPN
    )
    val socksPort by settingsStore.socksPort.collectAsStateWithLifecycle(
        initialValue = SettingsStore.DEFAULT_SOCKS_PORT
    )
    var socksPortInput by rememberSaveable { mutableStateOf(SettingsStore.DEFAULT_SOCKS_PORT.toString()) }
    val socksAuthEnabled by settingsStore.socksAuthEnabled.collectAsStateWithLifecycle(initialValue = false)
    val savedSocksUsername by settingsStore.socksUsername.collectAsStateWithLifecycle(initialValue = "")
    val savedSocksPassword by settingsStore.socksPassword.collectAsStateWithLifecycle(initialValue = "")
    var socksUsernameInput by rememberSaveable { mutableStateOf("") }
    var socksPasswordInput by rememberSaveable { mutableStateOf("") }
    val turnTcpEnabled by settingsStore.turnTcpEnabled.collectAsStateWithLifecycle(initialValue = true)
    val serverRawPort by settingsStore.serverRawPort.collectAsStateWithLifecycle(initialValue = 56003)
    var serverRawPortInput by rememberSaveable { mutableStateOf("56003") }
    LaunchedEffect(serverRawPort) {
        serverRawPortInput = serverRawPort.toString()
    }
    val detailedLogs by settingsStore.detailedLogs.collectAsStateWithLifecycle(initialValue = false)
    val updateCheckIntervalHours by settingsStore.updateCheckIntervalHours.collectAsStateWithLifecycle(
        initialValue = com.wdtt.client.DEFAULT_UPDATE_CHECK_INTERVAL_HOURS
    )
    val includeBetaUpdates by settingsStore.includeBetaUpdates.collectAsStateWithLifecycle(initialValue = false)
    val subscriptionAutoRefreshHours by settingsStore.subscriptionAutoRefreshHours.collectAsStateWithLifecycle(
        initialValue = SettingsStore.DEFAULT_SUB_AUTO_REFRESH_HOURS
    )
    var subAutoRefreshMenuExpanded by remember { mutableStateOf(false) }

    val currentProfileId by settingsStore.currentProfileId.collectAsStateWithLifecycle(initialValue = "")
    val currentProfileName by settingsStore.currentProfileName.collectAsStateWithLifecycle(initialValue = "")
    val savedPeer by settingsStore.peer.collectAsStateWithLifecycle(initialValue = "")
    val savedWorkers by settingsStore.workersPerHash.collectAsStateWithLifecycle(initialValue = 18)

    val profilesStore = remember { com.wdtt.client.ProfilesStore(context) }
    val profiles by profilesStore.profiles.collectAsStateWithLifecycle(initialValue = emptyList())

    val cooldownSeconds by TunnelManager.cooldownSeconds.collectAsStateWithLifecycle()
    var wasRunning by remember { mutableStateOf(false) }

    LaunchedEffect(tunnelRunning) {
        if (wasRunning && !tunnelRunning) {
            TunnelManager.startCooldown(5)
        }
        wasRunning = tunnelRunning
    }

    var peerInput by rememberSaveable { mutableStateOf("") }
    var workersInput by rememberSaveable { mutableFloatStateOf(18f) }
    var showHashesDialog by rememberSaveable { mutableStateOf(false) }
    var showSetupGuideDialog by rememberSaveable { mutableStateOf(false) }
    var autoCaptchaEnabled by rememberSaveable { mutableStateOf(true) }
    var useWVCaptcha by rememberSaveable { mutableStateOf(false) }
    var isManualMode by rememberSaveable { mutableStateOf(true) }
    var wbvManualMode by rememberSaveable { mutableStateOf(true) }
    val savedVkAuthMode by settingsStore.vkAuthMode.collectAsStateWithLifecycle(initialValue = "teams")
    var vkAuthModeState by rememberSaveable { mutableStateOf("teams") }
    LaunchedEffect(savedVkAuthMode) {
        val norm = when {
            savedVkAuthMode.equals("cookies", ignoreCase = true) -> "cookies"
            savedVkAuthMode.equals("teams", ignoreCase = true) -> "teams"
            savedVkAuthMode.equals("anonymous", ignoreCase = true) -> "anonymous"
            savedVkAuthMode.equals("account", ignoreCase = true) -> "account"
            else -> "teams"
        }
        if (vkAuthModeState != norm) {
            vkAuthModeState = norm
        }
    }
    var vkAccountAuth by rememberSaveable { mutableStateOf(false) }
    val vkCookiesMode = vkAuthModeState.equals("cookies", ignoreCase = true)
    val vkTeamsMode = vkAuthModeState.equals("teams", ignoreCase = true)
    val currentTurnTransport by settingsStore.turnTransportMode
        .collectAsStateWithLifecycle(initialValue = "tcp")
    var vkCookiesInput by rememberSaveable { mutableStateOf("") }
    val savedVkCookies by settingsStore.vkCookies.collectAsStateWithLifecycle(initialValue = "")
    var vkAuthBusy by remember { mutableStateOf(false) }
    val vkLoggedIn by settingsStore.isVkLoggedIn.collectAsStateWithLifecycle(initialValue = false)
    var manualPortsEnabled by rememberSaveable { mutableStateOf(false) }
    var serverDtlsPortInput by rememberSaveable { mutableStateOf("56000") }
    var serverWgPortInput by rememberSaveable { mutableStateOf("56001") }
    var showAppSettingsDialog by rememberSaveable { mutableStateOf(false) }
    val openAppSettingsRequest by TunnelManager.openAppSettingsRequest.collectAsStateWithLifecycle()
    var lastHandledOpenSettings by rememberSaveable { mutableLongStateOf(0L) }
    LaunchedEffect(openAppSettingsRequest) {
        if (openAppSettingsRequest > 0L && openAppSettingsRequest != lastHandledOpenSettings) {
            lastHandledOpenSettings = openAppSettingsRequest
            showAppSettingsDialog = true
        }
    }

    val currentHashesRaw by settingsStore.vkHashes.collectAsStateWithLifecycle(initialValue = "")
    val uniqueHashes = remember(currentHashesRaw) {
        currentHashesRaw.split(Regex("[,\\s\\n]+"))
            .filter { it.isNotBlank() && it.length >= 16 }
            .distinct()
    }
    val filledHashCount = uniqueHashes.size
    val combinedHashes = uniqueHashes.joinToString(",")
    val dynamicMaxWorkers = remember(filledHashCount, vkAccountAuth, vkCookiesMode, vkTeamsMode) {
        when {
            vkTeamsMode -> SettingsStore.VK_TEAMS_MAX_WORKERS.toFloat()
            vkCookiesMode -> SettingsStore.VK_COOKIES_MAX_WORKERS.toFloat()
            vkAccountAuth -> SettingsStore.VK_ACCOUNT_MAX_WORKERS.toFloat()
            else -> SettingsStore.maxAnonymousWorkers(filledHashCount.coerceAtLeast(1)).toFloat()
        }
    }

    val vkAnonPath by settingsStore.vkAnonPath.collectAsStateWithLifecycle(initialValue = "vkcalls")
    val goDnsPreset by settingsStore.goDnsPreset.collectAsStateWithLifecycle(initialValue = "yandex")
    val goDnsCustomStored by settingsStore.goDnsCustom.collectAsStateWithLifecycle(initialValue = "")
    val goDnsDohCustomStored by settingsStore.goDnsDohCustom.collectAsStateWithLifecycle(initialValue = "")
    val obfsMode by settingsStore.obfsMode.collectAsStateWithLifecycle(initialValue = "unified")
    val interfaceRole by settingsStore.interfaceRole.collectAsStateWithLifecycle(initialValue = "admin")
    LaunchedEffect(socksPort) {
        socksPortInput = socksPort.toString()
    }
    LaunchedEffect(savedSocksUsername) {
        socksUsernameInput = savedSocksUsername
    }
    LaunchedEffect(savedSocksPassword) {
        socksPasswordInput = savedSocksPassword
    }
    var goDnsCustomInput by rememberSaveable { mutableStateOf("") }
    var goDnsDohCustomInput by rememberSaveable { mutableStateOf("") }
    val useVKCallsAuth = !vkAnonPath.equals("legacy", ignoreCase = true)
    var portInput by rememberSaveable { mutableStateOf("9000") }
    var sniInput by rememberSaveable { mutableStateOf("") }



    val currentWorkers = when {
        vkCookiesMode || vkAccountAuth -> workersInput.coerceIn(1f, dynamicMaxWorkers)
        else -> workersInput.coerceIn(WORKERS_PER_GROUP.toFloat(), dynamicMaxWorkers)
    }

    val hashErrors = remember(currentHashesRaw) {
        buildList {
            val parts = currentHashesRaw.split(Regex("[,\\s\\n]+")).filter { it.isNotEmpty() }
            parts.forEachIndexed { i, h ->
                if (h.isNotBlank() && h.length < 16) add("Хеш ${i + 1} — короткий")
            }
            val filled = parts.filter { it.isNotBlank() && it.length >= 16 }
            if (filled.size != filled.distinct().size) add("Есть дубликаты хешей")
        }
    }
    val hasInputHashErrors = hashErrors.isNotEmpty()

    var showSecretsDialog by rememberSaveable { mutableStateOf(false) }
    var showAboutDialog by remember { mutableStateOf(false) }
    var initialized by rememberSaveable { mutableStateOf(false) }

    fun normalizeHashes(vararg hashes: String): String {
        return hashes
            .map { stripVkUrlStatic(it) }
            .filter { it.isNotBlank() && it.length >= 16 }
            .distinct()
            .joinToString(",")
    }

    LaunchedEffect(Unit) {
        val peer = settingsStore.peer.first()
        val hashes = settingsStore.vkHashes.first()
        val workers = settingsStore.workersPerHash.first()
        val port = settingsStore.listenPort.first()
        val manualPorts = settingsStore.manualPortsEnabled.first()
        val serverDtlsPort = settingsStore.serverDtlsPort.first()
        val serverWgPort = settingsStore.serverWgPort.first()
        val sni = settingsStore.sni.first()
        val captchaMode = settingsStore.captchaMode.first()
        val captchaMethod = settingsStore.captchaSolveMethod.first()
        val wbvCaptchaMethod = settingsStore.captchaWbvSolveMethod.first()
        val vkAuthMode = settingsStore.vkAuthMode.first()

        val embeddedPort = PeerAddress.port(peer)
        peerInput = PeerAddress.host(peer)
        val initialHashesList = hashes.split(Regex("[,\\s\\n]+"))
            .filter { it.isNotBlank() && it.length >= 16 }
            .distinct()
        val initialHashesCount = initialHashesList.size.coerceAtLeast(1)
        val normAuthMode = when {
            vkAuthMode.equals("cookies", ignoreCase = true) -> "cookies"
            vkAuthMode.equals("teams", ignoreCase = true) -> "teams"
            vkAuthMode.equals("anonymous", ignoreCase = true) -> "anonymous"
            vkAuthMode.equals("account", ignoreCase = true) -> "account"
            else -> "teams"
        }
        vkAuthModeState = normAuthMode
        vkAccountAuth = normAuthMode == "account"
        workersInput = clampWorkersForMode(workers.toFloat(), normAuthMode, initialHashesCount)
        portInput = port.toString()
        manualPortsEnabled = manualPorts
        serverDtlsPortInput = (embeddedPort ?: serverDtlsPort).toString()
        serverWgPortInput = serverWgPort.toString()
        if (embeddedPort != null && PeerAddress.hasExplicitPort(peer)) {
            if (embeddedPort != 56000) {
                settingsStore.saveManualPortsEnabled(true)
                manualPortsEnabled = true
            }
            settingsStore.savePorts(embeddedPort, serverWgPort, port)
            settingsStore.save(
                PeerAddress.host(peer), hashes, "",
                workers, "udp", port, sni
            )
        }
        sniInput = sni
        autoCaptchaEnabled = captchaMode == "auto"
        useWVCaptcha = captchaMode != "rjs"
        wbvManualMode = wbvCaptchaMethod != "auto"
        isManualMode = if (captchaMode == "wv") wbvManualMode else captchaMethod != "auto"
        vkAuthModeState = when {
            vkAuthMode.equals("cookies", ignoreCase = true) -> "cookies"
            vkAuthMode.equals("teams", ignoreCase = true) -> "teams"
            vkAuthMode.equals("anonymous", ignoreCase = true) -> "anonymous"
            vkAuthMode.equals("account", ignoreCase = true) -> "account"
            else -> "teams"
        }
        vkAccountAuth = vkAuthModeState == "account"
        vkCookiesInput = settingsStore.vkCookies.first()
        goDnsCustomInput = settingsStore.goDnsCustom.first()
        goDnsDohCustomInput = settingsStore.goDnsDohCustom.first().ifBlank {
            val legacy = settingsStore.goDnsCustom.first()
            if (legacy.startsWith("https://", ignoreCase = true)) legacy else ""
        }

        initialized = true
    }

    LaunchedEffect(goDnsCustomStored) {
        if (goDnsCustomInput != goDnsCustomStored) {
            goDnsCustomInput = goDnsCustomStored
        }
    }

    LaunchedEffect(goDnsDohCustomStored) {
        if (goDnsDohCustomInput != goDnsDohCustomStored) {
            goDnsDohCustomInput = goDnsDohCustomStored
        }
    }

    LaunchedEffect(savedVkCookies) {
        if (vkCookiesInput.isBlank() && savedVkCookies.isNotBlank()) {
            vkCookiesInput = savedVkCookies
        }
    }

    LaunchedEffect(initialized, currentProfileId, savedPeer, savedWorkers, savedListenPort, vkAuthModeState, combinedHashes) {
        if (!initialized || currentProfileId.isBlank()) return@LaunchedEffect
        if (savedPeer.isNotBlank()) {
            peerInput = PeerAddress.host(savedPeer)
            PeerAddress.port(savedPeer)?.let { embedded ->
                serverDtlsPortInput = embedded.toString()
            }
        }
        portInput = savedListenPort.toString()
        val hashesCount = combinedHashes.split(",").filter { it.isNotBlank() }.size.coerceAtLeast(1)
        workersInput = clampWorkersForMode(savedWorkers.toFloat(), vkAuthModeState, hashesCount)
    }

    LaunchedEffect(savedManualPortsEnabled) {
        manualPortsEnabled = savedManualPortsEnabled
    }

    LaunchedEffect(savedServerDtlsPort) {
        serverDtlsPortInput = savedServerDtlsPort.toString()
    }

    LaunchedEffect(savedServerWgPort) {
        serverWgPortInput = savedServerWgPort.toString()
    }

    LaunchedEffect(savedListenPort) {
        portInput = savedListenPort.toString()
    }

    if (!initialized) {
        Box(
            modifier = Modifier.fillMaxSize().padding(32.dp),
            contentAlignment = Alignment.Center
        ) {
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
                tonalElevation = 6.dp,
                modifier = Modifier.widthIn(max = 280.dp).fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 24.dp, vertical = 22.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "RTpTUN",
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold),
                        color = MaterialTheme.colorScheme.primary
                    )
                    LinearProgressIndicator(
                        modifier = Modifier.fillMaxWidth().height(5.dp).clip(RoundedCornerShape(999.dp)),
                        color = MaterialTheme.colorScheme.primary,
                        trackColor = MaterialTheme.colorScheme.primaryContainer
                    )
                    Text(
                        text = "Загрузка профиля...",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
        return
    }

    var saveJob by remember { mutableStateOf<Job?>(null) }

    fun persistTuning(hashes: String, authMode: String, workersVal: Float) {
        val savedLocalPort = if (manualPortsEnabled) portInput.toIntOrNull()?.coerceIn(1, 65535) ?: 9000 else 9000
        val hashesList = hashes.split(Regex("[,\\s\\n]+")).filter { it.isNotBlank() && it.length >= 16 }.distinct()
        val hashesCount = hashesList.size.coerceAtLeast(1)
        val finalWorkers = finalWorkersForMode(workersVal, authMode, hashesCount)
        val host = PeerAddress.host(peerInput.trim())
        val sniCopy = sniInput
        TunnelManager.scope.launch {
            settingsStore.save(
                host, hashes, "",
                finalWorkers, "udp", savedLocalPort, sniCopy
            )
            settingsStore.saveVkAuthMode(authMode)
            val activeId = settingsStore.currentProfileId.first()
            if (activeId.isNotBlank()) {
                val activeProfile = profilesStore.getProfileOnce(activeId)
                if (activeProfile != null && !activeProfile.isReadOnly) {
                    profilesStore.saveProfile(
                        activeProfile.copy(
                            workersPerHash = finalWorkers,
                            vkAuthMode = authMode
                        )
                    )
                }
            }
        }
    }

    fun saveTunnelSettingsNow(
        hashes: String = combinedHashes,
        authMode: String = vkAuthModeState,
        workersVal: Float = workersInput,
        onSaved: (() -> Unit)? = null
    ) {
        saveJob?.cancel()
        persistTuning(hashes, authMode, workersVal)
        if (onSaved != null) {
            scope.launch { onSaved.invoke() }
        }
    }

    fun scheduleSave() {
        saveJob?.cancel()
        val hashesSnap = combinedHashes
        val authSnap = vkAuthModeState
        val workersSnap = workersInput
        saveJob = TunnelManager.scope.launch {
            delay(250)
            persistTuning(hashesSnap, authSnap, workersSnap)
        }
    }

    val scrollState = rememberScrollState()

    val isPeerValid = peerInput.isNotBlank()
    val isHashesValid = vkTeamsMode || combinedHashes.isNotBlank()
    val socksAuthValid = connectionMode != SettingsStore.CONNECTION_MODE_SOCKS || !socksAuthEnabled ||
            (socksUsernameInput.isNotBlank() && socksPasswordInput.isNotBlank())
    val isValid = isPeerValid && isHashesValid && savedConnectionPassword.isNotBlank() &&
            (vkTeamsMode || !hasInputHashErrors) && socksAuthValid
    val effectiveServerDtlsPort = if (manualPortsEnabled) serverDtlsPortInput.toIntOrNull()?.coerceIn(1, 65535) ?: 56000 else 56000
    val effectiveLocalPort = if (manualPortsEnabled) portInput.toIntOrNull()?.coerceIn(1, 65535) ?: 9000 else 9000
    fun startTunnelService() {
        val effectiveCaptchaMode = if (autoCaptchaEnabled) "auto" else if (useWVCaptcha) "wv" else "rjs"
        val effectiveCaptchaSolveMethod = if (!autoCaptchaEnabled && effectiveCaptchaMode == "wv" && isManualMode) "manual" else "auto"
        val hashesList = combinedHashes.split(Regex("[,\\s\\n]+")).filter { it.isNotBlank() && it.length >= 16 }.distinct()
        val hashesCount = hashesList.size.coerceAtLeast(1)
        val maxW = SettingsStore.maxAnonymousWorkers(hashesCount)
        val finalWorkers = when {
            vkTeamsMode -> workersInput.toInt().coerceIn(9, SettingsStore.VK_TEAMS_MAX_WORKERS)
            vkCookiesMode -> workersInput.toInt().coerceIn(1, SettingsStore.VK_COOKIES_MAX_WORKERS)
            vkAccountAuth -> workersInput.toInt().coerceIn(1, SettingsStore.VK_ACCOUNT_MAX_WORKERS)
            else -> workersInput.toInt().coerceIn(9, maxW)
        }
        val host = PeerAddress.host(peerInput.trim())
        val peerForTunnel = PeerAddress.ensurePort(host, effectiveServerDtlsPort)
        saveJob?.cancel()
        // Не rememberCoroutineScope: уход на вкладку «Логи» отменяет Compose-scope и ломает старт.
        TunnelManager.scope.launch {
            val effectiveVkAnonPath = SettingsStore.resolveVkAnonPath(context)
            settingsStore.save(
                host, combinedHashes, "",
                finalWorkers, "udp", effectiveLocalPort, sniInput
            )
            settingsStore.saveCaptchaMode(effectiveCaptchaMode)
            settingsStore.saveCaptchaSolveMethod(effectiveCaptchaSolveMethod)
            settingsStore.saveVkAnonPath(effectiveVkAnonPath)
            settingsStore.saveVkAuthMode(vkAuthModeState)
            settingsStore.saveVkCookies(vkCookiesInput)
            val effectiveGoDns = settingsStore.resolveGoDnsArg()
            val intent = Intent(context, TunnelService::class.java).apply {
                action = "START"
                putExtra("peer",    peerForTunnel)
                putExtra("vk_hashes", combinedHashes)
                putExtra("secondary_vk_hash", "")
                putExtra("workers_per_hash", finalWorkers)
                putExtra("port", effectiveLocalPort)
                putExtra("sni", sniInput)
                putExtra("connection_password", savedConnectionPassword)
                putExtra("captcha_mode", effectiveCaptchaMode)
                putExtra("captcha_solve_method", effectiveCaptchaSolveMethod)
                putExtra("vk_auth_mode", vkAuthModeState)
                putExtra("vk_cookies", vkCookiesInput)
                putExtra("vk_anon_path", effectiveVkAnonPath)
                putExtra("turn_transport", currentTurnTransport)
                putExtra("go_dns_arg", effectiveGoDns)
                putExtra("obfs_mode", obfsMode)
                putExtra("connection_mode", connectionMode)
                putExtra("socks_port", SettingsStore.normalizeSocksPort(socksPortInput.toIntOrNull() ?: socksPort))
                putExtra("socks_auth_enabled", socksAuthEnabled)
                putExtra("socks_username", socksUsernameInput)
                putExtra("socks_password", socksPasswordInput)
            }
            if (Build.VERSION.SDK_INT >= 26) context.startForegroundService(intent)
            else context.startService(intent)
        }
    }

    fun requestVpnAndStart() {
        (context as? com.wdtt.client.MainActivity)?.requestNotificationPermissionIfNeeded()
        TunnelManager.beginConnecting()
        val proceed = {
            // Переключение на «Логи» только когда VPN уже выдан — иначе launcher вкладки уничтожается.
            if (autoSwitchToLogs) {
                onConnectRequested()
            }
            startTunnelService()
        }
        if (connectionMode == SettingsStore.CONNECTION_MODE_SOCKS) {
            proceed()
            return
        }
        val activity = context as? com.wdtt.client.MainActivity
        if (activity != null) {
            activity.prepareVpnThen(proceed)
        } else if (VpnService.prepare(context) == null) {
            proceed()
        } else {
            TunnelManager.cancelConnectingIfNeeded()
            Toast.makeText(context, "VPN-разрешение недоступно", Toast.LENGTH_SHORT).show()
        }
    }

    // ═══ Dialogs ═══
    if (showAboutDialog) {
        AlertDialog(
            onDismissRequest = { showAboutDialog = false },
            title = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Info, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(8.dp))
                    Text("О проекте RTpTUN", fontWeight = FontWeight.Bold)
                }
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        "RTpTUN — клиентское приложение для обхода блокировок через VK и WebRTC.",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    HorizontalDivider()
                    Text(
                        "📄 Лицензия: GNU GPL v3",
                        fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        "👨‍💻 Автор оригинальной базы WDTT:\namurcanov (github.com/amurcanov/proxy-turn-vk-android)",
                        style = MaterialTheme.typography.bodySmall
                    )
                    Text(
                        "🚀 Разработка и форк RTpTUN:\nSpaceNeuroX (github.com/SpaceNeuroX/proxy-turn-vk-android)",
                        style = MaterialTheme.typography.bodySmall
                    )
                    Text(
                        "В качестве технической основы использовались исходники оригинального проекта WDTT.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            },
            confirmButton = {
                Button(onClick = { showAboutDialog = false }) {
                    Text("Понятно")
                }
            }
        )
    }

    if (showSecretsDialog) {
        SecretsDialog(
            settingsStore = settingsStore,
            initialPassword = savedConnectionPassword,
            initialServerDtlsPort = serverDtlsPortInput,
            initialServerWgPort = serverWgPortInput,
            initialLocalPort = portInput,
            onSaved = { dtls, wg, local ->
                serverDtlsPortInput = dtls
                serverWgPortInput = wg
                portInput = local
            },
            onDismiss = { showSecretsDialog = false }
        )
    }

    if (showSetupGuideDialog) {
        AlertDialog(
            onDismissRequest = { showSetupGuideDialog = false },
            icon = {
                Icon(
                    Icons.Default.FolderOpen,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
            },
            title = {
                Text(
                    "Как подключиться",
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        "Профиль или конфигурация ещё не добавлены. Чтобы начать работу:",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text("1. Перейдите во вкладку «Профили»", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                            Text("2. Нажмите «Импорт подписки» или «+»", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                            Text("3. Вставьте ссылку на подписку или конфиг (ключ)", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                            Text("4. Выберите добавленный сервер и нажмите кнопку подключения", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                        }
                    }
                    Text(
                        "Поддерживаются обычные ссылки подписки, отдельные ссылки для VK Teams и ключи конфигурации.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        showSetupGuideDialog = false
                        onOpenProfiles()
                    }
                ) {
                    Text("Перейти в Профили")
                }
            },
            dismissButton = {
                TextButton(onClick = { showSetupGuideDialog = false }) {
                    Text("Закрыть")
                }
            }
        )
    }

    if (showHashesDialog) {
        val activeParts = currentHashesRaw.split(Regex("[,\\s\\n]+")).filter { it.isNotEmpty() }
        val captchaModeForCheck by settingsStore.captchaMode.collectAsStateWithLifecycle(initialValue = "auto")
        val goDnsArgForCheck = remember(goDnsPreset, goDnsCustomInput, goDnsDohCustomInput) {
            when (SettingsStore.normalizeGoDnsPreset(goDnsPreset)) {
                "custom" -> {
                    val servers = SettingsStore.normalizeGoDnsServers(goDnsCustomInput)
                    if (servers.isNotEmpty()) "custom:$servers" else "yandex"
                }
                "doh-custom" -> {
                    val urls = SettingsStore.normalizeGoDnsDohUrls(goDnsDohCustomInput)
                    if (urls.isNotEmpty()) "doh:$urls" else "doh-yandex"
                }
                else -> goDnsPreset
            }
        }
        HashesDialog(
            hash1 = activeParts.getOrElse(0) { "" },
            hash2 = activeParts.getOrElse(1) { "" },
            hash3 = activeParts.getOrElse(2) { "" },
            hash4 = activeParts.getOrElse(3) { "" },
            captchaMode = captchaModeForCheck,
            vkAnonPath = vkAnonPath,
            goDnsArg = goDnsArgForCheck,
            onSave = { h1, h2, h3, h4 ->
                val cleaned1 = stripVkUrlStatic(h1)
                val cleaned2 = stripVkUrlStatic(h2)
                val cleaned3 = stripVkUrlStatic(h3)
                val cleaned4 = stripVkUrlStatic(h4)
                val combined = normalizeHashes(cleaned1, cleaned2, cleaned3, cleaned4)

                scope.launch {
                    val currentProfileIdStr = settingsStore.currentProfileId.first()
                    val currentProfile = profiles.firstOrNull { it.id == currentProfileIdStr }

                    if (currentProfileIdStr.isEmpty() || (currentProfile != null && currentProfile.useGlobalHashes)) {
                        settingsStore.saveGlobalVkHashes(combined)
                    }
                    if (currentProfile != null) {
                        profilesStore.saveProfile(
                            currentProfile.copy(
                                vkHashes = combined,
                                useGlobalHashes = combined.isBlank() && !currentProfile.vkAuthMode.equals("teams", ignoreCase = true)
                            )
                        )
                    }

                    // Coerce workers count to new max immediately!
                    val newHashCount = combined.split(",").filter { it.isNotBlank() && it.length >= 16 }.size.coerceAtLeast(1)
                    val newMax = SettingsStore.maxAnonymousWorkers(newHashCount)
                    if (workersInput > newMax) {
                        workersInput = newMax.toFloat()
                    }

                    saveTunnelSettingsNow(combined) { showHashesDialog = false }
                }
            },
            onDismiss = { showHashesDialog = false }
        )
    }

    if (showAppSettingsDialog) {
        Dialog(
            onDismissRequest = { showAppSettingsDialog = false },
            properties = DialogProperties(
                usePlatformDefaultWidth = false,
                dismissOnBackPress = true,
                dismissOnClickOutside = true
            )
        ) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .navigationBarsPadding(),
                shape = RoundedCornerShape(28.dp),
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 6.dp
            ) {
                Column(modifier = Modifier.padding(20.dp)) {
                    var settingsCategory by rememberSaveable { mutableIntStateOf(0) }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Настройки", style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold))
                        IconButton(onClick = { showAppSettingsDialog = false }) {
                            Icon(Icons.Default.Close, contentDescription = "Закрыть")
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(4.dp),
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            listOf(
                                0 to "Сеть",
                                1 to "Работа",
                                2 to "Дизайн",
                                3 to "Версия"
                            ).forEach { (idx, title) ->
                                val active = settingsCategory == idx
                                Surface(
                                    onClick = { settingsCategory = idx },
                                    shape = RoundedCornerShape(10.dp),
                                    color = if (active) MaterialTheme.colorScheme.primary else androidx.compose.ui.graphics.Color.Transparent,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text(
                                        text = title,
                                        maxLines = 1,
                                        softWrap = false,
                                        textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = if (active) FontWeight.Bold else FontWeight.Medium),
                                        color = if (active) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(vertical = 8.dp, horizontal = 4.dp)
                                    )
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 510.dp)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        // ═══ Раздел: Оформление ═══
                        if (settingsCategory == 2) {
                        Text(
                            "Оформление",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.primary
                        )

                        Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                            // Тема оформления
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    "Тема оформления",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold
                                )

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    ProtocolChip(
                                        label = "Сист.",
                                        selected = themeMode == "system",
                                        enabled = true,
                                        isError = false,
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        onThemeChange("system")
                                    }
                                    ProtocolChip(
                                        label = "Свет.",
                                        selected = themeMode == "light",
                                        enabled = true,
                                        isError = false,
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        onThemeChange("light")
                                    }
                                    ProtocolChip(
                                        label = "Темн.",
                                        selected = themeMode == "dark",
                                        enabled = true,
                                        isError = false,
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        onThemeChange("dark")
                                    }
                                }
                            }

                            val supportsDynamicColor = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
                            if (supportsDynamicColor) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f).padding(end = 16.dp)) {
                                        Text(
                                            "Динамические цвета",
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                        Text(
                                            "Material You",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Switch(
                                        checked = isDynamicColor,
                                        onCheckedChange = { onDynamicColorChange(it) },
                                        modifier = Modifier.scale(0.8f)
                                    )
                                }
                            }

                            // Выбор палитры, если динамические цвета выключены
                            if (!isDynamicColor || !supportsDynamicColor) {
                                Column(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        "Цветовая палитра",
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.SemiBold
                                    )

                                    Row(
                                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        PaletteCircleOption("indigo", 0xFF5B588D, currentPalette, onPaletteChange)
                                        PaletteCircleOption("forest", 0xFF5F5D68, currentPalette, onPaletteChange)
                                        PaletteCircleOption("espresso", 0xFF6D4C41, currentPalette, onPaletteChange)
                                        PaletteCircleOption("cyberpunk", 0xFF00E5FF, currentPalette, onPaletteChange)
                                        PaletteCircleOption("amoled", 0xFF00E676, currentPalette, onPaletteChange)
                                    }
                                }
                            }
                        }

                        }
                        // ═══ Раздел: Поведение ═══
                        if (settingsCategory == 1) {
                        Text(
                            "Поведение",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.primary
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f).padding(end = 16.dp)) {
                                Text(
                                    "Логи при подключении",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Medium
                                )
                                Text(
                                    "Переключаться на вкладку «Логи» при запуске туннеля",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = autoSwitchToLogs,
                                onCheckedChange = { enabled ->
                                    scope.launch { settingsStore.saveAutoSwitchToLogs(enabled) }
                                }
                            )
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f).padding(end = 16.dp)) {
                                Text(
                                    "Схема подключения",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Medium
                                )
                                Text(
                                    "Показывать этапы DNS → VK → DTLS → VPN на вкладке «Логи»",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = connectionPipelineEnabled,
                                onCheckedChange = { enabled ->
                                    scope.launch {
                                        settingsStore.saveConnectionPipelineEnabled(enabled)
                                        if (!enabled) {
                                            TunnelManager.hideConnectionPipelineForSettings()
                                        }
                                    }
                                }
                            )
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f).padding(end = 16.dp)) {
                                Text(
                                    "Отключать на Wi-Fi",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Medium
                                )
                                Text(
                                    "Автоматически отключать туннель при подключении к Wi-Fi (удобно для обхода БС только в мобильной сети)",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = stopOnWifi,
                                onCheckedChange = { enabled ->
                                    scope.launch { settingsStore.saveStopOnWifi(enabled) }
                                }
                            )
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f).padding(end = 16.dp)) {
                                Text(
                                    "Автообновление обхода",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Medium
                                )
                                Text(
                                    "Каждые ${BypassRoutes.AUTO_REFRESH_INTERVAL_MS / 60_000} мин перерезолвить домены. Если IP сменились — кратко пересоберёт VPN (может рвать игру/звонки)",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = bypassAutoRefresh,
                                onCheckedChange = { enabled ->
                                    scope.launch {
                                        settingsStore.saveBypassAutoRefresh(enabled)
                                        if (!enabled) {
                                            BypassRoutes.stopAutoRefresh()
                                        } else if (TunnelManager.running.first()) {
                                            BypassRoutes.startAutoRefresh(TunnelManager.scope, context) {
                                                TunnelManager.addNetworkLog(
                                                    "[ОБХОД] IP доменов изменились — обновляю маршруты VPN"
                                                )
                                                TunnelManager.reloadWireGuard()
                                            }
                                        }
                                    }
                                }
                            )
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        val subRefreshLabel = when (subscriptionAutoRefreshHours) {
                            SettingsStore.SUB_AUTO_REFRESH_NEVER -> "Выкл"
                            SettingsStore.SUB_AUTO_REFRESH_EVERY_OPEN -> "При каждом открытии"
                            6 -> "Каждые 6 ч"
                            24 -> "Каждые 24 ч"
                            else -> "Каждые 12 ч"
                        }
                        Column(modifier = Modifier.fillMaxWidth()) {
                            Text(
                                "Автообновление подписок",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium
                            )
                            Text(
                                "Подтягивать профили с сервера подписки при открытии приложения (когда туннель выключен)",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            ExposedDropdownMenuBox(
                                expanded = subAutoRefreshMenuExpanded,
                                onExpandedChange = { subAutoRefreshMenuExpanded = !subAutoRefreshMenuExpanded }
                            ) {
                                OutlinedTextField(
                                    value = subRefreshLabel,
                                    onValueChange = {},
                                    readOnly = true,
                                    modifier = Modifier
                                        .menuAnchor()
                                        .fillMaxWidth(),
                                    label = { Text("Интервал") },
                                    trailingIcon = {
                                        ExposedDropdownMenuDefaults.TrailingIcon(expanded = subAutoRefreshMenuExpanded)
                                    },
                                    shape = RoundedCornerShape(12.dp),
                                )
                                ExposedDropdownMenu(
                                    expanded = subAutoRefreshMenuExpanded,
                                    onDismissRequest = { subAutoRefreshMenuExpanded = false }
                                ) {
                                    listOf(
                                        SettingsStore.SUB_AUTO_REFRESH_NEVER to "Выкл",
                                        6 to "Каждые 6 ч",
                                        SettingsStore.DEFAULT_SUB_AUTO_REFRESH_HOURS to "Каждые 12 ч",
                                        24 to "Каждые 24 ч",
                                        SettingsStore.SUB_AUTO_REFRESH_EVERY_OPEN to "При каждом открытии",
                                    ).forEach { (hours, title) ->
                                        DropdownMenuItem(
                                            text = { Text(title) },
                                            onClick = {
                                                subAutoRefreshMenuExpanded = false
                                                scope.launch {
                                                    settingsStore.saveSubscriptionAutoRefreshHours(hours)
                                                    com.wdtt.client.profiles.SubscriptionUpdateScheduler.scheduleOrCancel(context, hours)
                                                }
                                            },
                                            trailingIcon = {
                                                if (subscriptionAutoRefreshHours == hours) {
                                                    Icon(
                                                        Icons.Default.CheckCircle,
                                                        contentDescription = null,
                                                        tint = MaterialTheme.colorScheme.primary
                                                    )
                                                }
                                            }
                                        )
                                    }
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f).padding(end = 16.dp)) {
                                Text(
                                    "Подробные логи",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Medium
                                )
                                Text(
                                    "Записывать больше диагностической информации (замедляет работу)",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = detailedLogs,
                                onCheckedChange = { enabled ->
                                    scope.launch { settingsStore.saveDetailedLogs(enabled) }
                                }
                            )
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f).padding(end = 16.dp)) {
                                Text(
                                    "Проверять обновления",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Medium
                                )
                                Text(
                                    "Автоматически проверять наличие обновлений при открытии приложения",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = updateCheckIntervalHours != com.wdtt.client.UPDATE_CHECK_NEVER,
                                onCheckedChange = { enabled ->
                                    scope.launch {
                                        val newInterval = if (enabled) {
                                            com.wdtt.client.DEFAULT_UPDATE_CHECK_INTERVAL_HOURS
                                        } else {
                                            com.wdtt.client.UPDATE_CHECK_NEVER
                                        }
                                        settingsStore.saveUpdateCheckIntervalHours(newInterval)
                                    }
                                }
                            )
                        }

                        if (updateCheckIntervalHours != com.wdtt.client.UPDATE_CHECK_NEVER) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(top = 2.dp),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                listOf(
                                    6 to "6 ч",
                                    12 to "12 ч",
                                    24 to "24 ч (по умолч.)",
                                    48 to "48 ч"
                                ).forEach { (hours, label) ->
                                    FilterChip(
                                        selected = updateCheckIntervalHours == hours,
                                        onClick = {
                                            scope.launch {
                                                settingsStore.saveUpdateCheckIntervalHours(hours)
                                            }
                                        },
                                        label = { Text(label, style = MaterialTheme.typography.labelSmall) }
                                    )
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f).padding(end = 16.dp)) {
                                Text(
                                    "Бета-обновления",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Medium
                                )
                                Text(
                                    "Показывать pre-release сборки с GitHub (v*-beta)",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = includeBetaUpdates,
                                onCheckedChange = { enabled ->
                                    scope.launch { settingsStore.saveIncludeBetaUpdates(enabled) }
                                }
                            )
                        }

                        val notificationsEnabled = NotificationHelper.areNotificationsEnabled(context)
                        if (!notificationsEnabled) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.55f),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Text(
                                        "Уведомления отключены",
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onErrorContainer,
                                    )
                                    Text(
                                        "Без них не видно статус туннеля, капчу и вход VK. На Xiaomi/Samsung включите уведомления для RTpTUN вручную.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onErrorContainer,
                                    )
                                    OutlinedButton(
                                        onClick = {
                                            (context as? com.wdtt.client.MainActivity)?.let { activity ->
                                                if (Build.VERSION.SDK_INT >= 33 &&
                                                    !NotificationHelper.hasPostNotificationsPermission(context)
                                                ) {
                                                    activity.requestNotificationPermissionIfNeeded()
                                                } else {
                                                    activity.openNotificationSettings()
                                                }
                                            } ?: NotificationHelper.openAppNotificationSettings(context)
                                        },
                                        shape = RoundedCornerShape(10.dp),
                                    ) {
                                        Text("Включить уведомления")
                                    }
                                }
                            }
                        }

                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

                        // ═══ Раздел: Интерфейс ═══
                        Text(
                            "Интерфейс",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.primary
                        )

                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                "Режим приложения",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                "В режиме пользователя вкладка «Серверы» скрыта.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                ProtocolChip(
                                    label = "Пользователь",
                                    selected = interfaceRole == "user",
                                    enabled = true,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    scope.launch { settingsStore.saveInterfaceRole("user") }
                                }
                                ProtocolChip(
                                    label = "Админ",
                                    selected = interfaceRole == "admin",
                                    enabled = true,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    scope.launch { settingsStore.saveInterfaceRole("admin") }
                                }
                            }
                        }

                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

                        // ═══ Раздел: Сеть ═══
                        Text(
                            "Сеть",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.primary
                        )

                        GoDnsSettingsSection(
                            goDnsPreset = goDnsPreset,
                            goDnsCustomInput = goDnsCustomInput,
                            goDnsDohCustomInput = goDnsDohCustomInput,
                            tunnelRunning = tunnelRunning,
                            onPresetChange = { preset ->
                                scope.launch {
                                    settingsStore.saveGoDns(
                                        preset = preset,
                                        custom = goDnsCustomInput,
                                        dohCustom = goDnsDohCustomInput,
                                    )
                                }
                            },
                            onCustomChange = { value ->
                                goDnsCustomInput = value
                                scope.launch {
                                    settingsStore.saveGoDns(
                                        preset = goDnsPreset,
                                        custom = goDnsCustomInput,
                                        dohCustom = goDnsDohCustomInput,
                                    )
                                }
                            },
                            onDohCustomChange = { value ->
                                goDnsDohCustomInput = value
                                scope.launch {
                                    settingsStore.saveGoDns(
                                        preset = goDnsPreset,
                                        custom = goDnsCustomInput,
                                        dohCustom = goDnsDohCustomInput,
                                    )
                                }
                            },
                        )

                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

                        // ═══ Раздел: SOCKS5 Прокси ═══
                        Text(
                            "Настройки SOCKS5 Прокси",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.primary
                        )

                        OutlinedTextField(
                            value = socksPortInput,
                            onValueChange = { value ->
                                if (value.all { it.isDigit() } && value.length <= 5) {
                                    socksPortInput = value
                                    value.toIntOrNull()?.let { port ->
                                        scope.launch { settingsStore.saveSocksPort(port) }
                                    }
                                }
                            },
                            label = { Text("Порт SOCKS5 прокси") },
                            singleLine = true,
                            enabled = !tunnelRunning,
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(14.dp),
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column(modifier = Modifier.weight(1f).padding(end = 16.dp)) {
                                Text(
                                    "Авторизация SOCKS5",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Medium,
                                )
                                Text(
                                    "Требовать логин и пароль от клиентов",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Switch(
                                checked = socksAuthEnabled,
                                onCheckedChange = { enabled ->
                                    scope.launch {
                                        settingsStore.saveSocksAuthEnabled(enabled)
                                    }
                                },
                                enabled = !tunnelRunning,
                            )
                        }

                        AnimatedVisibility(visible = true) {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(
                                    value = socksUsernameInput,
                                    onValueChange = { value ->
                                        if (value.toByteArray().size <= 255) {
                                            socksUsernameInput = value
                                            scope.launch {
                                                settingsStore.saveSocksUsername(value)
                                            }
                                        }
                                    },
                                    label = { Text("Логин SOCKS5 (юзер)") },
                                    singleLine = true,
                                    enabled = !tunnelRunning && socksAuthEnabled,
                                    isError = socksAuthEnabled && socksUsernameInput.isBlank(),
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(14.dp),
                                )
                                OutlinedTextField(
                                    value = socksPasswordInput,
                                    onValueChange = { value ->
                                        if (value.toByteArray().size <= 255) {
                                            socksPasswordInput = value
                                            scope.launch {
                                                settingsStore.saveSocksPassword(value)
                                            }
                                        }
                                    },
                                    label = { Text("Пароль SOCKS5") },
                                    singleLine = true,
                                    enabled = !tunnelRunning && socksAuthEnabled,
                                    isError = socksAuthEnabled && socksPasswordInput.isBlank(),
                                    visualTransformation = PasswordVisualTransformation(),
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(14.dp),
                                )
                                if (!socksAuthValid) {
                                    Text(
                                        "Заполните логин и пароль SOCKS5",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.error,
                                    )
                                }
                            }
                        }

                        }
                        if (settingsCategory == 0) {
                        Surface(
                            onClick = {
                                val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                val socksAddr = SettingsStore.socksListenAddress(socksPortInput.toIntOrNull() ?: socksPort)
                                clipboard.setPrimaryClip(android.content.ClipData.newPlainText("socks", socksAddr))
                                Toast.makeText(context, "Скопировано: $socksAddr", Toast.LENGTH_SHORT).show()
                            },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("Прокси-адрес", style = MaterialTheme.typography.labelMedium)
                                    Text(
                                        SettingsStore.socksListenAddress(socksPortInput.toIntOrNull() ?: socksPort),
                                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold)
                                    )
                                }
                                Icon(Icons.Filled.ContentCopy, contentDescription = "Скопировать", tint = MaterialTheme.colorScheme.primary)
                            }
                        }

                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                "Режим подключения",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium
                            )
                            Text(
                                "Оба варианта — полноценный VPN (весь трафик через туннель), отличается только " +
                                        "транспортный протокол. WireGuard — основной, проверенный. Raw — без " +
                                        "WireGuard вообще, эксперимент, нужен сервер с -listen-raw. SOCKS5 — без " +
                                        "VPN-разрешения, прокси вручную.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                FilterChip(
                                    selected = connectionMode == SettingsStore.CONNECTION_MODE_VPN,
                                    onClick = {
                                        if (!tunnelRunning) {
                                            scope.launch { settingsStore.saveConnectionMode(SettingsStore.CONNECTION_MODE_VPN) }
                                        }
                                    },
                                    label = { Text("WG") },
                                    enabled = !tunnelRunning,
                                    modifier = Modifier.weight(1f)
                                )
                                FilterChip(
                                    selected = connectionMode == SettingsStore.CONNECTION_MODE_RAWTUN,
                                    onClick = {
                                        if (!tunnelRunning) {
                                            scope.launch { settingsStore.saveConnectionMode(SettingsStore.CONNECTION_MODE_RAWTUN) }
                                        }
                                    },
                                    label = { Text("Raw") },
                                    enabled = !tunnelRunning,
                                    modifier = Modifier.weight(1f)
                                )
                                FilterChip(
                                    selected = connectionMode == SettingsStore.CONNECTION_MODE_SOCKS,
                                    onClick = {
                                        if (!tunnelRunning) {
                                            scope.launch { settingsStore.saveConnectionMode(SettingsStore.CONNECTION_MODE_SOCKS) }
                                        }
                                    },
                                    label = { Text("SOCKS5") },
                                    enabled = !tunnelRunning,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            if (connectionMode == SettingsStore.CONNECTION_MODE_RAWTUN) {
                                Text(
                                    "Требует сервер, собранный с -listen-raw. Несовместим со старыми " +
                                            "серверами — если Raw не подключается, используйте режим WG.",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.error
                                )
                                OutlinedTextField(
                                    value = serverRawPortInput,
                                    onValueChange = { value ->
                                        if (value.all { it.isDigit() } && value.length <= 5) {
                                            serverRawPortInput = value
                                            value.toIntOrNull()?.let { port ->
                                                scope.launch { settingsStore.saveServerRawPort(port) }
                                            }
                                        }
                                    },
                                    label = { Text("Порт сервера (-listen-raw)") },
                                    singleLine = true,
                                    enabled = !tunnelRunning,
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(14.dp),
                                )
                            }
                            if (tunnelRunning) {
                                Text(
                                    "Смена режима — после отключения туннеля",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        // Применимо ко всем режимам — меняет только транспорт до
                        // TURN-relay (TCP или UDP), сама TURN/RTP-obfs логика не
                        // меняется. TCP по умолчанию.
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                "TURN-транспорт",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                FilterChip(
                                    selected = currentTurnTransport == "tcp",
                                    onClick = {
                                        if (!tunnelRunning) {
                                            scope.launch { settingsStore.saveTurnTransportMode("tcp") }
                                        }
                                    },
                                    label = { Text("TCP", maxLines = 1, softWrap = false) },
                                    enabled = !tunnelRunning,
                                    modifier = Modifier.weight(1f)
                                )
                                FilterChip(
                                    selected = currentTurnTransport == "udp",
                                    onClick = {
                                        if (!tunnelRunning) {
                                            scope.launch { settingsStore.saveTurnTransportMode("udp") }
                                        }
                                    },
                                    label = { Text("UDP", maxLines = 1, softWrap = false) },
                                    enabled = !tunnelRunning,
                                    modifier = Modifier.weight(1f)
                                )
                                FilterChip(
                                    selected = currentTurnTransport == "mixed",
                                    onClick = {
                                        if (!tunnelRunning) {
                                            scope.launch { settingsStore.saveTurnTransportMode("mixed") }
                                        }
                                    },
                                    label = { Text("Смеш.", maxLines = 1, softWrap = false) },
                                    enabled = !tunnelRunning,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }

                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                "Маскировка трафика (RTP / WebRTC)",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                            listOf(
                                Triple("unified", "Микс (Видео + Аудио)", "Двойной RTP-поток + заголовки WebRTC и точные метки времени (Рекомендуется)"),
                                Triple("audio", "Аудио (OPUS)", "Лёгкий голосовой поток звонка VK (PT 111)"),
                                Triple("video", "Видео (H.264)", "Крупные видеопакеты звонка VK (PT 96)")
                            ).forEach { (mode, title, desc) ->
                                val selected = obfsMode == mode
                                Surface(
                                    onClick = {
                                        if (!tunnelRunning) {
                                            scope.launch { settingsStore.saveObfsMode(mode) }
                                        }
                                    },
                                    shape = RoundedCornerShape(14.dp),
                                    color = if (selected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.75f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                                    border = androidx.compose.foundation.BorderStroke(
                                        width = if (selected) 1.5.dp else 1.dp,
                                        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f)
                                    ),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Text(
                                            text = if (selected) "● $title" else title,
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = desc,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f) else MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                            if (tunnelRunning) {
                                Text(
                                    "Смена режима — после отключения туннеля",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        }
                        if (settingsCategory == 3) {
                        Text(
                            "О проекте RTpTUN",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.primary
                        )

                        val currentVersion = remember { "v${com.rtptun.client.BuildConfig.VERSION_NAME.removePrefix("v")}" }
                        var isCheckingUpdates by remember { mutableStateOf(false) }
                        var settingsReleaseDialog by remember { mutableStateOf<com.wdtt.client.AppReleaseInfo?>(null) }
                        val updateLatestVersion by settingsStore.updateLatestVersion.collectAsStateWithLifecycle(initialValue = "")
                        val updateLastError by settingsStore.updateLastError.collectAsStateWithLifecycle(initialValue = "")

                        settingsReleaseDialog?.let { release ->
                            com.wdtt.client.ui.AppUpdateDialog(
                                release = release,
                                onPostpone = { settingsReleaseDialog = null },
                                onUpdate = {
                                    settingsReleaseDialog = null
                                    try {
                                        val intent = android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(release.releaseUrl))
                                        context.startActivity(intent)
                                    } catch (_: Exception) {}
                                }
                            )
                        }

                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column {
                                    Text(
                                        text = "RTpTUN",
                                        style = MaterialTheme.typography.bodyLarge,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "Версия $currentVersion",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }

                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Button(
                                        onClick = {
                                            val intent = Intent(Intent.ACTION_VIEW, Uri.parse("https://t.me/darkbitVPN"))
                                            context.startActivity(intent)
                                        },
                                        shape = RoundedCornerShape(8.dp),
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                                        ),
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                                    ) {
                                        Text("Telegram", style = MaterialTheme.typography.labelMedium)
                                    }
                                }
                            }

                            Text(
                                text = "Проект распространяется по лицензии GNU GPL v3.\n\n" +
                                        "• Автор оригинальной базы WDTT: amurcanov (github.com/amurcanov/proxy-turn-vk-android)\n" +
                                        "• Разработка и форк qWDTT: SpaceNeuroX (github.com/SpaceNeuroX/proxy-turn-vk-android)\n\n" +
                                        "В качестве технической основы использовались исходники оригинального проекта WDTT.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )

                            Spacer(modifier = Modifier.height(8.dp))



                            // Проверка обновлений
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                val updateStatusText = remember(isCheckingUpdates, updateLatestVersion, updateLastError) {
                                    when {
                                        isCheckingUpdates -> "Проверяем..."
                                        updateLatestVersion.isNotBlank() && isNewerVersion(currentVersion, updateLatestVersion, includeBetaUpdates) -> "Доступна $updateLatestVersion!"
                                        updateLatestVersion.isNotBlank() -> "Обновлений нет"
                                        updateLastError.isNotBlank() -> "Ошибка"
                                        else -> "Не проверено"
                                    }
                                }

                                Column(modifier = Modifier.weight(1f).padding(end = 16.dp)) {
                                    Text(
                                        "Обновления",
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Medium
                                    )
                                    Text(
                                        text = updateStatusText,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = if (updateLatestVersion.isNotBlank() && isNewerVersion(currentVersion, updateLatestVersion, includeBetaUpdates)) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        }
                                    )
                                }

                                Button(
                                    onClick = {
                                        scope.launch {
                                            isCheckingUpdates = true
                                            try {
                                                val release = com.wdtt.client.fetchLatestReleaseInfo(
                                                    currentVersion,
                                                    includeBetaUpdates,
                                                )
                                                if (release != null) {
                                                    settingsStore.saveUpdateState(
                                                        lastCheckAt = System.currentTimeMillis(),
                                                        latestVersion = release.versionTag,
                                                        error = ""
                                                    )
                                                    if (isNewerVersion(currentVersion, release.versionTag, includeBetaUpdates)) {
                                                        settingsReleaseDialog = release
                                                    } else {
                                                        Toast.makeText(context, "У вас последняя версия ($currentVersion)!", Toast.LENGTH_SHORT).show()
                                                    }
                                                } else {
                                                    settingsStore.saveUpdateState(
                                                        lastCheckAt = System.currentTimeMillis(),
                                                        latestVersion = "",
                                                        error = "Ошибка"
                                                    )
                                                    Toast.makeText(context, "Не удалось проверить обновления", Toast.LENGTH_SHORT).show()
                                                }
                                            } catch (e: java.lang.Exception) {
                                                Toast.makeText(context, "Ошибка: ${e.message}", Toast.LENGTH_SHORT).show()
                                            } finally {
                                                isCheckingUpdates = false
                                            }
                                        }
                                    },
                                    enabled = !isCheckingUpdates,
                                    shape = RoundedCornerShape(8.dp),
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                                ) {
                                    val hasNewer = updateLatestVersion.isNotBlank() && isNewerVersion(currentVersion, updateLatestVersion, includeBetaUpdates)
                                    Text(if (hasNewer) "Обновить" else "Проверить", style = MaterialTheme.typography.labelMedium)
                                }
                            }

                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f))

                            // Копия отчета
                            OutlinedButton(
                                onClick = {
                                    val reportText = """
                                    Приложение: RTpTUN
                                    Версия: $currentVersion
                                    Android API: ${Build.VERSION.SDK_INT}
                                    Архитектура (ABI): ${Build.SUPPORTED_ABIS.firstOrNull() ?: "unknown"}
                                    Устройство: ${Build.MANUFACTURER} ${Build.MODEL}
                                """.trimIndent()
                                    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                    clipboard.setPrimaryClip(ClipData.newPlainText("RTpTUN Report", reportText))
                                    Toast.makeText(context, "Отчёт о системе скопирован!", Toast.LENGTH_SHORT).show()
                                },
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Text("Скопировать системный отчёт")
                            }

                            Spacer(Modifier.height(12.dp))
                        }
                        }
                    }
                    Spacer(Modifier.height(16.dp))
                    Button(
                        onClick = { showAppSettingsDialog = false },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("Готово")
                    }
                }
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(scrollState)
            .padding(horizontal = 14.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // ═══ Топ-тулбар с заголовком и иконкой настроек ═══
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 2.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable { showAboutDialog = true }
            ) {
                Text(
                    text = "RTpTUN",
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold),
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = "v${com.rtptun.client.BuildConfig.VERSION_NAME.removePrefix("v")}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f),
                    modifier = Modifier.padding(bottom = 3.dp)
                )
            }

            // Иконка настроек (шестеренка)
            IconButton(
                onClick = { onOpenSettings() },
                modifier = Modifier.size(36.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Settings,
                    contentDescription = "Перейти в Настройки",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp)
                )
            }
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f))

        // ═══ 1. ВЫБОР ПРОФИЛЯ И МОЩНОСТЬ (СВЕРХУ) ═══
        AppSectionCard(
            contentPadding = PaddingValues(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text("Сервер / Профиль", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)

            if (profiles.isNotEmpty()) {
                var expanded by remember { mutableStateOf(false) }
                Box(modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(
                        onClick = { expanded = true },
                        modifier = Modifier.fillMaxWidth().height(46.dp),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.15f),
                            contentColor = MaterialTheme.colorScheme.primary
                        ),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        val activeProfile = profiles.find { it.id == currentProfileId }
                        if (activeProfile != null) {
                            com.wdtt.client.CountryFlagBadge(peer = activeProfile.peer, name = activeProfile.name, modifier = Modifier.size(24.dp))
                            Spacer(Modifier.width(10.dp))
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.Center
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    if (activeProfile.isReadOnly || activeProfile.groupId.isNotBlank()) {
                                        Icon(Icons.Filled.Lock, null, modifier = Modifier.size(12.dp), tint = MaterialTheme.colorScheme.primary)
                                    }
                                    Text(
                                        text = activeProfile.name,
                                        fontWeight = FontWeight.Bold,
                                        style = MaterialTheme.typography.bodyMedium,
                                        maxLines = 1,
                                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                                    )
                                }
                                Text(
                                    text = PeerAddress.host(activeProfile.peer),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                                )
                            }
                        } else {
                            Icon(Icons.Default.PlayArrow, null, Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "Быстрый выбор профиля",
                                fontWeight = FontWeight.Bold,
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        Icon(Icons.Default.ChevronRight, null, Modifier.size(18.dp))
                    }

                    DropdownMenu(
                        expanded = expanded,
                        onDismissRequest = { expanded = false },
                        modifier = Modifier
                            .fillMaxWidth(0.88f)
                            .clip(RoundedCornerShape(20.dp))
                            .background(MaterialTheme.colorScheme.surface)
                    ) {
                        profiles.forEach { p ->
                            val isSubProfile = p.isReadOnly || p.groupId.isNotBlank()
                            DropdownMenuItem(
                                text = {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        com.wdtt.client.CountryFlagBadge(peer = p.peer, name = p.name, modifier = Modifier.size(20.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = if (isSubProfile) "🔒 ${p.name} (Из подписки)" else p.name,
                                                fontWeight = if (p.id == currentProfileId) FontWeight.Bold else FontWeight.Normal,
                                                color = if (p.id == currentProfileId) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                                                maxLines = 1,
                                                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = PeerAddress.host(p.peer),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                },
                                onClick = {
                                    expanded = false
                                    scope.launch {
                                        profilesStore.applyProfile(context, p.id)
                                        peerInput = PeerAddress.host(settingsStore.peer.first())
                                        portInput = settingsStore.listenPort.first().toString()
                                        workersInput = settingsStore.workersPerHash.first().toFloat()
                                        if (tunnelRunning) {
                                            context.startService(Intent(context, TunnelService::class.java).apply { action = "STOP" })
                                            delay(800)
                                            requestVpnAndStart()
                                        }
                                        Toast.makeText(context, "Профиль «${p.name}» применен!", Toast.LENGTH_SHORT).show()
                                    }
                                }
                            )
                        }
                    }
                }
            } else {
                Surface(
                    onClick = onOpenProfiles,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.22f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f))
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(Icons.Default.FolderOpen, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(22.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Нет активного конфига", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                            Text("Зайдите в «Профили» и вставьте ссылку на подписку или конфиг", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Icon(Icons.Default.ChevronRight, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f))

            // ═══ МОЩНОСТЬ ВОРКЕРОВ (СЛАЙДЕР СВЕРХУ) ═══
            val maxWorkersForHashes = when {
                vkTeamsMode -> SettingsStore.VK_TEAMS_MAX_WORKERS
                vkCookiesMode -> SettingsStore.VK_COOKIES_MAX_WORKERS
                vkAccountAuth -> SettingsStore.VK_ACCOUNT_MAX_WORKERS
                else -> SettingsStore.maxAnonymousWorkers(filledHashCount.coerceAtLeast(1))
            }
            val currentWorkersVal = workersInput.coerceIn(1f, maxWorkersForHashes.toFloat())

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                    Text("⚡ Мощность воркеров", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(
                        when {
                            vkTeamsMode -> "VK Teams • до ${SettingsStore.VK_TEAMS_MAX_WORKERS} потоков (6 групп по 9)"
                            vkCookiesMode -> "1 аккаунт • 1 хеш • до 8 потоков (рек. 4)"
                            else -> "Макс. $maxWorkersForHashes потоков ($filledHashCount/${SettingsStore.MAX_VK_HASHES} хеш)"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                ) {
                    val wCount = currentWorkersVal.roundToInt()
                    val wWord = when {
                        wCount % 100 in 11..14 -> "потоков"
                        wCount % 10 == 1 -> "поток"
                        wCount % 10 in 2..4 -> "потока"
                        else -> "потоков"
                    }
                    Text(
                        text = "$wCount $wWord",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            Slider(
                value = currentWorkersVal,
                onValueChange = { raw ->
                    workersInput = raw.roundToInt().toFloat()
                    scheduleSave()
                },
                valueRange = 1f..maxWorkersForHashes.toFloat(),
                enabled = !tunnelRunning,
                modifier = Modifier.fillMaxWidth()
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                val presets = when {
                    vkTeamsMode -> listOf(9, 18, 27, 36, 45, 54)
                    vkCookiesMode -> listOf(1, 2, 4, 6, 8)
                    else -> listOf(9, 18, 27, 36, 54, 81, 108, 135, 162)
                }
                presets.filter { it <= maxWorkersForHashes }.forEach { preset ->
                    val labelText = if (vkCookiesMode && preset == SettingsStore.VK_COOKIES_DEFAULT_WORKERS) "4 (рек.)" else "$preset"
                    FilterChip(
                        selected = currentWorkersVal.roundToInt() == preset,
                        onClick = {
                            if (!tunnelRunning) {
                                val nextWorkers = preset.toFloat()
                                workersInput = nextWorkers
                                saveTunnelSettingsNow(workersVal = nextWorkers)
                            }
                        },
                        label = {
                            Text(
                                labelText,
                                style = MaterialTheme.typography.labelSmall,
                                maxLines = 1,
                                softWrap = false
                            )
                        },
                        enabled = !tunnelRunning
                    )
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f))

            // ═══ АВТОРИЗАЦИЯ VK (COOKIES ТОЛЬКО ДЛЯ ЗВОНКОВ) ═══
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    "🔑 Авторизация VK (для звонков)",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ProtocolChip(
                        label = "Анонимно",
                        selected = vkAuthModeState == "anonymous",
                        enabled = !tunnelRunning,
                        modifier = Modifier.weight(1f)
                    ) {
                        vkAuthModeState = "anonymous"
                        vkAccountAuth = false
                        val nextWorkers = clampWorkersForMode(workersInput, "anonymous", filledHashCount.coerceAtLeast(1))
                        workersInput = nextWorkers
                        saveTunnelSettingsNow(authMode = "anonymous", workersVal = nextWorkers)
                    }
                    ProtocolChip(
                        label = "Cookies VK",
                        selected = vkAuthModeState == "cookies",
                        enabled = !tunnelRunning,
                        modifier = Modifier.weight(1f)
                    ) {
                        vkAuthModeState = "cookies"
                        vkAccountAuth = false
                        val nextWorkers = SettingsStore.VK_COOKIES_DEFAULT_WORKERS.toFloat()
                        workersInput = nextWorkers
                        saveTunnelSettingsNow(authMode = "cookies", workersVal = nextWorkers)
                    }
                    ProtocolChip(
                        label = "VK Teams",
                        selected = vkAuthModeState == "teams",
                        enabled = !tunnelRunning,
                        modifier = Modifier.weight(1f)
                    ) {
                        vkAuthModeState = "teams"
                        vkAccountAuth = false
                        val nextWorkers = clampWorkersForMode(workersInput, "teams", filledHashCount.coerceAtLeast(1))
                        workersInput = nextWorkers
                        saveTunnelSettingsNow(authMode = "teams", workersVal = nextWorkers)
                    }
                }

                if (vkTeamsMode) {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.25f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f))
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                "VK Teams (без аккаунта и хешей)",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                "Клиент сам регистрирует гостя и создаёт звонки в VK Teams (1 звонок на каждые 9 потоков, до 54 потоков). Хеши, cookies и капча не требуются.",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }



                if (vkCookiesMode) {
                    val primaryHashFromStore = uniqueHashes.firstOrNull().orEmpty()
                    var singleHashInput by rememberSaveable { mutableStateOf(primaryHashFromStore) }
                    var hashSaveJob by remember { mutableStateOf<Job?>(null) }
                    LaunchedEffect(primaryHashFromStore) {
                        if (hashSaveJob?.isActive != true && singleHashInput != primaryHashFromStore) {
                            singleHashInput = primaryHashFromStore
                        }
                    }

                    val accountCount = remember(vkCookiesInput) {
                        com.wdtt.client.VkWebViewCookies.countCallAccounts(vkCookiesInput)
                    }
                    val hasSession = remember(vkCookiesInput) {
                        com.wdtt.client.VkWebViewCookies.hasCallSession(vkCookiesInput)
                    }
                    var cookiesSaveJob by remember { mutableStateOf<Job?>(null) }
                    var isCheckingCookies by remember { mutableStateOf(false) }
                    var cookieCheckResults by remember {
                        mutableStateOf<List<com.wdtt.client.VkWebViewCookies.AccountCheckResult>>(emptyList())
                    }
                    val clipboardManager = androidx.compose.ui.platform.LocalClipboardManager.current

                    val cookieFilePicker = androidx.activity.compose.rememberLauncherForActivityResult(
                        contract = androidx.activity.result.contract.ActivityResultContracts.OpenDocument()
                    ) { uri ->
                        if (uri != null) {
                            scope.launch {
                                val rawText = withContext(Dispatchers.IO) {
                                    runCatching {
                                        context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
                                    }.getOrNull().orEmpty()
                                }.trim()
                                if (rawText.isBlank()) {
                                    Toast.makeText(context, "Файл пустой или не читается", Toast.LENGTH_SHORT).show()
                                } else {
                                    val scoped = com.wdtt.client.VkWebViewCookies.formatCallOnlyPool(rawText)
                                    val toSave = scoped.ifBlank { rawText }
                                    vkCookiesInput = toSave
                                    cookieCheckResults = emptyList()
                                    settingsStore.saveVkCookies(toSave)
                                    withContext(Dispatchers.IO) {
                                        com.wdtt.client.VkWebViewCookies.injectCallOnlyCookiesIntoWebView(toSave)
                                    }
                                    val accs = com.wdtt.client.VkWebViewCookies.countCallAccounts(toSave)
                                    Toast.makeText(
                                        context,
                                        if (accs > 1) "Загружено аккаунтов: $accs" else "Cookies загружены",
                                        Toast.LENGTH_SHORT
                                    ).show()
                                }
                            }
                        }
                    }

                    var vkCookiesExpanded by rememberSaveable { mutableStateOf(!hasSession || primaryHashFromStore.isBlank()) }

                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.28f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable { vkCookiesExpanded = !vkCookiesExpanded }
                                    .padding(vertical = 2.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    modifier = Modifier.weight(1f).padding(end = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(9.dp)
                                            .clip(CircleShape)
                                            .background(
                                                when {
                                                    hasSession && primaryHashFromStore.isNotBlank() -> Color(0xFF00E676)
                                                    hasSession || accountCount > 0 -> MaterialTheme.colorScheme.tertiary
                                                    else -> MaterialTheme.colorScheme.outline
                                                }
                                            )
                                    )
                                    Column {
                                        Text(
                                            "Хеш и Cookies VK",
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                                        )
                                        Text(
                                            if (accountCount > 1) "Пул: $accountCount акк. • 1 хеш"
                                            else if (primaryHashFromStore.isNotBlank()) "1 хеш задан • нажмите, чтобы ${if (vkCookiesExpanded) "скрыть" else "раскрыть"}"
                                            else "1 хеш • нажмите, чтобы ${if (vkCookiesExpanded) "скрыть" else "раскрыть"}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                                        )
                                    }
                                }
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = when {
                                            hasSession -> MaterialTheme.colorScheme.primaryContainer
                                            accountCount > 0 -> MaterialTheme.colorScheme.tertiaryContainer
                                            else -> MaterialTheme.colorScheme.surfaceVariant
                                        }
                                    ) {
                                        Text(
                                            text = when {
                                                hasSession && accountCount > 1 -> "✓ Пул ($accountCount)"
                                                hasSession -> "✓ Сессия OK"
                                                accountCount > 0 -> "! Нет sid"
                                                else -> "Нет кук"
                                            },
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            softWrap = false,
                                            color = when {
                                                hasSession -> MaterialTheme.colorScheme.onPrimaryContainer
                                                accountCount > 0 -> MaterialTheme.colorScheme.onTertiaryContainer
                                                else -> MaterialTheme.colorScheme.onSurfaceVariant
                                            },
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                        )
                                    }
                                    Text(

                                        text = if (vkCookiesExpanded) "▲" else "▼",

                                        style = MaterialTheme.typography.labelMedium,

                                        color = MaterialTheme.colorScheme.onSurfaceVariant

                                    )

                                }
                            }

                            androidx.compose.animation.AnimatedVisibility(visible = vkCookiesExpanded) {
                                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {


                            // 1. Поле для 1 хеша VK
                            OutlinedTextField(
                                value = singleHashInput,
                                onValueChange = { raw ->
                                    val cleaned = stripVkUrlStatic(raw.filter { c -> !c.isWhitespace() })
                                    singleHashInput = cleaned
                                    hashSaveJob?.cancel()
                                    hashSaveJob = scope.launch {
                                        delay(300)
                                        val merged = normalizeHashes(
                                            cleaned,
                                            uniqueHashes.getOrElse(1) { "" },
                                            uniqueHashes.getOrElse(2) { "" },
                                            uniqueHashes.getOrElse(3) { "" }
                                        )
                                        val currentProfileIdStr = settingsStore.currentProfileId.first()
                                        val currentProfile = profiles.firstOrNull { it.id == currentProfileIdStr }
                                        if (currentProfileIdStr.isEmpty() || (currentProfile != null && currentProfile.useGlobalHashes)) {
                                            settingsStore.saveGlobalVkHashes(merged)
                                        }
                                        if (currentProfile != null) {
                                            profilesStore.saveProfile(
                                                currentProfile.copy(
                                                    vkHashes = merged,
                                                    useGlobalHashes = merged.isBlank() && !currentProfile.vkAuthMode.equals("teams", ignoreCase = true)
                                                )
                                            )
                                        }
                                        saveTunnelSettingsNow(merged)
                                    }
                                },
                                label = { Text("VK Хеш звонка (1 хеш)", maxLines = 1) },
                                placeholder = { Text("Ссылка или хеш звонка VK", maxLines = 1) },
                                singleLine = true,
                                enabled = !tunnelRunning,
                                trailingIcon = if (singleHashInput.isNotBlank() && !tunnelRunning) {
                                    {
                                        IconButton(onClick = {
                                            singleHashInput = ""
                                            hashSaveJob?.cancel()
                                            hashSaveJob = scope.launch {
                                                val merged = normalizeHashes(
                                                    "",
                                                    uniqueHashes.getOrElse(1) { "" },
                                                    uniqueHashes.getOrElse(2) { "" },
                                                    uniqueHashes.getOrElse(3) { "" }
                                                )
                                                settingsStore.saveGlobalVkHashes(merged)
                                                saveTunnelSettingsNow(merged)
                                            }
                                        }) {
                                            Icon(Icons.Default.Close, contentDescription = "Очистить хеш", modifier = Modifier.size(18.dp))
                                        }
                                    }
                                } else null,
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(12.dp)
                            )

                            val activeProfForCookies = profiles.find { it.id == currentProfileId }
                            var overrideProtectedCookies by rememberSaveable(currentProfileId) { mutableStateOf(false) }
                            val hasEmbeddedProtectedCookies = activeProfForCookies != null &&
                                (activeProfForCookies.isReadOnly || activeProfForCookies.groupId.isNotBlank()) &&
                                activeProfForCookies.vkCookies.isNotBlank()
                            val cookiesProtected = hasEmbeddedProtectedCookies && !overrideProtectedCookies

                            if (cookiesProtected) {
                                Surface(
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f)
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Row(
                                            modifier = Modifier.weight(1f),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Icon(
                                                Icons.Default.Lock,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Text(
                                                "VK Cookies скрыты и защищены профилем",
                                                style = MaterialTheme.typography.bodySmall,
                                                fontWeight = FontWeight.Medium,
                                                color = MaterialTheme.colorScheme.onSecondaryContainer
                                            )
                                        }
                                        TextButton(
                                            onClick = {
                                                vkCookiesInput = ""
                                                overrideProtectedCookies = true
                                            },
                                            enabled = !tunnelRunning
                                        ) {
                                            Text("Загрузить свои", maxLines = 1, softWrap = false)
                                        }
                                    }
                                }
                            } else {
                                // 2. До 4 групп/аккаунтов VK Cookies прямо под хешем
                                val parsedSlots = remember(vkCookiesInput) {
                                    val entries = com.wdtt.client.VkWebViewCookies.splitAccountEntries(vkCookiesInput)
                                    List(4) { idx -> entries.getOrElse(idx) { "" } }
                                }
                                var visibleCookieSlots by rememberSaveable {
                                    mutableIntStateOf(
                                        com.wdtt.client.VkWebViewCookies.splitAccountEntries(vkCookiesInput).size.coerceIn(1, 4)
                                    )
                                }
                                var targetSlotForFile by remember { mutableIntStateOf(0) }
                                val duplicateCookies = remember(parsedSlots) {
                                    val nonEmpty = parsedSlots.filter { it.isNotBlank() }
                                    nonEmpty.size != nonEmpty.distinct().size
                                }

                                val slotFilePicker = androidx.activity.compose.rememberLauncherForActivityResult(
                                    contract = androidx.activity.result.contract.ActivityResultContracts.OpenDocument()
                                ) { uri ->
                                    if (uri != null) {
                                        scope.launch {
                                            val rawText = withContext(Dispatchers.IO) {
                                                runCatching {
                                                    context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
                                                }.getOrNull().orEmpty()
                                            }.trim()
                                            if (rawText.isBlank()) {
                                                Toast.makeText(context, "Файл пустой или не читается", Toast.LENGTH_SHORT).show()
                                            } else {
                                                val fileEntries = com.wdtt.client.VkWebViewCookies.splitAccountEntries(rawText)
                                                val toSave = if (fileEntries.size > 1) {
                                                    val pool = com.wdtt.client.VkWebViewCookies.formatCallOnlyPool(rawText)
                                                    visibleCookieSlots = fileEntries.size.coerceIn(1, 4)
                                                    pool
                                                } else {
                                                    val single = com.wdtt.client.VkWebViewCookies.formatCallOnlyHeader(rawText).ifBlank { rawText }
                                                    val updated = parsedSlots.toMutableList()
                                                    updated[targetSlotForFile] = single
                                                    updated.filter { it.isNotBlank() }.joinToString("\n")
                                                }
                                                vkCookiesInput = toSave
                                                cookieCheckResults = emptyList()
                                                settingsStore.saveVkCookies(toSave)
                                                withContext(Dispatchers.IO) {
                                                    com.wdtt.client.VkWebViewCookies.injectCallOnlyCookiesIntoWebView(toSave)
                                                }
                                                Toast.makeText(context, "Cookies загружены", Toast.LENGTH_SHORT).show()
                                            }
                                        }
                                    }
                                }

                                if (duplicateCookies) {
                                    Surface(
                                        modifier = Modifier.fillMaxWidth(),
                                        shape = RoundedCornerShape(10.dp),
                                        color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.7f)
                                    ) {
                                        Text(
                                            "⚠️ Обнаружены одинаковые cookies в нескольких слотах!",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onErrorContainer,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                        )
                                    }
                                }

                                var editorSlotIdx by rememberSaveable { mutableStateOf<Int?>(null) }

                                val activeEditorSlot = editorSlotIdx
                                if (activeEditorSlot != null && activeEditorSlot in 0 until 4 && !cookiesProtected) {
                                    var draftCookies by remember(activeEditorSlot) {
                                        mutableStateOf(parsedSlots.getOrElse(activeEditorSlot) { "" })
                                    }
                                    val draftCount = remember(draftCookies) {
                                        com.wdtt.client.VkWebViewCookies.filterCallOnlyCookies(draftCookies).size
                                    }
                                    val draftHasSid = remember(draftCookies) {
                                        com.wdtt.client.VkWebViewCookies.hasCallSession(draftCookies)
                                    }

                                    Dialog(
                                        onDismissRequest = { editorSlotIdx = null },
                                        properties = DialogProperties(usePlatformDefaultWidth = false)
                                    ) {
                                        Surface(
                                            modifier = Modifier
                                                .fillMaxWidth(0.94f)
                                                .padding(vertical = 24.dp),
                                            shape = RoundedCornerShape(20.dp),
                                            color = MaterialTheme.colorScheme.surface,
                                            tonalElevation = 8.dp
                                        ) {
                                            Column(
                                                modifier = Modifier.padding(18.dp),
                                                verticalArrangement = Arrangement.spacedBy(12.dp)
                                            ) {
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.SpaceBetween,
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    Column(modifier = Modifier.weight(1f)) {
                                                        Text(
                                                            "Редактор VK Cookies — Аккаунт #${activeEditorSlot + 1}",
                                                            style = MaterialTheme.typography.titleMedium,
                                                            fontWeight = FontWeight.Bold
                                                        )
                                                        Text(
                                                            if (draftHasSid) "✓ Сессия OK ($draftCount кук для звонков)"
                                                            else if (draftCount > 0) "⚠️ Нет remixsid ($draftCount кук)"
                                                            else "Вставьте cookies или загрузите из файла",
                                                            style = MaterialTheme.typography.labelSmall,
                                                            color = if (draftHasSid) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                                        )
                                                    }
                                                    IconButton(onClick = { editorSlotIdx = null }) {
                                                        Icon(Icons.Default.Close, contentDescription = "Закрыть")
                                                    }
                                                }

                                                OutlinedTextField(
                                                    value = draftCookies,
                                                    onValueChange = { draftCookies = it },
                                                    label = { Text("VK Cookies (личный конфиг)") },
                                                    placeholder = { Text("remixsid=...; remixnsid=...; ...") },
                                                    enabled = !tunnelRunning,
                                                    minLines = 6,
                                                    maxLines = 12,
                                                    modifier = Modifier.fillMaxWidth(),
                                                    shape = RoundedCornerShape(12.dp)
                                                )

                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                                ) {
                                                    OutlinedButton(
                                                        onClick = {
                                                            targetSlotForFile = activeEditorSlot
                                                            editorSlotIdx = null
                                                            slotFilePicker.launch(arrayOf("text/*", "application/json", "*/*"))
                                                        },
                                                        enabled = !tunnelRunning,
                                                        shape = RoundedCornerShape(10.dp),
                                                        modifier = Modifier.weight(1f)
                                                    ) {
                                                        Icon(Icons.Default.FolderOpen, contentDescription = null, modifier = Modifier.size(16.dp))
                                                        Spacer(Modifier.width(4.dp))
                                                        Text("Файл", maxLines = 1, softWrap = false)
                                                    }
                                                    OutlinedButton(
                                                        onClick = {
                                                            val clip = clipboardManager.getText()?.text?.trim().orEmpty()
                                                            if (clip.isNotEmpty()) {
                                                                val entries = com.wdtt.client.VkWebViewCookies.splitAccountEntries(clip)
                                                                draftCookies = if (entries.size == 1) {
                                                                    com.wdtt.client.VkWebViewCookies.formatCallOnlyHeader(clip).ifBlank { clip }
                                                                } else {
                                                                    clip
                                                                }
                                                            } else {
                                                                Toast.makeText(context, "Буфер обмена пуст", Toast.LENGTH_SHORT).show()
                                                            }
                                                        },
                                                        enabled = !tunnelRunning,
                                                        shape = RoundedCornerShape(10.dp),
                                                        modifier = Modifier.weight(1f)
                                                    ) {
                                                        Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                                                        Spacer(Modifier.width(4.dp))
                                                        Text("Вставить", maxLines = 1, softWrap = false)
                                                    }
                                                    if (draftCookies.isNotBlank()) {
                                                        OutlinedButton(
                                                            onClick = { draftCookies = "" },
                                                            enabled = !tunnelRunning,
                                                            shape = RoundedCornerShape(10.dp)
                                                        ) {
                                                            Text("Очист.", color = MaterialTheme.colorScheme.error, maxLines = 1, softWrap = false)
                                                        }
                                                    }
                                                }

                                                Button(
                                                    onClick = {
                                                        val entries = com.wdtt.client.VkWebViewCookies.splitAccountEntries(draftCookies)
                                                        val mergedPool = if (entries.size > 1) {
                                                            visibleCookieSlots = entries.size.coerceIn(1, 4)
                                                            com.wdtt.client.VkWebViewCookies.formatCallOnlyPool(draftCookies)
                                                        } else {
                                                            val single = com.wdtt.client.VkWebViewCookies.formatCallOnlyHeader(draftCookies)
                                                                .ifBlank { draftCookies.replace("\n", " ").trim() }
                                                            val updated = parsedSlots.toMutableList()
                                                            updated[activeEditorSlot] = single
                                                            updated.filter { it.isNotBlank() }.joinToString("\n")
                                                        }
                                                        vkCookiesInput = mergedPool
                                                        cookieCheckResults = emptyList()
                                                        scope.launch {
                                                            settingsStore.saveVkCookies(mergedPool)
                                                            withContext(Dispatchers.IO) {
                                                                com.wdtt.client.VkWebViewCookies.injectCallOnlyCookiesIntoWebView(mergedPool)
                                                            }
                                                        }
                                                        editorSlotIdx = null
                                                    },
                                                    enabled = !tunnelRunning,
                                                    shape = RoundedCornerShape(12.dp),
                                                    modifier = Modifier.fillMaxWidth().height(46.dp)
                                                ) {
                                                    Text("Сохранить и закрыть", fontWeight = FontWeight.SemiBold)
                                                }
                                            }
                                        }
                                    }
                                }

                                for (slotIdx in 0 until visibleCookieSlots) {
                                    val slotCookieVal = parsedSlots[slotIdx]
                                    val slotCookieCount = remember(slotCookieVal) {
                                        com.wdtt.client.VkWebViewCookies.filterCallOnlyCookies(slotCookieVal).size
                                    }
                                    val slotHasSid = remember(slotCookieVal) {
                                        com.wdtt.client.VkWebViewCookies.hasCallSession(slotCookieVal)
                                    }

                                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Surface(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(RoundedCornerShape(12.dp))
                                                .clickable(enabled = !tunnelRunning) { editorSlotIdx = slotIdx },
                                            shape = RoundedCornerShape(12.dp),
                                            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.78f),
                                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f))
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(8.dp)
                                                        .clip(CircleShape)
                                                        .background(
                                                            when {
                                                                slotHasSid -> Color(0xFF00E676)
                                                                slotCookieVal.isNotBlank() -> MaterialTheme.colorScheme.tertiary
                                                                else -> MaterialTheme.colorScheme.outline
                                                            }
                                                        )
                                                )
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(
                                                        "Аккаунт #${slotIdx + 1} (личный конфиг)",
                                                        style = MaterialTheme.typography.labelMedium,
                                                        fontWeight = FontWeight.SemiBold,
                                                        maxLines = 1
                                                    )
                                                    Text(
                                                        if (slotCookieVal.isNotBlank()) "🔒 $slotCookieCount кук • нажмите для редактора"
                                                        else "Пусто • нажмите, чтобы вставить cookies",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                        maxLines = 1
                                                    )
                                                }
                                                Surface(
                                                    shape = RoundedCornerShape(8.dp),
                                                    color = MaterialTheme.colorScheme.primaryContainer
                                                ) {
                                                    Text(
                                                        if (slotCookieVal.isNotBlank()) "👁 Редактор" else "+ Ввести",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        fontWeight = FontWeight.SemiBold,
                                                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                                                        maxLines = 1,
                                                        softWrap = false,
                                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                                    )
                                                }
                                                if ((slotCookieVal.isNotBlank() || slotIdx > 0) && !tunnelRunning) {
                                                    IconButton(
                                                        onClick = {
                                                            val updated = parsedSlots.toMutableList()
                                                            updated[slotIdx] = ""
                                                            val mergedPool = updated.filter { it.isNotBlank() }.joinToString("\n")
                                                            vkCookiesInput = mergedPool
                                                            cookieCheckResults = emptyList()
                                                            if (slotIdx > 0 && visibleCookieSlots > 1) {
                                                                visibleCookieSlots = (visibleCookieSlots - 1).coerceAtLeast(1)
                                                            }
                                                            scope.launch { settingsStore.saveVkCookies(mergedPool) }
                                                        },
                                                        modifier = Modifier.size(28.dp)
                                                    ) {
                                                        Icon(Icons.Default.Close, contentDescription = "Удалить слот", modifier = Modifier.size(16.dp))
                                                    }
                                                }
                                            }
                                        }
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            OutlinedButton(
                                                onClick = {
                                                    targetSlotForFile = slotIdx
                                                    slotFilePicker.launch(arrayOf("text/*", "application/json", "*/*"))
                                                },
                                                enabled = !tunnelRunning,
                                                shape = RoundedCornerShape(8.dp),
                                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                                                modifier = Modifier.weight(1f)
                                            ) {
                                                Icon(Icons.Default.FolderOpen, contentDescription = null, modifier = Modifier.size(14.dp))
                                                Spacer(Modifier.width(4.dp))
                                                Text("Файл #${slotIdx + 1}", style = MaterialTheme.typography.labelSmall, maxLines = 1, softWrap = false)
                                            }
                                            OutlinedButton(
                                                onClick = {
                                                    val clip = clipboardManager.getText()?.text?.trim().orEmpty()
                                                    if (clip.isNotEmpty()) {
                                                        val entries = com.wdtt.client.VkWebViewCookies.splitAccountEntries(clip)
                                                        val mergedPool = if (entries.size > 1) {
                                                            visibleCookieSlots = entries.size.coerceIn(1, 4)
                                                            com.wdtt.client.VkWebViewCookies.formatCallOnlyPool(clip)
                                                        } else {
                                                            val single = com.wdtt.client.VkWebViewCookies.formatCallOnlyHeader(clip).ifBlank { clip }
                                                            val updated = parsedSlots.toMutableList()
                                                            updated[slotIdx] = single
                                                            updated.filter { it.isNotBlank() }.joinToString("\n")
                                                        }
                                                        vkCookiesInput = mergedPool
                                                        cookieCheckResults = emptyList()
                                                        scope.launch {
                                                            settingsStore.saveVkCookies(mergedPool)
                                                            withContext(Dispatchers.IO) {
                                                                com.wdtt.client.VkWebViewCookies.injectCallOnlyCookiesIntoWebView(mergedPool)
                                                            }
                                                        }
                                                        Toast.makeText(context, "Cookies вставлены", Toast.LENGTH_SHORT).show()
                                                    } else {
                                                        Toast.makeText(context, "Буфер обмена пуст", Toast.LENGTH_SHORT).show()
                                                    }
                                                },
                                                enabled = !tunnelRunning,
                                                shape = RoundedCornerShape(8.dp),
                                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                                                modifier = Modifier.weight(1f)
                                            ) {
                                                Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(14.dp))
                                                Spacer(Modifier.width(4.dp))
                                                Text("Вставить", style = MaterialTheme.typography.labelSmall, maxLines = 1, softWrap = false)
                                            }
                                        }
                                    }
                                }

                                if (visibleCookieSlots < 4 && !tunnelRunning) {
                                    OutlinedButton(
                                        onClick = { visibleCookieSlots = (visibleCookieSlots + 1).coerceAtMost(4) },
                                        shape = RoundedCornerShape(10.dp),
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text(
                                            "+ Добавить группу cookies (${visibleCookieSlots}/4)",
                                            style = MaterialTheme.typography.labelSmall,
                                            maxLines = 1,
                                            softWrap = false
                                        )
                                    }
                                }

                                // 3. Кнопки проверки и смены аккаунта
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    OutlinedButton(
                                        onClick = {
                                            if (!isCheckingCookies && vkCookiesInput.isNotBlank()) {
                                                isCheckingCookies = true
                                                scope.launch {
                                                    val res = com.wdtt.client.VkWebViewCookies.checkAccountsStatus(vkCookiesInput)
                                                    cookieCheckResults = res
                                                    isCheckingCookies = false
                                                }
                                            }
                                        },
                                        enabled = !isCheckingCookies && vkCookiesInput.isNotBlank(),
                                        shape = RoundedCornerShape(10.dp),
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        if (isCheckingCookies) {
                                            CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp)
                                        } else {
                                            Icon(Icons.Default.Verified, contentDescription = null, modifier = Modifier.size(15.dp))
                                        }
                                        Spacer(Modifier.width(4.dp))
                                        Text(
                                            if (isCheckingCookies) "…" else "Проверить",
                                            style = MaterialTheme.typography.labelSmall,
                                            maxLines = 1,
                                            softWrap = false
                                        )
                                    }
                                    if (accountCount > 1) {
                                        OutlinedButton(
                                            onClick = {
                                                if (com.wdtt.client.VkWebViewCookies.poolSize() <= 1) {
                                                    com.wdtt.client.VkWebViewCookies.initPool(vkCookiesInput)
                                                }
                                                val nextAcc = com.wdtt.client.VkWebViewCookies.markCurrentFailedAndRotate()
                                                if (nextAcc != null) {
                                                    val nextIdx = com.wdtt.client.VkWebViewCookies.currentPoolIndex() + 1
                                                    Toast.makeText(context, "Переключено на аккаунт #$nextIdx", Toast.LENGTH_SHORT).show()
                                                }
                                            },
                                            shape = RoundedCornerShape(10.dp),
                                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Text(
                                                "🔄 Сменить акк",
                                                style = MaterialTheme.typography.labelSmall,
                                                maxLines = 1,
                                                softWrap = false
                                            )
                                        }
                                    }
                                }

                                Text(
                                    "⚠️ Важно: нельзя использовать один аккаунт на нескольких пользователей с одинаковыми хешами — у каждого должен быть свой уникальный хеш.",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )

                                if (cookieCheckResults.isNotEmpty()) {
                                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        cookieCheckResults.forEach { res ->
                                            Text(
                                                text = if (res.isAlive) "✓ Аккаунт #${res.index}: ${res.message} (${res.cookieCount} кук)"
                                                else "✕ Аккаунт #${res.index}: ${res.message}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = if (res.isAlive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
                                            )
                                        }
                                    }
                                }
                            }
                                }
                            }
                        }
                    }
                }

                if (!vkTeamsMode && !vkCookiesMode) {
                    Surface(
                        onClick = { if (!tunnelRunning) showHashesDialog = true },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.28f),
                        border = BorderStroke(
                            1.dp,
                            if (filledHashCount == 0) MaterialTheme.colorScheme.error.copy(alpha = 0.5f)
                            else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
                        )
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                Text(
                                    "VK Хеши звонков",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    if (filledHashCount > 0) "Задано хешей: $filledHashCount/${SettingsStore.MAX_VK_HASHES} • нажмите, чтобы добавить или изменить"
                                    else "Хеши не заданы — нажмите, чтобы загрузить или добавить",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (filledHashCount == 0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Text(
                                text = if (filledHashCount > 0) "Изменить" else "Добавить",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }
        }

        // ═══ 2. КНОПКА ПОДКЛЮЧЕНИЯ И ВЫБОР РЕЖИМА ═══
        val tunnelSecretsMissing = savedConnectionPassword.isBlank()

        AppSectionCard(
            contentPadding = PaddingValues(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            GrandPowerButton(
                tunnelRunning = tunnelRunning,
                tunnelConnecting = tunnelConnecting,
                tunnelReconnecting = tunnelReconnecting,
                connectCancelArmed = connectCancelArmed,
                cooldownSeconds = cooldownSeconds,
                enabled = (cooldownSeconds == 0 && !tunnelConnecting && !tunnelReconnecting) ||
                        tunnelRunning ||
                        tunnelReconnecting ||
                        (tunnelConnecting && connectCancelArmed),
                onClick = {
                    when {
                        tunnelRunning || tunnelReconnecting || (tunnelConnecting && connectCancelArmed) -> {
                            context.startService(
                                Intent(context, TunnelService::class.java).apply { action = "STOP" }
                            )
                        }
                        tunnelConnecting -> {
                            // Grace: игнор
                        }
                        !isValid -> {
                            showSetupGuideDialog = true
                        }
                        else -> {
                            requestVpnAndStart()
                        }
                    }
                }
            )

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f))

            // Переключатель режима подключения (WireGuard / Raw-IP / SOCKS5) СНИЗУ ПОД КНОПКОЙ
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = connectionMode == SettingsStore.CONNECTION_MODE_VPN,
                    onClick = {
                        if (!tunnelRunning) {
                            scope.launch { settingsStore.saveConnectionMode(SettingsStore.CONNECTION_MODE_VPN) }
                        }
                    },
                    label = { Text("WireGuard", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelMedium) },
                    enabled = !tunnelRunning,
                    modifier = Modifier.weight(1f)
                )
                FilterChip(
                    selected = connectionMode == SettingsStore.CONNECTION_MODE_RAWTUN,
                    onClick = {
                        if (!tunnelRunning) {
                            scope.launch { settingsStore.saveConnectionMode(SettingsStore.CONNECTION_MODE_RAWTUN) }
                        }
                    },
                    label = { Text("Raw-IP", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelMedium) },
                    enabled = !tunnelRunning,
                    modifier = Modifier.weight(1f)
                )
                FilterChip(
                    selected = connectionMode == SettingsStore.CONNECTION_MODE_SOCKS,
                    onClick = {
                        if (!tunnelRunning) {
                            scope.launch { settingsStore.saveConnectionMode(SettingsStore.CONNECTION_MODE_SOCKS) }
                        }
                    },
                    label = { Text("SOCKS5", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelMedium) },
                    enabled = !tunnelRunning,
                    modifier = Modifier.weight(1f)
                )
            }

            OutlinedButton(
                onClick = {
                    val activeProf = profiles.find { it.id == currentProfileId }
                    if (activeProf != null && (activeProf.isReadOnly || activeProf.groupId.isNotBlank())) {
                        Toast.makeText(context, "🔒 Пароль и секреты сервера защищены подпиской.", Toast.LENGTH_LONG).show()
                    } else {
                        showSecretsDialog = true
                    }
                },
                modifier = Modifier.fillMaxWidth().height(48.dp),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.outlinedButtonColors(
                    containerColor = if (tunnelSecretsMissing) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.surface,
                    contentColor = if (tunnelSecretsMissing) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onSurface
                ),
                border = BorderStroke(
                    1.dp,
                    if (tunnelSecretsMissing) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)
                )
            ) {
                Icon(Icons.Default.Key, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(if (tunnelSecretsMissing) "Укажите секреты сервера!" else "Секреты подключения", fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@Composable
private fun GrandPowerButton(
    tunnelRunning: Boolean,
    tunnelConnecting: Boolean,
    tunnelReconnecting: Boolean,
    connectCancelArmed: Boolean,
    cooldownSeconds: Int,
    enabled: Boolean,
    onClick: () -> Unit
) {
    val transition = rememberInfiniteTransition(label = "pulse")
    val pulseScale by transition.animateFloat(
        initialValue = 1f,
        targetValue = 1.12f,
        animationSpec = infiniteRepeatable(
            animation = tween(1200, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse_scale"
    )

    val glowColor by animateColorAsState(
        targetValue = when {
            tunnelRunning -> Color(0xFF00E676)
            tunnelConnecting -> MaterialTheme.colorScheme.primary
            else -> MaterialTheme.colorScheme.outline.copy(alpha = 0.2f)
        },
        animationSpec = tween(500),
        label = "glow_color"
    )

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.size(140.dp)
        ) {
            if (tunnelRunning || tunnelConnecting) {
                Box(
                    modifier = Modifier
                        .size(if (tunnelConnecting) 140.dp * pulseScale else 135.dp)
                        .clip(CircleShape)
                        .background(
                            Brush.radialGradient(
                                colors = listOf(glowColor.copy(alpha = 0.4f), Color.Transparent)
                            )
                        )
                )
            }

            Surface(
                onClick = onClick,
                enabled = enabled,
                shape = CircleShape,
                color = when {
                    tunnelRunning -> Color(0xFF00E676).copy(alpha = 0.18f)
                    tunnelConnecting -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)
                    else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)
                },
                border = BorderStroke(width = 3.dp, color = glowColor),
                tonalElevation = 8.dp,
                shadowElevation = if (tunnelRunning) 12.dp else 4.dp,
                modifier = Modifier.size(115.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = when {
                            tunnelRunning || (tunnelConnecting && connectCancelArmed) -> Icons.Default.Stop
                            else -> Icons.Default.PowerSettingsNew
                        },
                        contentDescription = "Кнопка подключения",
                        tint = when {
                            tunnelRunning -> Color(0xFF00E676)
                            tunnelConnecting -> MaterialTheme.colorScheme.primary
                            else -> MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        modifier = Modifier.size(52.dp)
                    )
                }
            }
        }

        Surface(
            shape = RoundedCornerShape(20.dp),
            color = when {
                tunnelRunning -> Color(0xFF00E676).copy(alpha = 0.15f)
                tunnelConnecting -> MaterialTheme.colorScheme.primaryContainer
                else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
            },
            border = BorderStroke(
                1.dp,
                when {
                    tunnelRunning -> Color(0xFF00E676).copy(alpha = 0.5f)
                    tunnelConnecting -> MaterialTheme.colorScheme.primary
                    else -> MaterialTheme.colorScheme.outline.copy(alpha = 0.3f)
                }
            )
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(
                            when {
                                tunnelRunning -> Color(0xFF00E676)
                                tunnelConnecting -> MaterialTheme.colorScheme.primary
                                else -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                            }
                        )
                )
                Text(
                    text = when {
                        tunnelReconnecting -> "ПЕРЕПОДКЛЮЧЕНИЕ..."
                        tunnelConnecting && !tunnelRunning -> "ПОДКЛЮЧЕНИЕ..."
                        tunnelRunning -> "ПОДКЛЮЧЕНО"
                        cooldownSeconds > 0 -> "ПОДОЖДИТЕ ($cooldownSeconds)"
                        else -> "ОТКЛЮЧЕНО"
                    },
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = when {
                        tunnelRunning -> Color(0xFF00E676)
                        tunnelConnecting -> MaterialTheme.colorScheme.primary
                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                    }
                )
            }
        }
    }
}

// ═══ Reusable mode chip ═══
@Composable
private fun ProtocolChip(
    label: String,
    selected: Boolean,
    enabled: Boolean = true,
    isError: Boolean = false,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        enabled = enabled,
        modifier = modifier,
        label = {
            Text(
                label,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                color = if (isError) MaterialTheme.colorScheme.error else Color.Unspecified,
                maxLines = 1,
                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
            )
        },
        shape = RoundedCornerShape(16.dp),
        colors = FilterChipDefaults.filterChipColors(
            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
            selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
            containerColor = MaterialTheme.colorScheme.surfaceVariant,
            labelColor = MaterialTheme.colorScheme.onSurface,
            disabledLabelColor = if (isError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f)
        ),
        border = FilterChipDefaults.filterChipBorder(
            enabled = true,
            selected = selected,
            borderColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f),
            selectedBorderColor = MaterialTheme.colorScheme.primary
        )
    )
}

@Composable
private fun CompactSteppedSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    valueRange: ClosedFloatingPointRange<Float>,
    stepSize: Float,
    enabled: Boolean,
    modifier: Modifier = Modifier
) {
    fun snap(raw: Float): Float {
        val min = valueRange.start
        val max = valueRange.endInclusive
        val snapped = (((raw - min) / stepSize).roundToInt() * stepSize) + min
        return snapped.coerceIn(min, max)
    }

    val steps = (((valueRange.endInclusive - valueRange.start) / stepSize).roundToInt() - 1).coerceAtLeast(0)
    val clampedValue = value.coerceIn(valueRange.start, valueRange.endInclusive)
    val valueLabel = clampedValue.toInt().toString()

    Slider(
        value = clampedValue,
        onValueChange = { onValueChange(snap(it)) },
        valueRange = valueRange,
        steps = steps,
        enabled = enabled,
        modifier = modifier.semantics {
            contentDescription = "Количество потоков"
            stateDescription = "$valueLabel, от ${valueRange.start.toInt()} до ${valueRange.endInclusive.toInt()}"
        }
    )
}

// Округление до ближайшего кратного WORKERS_PER_GROUP (анонимный режим) или 1..max (аккаунт VK)
private fun roundToGroup(value: Float, maxW: Float = 96f, accountMode: Boolean = false): Float {
    if (accountMode || maxW < WORKERS_PER_GROUP) {
        return value.coerceIn(1f, maxW.coerceAtLeast(1f))
    }
    val rounded = (Math.round(value / WORKERS_PER_GROUP) * WORKERS_PER_GROUP).toFloat()
    return rounded.coerceIn(WORKERS_PER_GROUP.toFloat(), maxW)
}

private fun clampWorkersForMode(workers: Float, authMode: String, hashCount: Int): Float {
    return when {
        authMode.equals("cookies", ignoreCase = true) -> {
            val w = workers.roundToInt()
            (if (w > SettingsStore.VK_COOKIES_MAX_WORKERS) SettingsStore.VK_COOKIES_DEFAULT_WORKERS
            else w.coerceIn(1, SettingsStore.VK_COOKIES_MAX_WORKERS)).toFloat()
        }
        authMode.equals("account", ignoreCase = true) -> {
            workers.roundToInt().coerceIn(1, SettingsStore.VK_ACCOUNT_MAX_WORKERS).toFloat()
        }
        authMode.equals("teams", ignoreCase = true) -> {
            roundToGroup(workers, SettingsStore.VK_TEAMS_MAX_WORKERS.toFloat(), false)
        }
        else -> {
            roundToGroup(workers, SettingsStore.maxAnonymousWorkers(hashCount.coerceAtLeast(1)).toFloat(), false)
        }
    }
}

private fun finalWorkersForMode(workers: Float, authMode: String, hashCount: Int): Int {
    return when {
        authMode.equals("teams", ignoreCase = true) -> workers.toInt().coerceIn(9, SettingsStore.VK_TEAMS_MAX_WORKERS)
        authMode.equals("cookies", ignoreCase = true) -> workers.toInt().coerceIn(1, SettingsStore.VK_COOKIES_MAX_WORKERS)
        authMode.equals("account", ignoreCase = true) -> workers.toInt().coerceIn(1, SettingsStore.VK_ACCOUNT_MAX_WORKERS)
        else -> workers.toInt().coerceIn(9, SettingsStore.maxAnonymousWorkers(hashCount.coerceAtLeast(1)))
    }
}

// ═══ Модальное окно хешей ═══
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HashesDialog(
    hash1: String,
    hash2: String,
    hash3: String,
    hash4: String,
    captchaMode: String = "auto",
    vkAnonPath: String = "vkcalls",
    goDnsArg: String = "yandex",
    onSave: (String, String, String, String) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var h1 by remember { mutableStateOf(hash1) }
    var h2 by remember { mutableStateOf(hash2) }
    var h3 by remember { mutableStateOf(hash3) }
    var h4 by remember { mutableStateOf(hash4) }
    var isChecking by remember { mutableStateOf(false) }
    var isGenerating by remember { mutableStateOf(false) }
    var checkJob by remember { mutableStateOf<Job?>(null) }
    var checkResults by remember { mutableStateOf<Map<Int, com.wdtt.client.HashCheckResult>>(emptyMap()) }
    var menuExpanded by remember { mutableStateOf(false) }

    val currentHashes = remember(h1, h2, h3, h4) {
        listOf(h1, h2, h3, h4).map { stripVkUrlStatic(it) }
    }
    val filledHashes = remember(currentHashes) {
        currentHashes.filter { it.isNotBlank() }
    }
    val checkableHashes = remember(currentHashes) {
        currentHashes.mapIndexedNotNull { index, hash ->
            if (hash.length >= 16) index + 1 to hash else null
        }
    }
    val completedChecks = checkResults.values.count {
        it.status !in setOf("pending", "checking", "solving_captcha")
    }
    val okCount = checkResults.values.count { it.status == "ok" }
    val badCount = checkResults.values.count {
        it.status in setOf("dead", "error", "network", "limited", "captcha")
    }
    val tunnelBusy by TunnelManager.running.collectAsStateWithLifecycle()
    val vkLoggedIn = remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        vkLoggedIn.value = withContext(Dispatchers.IO) { VkAuthWebViewManager.hasVkSessionCookie() }
    }
    val progress = if (checkableHashes.isEmpty()) {
        0f
    } else {
        completedChecks.toFloat() / checkableHashes.size.toFloat()
    }

    fun startHashGeneration() {
        if (isGenerating || isChecking || tunnelBusy || filledHashes.size >= SettingsStore.MAX_VK_HASHES) return
        if (!VkAuthWebViewManager.hasVkSessionCookie()) {
            Toast.makeText(context, "Сначала войдите в аккаунт VK", Toast.LENGTH_SHORT).show()
            return
        }
        checkJob = scope.launch {
            isGenerating = true
            val emptyCount = (SettingsStore.MAX_VK_HASHES - filledHashes.size).coerceAtLeast(1)
            try {
                val result = withContext(Dispatchers.IO) {
                    com.wdtt.client.VkCallHashGenerator.generateHashes(context, emptyCount)
                }
                result.fold(
                    onSuccess = { newHashes ->
                        val slots = mutableListOf(h1, h2, h3, h4)
                        newHashes.forEach { hash ->
                            val idx = slots.indexOfFirst { it.isBlank() }
                            if (idx >= 0) slots[idx] = hash
                        }
                        h1 = slots[0]
                        h2 = slots[1]
                        h3 = slots[2]
                        h4 = slots[3]
                        Toast.makeText(
                            context,
                            "Создано хешей: ${newHashes.size}",
                            Toast.LENGTH_SHORT
                        ).show()
                    },
                    onFailure = { e ->
                        Toast.makeText(
                            context,
                            e.message ?: "Не удалось создать звонок VK",
                            Toast.LENGTH_LONG
                        ).show()
                    }
                )
            } finally {
                isGenerating = false
                checkJob = null
            }
        }
    }

    fun cancelHashCheck(updateUi: Boolean = true) {
        checkJob?.cancel()
        checkJob = null
        ManlCaptchaWebViewManager.cancelCaptcha()
        if (updateUi) {
            isChecking = false
            val active = checkResults.filterValues {
                it.status in setOf("pending", "checking", "solving_captcha")
            }
            if (active.isNotEmpty()) {
                checkResults = checkResults + active.mapValues { (_, r) ->
                    r.copy(status = "cancelled", message = "Остановлено")
                }
            }
        }
    }

    fun closeDialog() {
        cancelHashCheck()
        onDismiss()
    }

    fun startHashCheck() {
        if (isChecking || tunnelBusy || checkableHashes.isEmpty()) return
        checkJob = scope.launch {
            isChecking = true
            checkResults = checkableHashes.associate { (slot, hash) ->
                slot to com.wdtt.client.HashCheckResult(
                    hash = hash,
                    status = "pending",
                    message = "В очереди"
                )
            }
            try {
                val results = withContext(Dispatchers.IO) {
                    com.wdtt.client.HashCheckHelper.checkHashes(
                        context = context,
                        hashes = checkableHashes,
                        captchaMode = captchaMode,
                        vkAnonPath = vkAnonPath,
                        goDnsArg = goDnsArg,
                        onUpdate = { slot, result ->
                            scope.launch(Dispatchers.Main) {
                                checkResults = checkResults + (slot to result)
                            }
                        }
                    )
                }
                checkResults = results
            } catch (e: Exception) {
                val message = e.message ?: "Сбой диагностики"
                checkResults = checkableHashes.associate { (slot, hash) ->
                    slot to (checkResults[slot] ?: com.wdtt.client.HashCheckResult(
                        hash = hash,
                        status = "error",
                        message = message
                    ))
                }
            } finally {
                isChecking = false
                checkJob = null
            }
        }
    }

    DisposableEffect(Unit) {
        onDispose { cancelHashCheck(updateUi = false) }
    }

    Dialog(
        onDismissRequest = { closeDialog() },
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp)
                .fillMaxHeight(0.92f),
            shape = RoundedCornerShape(22.dp),
            color = MaterialTheme.colorScheme.surface,
            contentColor = MaterialTheme.colorScheme.onSurface,
            tonalElevation = 8.dp
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                // ─── Header (fixed) ───
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, end = 4.dp, top = 12.dp, bottom = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        Icons.Default.Tag,
                        null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        "VK Хеши",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f)
                    )
                    Box {
                        IconButton(
                            onClick = { menuExpanded = true },
                            enabled = filledHashes.isNotEmpty(),
                            modifier = Modifier.size(40.dp)
                        ) {
                            Icon(Icons.Default.MoreVert, contentDescription = "Действия")
                        }
                        DropdownMenu(
                            expanded = menuExpanded,
                            onDismissRequest = { menuExpanded = false }
                        ) {
                            DropdownMenuItem(
                                text = { Text("Копировать через запятую") },
                                onClick = {
                                    menuExpanded = false
                                    copyText(context, "VK Хеши", filledHashes.joinToString(","))
                                },
                                enabled = filledHashes.isNotEmpty()
                            )
                            DropdownMenuItem(
                                text = { Text("Копировать по строкам") },
                                onClick = {
                                    menuExpanded = false
                                    copyText(context, "VK Хеши", filledHashes.joinToString("\n"))
                                },
                                enabled = filledHashes.isNotEmpty()
                            )
                            DropdownMenuItem(
                                text = { Text("Сбросить статусы") },
                                onClick = {
                                    menuExpanded = false
                                    if (!isChecking) checkResults = emptyMap()
                                },
                                enabled = checkResults.isNotEmpty() && !isChecking
                            )
                        }
                    }
                    IconButton(onClick = { closeDialog() }, modifier = Modifier.size(40.dp)) {
                        Icon(Icons.Default.Close, contentDescription = "Закрыть")
                    }
                }

                AnimatedVisibility(visible = isChecking || checkResults.isNotEmpty()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        LinearProgressIndicator(
                            progress = { if (isChecking) progress.coerceIn(0.05f, 1f) else 1f },
                            modifier = Modifier.weight(1f).height(4.dp),
                            color = when {
                                badCount > 0 && !isChecking -> MaterialTheme.colorScheme.error
                                okCount > 0 -> MaterialTheme.colorScheme.primary
                                else -> MaterialTheme.colorScheme.tertiary
                            },
                            trackColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f),
                        )
                        Text(
                            if (isChecking) {
                                "$completedChecks/${checkableHashes.size}"
                            } else {
                                "✓$okCount ✕$badCount"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                // ─── Slots (scroll) ───
                Column(
                    modifier = Modifier
                        .weight(1f, fill = true)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (vkLoggedIn.value) {
                        OutlinedButton(
                            onClick = { startHashGeneration() },
                            modifier = Modifier.fillMaxWidth().height(44.dp),
                            shape = RoundedCornerShape(12.dp),
                            enabled = !isGenerating && !isChecking && !tunnelBusy && filledHashes.size < SettingsStore.MAX_VK_HASHES,
                        ) {
                            if (isGenerating) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    strokeWidth = 2.dp
                                )
                            } else {
                                Icon(Icons.Default.PlayArrow, null, modifier = Modifier.size(16.dp))
                            }
                            Spacer(Modifier.width(8.dp))
                            Text(
                                if (isGenerating) "Создаём звонок VK…" else "Сгенерировать хеш VK",
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    } else {
                        Text(
                            "Для автогенерации хешей включите «Вход через аккаунт VK» на вкладке «Туннель» и войдите в VK",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    listOf(
                        Triple("1", h1) { v: String -> h1 = v },
                        Triple("2", h2) { v: String -> h2 = v },
                        Triple("3", h3) { v: String -> h3 = v },
                        Triple("4", h4) { v: String -> h4 = v }
                    ).forEachIndexed { idx, (label, value, onChange) ->
                        HashSlotCard(
                            slot = idx + 1,
                            label = label,
                            required = idx == 0,
                            value = value,
                            result = checkResults[idx + 1],
                            enabled = !isChecking && !isGenerating,
                            onValueChange = { raw ->
                                onChange(stripVkUrlStatic(raw.filter { c -> c != ' ' && c != '\n' }))
                            },
                            onCopy = {
                                val cleaned = stripVkUrlStatic(value)
                                if (cleaned.isNotBlank()) copyText(context, "VK Хеш ${idx + 1}", cleaned)
                            }
                        )
                    }
                    if (tunnelBusy) {
                        Text(
                            "Проверка недоступна при активном туннеле.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.tertiary
                        )
                    }
                    Spacer(Modifier.height(4.dp))
                }

                // ─── Footer (fixed) ───
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (isChecking) {
                        OutlinedButton(
                            onClick = { cancelHashCheck() },
                            modifier = Modifier.weight(1f).height(44.dp),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text("Стоп", color = MaterialTheme.colorScheme.error, maxLines = 1)
                        }
                    } else {
                        OutlinedButton(
                            onClick = { startHashCheck() },
                            modifier = Modifier.weight(1f).height(44.dp),
                            shape = RoundedCornerShape(12.dp),
                            enabled = checkableHashes.isNotEmpty() && !tunnelBusy,
                            contentPadding = PaddingValues(horizontal = 10.dp)
                        ) {
                            Icon(Icons.Default.Verified, null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(
                                if (tunnelBusy) "Занято" else "Проверить",
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1
                            )
                        }
                    }
                    Button(
                        onClick = {
                            cancelHashCheck(updateUi = false)
                            onSave(h1, h2, h3, h4)
                        },
                        modifier = Modifier.weight(1f).height(44.dp),
                        shape = RoundedCornerShape(12.dp),
                        enabled = h1.isNotBlank() && h1.length >= 16 && !isChecking,
                        colors = ButtonDefaults.buttonColors(contentColor = MaterialTheme.colorScheme.onPrimary),
                        contentPadding = PaddingValues(horizontal = 10.dp)
                    ) {
                        Text("Сохранить", fontWeight = FontWeight.SemiBold, maxLines = 1)
                    }
                }
            }
        }
    }
}

@Composable
private fun HashSlotCard(
    slot: Int,
    label: String,
    required: Boolean,
    value: String,
    result: com.wdtt.client.HashCheckResult?,
    enabled: Boolean,
    onValueChange: (String) -> Unit,
    onCopy: () -> Unit,
) {
    val cleaned = stripVkUrlStatic(value)
    val isShort = cleaned.isNotBlank() && cleaned.length < 16
    val statusText = when {
        isShort -> "короткий"
        result == null -> null
        else -> when (result.status) {
            "ok" -> "живой"
            "dead" -> "закрыт"
            "captcha" -> "капча"
            "limited" -> "лимит"
            "network" -> "сеть"
            "checking", "solving_captcha" -> "…"
            "pending" -> "…"
            "cancelled" -> "стоп"
            else -> "ошибка"
        }
    }
    val statusColor = when {
        isShort -> MaterialTheme.colorScheme.error
        result?.status == "ok" -> MaterialTheme.colorScheme.primary
        result?.status in setOf("checking", "pending", "solving_captcha", "captcha", "limited") ->
            MaterialTheme.colorScheme.tertiary
        result != null -> MaterialTheme.colorScheme.error
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }

    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        enabled = enabled,
        singleLine = true,
        isError = isShort || result?.status in setOf("dead", "error", "network"),
        label = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(if (required) "Слот $label *" else "Слот $label")
                if (statusText != null) {
                    Text(" · ", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(statusText, color = statusColor, fontWeight = FontWeight.SemiBold)
                }
            }
        },
        placeholder = { Text("ссылка или хеш") },
        supportingText = when {
            isShort -> {{ Text("мин. 16 символов", color = MaterialTheme.colorScheme.error) }}
            result != null && result.status !in setOf("pending", "checking", "solving_captcha") -> {
                { Text(result.message, maxLines = 1) }
            }
            else -> null
        },
        trailingIcon = {
            if (cleaned.isNotBlank()) {
                IconButton(onClick = onCopy, enabled = enabled, modifier = Modifier.size(36.dp)) {
                    Icon(
                        Icons.Default.ContentCopy,
                        contentDescription = "Копировать",
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        },
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
    )
}

private fun copyText(context: Context, label: String, value: String) {
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    clipboard.setPrimaryClip(ClipData.newPlainText(label, value))
    Toast.makeText(context, "Скопировано", Toast.LENGTH_SHORT).show()
}

// ═══ Модальное окно секретов ═══
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SecretsDialog(
    settingsStore: SettingsStore,
    initialPassword: String,
    initialServerDtlsPort: String,
    initialServerWgPort: String,
    initialLocalPort: String,
    onSaved: (String, String, String) -> Unit,
    onDismiss: () -> Unit
) {
    val scope = rememberCoroutineScope()
    var passwordInput by rememberSaveable { mutableStateOf(initialPassword) }
    var serverDtlsPort by rememberSaveable { mutableStateOf(initialServerDtlsPort.ifBlank { "56000" }) }
    var serverWgPort by rememberSaveable { mutableStateOf(initialServerWgPort.ifBlank { "56001" }) }
    var localPort by rememberSaveable { mutableStateOf(initialLocalPort.ifBlank { "9000" }) }

    fun normalizePort(value: String, fallback: String): String {
        return value.toIntOrNull()?.takeIf { it in 1..65535 }?.toString() ?: fallback
    }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            contentColor = MaterialTheme.colorScheme.onSurface,
            tonalElevation = 8.dp
        ) {
            Column(
                modifier = Modifier.padding(24.dp).fillMaxWidth().verticalScroll(rememberScrollState())
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.Key,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(24.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Секреты", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(imageVector = Icons.Default.Close, contentDescription = "Закрыть")
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                OutlinedTextField(
                    value = passwordInput,
                    onValueChange = { passwordInput = it },
                    label = { Text("Заданный пароль туннеля") },
                    placeholder = { Text("Придумайте надежный пароль") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                )

                Spacer(modifier = Modifier.height(16.dp))
                HorizontalDivider()
                Spacer(modifier = Modifier.height(8.dp))
                Text("Порты", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold)
                Text(
                    "Стандартные: DTLS 56000, WireGuard 56001, локальный 9000",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = serverDtlsPort,
                    onValueChange = { serverDtlsPort = it.filter(Char::isDigit).take(5) },
                    label = { Text("Порт сервера DTLS") },
                    placeholder = { Text("56000") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                )
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = serverWgPort,
                    onValueChange = { serverWgPort = it.filter(Char::isDigit).take(5) },
                    label = { Text("Порт сервера WireGuard") },
                    placeholder = { Text("56001") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                )
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = localPort,
                    onValueChange = { localPort = it.filter(Char::isDigit).take(5) },
                    label = { Text("Локальный порт VPN") },
                    placeholder = { Text("9000") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                )

                Spacer(modifier = Modifier.height(20.dp))

                Button(
                    onClick = {
                        val finalDtls = normalizePort(serverDtlsPort, "56000")
                        val finalWg = normalizePort(serverWgPort, "56001")
                        val finalLocal = normalizePort(localPort, "9000")
                        scope.launch {
                            settingsStore.saveConnectionPassword(passwordInput)
                            settingsStore.savePorts(finalDtls.toInt(), finalWg.toInt(), finalLocal.toInt())
                            val customPorts = finalDtls != "56000" || finalWg != "56001" || finalLocal != "9000"
                            if (customPorts) {
                                settingsStore.saveManualPortsEnabled(true)
                            }
                            onSaved(finalDtls, finalWg, finalLocal)
                            onDismiss()
                        }
                    },
                    modifier = Modifier.fillMaxWidth().height(48.dp),
                    shape = RoundedCornerShape(16.dp),
                    enabled = passwordInput.isNotEmpty(),
                    colors = ButtonDefaults.buttonColors(contentColor = MaterialTheme.colorScheme.onPrimary)
                ) {
                    Text("Сохранить", fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

@Composable
private fun PaletteCircleOption(
    paletteId: String,
    colorHex: Long,
    selectedId: String,
    onClick: (String) -> Unit
) {
    val isSelected = paletteId == selectedId
    val baseModifier = Modifier
        .size(36.dp)
        .clip(androidx.compose.foundation.shape.CircleShape)
        .background(Color(colorHex))
        .clickable { onClick(paletteId) }

    val finalModifier = if (isSelected) {
        baseModifier.border(3.dp, MaterialTheme.colorScheme.primary, androidx.compose.foundation.shape.CircleShape)
    } else {
        baseModifier
    }

    Box(
        modifier = finalModifier
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun GoDnsSettingsSection(
    goDnsPreset: String,
    goDnsCustomInput: String,
    goDnsDohCustomInput: String,
    tunnelRunning: Boolean,
    onPresetChange: (String) -> Unit,
    onCustomChange: (String) -> Unit,
    onDohCustomChange: (String) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    var isCheckingDns by remember { mutableStateOf(false) }
    var checkResultText by remember { mutableStateOf<String?>(null) }
    var checkResultOk by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    val udpPresets = remember {
        listOf(
            "yandex" to "Яндекс DNS",
            "mts" to "МТС DNS",
            "beeline" to "Билайн DNS",
            "megafon" to "Мегафон DNS",
            "tele2" to "Теле2 DNS",
            "sbermobile" to "Сбермобайл DNS",
            "volna" to "Волна мобайл DNS",
            "cloudflare" to "Cloudflare",
            "google" to "Google DNS",
            "custom" to "Свой DNS",
        )
    }
    val dohPresets = remember {
        listOf(
            "doh-yandex" to "Яндекс DoH",
            "doh-cloudflare" to "Cloudflare DoH",
            "doh-google" to "Google DoH",
            "doh-custom" to "Свой DoH",
        )
    }

    fun presetSubtitle(preset: String): String {
        return when (preset) {
            "custom" -> SettingsStore.goDnsDisplay("custom", goDnsCustomInput).servers
                .joinToString(" · ")
                .ifBlank { "укажите IP ниже" }
            "doh-custom" -> SettingsStore.goDnsDisplay("doh-custom", goDnsDohCustomInput).servers
                .joinToString(" · ")
                .ifBlank { "укажите URL ниже" }
            else -> SettingsStore.goDnsDisplay(preset).servers.joinToString(" · ")
        }
    }

    val display = SettingsStore.goDnsDisplay(
        goDnsPreset,
        if (goDnsPreset == "doh-custom") goDnsDohCustomInput else goDnsCustomInput,
    )
    val isDohSelected = SettingsStore.isDohGoDnsPreset(goDnsPreset)
    val canCheck = !isCheckingDns && when (goDnsPreset) {
        "custom" -> goDnsCustomInput.isNotBlank()
        "doh-custom" -> goDnsDohCustomInput.isNotBlank()
        else -> true
    }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
            "DNS для VK",
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.SemiBold
        )
        Text(
            "Резолв login.vk.ru и api.vk.me при подключении.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        ExposedDropdownMenuBox(
            expanded = expanded,
            onExpandedChange = { if (!tunnelRunning) expanded = !expanded }
        ) {
            OutlinedTextField(
                value = display.title,
                onValueChange = {},
                readOnly = true,
                enabled = !tunnelRunning,
                modifier = Modifier
                    .menuAnchor()
                    .fillMaxWidth(),
                label = { Text("Провайдер DNS") },
                supportingText = {
                    Text(
                        "${presetSubtitle(goDnsPreset)} · ${if (isDohSelected) "DoH" else "UDP :53"}"
                    )
                },
                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
                shape = RoundedCornerShape(12.dp),
                colors = OutlinedTextFieldDefaults.colors()
            )
            ExposedDropdownMenu(
                expanded = expanded,
                onDismissRequest = { expanded = false },
                modifier = Modifier.widthIn(min = 280.dp)
            ) {
                Text(
                    "UDP · порт 53",
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
                udpPresets.forEach { (preset, title) ->
                    GoDnsDropdownItem(
                        title = title,
                        subtitle = presetSubtitle(preset),
                        selected = goDnsPreset == preset,
                        onClick = {
                            expanded = false
                            checkResultText = null
                            onPresetChange(preset)
                        }
                    )
                }

                HorizontalDivider(
                    modifier = Modifier.padding(vertical = 4.dp),
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                )

                Text(
                    "DoH · HTTPS",
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
                dohPresets.forEach { (preset, title) ->
                    GoDnsDropdownItem(
                        title = title,
                        subtitle = presetSubtitle(preset),
                        selected = goDnsPreset == preset,
                        onClick = {
                            expanded = false
                            checkResultText = null
                            onPresetChange(preset)
                        }
                    )
                }
            }
        }

        if (goDnsPreset == "custom" || goDnsPreset == "doh-custom") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.Top
            ) {
                if (goDnsPreset == "custom") {
                    OutlinedTextField(
                        value = goDnsCustomInput,
                        onValueChange = { value ->
                            checkResultText = null
                            onCustomChange(value.filter { c -> c.isDigit() || c in ".,; \t" })
                        },
                        modifier = Modifier.weight(1f),
                        enabled = !tunnelRunning,
                        label = { Text("IP-адреса DNS") },
                        placeholder = { Text("1.1.1.1, 8.8.8.8") },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
                    )
                }
                if (goDnsPreset == "doh-custom") {
                    OutlinedTextField(
                        value = goDnsDohCustomInput,
                        onValueChange = { value ->
                            checkResultText = null
                            onDohCustomChange(value)
                        },
                        modifier = Modifier.weight(1f),
                        enabled = !tunnelRunning,
                        label = { Text("URL DoH") },
                        placeholder = { Text("https://…/dns-query") },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri)
                    )
                }
            }
        }

        OutlinedButton(
            onClick = {
                if (!canCheck) return@OutlinedButton
                scope.launch {
                    isCheckingDns = true
                    checkResultText = null
                    try {
                        val result = com.wdtt.client.GoDnsProbe.checkPreset(
                            preset = goDnsPreset,
                            customRaw = goDnsCustomInput,
                            dohCustomRaw = goDnsDohCustomInput,
                        )
                        checkResultOk = result.reachable
                        checkResultText = if (result.reachable) {
                            "Доступен: ${result.statusText}"
                        } else {
                            "Недоступен: ${result.statusText}"
                        }
                    } catch (e: Exception) {
                        checkResultOk = false
                        checkResultText = "Ошибка проверки: ${e.message ?: e::class.java.simpleName}"
                    } finally {
                        isCheckingDns = false
                    }
                }
            },
            enabled = canCheck,
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(12.dp)
        ) {
            if (isCheckingDns) {
                CircularProgressIndicator(
                    modifier = Modifier.size(16.dp),
                    strokeWidth = 2.dp
                )
                Spacer(Modifier.width(8.dp))
                Text("Проверка…")
            } else {
                Icon(
                    imageVector = Icons.Default.Public,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text("Проверить DNS")
            }
        }

        checkResultText?.let { text ->
            Text(
                text = text,
                style = MaterialTheme.typography.bodySmall,
                color = if (checkResultOk) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.error
                }
            )
        }

        if (tunnelRunning) {
            Text(
                "Перезапустите туннель, чтобы применить DNS.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.tertiary
            )
        }
    }
}

@Composable
private fun GoDnsDropdownItem(
    title: String,
    subtitle: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    DropdownMenuItem(
        text = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        title,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        color = if (selected) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurface
                        }
                    )
                    Text(
                        subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                    )
                }
                if (selected) {
                    Icon(
                        imageVector = Icons.Default.CheckCircle,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }
        },
        onClick = onClick,
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp)
    )
}

