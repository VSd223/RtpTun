package com.wdtt.client.ui

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Extension
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Router
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.wdtt.client.AppReleaseInfo
import com.wdtt.client.GoDnsProbe
import com.wdtt.client.SettingsStore
import com.wdtt.client.fetchLatestReleaseInfo
import com.wdtt.client.isNewerVersion
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AntiBlockTab(
    themeMode: String = "system",
    onThemeChange: (String) -> Unit = {},
    isDynamicColor: Boolean = false,
    onDynamicColorChange: (Boolean) -> Unit = {},
    currentPalette: String = "indigo",
    onPaletteChange: (String) -> Unit = {}
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val settingsStore = remember { SettingsStore(context) }

    var activeSection by rememberSaveable { mutableIntStateOf(0) }

    val captchaMode by settingsStore.captchaMode.collectAsStateWithLifecycle(initialValue = "auto")
    val captchaSolveMethod by settingsStore.captchaSolveMethod.collectAsStateWithLifecycle(initialValue = "auto")
    val vkAnonPath by settingsStore.vkAnonPath.collectAsStateWithLifecycle(initialValue = "vkcalls")

    val goDnsPreset by settingsStore.goDnsPreset.collectAsStateWithLifecycle(initialValue = "yandex")
    val goDnsCustomStored by settingsStore.goDnsCustom.collectAsStateWithLifecycle(initialValue = "")
    val goDnsDohCustomStored by settingsStore.goDnsDohCustom.collectAsStateWithLifecycle(initialValue = "")

    var goDnsCustomInput by rememberSaveable { mutableStateOf("") }
    var goDnsDohCustomInput by rememberSaveable { mutableStateOf("") }
    var dnsTesting by remember { mutableStateOf(false) }
    var dnsTestResult by remember { mutableStateOf<Pair<Boolean, String>?>(null) }
    var dnsDropdownExpanded by remember { mutableStateOf(false) }

    val turnTransportMode by settingsStore.turnTransportMode.collectAsStateWithLifecycle(initialValue = "tcp")
    val noDtlsEnabled by settingsStore.noDtlsEnabled.collectAsStateWithLifecycle(initialValue = false)
    val obfsMode by settingsStore.obfsMode.collectAsStateWithLifecycle(initialValue = "unified")
    val detailedLogs by settingsStore.detailedLogs.collectAsStateWithLifecycle(initialValue = false)

    val socksPort by settingsStore.socksPort.collectAsStateWithLifecycle(initialValue = SettingsStore.DEFAULT_SOCKS_PORT)
    val socksAuthEnabled by settingsStore.socksAuthEnabled.collectAsStateWithLifecycle(initialValue = false)
    val savedSocksUsername by settingsStore.socksUsername.collectAsStateWithLifecycle(initialValue = "")
    val savedSocksPassword by settingsStore.socksPassword.collectAsStateWithLifecycle(initialValue = "")

    var socksPortInput by rememberSaveable { mutableStateOf("1080") }
    var socksUsernameInput by rememberSaveable { mutableStateOf("") }
    var socksPasswordInput by rememberSaveable { mutableStateOf("") }

    val includeBetaUpdates by settingsStore.includeBetaUpdates.collectAsStateWithLifecycle(initialValue = false)
    val updateLatestVersion by settingsStore.updateLatestVersion.collectAsStateWithLifecycle(initialValue = "")
    val updateLastError by settingsStore.updateLastError.collectAsStateWithLifecycle(initialValue = "")
    val currentVersion = remember { "v${com.rtptun.client.BuildConfig.VERSION_NAME.removePrefix("v")}" }
    var isCheckingUpdates by remember { mutableStateOf(false) }
    var releaseDialogInfo by remember { mutableStateOf<AppReleaseInfo?>(null) }

    LaunchedEffect(goDnsCustomStored) { goDnsCustomInput = goDnsCustomStored }
    LaunchedEffect(goDnsDohCustomStored) { goDnsDohCustomInput = goDnsDohCustomStored }
    LaunchedEffect(socksPort) { socksPortInput = socksPort.toString() }
    LaunchedEffect(savedSocksUsername) { socksUsernameInput = savedSocksUsername }
    LaunchedEffect(savedSocksPassword) { socksPasswordInput = savedSocksPassword }

    releaseDialogInfo?.let { release ->
        AppUpdateDialog(
            release = release,
            onPostpone = { releaseDialogInfo = null },
            onUpdate = {
                releaseDialogInfo = null
                try {
                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(release.releaseUrl)))
                } catch (_: Exception) {}
            }
        )
    }

    val dnsPresets = remember {
        listOf(
            "yandex" to "Яндекс Безопасный (UDP 77.88.8.8)",
            "doh-yandex" to "Яндекс DoH (Шифрованный HTTPS)",
            "cloudflare" to "Cloudflare (UDP 1.1.1.1)",
            "doh-cloudflare" to "Cloudflare DoH (Шифрованный HTTPS)",
            "google" to "Google DNS (UDP 8.8.8.8)",
            "doh-google" to "Google DoH (Шифрованный HTTPS)",
            "mts" to "МТС DNS",
            "beeline" to "Билайн DNS",
            "megafon" to "Мегафон DNS",
            "tele2" to "Теле2 DNS",
            "sbermobile" to "Сбермобайл DNS",
            "volna" to "Волна мобайл DNS",
            "custom" to "Свой UDP IP адрес",
            "doh-custom" to "Свой DoH URL (HTTPS)"
        )
    }
    val currentDnsName = dnsPresets.find { it.first == goDnsPreset }?.second ?: "Выберите DNS"

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Шапка
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier.size(42.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.Settings,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Настройки",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "Маскировка, обход блокировок, прокси и обновления",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // Современная панель категорий с готовыми иконками (в одну строку, без переносов)
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                listOf(
                    Triple(0, "Сеть", Icons.Rounded.Tune),
                    Triple(1, "Обход", Icons.Rounded.Security),
                    Triple(2, "Прокси", Icons.Rounded.Router),
                    Triple(3, "Вид", Icons.Rounded.Palette)
                ).forEach { (idx, label, icon) ->
                    val selected = activeSection == idx
                    Surface(
                        onClick = { activeSection = idx },
                        shape = RoundedCornerShape(12.dp),
                        color = if (selected) MaterialTheme.colorScheme.primary else Color.Transparent,
                        modifier = Modifier.weight(1f)
                    ) {
                        Row(
                            modifier = Modifier.padding(vertical = 9.dp, horizontal = 4.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = icon,
                                contentDescription = null,
                                tint = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = label,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis,
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                ),
                                color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }

        // Контент выбранной категории
        AnimatedContent(
            targetState = activeSection,
            transitionSpec = { fadeIn(tween(150)).togetherWith(fadeOut(tween(120))) },
            modifier = Modifier.weight(1f),
            label = "settings_section"
        ) { section ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                when (section) {
                    // ═══ 0. СЕТЬ И МАСКИРОВКА ═══
                    0 -> {
                        AppSectionCard {
                            Column(
                                modifier = Modifier.padding(16.dp).animateContentSize(),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Icon(Icons.Rounded.Shield, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                                    Text("Маскировка трафика (RTP / WebRTC)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                }

                                listOf(
                                    Triple("unified", "Микс (Видео + Аудио)", "Двойной RTP-поток + заголовки WebRTC и точные метки времени (Рекомендуется)" to Icons.Rounded.AutoAwesome),
                                    Triple("audio", "Аудио (OPUS)", "Лёгкий голосовой поток звонка VK (PT 111)" to Icons.Rounded.Headphones),
                                    Triple("video", "Видео (H.264)", "Крупные видеопакеты звонка VK (PT 96)" to Icons.Rounded.Videocam)
                                ).forEach { (mode, title, pair) ->
                                    val (desc, icon) = pair
                                    val selected = obfsMode == mode
                                    Surface(
                                        onClick = { scope.launch { settingsStore.saveObfsMode(mode) } },
                                        shape = RoundedCornerShape(14.dp),
                                        color = if (selected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.78f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f),
                                        border = BorderStroke(
                                            width = if (selected) 1.5.dp else 1.dp,
                                            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f)
                                        ),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 11.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                                        ) {
                                            Icon(
                                                imageVector = icon,
                                                contentDescription = null,
                                                tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.size(22.dp)
                                            )
                                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                                Text(
                                                    text = title,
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
                                            Icon(
                                                imageVector = if (selected) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                                                contentDescription = null,
                                                tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                                                modifier = Modifier.size(20.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        AppSectionCard {
                            Column(
                                modifier = Modifier.padding(16.dp).animateContentSize(),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Text("Сетевой протокол TURN", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)

                                // Однострочный сегментированный выбор протокола (никогда не переносится на 2 строки)
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth().padding(4.dp),
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        listOf(
                                            Triple("udp", "UDP", Icons.Rounded.Bolt),
                                            Triple("tcp", "TCP", Icons.Rounded.Lock),
                                            Triple("mixed", "Смеш.", Icons.Rounded.Shuffle)
                                        ).forEach { (mode, label, icon) ->
                                            val selected = turnTransportMode == mode
                                            Surface(
                                                onClick = { scope.launch { settingsStore.saveTurnTransportMode(mode) } },
                                                shape = RoundedCornerShape(9.dp),
                                                color = if (selected) MaterialTheme.colorScheme.primary else Color.Transparent,
                                                modifier = Modifier.weight(1f)
                                            ) {
                                                Row(
                                                    modifier = Modifier.padding(vertical = 8.dp, horizontal = 6.dp),
                                                    horizontalArrangement = Arrangement.Center,
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    Icon(
                                                        imageVector = icon,
                                                        contentDescription = null,
                                                        tint = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                                                        modifier = Modifier.size(15.dp)
                                                    )
                                                    Spacer(Modifier.width(4.dp))
                                                    Text(
                                                        text = label,
                                                        maxLines = 1,
                                                        softWrap = false,
                                                        style = MaterialTheme.typography.labelMedium,
                                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                                        color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }

                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth().clickable { scope.launch { settingsStore.saveNoDtlsEnabled(!noDtlsEnabled) } }.padding(12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                                            Text("Обфускация No-DTLS (AEAD)", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                                            Text("Защита от глубокого анализа пакетов (DPI)", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                        Switch(checked = noDtlsEnabled, onCheckedChange = { scope.launch { settingsStore.saveNoDtlsEnabled(it) } })
                                    }
                                }

                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth().clickable { scope.launch { settingsStore.saveDetailedLogs(!detailedLogs) } }.padding(12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                                            Text("Подробные логи", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                                            Text("Отладочная информация пакетов", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                        Switch(checked = detailedLogs, onCheckedChange = { scope.launch { settingsStore.saveDetailedLogs(it) } })
                                    }
                                }
                            }
                        }
                    }

                    // ═══ 1. ОБХОД И DNS ═══
                    1 -> {
                        AppSectionCard {
                            Column(
                                modifier = Modifier.padding(16.dp).animateContentSize(),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Icon(Icons.Rounded.Security, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                                    Text("Обход капчи и путь VK", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                }

                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    SingleChoicePill(
                                        label = "Звонок (Авто)",
                                        icon = Icons.Rounded.Call,
                                        selected = captchaMode == "auto" && captchaSolveMethod == "auto",
                                        onClick = { scope.launch { settingsStore.saveCaptchaMode("auto"); settingsStore.saveCaptchaSolveMethod("auto") } },
                                        modifier = Modifier.weight(1f)
                                    )
                                    SingleChoicePill(
                                        label = "Капча (Ручной)",
                                        icon = Icons.Rounded.Extension,
                                        selected = captchaMode == "wv" || captchaMode == "rjs",
                                        onClick = { scope.launch { settingsStore.saveCaptchaMode("wv"); settingsStore.saveCaptchaSolveMethod("manual") } },
                                        modifier = Modifier.weight(1f)
                                    )
                                }

                                AnimatedVisibility(visible = captchaMode == "wv" || captchaMode == "rjs", enter = fadeIn() + expandVertically(), exit = fadeOut() + shrinkVertically()) {
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        SingleChoicePill(
                                            label = "WebView",
                                            icon = Icons.Rounded.Public,
                                            selected = captchaMode == "wv",
                                            onClick = { scope.launch { settingsStore.saveCaptchaMode("wv"); settingsStore.saveCaptchaSolveMethod("manual") } },
                                            modifier = Modifier.weight(1f)
                                        )
                                        SingleChoicePill(
                                            label = "RJS",
                                            icon = Icons.Rounded.Bolt,
                                            selected = captchaMode == "rjs",
                                            onClick = { scope.launch { settingsStore.saveCaptchaMode("rjs"); settingsStore.saveCaptchaSolveMethod("manual") } },
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                }

                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    SingleChoicePill(
                                        label = "vkcalls (Новый)",
                                        icon = null,
                                        selected = vkAnonPath == "vkcalls",
                                        onClick = { scope.launch { settingsStore.saveVkAnonPath("vkcalls") } },
                                        modifier = Modifier.weight(1f)
                                    )
                                    SingleChoicePill(
                                        label = "legacy (Старый)",
                                        icon = null,
                                        selected = vkAnonPath == "legacy",
                                        onClick = { scope.launch { settingsStore.saveVkAnonPath("legacy") } },
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }

                        AppSectionCard {
                            Column(
                                modifier = Modifier.padding(16.dp).animateContentSize(),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Icon(Icons.Rounded.Dns, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                                    Text("Шифрованный DNS (DoH / UDP)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                }

                                ExposedDropdownMenuBox(
                                    expanded = dnsDropdownExpanded,
                                    onExpandedChange = { dnsDropdownExpanded = !dnsDropdownExpanded },
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    OutlinedTextField(
                                        value = currentDnsName,
                                        onValueChange = {},
                                        readOnly = true,
                                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = dnsDropdownExpanded) },
                                        modifier = Modifier.menuAnchor().fillMaxWidth(),
                                        shape = RoundedCornerShape(14.dp),
                                        colors = ExposedDropdownMenuDefaults.outlinedTextFieldColors()
                                    )
                                    ExposedDropdownMenu(expanded = dnsDropdownExpanded, onDismissRequest = { dnsDropdownExpanded = false }) {
                                        dnsPresets.forEach { (presetKey, presetName) ->
                                            DropdownMenuItem(
                                                text = { Text(presetName) },
                                                onClick = {
                                                    dnsDropdownExpanded = false
                                                    dnsTestResult = null
                                                    scope.launch { settingsStore.saveGoDns(presetKey, goDnsCustomInput, goDnsDohCustomInput) }
                                                }
                                            )
                                        }
                                    }
                                }

                                AnimatedVisibility(visible = goDnsPreset == "custom") {
                                    OutlinedTextField(
                                        value = goDnsCustomInput,
                                        onValueChange = {
                                            goDnsCustomInput = it
                                            dnsTestResult = null
                                            scope.launch { settingsStore.saveGoDns(goDnsPreset, it, goDnsDohCustomInput) }
                                        },
                                        label = { Text("IP кастомного UDP DNS") },
                                        singleLine = true,
                                        modifier = Modifier.fillMaxWidth(),
                                        shape = RoundedCornerShape(12.dp)
                                    )
                                }

                                AnimatedVisibility(visible = goDnsPreset == "doh-custom") {
                                    OutlinedTextField(
                                        value = goDnsDohCustomInput,
                                        onValueChange = {
                                            goDnsDohCustomInput = it
                                            dnsTestResult = null
                                            scope.launch { settingsStore.saveGoDns(goDnsPreset, goDnsCustomInput, it) }
                                        },
                                        label = { Text("URL кастомного DoH (HTTPS)") },
                                        singleLine = true,
                                        modifier = Modifier.fillMaxWidth(),
                                        shape = RoundedCornerShape(12.dp)
                                    )
                                }

                                val canCheckDns = !dnsTesting && when (goDnsPreset) {
                                    "custom" -> goDnsCustomInput.isNotBlank()
                                    "doh-custom" -> goDnsDohCustomInput.isNotBlank()
                                    else -> true
                                }
                                Button(
                                    onClick = {
                                        if (!canCheckDns) return@Button
                                        scope.launch {
                                            dnsTesting = true
                                            dnsTestResult = null
                                            try {
                                                val res = withContext(Dispatchers.IO) {
                                                    GoDnsProbe.checkPreset(goDnsPreset, goDnsCustomInput, goDnsDohCustomInput)
                                                }
                                                dnsTestResult = if (res.reachable) {
                                                    true to "Стабильно (${res.okHosts.firstOrNull() ?: "OK"})"
                                                } else {
                                                    false to "Сервер недоступен"
                                                }
                                            } catch (_: Exception) {
                                                dnsTestResult = false to "Ошибка проверки"
                                            } finally {
                                                dnsTesting = false
                                            }
                                        }
                                    },
                                    enabled = canCheckDns,
                                    modifier = Modifier.fillMaxWidth().height(46.dp),
                                    shape = RoundedCornerShape(12.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primaryContainer, contentColor = MaterialTheme.colorScheme.onPrimaryContainer)
                                ) {
                                    if (dnsTesting) {
                                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                                        Spacer(Modifier.width(8.dp))
                                        Text("Пинг DNS...")
                                    } else {
                                        Icon(Icons.Rounded.Verified, null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(8.dp))
                                        Text("Проверить DNS")
                                    }
                                }
                                dnsTestResult?.let { (ok, msg) ->
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Icon(
                                            imageVector = if (ok) Icons.Rounded.CheckCircle else Icons.Rounded.ErrorOutline,
                                            contentDescription = null,
                                            tint = if (ok) Color(0xFF43A047) else MaterialTheme.colorScheme.error,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Text(
                                            text = msg,
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = if (ok) Color(0xFF43A047) else MaterialTheme.colorScheme.error
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // ═══ 2. ПРОКСИ SOCKS5 ═══
                    2 -> {
                        AppSectionCard {
                            Column(
                                modifier = Modifier.padding(16.dp).animateContentSize(),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Icon(Icons.Rounded.Router, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                                    Text("Локальный SOCKS5 Прокси", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                }

                                OutlinedTextField(
                                    value = socksPortInput,
                                    onValueChange = { value ->
                                        if (value.all { it.isDigit() } && value.length <= 5) {
                                            socksPortInput = value
                                            value.toIntOrNull()?.let { port -> scope.launch { settingsStore.saveSocksPort(port) } }
                                        }
                                    },
                                    label = { Text("Порт SOCKS5 (по умолчанию 1080)") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(12.dp),
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                                )

                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth().clickable { scope.launch { settingsStore.saveSocksAuthEnabled(!socksAuthEnabled) } }.padding(14.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                                            Text("Требовать авторизацию", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                                            Text("Защита прокси логином и паролем", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                        Switch(checked = socksAuthEnabled, onCheckedChange = { scope.launch { settingsStore.saveSocksAuthEnabled(it) } })
                                    }
                                }

                                AnimatedVisibility(visible = socksAuthEnabled) {
                                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                        OutlinedTextField(
                                            value = socksUsernameInput,
                                            onValueChange = { value ->
                                                if (value.toByteArray().size <= 255) {
                                                    socksUsernameInput = value
                                                    scope.launch { settingsStore.saveSocksUsername(value) }
                                                }
                                            },
                                            label = { Text("Логин SOCKS5") },
                                            singleLine = true,
                                            isError = socksAuthEnabled && socksUsernameInput.isBlank(),
                                            modifier = Modifier.fillMaxWidth(),
                                            shape = RoundedCornerShape(12.dp)
                                        )
                                        OutlinedTextField(
                                            value = socksPasswordInput,
                                            onValueChange = { value ->
                                                if (value.toByteArray().size <= 255) {
                                                    socksPasswordInput = value
                                                    scope.launch { settingsStore.saveSocksPassword(value) }
                                                }
                                            },
                                            label = { Text("Пароль SOCKS5") },
                                            singleLine = true,
                                            isError = socksAuthEnabled && socksPasswordInput.isBlank(),
                                            modifier = Modifier.fillMaxWidth(),
                                            shape = RoundedCornerShape(12.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // ═══ 3. ДИЗАЙН И ОБНОВЛЕНИЯ ═══
                    3 -> {
                        AppSectionCard {
                            Column(
                                modifier = Modifier.padding(16.dp).animateContentSize(),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Icon(Icons.Rounded.Palette, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                                    Text("Оформление интерфейса", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                }

                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    listOf("system" to "Сист.", "light" to "Свет.", "dark" to "Тёмн.").forEach { (m, lbl) ->
                                        SingleChoicePill(
                                            label = lbl,
                                            icon = null,
                                            selected = themeMode == m,
                                            onClick = { onThemeChange(m) },
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    ThemePreviewCard("indigo", "Индиго", Color(0xFF5B588D), Color(0xFF7E79B5), currentPalette, onPaletteChange)
                                    ThemePreviewCard("cyberpunk", "Cyberpunk", Color(0xFF00E5FF), Color(0xFFFF007F), currentPalette, onPaletteChange)
                                    ThemePreviewCard("amoled", "Amoled", Color(0xFF00E676), Color(0xFF121212), currentPalette, onPaletteChange)
                                    ThemePreviewCard("forest", "Лес", Color(0xFF5F5D68), Color(0xFF2E7D32), currentPalette, onPaletteChange)
                                    ThemePreviewCard("espresso", "Espresso", Color(0xFF6D4C41), Color(0xFF8D6E63), currentPalette, onPaletteChange)
                                }
                            }
                        }

                        AppSectionCard {
                            Column(
                                modifier = Modifier.padding(16.dp).animateContentSize(),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Icon(Icons.Rounded.SystemUpdate, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                                    Text("Обновление приложения", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                }

                                val hasNewer = updateLatestVersion.isNotBlank() && isNewerVersion(currentVersion, updateLatestVersion, includeBetaUpdates)
                                val statusText = when {
                                    isCheckingUpdates -> "Проверяем GitHub..."
                                    hasNewer -> "Доступна новая версия $updateLatestVersion"
                                    updateLatestVersion.isNotBlank() -> "Установлена последняя версия"
                                    updateLastError.isNotBlank() -> "Не удалось проверить"
                                    else -> "Текущая версия: $currentVersion"
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                                        Text("RTpTUN $currentVersion", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                                        Text(
                                            text = statusText,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = if (hasNewer) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Button(
                                        onClick = {
                                            scope.launch {
                                                isCheckingUpdates = true
                                                try {
                                                    val release = fetchLatestReleaseInfo(currentVersion, includeBetaUpdates)
                                                    if (release != null) {
                                                        settingsStore.saveUpdateState(System.currentTimeMillis(), release.versionTag, "")
                                                        if (isNewerVersion(currentVersion, release.versionTag, includeBetaUpdates)) {
                                                            releaseDialogInfo = release
                                                        } else {
                                                            Toast.makeText(context, "У вас последняя версия ($currentVersion)", Toast.LENGTH_SHORT).show()
                                                        }
                                                    } else {
                                                        settingsStore.saveUpdateState(System.currentTimeMillis(), "", "Ошибка")
                                                        Toast.makeText(context, "Не удалось проверить обновления", Toast.LENGTH_SHORT).show()
                                                    }
                                                } catch (e: Exception) {
                                                    Toast.makeText(context, "Ошибка: ${e.message}", Toast.LENGTH_SHORT).show()
                                                } finally {
                                                    isCheckingUpdates = false
                                                }
                                            }
                                        },
                                        enabled = !isCheckingUpdates,
                                        shape = RoundedCornerShape(10.dp)
                                    ) {
                                        Text(if (hasNewer) "Обновить" else "Проверить", maxLines = 1, softWrap = false)
                                    }
                                }
                            }
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
            }
        }
    }
}

@Composable
private fun SingleChoicePill(
    label: String,
    icon: ImageVector?,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
        border = BorderStroke(
            width = if (selected) 1.5.dp else 1.dp,
            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)
        ),
        modifier = modifier
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(Modifier.width(6.dp))
            }
            Text(
                text = label,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.labelMedium.copy(
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                ),
                color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@Composable
private fun ThemePreviewCard(
    paletteId: String,
    title: String,
    primaryColor: Color,
    secondaryColor: Color,
    selectedId: String,
    onClick: (String) -> Unit
) {
    val isSelected = paletteId == selectedId
    val borderColor = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)
    val borderWidth = if (isSelected) 2.dp else 1.dp

    Surface(
        onClick = { onClick(paletteId) },
        shape = RoundedCornerShape(14.dp),
        color = if (isSelected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f),
        border = BorderStroke(borderWidth, borderColor),
        modifier = Modifier
            .width(88.dp)
            .height(68.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(8.dp),
            verticalArrangement = Arrangement.SpaceBetween,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(18.dp)
                        .clip(CircleShape)
                        .background(primaryColor)
                )
                Box(
                    modifier = Modifier
                        .size(18.dp)
                        .clip(CircleShape)
                        .background(secondaryColor)
                )
            }
            Text(
                text = title,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                maxLines = 1
            )
        }
    }
}
