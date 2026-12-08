package com.wdtt.client.ui

import android.content.ClipboardManager
import android.content.Context
import kotlin.math.roundToInt
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.horizontalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Checklist
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.RssFeed
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import com.wdtt.client.stripVkUrlStatic
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.filled.*
import com.wdtt.client.PeerAddress
import com.wdtt.client.ConnectionProfile
import com.wdtt.client.ProfilesStore
import android.widget.Toast
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.security.MessageDigest
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec
import com.wdtt.client.SettingsStore
import kotlinx.coroutines.launch
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.first
import org.json.JSONArray
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream
import java.util.zip.ZipEntry
import com.wdtt.client.ProfileGroup
import com.wdtt.client.ProfileSubscription
import java.util.UUID
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.foundation.BorderStroke
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material3.ButtonDefaults
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material.icons.filled.FileOpen
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material3.IconButton
import androidx.compose.material.icons.filled.Info
import androidx.compose.material3.FilterChip
import androidx.compose.foundation.lazy.items
import androidx.compose.material.SwipeToDismiss
import androidx.compose.material.DismissValue
import androidx.compose.material.DismissDirection
import androidx.compose.material.ExperimentalMaterialApi
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.RssFeed
import androidx.compose.material.rememberDismissState
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.imePadding
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.SignalCellularAlt
import androidx.compose.material.icons.filled.Sort
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.lifecycle.repeatOnLifecycle

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterialApi::class, ExperimentalFoundationApi::class)
@Composable
fun ProfilesTab(
    onProfileApplied: () -> Unit = {},
    importFileUri: android.net.Uri? = null,
    onImportHandled: () -> Unit = {},
    requestCreateProfile: Boolean = false,
    onCreateProfileHandled: () -> Unit = {}
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val profilesStore = remember { ProfilesStore(context) }
    val settingsStore = remember { SettingsStore(context) }

    val profilesState by profilesStore.profiles.collectAsStateWithLifecycle(initialValue = null)
    val groupsState by profilesStore.groups.collectAsStateWithLifecycle(initialValue = null)
    val subscriptionsState by profilesStore.subscriptions.collectAsStateWithLifecycle(initialValue = null)

    val profiles = profilesState ?: emptyList()
    val groups = groupsState ?: emptyList()
    val subscriptions = subscriptionsState ?: emptyList()
    val isLoadingData = profilesState == null || groupsState == null || subscriptionsState == null


    var showMoreMenu by remember { mutableStateOf(false) }
    var showCreateSheet by remember { mutableStateOf(false) }
    var showExportSheet by remember { mutableStateOf<ConnectionProfile?>(null) }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = false)
    val snackbarHostState = remember { SnackbarHostState() }
    var groupToExport by remember { mutableStateOf<ProfileGroup?>(null) }
    val globalHashes by settingsStore.globalVkHashes.collectAsStateWithLifecycle(initialValue = "")

    LaunchedEffect(requestCreateProfile) {
        if (requestCreateProfile) {
            showCreateSheet = true
            onCreateProfileHandled()
        }
    }

    val pingResults = com.wdtt.client.PingHelper.pingResults
    val pingingState = com.wdtt.client.PingHelper.pingingState
    val pingJobs = remember { mutableMapOf<String, Job>() }

    val tunnelRunning by com.wdtt.client.TunnelManager.running.collectAsStateWithLifecycle(initialValue = false)
    val tunnelConnecting by com.wdtt.client.TunnelManager.isConnecting.collectAsStateWithLifecycle(initialValue = false)

    LaunchedEffect(tunnelRunning, tunnelConnecting) {
        if (tunnelRunning || tunnelConnecting) {
            pingJobs.values.toList().forEach { it.cancel() }
            pingJobs.clear()
            profiles.forEach { pingingState[it.id] = false }
        }
    }

    fun pingProfile(profile: ConnectionProfile) {
        if (pingingState[profile.id] == true) return
        pingingState[profile.id] = true
        pingJobs[profile.id] = scope.launch {
            try {
                // Resolve effective hashes: use global if profile says so
                val effectiveHashes = if (profile.useGlobalHashes) globalHashes.ifEmpty { profile.vkHashes } else profile.vkHashes
                val profileWithHashes = profile.copy(vkHashes = effectiveHashes)
                val result = com.wdtt.client.PingHelper.measurePing(context, profileWithHashes)
                pingResults[profile.id] = result
            } finally {
                pingingState[profile.id] = false
                pingJobs.remove(profile.id)
            }
        }
    }

    fun pingAllProfiles(list: List<ConnectionProfile>) {
        list.forEach { pingProfile(it) }
    }

    fun cancelPings() {
        pingJobs.values.toList().forEach { it.cancel() }
        pingJobs.clear()
        profiles.forEach { pingingState[it.id] = false }
    }

    val exportZipLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { uri ->
        if (uri != null) {
            scope.launch {
                try {
                    withContext(Dispatchers.IO) {
                        val jsonArray = JSONArray()
                        profiles.forEach { p ->
                            val obj = JSONObject()
                            obj.put("id", p.id)
                            obj.put("name", p.name)
                            obj.put("peer", p.peer)
                            obj.put("vkHashes", p.vkHashes)
                            obj.put("workersPerHash", p.workersPerHash)
                            obj.put("listenPort", p.listenPort)
                            obj.put("password", p.password)
                            val groupName = groups.find { it.id == p.groupId }?.name ?: ""
                            obj.put("groupName", groupName)
                            jsonArray.put(obj)
                        }
                        context.contentResolver.openOutputStream(uri)?.use { os ->
                            ZipOutputStream(os).use { zos ->
                                val entry = ZipEntry("profiles.json")
                                zos.putNextEntry(entry)
                                zos.write(jsonArray.toString().toByteArray(Charsets.UTF_8))
                                zos.closeEntry()
                            }
                        }
                    }
                    Toast.makeText(context, "Профили успешно экспортированы", Toast.LENGTH_SHORT).show()
                } catch (e: Exception) {
                    Toast.makeText(context, "Ошибка экспорта: ${e.message}", Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    val exportJsonLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) {
            scope.launch {
                try {
                    withContext(Dispatchers.IO) {
                        val jsonArray = JSONArray()
                        val profilesToExport = if (groupToExport != null) profiles.filter { it.groupId == groupToExport!!.id } else profiles
                        profilesToExport.forEach { p ->
                            val obj = JSONObject()
                            obj.put("id", p.id)
                            obj.put("name", p.name)
                            obj.put("peer", p.peer)
                            obj.put("vkHashes", p.vkHashes)
                            obj.put("workersPerHash", p.workersPerHash)
                            obj.put("listenPort", p.listenPort)
                            obj.put("password", p.password)
                            jsonArray.put(obj)
                        }
                        context.contentResolver.openOutputStream(uri)?.use { os ->
                            val output = if (groupToExport != null) {
                                val rootObj = JSONObject()
                                rootObj.put("subscriptionName", groupToExport!!.name)
                                rootObj.put("profiles", jsonArray)
                                rootObj.toString(4)
                            } else {
                                jsonArray.toString(4)
                            }
                            os.write(output.toByteArray(Charsets.UTF_8))
                        }
                    }
                    Toast.makeText(context, "Папка успешно экспортирована", Toast.LENGTH_SHORT).show()
                } catch (e: Exception) {
                    Toast.makeText(context, "Ошибка экспорта: ${e.message}", Toast.LENGTH_LONG).show()
                } finally {
                    groupToExport = null
                }
            }
        } else {
            groupToExport = null
        }
    }

    val importZipLauncher = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) {
            scope.launch {
                try {
                    var importedCount = 0
                    withContext(Dispatchers.IO) {
                        context.contentResolver.openInputStream(uri)?.use { inputStream ->
                            ZipInputStream(inputStream).use { zis ->
                                var entry = zis.nextEntry
                                while (entry != null) {
                                    if (entry.name.endsWith(".json")) {
                                        val content = zis.bufferedReader(Charsets.UTF_8).readText()
                                        val jsonArray = JSONArray(content)
                                        val localGroupsCache = mutableMapOf<String, String>()

                                        for (i in 0 until jsonArray.length()) {
                                            val obj = jsonArray.getJSONObject(i)
                                            val name = obj.optString("name", "Imported")
                                            val peer = obj.optString("peer", "")
                                            val vkHashes = obj.optString("vkHashes", "")
                                            val workers = obj.optInt("workersPerHash", 9)
                                            val port = obj.optInt("listenPort", 9000)
                                            val pass = obj.optString("password", "")
                                            val groupName = obj.optString("groupName", "")
                                            
                                            val targetGroupId = if (groupName.isNotBlank()) {
                                                localGroupsCache.getOrPut(groupName.trim().lowercase()) {
                                                    profilesStore.resolveGroupIdForImport(groupName)
                                                }
                                            } else {
                                                ""
                                            }
                                            
                                            profilesStore.createProfile(name, peer, vkHashes, workers, port, pass, targetGroupId)
                                            importedCount++
                                        }
                                        break
                                    }
                                    entry = zis.nextEntry
                                }
                            }
                        }
                    }
                    Toast.makeText(context, "Импортировано профилей: $importedCount", Toast.LENGTH_SHORT).show()
                } catch (e: Exception) {
                    Toast.makeText(context, "Ошибка импорта: ${e.message}", Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    val sortByPing by settingsStore.sortProfilesByPing.collectAsStateWithLifecycle(initialValue = false)
    val displayProfiles by remember(profiles, sortByPing) {
        androidx.compose.runtime.derivedStateOf {
            if (sortByPing) {
                profiles.sortedWith(compareBy<ConnectionProfile> {
                    val ping = pingResults[it.id]
                    if (ping != null && ping >= 0) ping else Long.MAX_VALUE
                }.thenBy { it.name })
            } else {
                profiles
            }
        }
    }
    val currentPeer by settingsStore.peer.collectAsStateWithLifecycle(initialValue = "")
    val currentHashes by settingsStore.vkHashes.collectAsStateWithLifecycle(initialValue = "")
    val currentWorkers by settingsStore.workersPerHash.collectAsStateWithLifecycle(initialValue = 9)
    val currentPort by settingsStore.listenPort.collectAsStateWithLifecycle(initialValue = 9000)
    val currentPassword by settingsStore.connectionPassword.collectAsStateWithLifecycle(initialValue = "")
    val currentProfileId by settingsStore.currentProfileId.collectAsStateWithLifecycle(initialValue = "")

    var editorVisible by rememberSaveable { mutableStateOf(false) }
    var editingProfileId by rememberSaveable { mutableStateOf<String?>(null) }
    var editingReadOnly by rememberSaveable { mutableStateOf(false) }
    var nameInput by rememberSaveable { mutableStateOf("") }
    var peerInput by rememberSaveable { mutableStateOf("") }
    var h1Input by rememberSaveable { mutableStateOf("") }
    var h2Input by rememberSaveable { mutableStateOf("") }
    var h3Input by rememberSaveable { mutableStateOf("") }
    var h4Input by rememberSaveable { mutableStateOf("") }
    var workersInput by rememberSaveable { mutableStateOf("9") }
    var portInput by rememberSaveable { mutableStateOf("9000") }
    var passwordInput by rememberSaveable { mutableStateOf("") }
    var useGlobalHashesInput by rememberSaveable { mutableStateOf(true) }
    var showGroupManagement by rememberSaveable { mutableStateOf(false) }
    var showAddSubscriptionDialog by rememberSaveable { mutableStateOf(false) }
    var savingSubscription by remember { mutableStateOf(false) }
    var refreshingSubId by remember { mutableStateOf<String?>(null) }
    var deleteSubTarget by remember { mutableStateOf<ProfileSubscription?>(null) }
    var selectedFilterGroup by rememberSaveable { mutableStateOf<String?>(null) }
    var moveToGroupTarget by rememberSaveable { mutableStateOf<ConnectionProfile?>(null) }
    var deleteTarget by rememberSaveable { mutableStateOf<ConnectionProfile?>(null) }
    var pendingDeletes by remember { mutableStateOf(setOf<String>()) }
    var multiSelectMode by rememberSaveable { mutableStateOf(false) }
    var selectedProfileIds by remember { mutableStateOf(setOf<String>()) }
    var showBatchDeleteDialog by rememberSaveable { mutableStateOf(false) }
    var scannedProfile by remember { mutableStateOf<ConnectionProfile?>(null) }
    var scannedMultipleProfiles by remember { mutableStateOf<ParsedSubscription?>(null) }
    var showFormatsInfoDialog by rememberSaveable { mutableStateOf(false) }
    val deviceStatuses = remember { mutableStateMapOf<String, ProfileDeviceStatus>() }
    var unbindTarget by remember { mutableStateOf<ConnectionProfile?>(null) }
    var unbindOnlyCurrent by remember { mutableStateOf(true) }
    val savedServerDtlsPort by settingsStore.serverDtlsPort.collectAsStateWithLifecycle(initialValue = 56000)
    val savedManualPortsEnabled by settingsStore.manualPortsEnabled.collectAsStateWithLifecycle(initialValue = false)

    LaunchedEffect(scannedProfile) {
        val profile = scannedProfile ?: return@LaunchedEffect
        // Пробиваем IP только если в имени еще нет флага (эмодзи)
        if (!profile.name.contains(Regex("\\p{So}"))) {
            withContext(Dispatchers.IO) {
                try {
                    val ip = profile.peer.substringBefore(":")
                    val url = java.net.URL("http://ip-api.com/json/$ip?lang=ru")
                    val conn = url.openConnection() as java.net.HttpURLConnection
                    conn.connectTimeout = 3000
                    conn.readTimeout = 3000
                    if (conn.responseCode == 200) {
                        val text = conn.inputStream.bufferedReader().use { it.readText() }
                        val json = org.json.JSONObject(text)
                        if (json.optString("status") == "success") {
                            val countryCode = json.optString("countryCode", "")
                            if (countryCode.isNotBlank() && countryCode != "XX") {
                                val upper = countryCode.uppercase()
                                val flag = if (upper.length == 2) {
                                    val firstLetter = Character.codePointAt(upper, 0) - 0x41 + 0x1F1E6
                                    val secondLetter = Character.codePointAt(upper, 1) - 0x41 + 0x1F1E6
                                    String(Character.toChars(firstLetter)) + String(Character.toChars(secondLetter))
                                } else ""
                                
                                if (flag.isNotEmpty()) {
                                    withContext(Dispatchers.Main) {
                                        scannedProfile = profile.copy(name = "$flag ${profile.name}")
                                    }
                                }
                            }
                        }
                    }
                } catch (_: Exception) {}
            }
        }
    }

    LaunchedEffect(scannedMultipleProfiles) {
        val parsed = scannedMultipleProfiles ?: return@LaunchedEffect
        val profilesToUpdate = parsed.profiles.filter { !it.name.contains(Regex("\\p{So}")) }
        if (profilesToUpdate.isNotEmpty()) {
            withContext(Dispatchers.IO) {
                val updatedProfiles = parsed.profiles.toMutableList()
                var modified = false
                for ((index, profile) in updatedProfiles.withIndex()) {
                    if (profile.name.contains(Regex("\\p{So}"))) continue
                    try {
                        val ip = profile.peer.substringBefore(":")
                        val url = java.net.URL("http://ip-api.com/json/$ip?lang=ru")
                        val conn = url.openConnection() as java.net.HttpURLConnection
                        conn.connectTimeout = 2000
                        conn.readTimeout = 2000
                        if (conn.responseCode == 200) {
                            val text = conn.inputStream.bufferedReader().use { it.readText() }
                            val json = org.json.JSONObject(text)
                            if (json.optString("status") == "success") {
                                val countryCode = json.optString("countryCode", "")
                                if (countryCode.isNotBlank() && countryCode != "XX") {
                                    val upper = countryCode.uppercase()
                                    val flag = if (upper.length == 2) {
                                        val firstLetter = Character.codePointAt(upper, 0) - 0x41 + 0x1F1E6
                                        val secondLetter = Character.codePointAt(upper, 1) - 0x41 + 0x1F1E6
                                        String(Character.toChars(firstLetter)) + String(Character.toChars(secondLetter))
                                    } else ""
                                    
                                    if (flag.isNotEmpty()) {
                                        updatedProfiles[index] = profile.copy(name = "$flag ${profile.name}")
                                        modified = true
                                    }
                                }
                            }
                        }
                        kotlinx.coroutines.delay(200)
                    } catch (_: Exception) {}
                }
                if (modified) {
                    withContext(Dispatchers.Main) {
                        scannedMultipleProfiles = parsed.copy(profiles = updatedProfiles)
                    }
                }
            }
        }
    }

    val subscriptionGroupIds = remember(subscriptions) {
        subscriptions.mapNotNull { it.groupId.takeIf { id -> id.isNotBlank() } }.toSet()
    }
    val isSubscriptionFilter = selectedFilterGroup != null && subscriptionGroupIds.contains(selectedFilterGroup)
    val visibleSubscriptions = remember(subscriptions, selectedFilterGroup) {
        when (selectedFilterGroup) {
            null -> subscriptions
            "local" -> emptyList()
            else -> subscriptions.filter { it.groupId == selectedFilterGroup }
        }
    }

    var collapsedGroupIds by rememberSaveable { mutableStateOf(setOf<String>()) }

    val visibleProfiles = remember(displayProfiles, pendingDeletes, selectedFilterGroup, collapsedGroupIds) {
        displayProfiles
            .filterNot { pendingDeletes.contains(it.id) }
            .filterNot { collapsedGroupIds.contains(it.groupId) }
            .filter { profile ->
                when (selectedFilterGroup) {
                    null -> true
                    "local" -> profile.groupId.isBlank()
                    else -> profile.groupId == selectedFilterGroup
                }
            }
    }

    val density = LocalDensity.current
    val spacingPx = with(density) { 12.dp.toPx() }

    var draggingList by remember { mutableStateOf(emptyList<ConnectionProfile>()) }
    var isDragging by remember { mutableStateOf(false) }
    var draggedIndex by remember { mutableStateOf<Int?>(null) }
    var dragOffset by remember { mutableStateOf(0f) }
    var itemHeights by remember { mutableStateOf(mapOf<String, Int>()) }

    LaunchedEffect(visibleProfiles, isDragging) {
        if (!isDragging) {
            draggingList = visibleProfiles.sortedBy { profile ->
                if (profile.groupId.isBlank()) 1 else 0
            }
        }
    }

    fun importFromClipboard() {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        val clip = clipboard.primaryClip
        val text = clip?.getItemAt(0)?.text?.toString()?.trim().orEmpty()
        if (text.isBlank()) {
            Toast.makeText(context, "Буфер обмена пуст", Toast.LENGTH_SHORT).show()
            return
        }

        if ((text.startsWith("http://", ignoreCase = true) || text.startsWith("https://", ignoreCase = true)) &&
            !text.contains("rtptun://config", ignoreCase = true)
        ) {
            savingSubscription = true
            Toast.makeText(context, "Загрузка подписки по ссылке...", Toast.LENGTH_SHORT).show()
            scope.launch {
                val result = profilesStore.addSubscription(text)
                savingSubscription = false
                result.fold(
                    onSuccess = { sub ->
                        Toast.makeText(context, "Подписка «${sub.name}» добавлена ✓", Toast.LENGTH_SHORT).show()
                        selectedFilterGroup = sub.groupId
                    },
                    onFailure = { e ->
                        val parsed = parseMultipleConfigs(text)
                        if (parsed != null) {
                            if (parsed.profiles.size == 1) {
                                scannedProfile = parsed.profiles.first()
                            } else {
                                scannedMultipleProfiles = parsed
                            }
                            Toast.makeText(context, "Конфигурация распознана", Toast.LENGTH_SHORT).show()
                        } else {
                            Toast.makeText(context, "Ошибка добавления подписки: ${e.message}", Toast.LENGTH_LONG).show()
                        }
                    }
                )
            }
            return
        }

        val cipherProfiles = com.wdtt.client.ConfigCipher.parseMultipleLines(text)
        if (cipherProfiles.isNotEmpty()) {
            if (cipherProfiles.size == 1) {
                scannedProfile = cipherProfiles.first()
            } else {
                scannedMultipleProfiles = ParsedSubscription(profiles = cipherProfiles, suggestedName = "Импортированные профили")
            }
            Toast.makeText(context, "Распознано профилей: ${cipherProfiles.size}", Toast.LENGTH_SHORT).show()
            return
        }

        val parsed = parseMultipleConfigs(text)
        if (parsed != null) {
            if (parsed.profiles.size == 1) {
                scannedProfile = parsed.profiles.first()
            } else {
                scannedMultipleProfiles = parsed
            }
            Toast.makeText(context, "Конфигурация распознана", Toast.LENGTH_SHORT).show()
        } else {
            Toast.makeText(context, "В буфере не найдена валидная ссылка или конфиг", Toast.LENGTH_LONG).show()
        }
    }

    // Лаунчер системного выборщика файлов
    val filePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri ->
        if (uri != null) {
            try {
                val text = context.contentResolver.openInputStream(uri)?.bufferedReader()?.readText() ?: ""
                val parsed = parseMultipleConfigs(text)
                if (parsed != null) {
                    if (parsed.profiles.size == 1) {
                        scannedProfile = parsed.profiles.first()
                    } else {
                        scannedMultipleProfiles = parsed
                    }
                } else {
                    Toast.makeText(context, "Неверный формат файла", Toast.LENGTH_LONG).show()
                }
            } catch (e: Exception) {
                Toast.makeText(context, "Ошибка чтения файла: ${e.message}", Toast.LENGTH_SHORT).show()
            }
        }
    }

    // Автообработка URI если приложение открыли через файл
    LaunchedEffect(importFileUri) {
        val uri = importFileUri ?: return@LaunchedEffect
        try {
            val text = context.contentResolver.openInputStream(uri)?.bufferedReader()?.readText() ?: ""
            val parsed = parseMultipleConfigs(text)
            if (parsed != null) {
                if (parsed.profiles.size == 1) {
                    scannedProfile = parsed.profiles.first()
                } else {
                    scannedMultipleProfiles = parsed
                }
            } else {
                Toast.makeText(context, "Неверный формат файла", Toast.LENGTH_LONG).show()
            }
        } catch (e: Exception) {
            Toast.makeText(context, "Ошибка чтения файла: ${e.message}", Toast.LENGTH_SHORT).show()
        }
        onImportHandled()
    }

    val lifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current
    LaunchedEffect(profiles.map { it.id }, savedManualPortsEnabled, savedServerDtlsPort) {
        val androidId = android.provider.Settings.Secure.getString(context.contentResolver, android.provider.Settings.Secure.ANDROID_ID) ?: "unknown"
        val dtlsPort = if (savedManualPortsEnabled) savedServerDtlsPort else 56000
        lifecycleOwner.lifecycle.repeatOnLifecycle(androidx.lifecycle.Lifecycle.State.RESUMED) {
            while (true) {
                profiles.forEach { profile ->
                    if (profile.password.isNotBlank() && profile.peer.isNotBlank()) {
                        launch {
                            val status = fetchProfileStatus(profile.peer, dtlsPort, profile.password, androidId)
                            if (status != null) {
                                deviceStatuses[profile.id] = status
                            } else {
                                deviceStatuses[profile.id] = ProfileDeviceStatus(isError = true)
                            }
                        }
                    }
                }
                kotlinx.coroutines.delay(30000)
            }
        }
    }

    fun openEditor(profile: ConnectionProfile? = null) {
        editingReadOnly = profile != null && (profile.isReadOnly || profile.groupId.isNotBlank())
        editingProfileId = profile?.id
        nameInput = profile?.name ?: ""
        peerInput = profile?.peer ?: ""
        val currentHashParts = (profile?.vkHashes ?: "")
            .split(Regex("[,\\s\\n]+"))
            .map { stripVkUrlStatic(it) }
            .filter { it.isNotBlank() }
        h1Input = currentHashParts.getOrElse(0) { "" }
        h2Input = currentHashParts.getOrElse(1) { "" }
        h3Input = currentHashParts.getOrElse(2) { "" }
        h4Input = currentHashParts.getOrElse(3) { "" }
        workersInput = (profile?.workersPerHash ?: 18).toString()
        portInput = (profile?.listenPort ?: 9000).toString()
        passwordInput = profile?.password ?: ""
        useGlobalHashesInput = profile?.useGlobalHashes ?: false
        editorVisible = true
    }

    fun saveEditor() {
        if (!editorVisible) return
        
        val name = nameInput.trim().ifEmpty { "Новый профиль" }
        val peer = peerInput.trim()
        val hashes = listOf(h1Input, h2Input, h3Input, h4Input)
            .map { stripVkUrlStatic(it) }
            .filter { it.isNotBlank() }
            .joinToString(",")
        val workers = (workersInput.toIntOrNull() ?: 18).coerceIn(1, 162)
        val port = portInput.toIntOrNull()?.coerceIn(1, 65535) ?: 9000
        val password = passwordInput.trim()
        
        if (!editingReadOnly && (peer.isBlank() || password.isBlank())) {
            Toast.makeText(context, "Заполните IP сервера и пароль", Toast.LENGTH_SHORT).show()
            return
        }

        editorVisible = false

        val currentEditId = editingProfileId
        val wasReadOnly = editingReadOnly
        scope.launch {
            if (currentEditId == null) {
                val p = profilesStore.createProfile(name, peer, hashes, workers, port, password, "")
                profilesStore.saveProfile(p)
                Toast.makeText(context, "Профиль «$name» создан ✓", Toast.LENGTH_SHORT).show()
            } else {
                val existingProfile = profiles.firstOrNull { it.id == currentEditId }
                if (wasReadOnly && existingProfile != null) {
                    val updated = existingProfile.copy(
                        vkHashes = hashes,
                        workersPerHash = workers,
                        useGlobalHashes = hashes.isBlank() && !existingProfile.vkAuthMode.equals("teams", ignoreCase = true)
                    )
                    profilesStore.saveProfile(updated)
                    if (currentEditId == currentProfileId) {
                        val manualPorts = settingsStore.manualPortsEnabled.first()
                        val serverDtlsPort = if (manualPorts) settingsStore.serverDtlsPort.first() else 56000
                        val peerWithPort = PeerAddress.ensurePort(updated.peer, serverDtlsPort)
                        val finalHashes = if (updated.useGlobalHashes) globalHashes.ifEmpty { hashes } else hashes
                        settingsStore.save(peerWithPort, finalHashes, "", workers, "udp", updated.listenPort)
                    }
                    Toast.makeText(context, "Хеши и потоки для «${existingProfile.name}» сохранены ✓", Toast.LENGTH_SHORT).show()
                } else {
                    val existingTraffic = existingProfile?.trafficMb ?: 0.0
                    val existingGroupId = existingProfile?.groupId ?: ""
                    profilesStore.saveProfile(
                        ConnectionProfile(
                            id = currentEditId,
                            name = name,
                            peer = peer,
                            vkHashes = hashes,
                            workersPerHash = workers,
                            listenPort = port,
                            password = password,
                            trafficMb = existingTraffic,
                            groupId = existingGroupId,
                            useGlobalHashes = false,
                            vkCookies = existingProfile?.vkCookies ?: "",
                            vkAuthMode = existingProfile?.vkAuthMode ?: ""
                        )
                    )
                    Toast.makeText(context, "Профиль «$name» сохранен ✓", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    if (editorVisible) {
        AlertDialog(
            onDismissRequest = { editorVisible = false },
            properties = androidx.compose.ui.window.DialogProperties(decorFitsSystemWindows = false),
            modifier = Modifier.imePadding(),
            title = {
                Text(
                    when {
                        editingProfileId == null -> "Новый профиль"
                        editingReadOnly -> "Хеши и потоки"
                        else -> "Редактировать профиль"
                    }
                )
            },
            text = {
                Column(
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.verticalScroll(rememberScrollState())
                ) {
                    if (editingReadOnly) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "🔒 Сервер и пароль защищены конфигом. Вы можете загружать, добавлять и менять VK-хеши и потоки.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                    } else {
                        OutlinedTextField(
                            value = nameInput,
                            onValueChange = { nameInput = it },
                            label = { Text("Название") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp)
                        )
                        OutlinedTextField(
                            value = peerInput,
                            onValueChange = { peerInput = it },
                            label = { Text("Peer (IP:Порт)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp)
                        )
                        OutlinedTextField(
                            value = passwordInput,
                            onValueChange = { passwordInput = it },
                            label = { Text("Пароль") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp)
                        )
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "VK Хеши (4 Слота)",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        listOf(
                            Triple("Слот 1 (Основной) *", h1Input) { v: String -> h1Input = v },
                            Triple("Слот 2", h2Input) { v: String -> h2Input = v },
                            Triple("Слот 3", h3Input) { v: String -> h3Input = v },
                            Triple("Слот 4", h4Input) { v: String -> h4Input = v },
                        ).forEach { (label, value, onChange) ->
                            val cleaned = stripVkUrlStatic(value)
                            OutlinedTextField(
                                value = value,
                                onValueChange = { raw -> onChange(stripVkUrlStatic(raw.filter { c -> c != ' ' && c != '\n' })) },
                                label = { Text(label) },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(12.dp),
                                trailingIcon = {
                                    if (cleaned.isNotBlank()) {
                                        IconButton(onClick = { onChange("") }, modifier = Modifier.size(32.dp)) {
                                            Icon(Icons.Default.Close, contentDescription = "Очистить", modifier = Modifier.size(16.dp))
                                        }
                                    }
                                }
                            )
                        }
                    }

                    // ═══ Крутилка / Слайдер мощностей (потоки зависит от хешей: 27 на хеш) ═══
                    val filledHashCount = listOf(h1Input, h2Input, h3Input, h4Input)
                        .map { stripVkUrlStatic(it) }
                        .filter { it.isNotBlank() && it.length >= 16 }
                        .size
                        .coerceAtLeast(1)
                    val maxWorkersForHashes = (filledHashCount * 27).coerceIn(27, 162)
                    val currentWorkersVal = (workersInput.toFloatOrNull() ?: 18f).coerceIn(1f, maxWorkersForHashes.toFloat())

                    Column(
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier.padding(top = 4.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(
                                    text = "⚡ Потоки (мощность)",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = "Макс. $maxWorkersForHashes ($filledHashCount/4 хеш)",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = MaterialTheme.colorScheme.primaryContainer,
                                contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                            ) {
                                Text(
                                    text = "${currentWorkersVal.roundToInt()} потоков",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }

                        Slider(
                            value = currentWorkersVal,
                            onValueChange = { workersInput = it.roundToInt().toString() },
                            valueRange = 1f..maxWorkersForHashes.toFloat(),
                            modifier = Modifier.fillMaxWidth()
                        )

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            listOf(9, 18, 27, 36, 54, 81, 108, 135, 162).filter { it <= maxWorkersForHashes }.forEach { preset ->
                                FilterChip(
                                    selected = currentWorkersVal.roundToInt() == preset,
                                    onClick = { workersInput = preset.toString() },
                                    label = { Text("$preset", style = MaterialTheme.typography.labelSmall) }
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { saveEditor() }) { Text("Сохранить") }
            },
            dismissButton = {
                TextButton(onClick = { editorVisible = false }) { Text("Отмена") }
            }
        )
    }

    if (showAddSubscriptionDialog) {
        AddSubscriptionDialog(
            saving = savingSubscription,
            onDismiss = { if (!savingSubscription) showAddSubscriptionDialog = false },
            onConfirm = { url ->
                savingSubscription = true
                scope.launch {
                    val result = profilesStore.addSubscription(url)
                    savingSubscription = false
                    result.fold(
                        onSuccess = {
                            Toast.makeText(context, "Подписка «${it.name}» добавлена", Toast.LENGTH_SHORT).show()
                            selectedFilterGroup = it.groupId.ifBlank { selectedFilterGroup }
                            showAddSubscriptionDialog = false
                        },
                        onFailure = { e ->
                            Toast.makeText(context, "Ошибка: ${e.message}", Toast.LENGTH_LONG).show()
                        }
                    )
                }
            }
        )
    }

    deleteSubTarget?.let { sub ->
        DeleteSubscriptionDialog(
            sub = sub,
            onDismiss = { deleteSubTarget = null },
            onConfirm = {
                scope.launch {
                    profilesStore.deleteSubscription(sub.id)
                    if (selectedFilterGroup == sub.groupId) selectedFilterGroup = null
                    deleteSubTarget = null
                    Toast.makeText(context, "Подписка удалена", Toast.LENGTH_SHORT).show()
                }
            }
        )
    }

    if (showGroupManagement) {
        GroupManagementDialog(
            groups = groups,
            subscriptionGroupIds = subscriptionGroupIds,
            profilesStore = profilesStore,
            onDismissRequest = { showGroupManagement = false },
            onExportGroup = { group ->
                showGroupManagement = false
                groupToExport = group
                exportJsonLauncher.launch("${group.name}.json")
            }
        )
    }

    if (moveToGroupTarget != null) {
        MoveToGroupDialog(
            profile = moveToGroupTarget!!,
            groups = groups,
            excludedGroupIds = subscriptionGroupIds,
            onDismissRequest = { moveToGroupTarget = null },
            onGroupSelected = { groupId ->
                val target = moveToGroupTarget!!
                scope.launch {
                    try {
                        profilesStore.saveProfile(target.copy(groupId = groupId))
                    } catch (e: Exception) {
                        Toast.makeText(context, e.message ?: "Ошибка", Toast.LENGTH_LONG).show()
                    }
                }
                moveToGroupTarget = null
            }
        )
    }

    if (deleteTarget != null) {
        val target = deleteTarget!!
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            title = {
                Text(
                    text = "Удалить профиль?",
                    fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.titleLarge
                )
            },
            text = {
                Text("Вы действительно хотите удалить профиль «${target.name}»?\n\nЭто действие нельзя будет отменить.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        val targetId = target.id
                        pendingDeletes = pendingDeletes + targetId
                        deleteTarget = null
                        scope.launch {
                            profilesStore.deleteProfile(targetId)
                            pendingDeletes = pendingDeletes - targetId
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text("Удалить", color = MaterialTheme.colorScheme.onError)
                }
            },
            dismissButton = {
                TextButton(onClick = { deleteTarget = null }) {
                    Text("Отмена")
                }
            }
        )
    }

    if (showBatchDeleteDialog) {
        AlertDialog(
            onDismissRequest = { showBatchDeleteDialog = false },
            icon = {
                Icon(
                    imageVector = Icons.Filled.DeleteSweep,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error,
                    modifier = Modifier.size(36.dp)
                )
            },
            title = {
                Text(
                    text = "Массовое удаление",
                    fontWeight = FontWeight.Bold,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center
                )
            },
            text = {
                Column(
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Вы собираетесь удалить выбранные профили в количестве: ${selectedProfileIds.size} шт.",
                        style = MaterialTheme.typography.bodyMedium,
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                        modifier = Modifier.fillMaxWidth()
                    )
                    
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.4f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Filled.Warning, contentDescription = null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(20.dp))
                            Text(
                                text = "Это действие безвозвратно удалит выбранные подключения из памяти устройства.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val idsToDelete = selectedProfileIds.toList()
                        pendingDeletes = pendingDeletes + idsToDelete.toSet()
                        showBatchDeleteDialog = false
                        multiSelectMode = false
                        selectedProfileIds = emptySet()
                        scope.launch {
                            idsToDelete.forEach { id ->
                                profilesStore.deleteProfile(id)
                            }
                            pendingDeletes = pendingDeletes - idsToDelete.toSet()
                            Toast.makeText(context, "Удалено профилей: ${idsToDelete.size}", Toast.LENGTH_SHORT).show()
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text("Удалить (${selectedProfileIds.size})", color = MaterialTheme.colorScheme.onError)
                }
            },
            dismissButton = {
                TextButton(onClick = { showBatchDeleteDialog = false }) {
                    Text("Отмена")
                }
            }
        )
    }

    if (unbindTarget != null) {
        val target = unbindTarget!!
        AlertDialog(
            onDismissRequest = { unbindTarget = null },
            title = {
                Text(
                    text = "Отвязать устройство",
                    fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.titleLarge
                )
            },
            text = {
                Text(
                    if (unbindOnlyCurrent) "Вы действительно хотите отвязать текущее устройство от этого профиля?"
                    else "Вы действительно хотите сбросить ВСЕ привязанные устройства от этого профиля?\n\nЭто освободит все лимиты подключения."
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        val androidId = android.provider.Settings.Secure.getString(context.contentResolver, android.provider.Settings.Secure.ANDROID_ID) ?: "unknown"
                        val deviceIdToSend = if (unbindOnlyCurrent) androidId else ""
                        val dtlsPort = if (savedManualPortsEnabled) savedServerDtlsPort else 56000
                        deviceStatuses[target.id] = (deviceStatuses[target.id] ?: ProfileDeviceStatus()).copy(isLoading = true)
                        scope.launch {
                            val success = sendUnbindRequest(target.peer, dtlsPort, target.password, deviceIdToSend)
                            if (success) {
                                Toast.makeText(context, if (unbindOnlyCurrent) "Устройство успешно отвязано!" else "Все привязки успешно сброшены!", Toast.LENGTH_SHORT).show()
                                val status = fetchProfileStatus(target.peer, dtlsPort, target.password, androidId)
                                if (status != null) {
                                    deviceStatuses[target.id] = status
                                } else {
                                    deviceStatuses[target.id] = ProfileDeviceStatus(isError = true)
                                }
                            } else {
                                Toast.makeText(context, "Не удалось отвязать устройства", Toast.LENGTH_SHORT).show()
                                deviceStatuses[target.id] = (deviceStatuses[target.id] ?: ProfileDeviceStatus()).copy(isLoading = false)
                            }
                        }
                        unbindTarget = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text(if (unbindOnlyCurrent) "Отвязать" else "Сбросить", color = MaterialTheme.colorScheme.onError)
                }
            },
            dismissButton = {
                TextButton(onClick = { unbindTarget = null }) {
                    Text("Отмена")
                }
            }
        )
    }

    if (scannedProfile != null) {
        val profile = scannedProfile!!
        AlertDialog(
            onDismissRequest = { scannedProfile = null },
            icon = {
                Icon(
                    imageVector = Icons.Filled.CloudDownload,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(36.dp)
                )
            },
            title = {
                Text(
                    text = "Новый профиль",
                    fontWeight = FontWeight.Bold,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center
                )
            },
            text = {
                Column(
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Добавить эту конфигурацию в список ваших подключений?",
                        style = MaterialTheme.typography.bodyMedium,
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            // Название
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Surface(
                                    shape = CircleShape,
                                    color = MaterialTheme.colorScheme.primaryContainer,
                                    modifier = Modifier.size(36.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(Icons.Filled.Badge, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimaryContainer, modifier = Modifier.size(18.dp))
                                    }
                                }
                                Spacer(Modifier.width(12.dp))
                                Column {
                                    Text("Название", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Text(profile.name, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }

                            // Сервер
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Surface(
                                    shape = CircleShape,
                                    color = MaterialTheme.colorScheme.tertiaryContainer,
                                    modifier = Modifier.size(36.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(Icons.Filled.Dns, contentDescription = null, tint = MaterialTheme.colorScheme.onTertiaryContainer, modifier = Modifier.size(18.dp))
                                    }
                                }
                                Spacer(Modifier.width(12.dp))
                                Column {
                                    Text("Адрес сервера", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    val displayPeer = if (profile.isReadOnly) {
                                        val port = profile.peer.substringAfter(":", "56000")
                                        "***.***.***.***:$port"
                                    } else profile.peer
                                    Text(displayPeer, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                                }
                            }

                            // Детали (Потоки и Хеши)
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Surface(
                                    shape = CircleShape,
                                    color = MaterialTheme.colorScheme.secondaryContainer,
                                    modifier = Modifier.size(36.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(Icons.Filled.Bolt, contentDescription = null, tint = MaterialTheme.colorScheme.onSecondaryContainer, modifier = Modifier.size(18.dp))
                                    }
                                }
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("Потоки", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Text(profile.workersPerHash.toString(), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                                }
                                
                                val hashCount = if (profile.vkHashes.isBlank()) 0 else profile.vkHashes.trim().split(",").count { it.isNotBlank() }
                                
                                Surface(
                                    shape = CircleShape,
                                    color = MaterialTheme.colorScheme.errorContainer,
                                    modifier = Modifier.size(36.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(Icons.Filled.VpnKey, contentDescription = null, tint = MaterialTheme.colorScheme.onErrorContainer, modifier = Modifier.size(18.dp))
                                    }
                                }
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("Хеши", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Text(hashCount.toString(), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                                }
                            }
                        }
                    }

                    if (profile.vkHashes.isBlank()) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.6f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Filled.Warning, contentDescription = null, tint = MaterialTheme.colorScheme.onErrorContainer, modifier = Modifier.size(20.dp))
                                Text(
                                    text = "Хеш звонка не указан. Добавьте его позже в настройках, иначе профиль может не работать.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                    lineHeight = 16.sp
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        scope.launch {
                            profilesStore.saveProfile(profile.copy(id = java.util.UUID.randomUUID().toString()))
                            Toast.makeText(context, "Профиль «${profile.name}» сохранен!", Toast.LENGTH_SHORT).show()
                            scannedProfile = null
                        }
                    },
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text("Сохранить")
                }
            },
            dismissButton = {
                TextButton(onClick = { scannedProfile = null }) {
                    Text("Отмена")
                }
            }
        )
    }

    if (scannedMultipleProfiles != null) {
        val parsed = scannedMultipleProfiles!!
        val list = parsed.profiles
        var folderNameInput by remember { mutableStateOf(parsed.suggestedName ?: "Новая группа") }
        val importBlocked = groups.find { it.name.equals(folderNameInput.trim(), ignoreCase = true) }
            ?.let { subscriptionGroupIds.contains(it.id) } == true
        AlertDialog(
            onDismissRequest = { scannedMultipleProfiles = null },
            icon = {
                Icon(
                    imageVector = Icons.Filled.Folder,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(32.dp)
                )
            },
            title = {
                Text(
                    text = "Импорт группы",
                    fontWeight = FontWeight.Bold,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center
                )
            },
            text = {
                Column(
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Найдено профилей: ${list.size}",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    if (parsed.description.isNotBlank()) {
                        Text(
                            text = parsed.description,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (parsed.trafficUsedMb > 0 || parsed.trafficLimitMb > 0) {
                        val trafficLine = buildString {
                            if (parsed.trafficUsedMb > 0) append("Трафик: ${parsed.trafficUsedMb} МБ")
                            if (parsed.trafficLimitMb > 0) {
                                if (isNotEmpty()) append(" / ")
                                append("лимит ${parsed.trafficLimitMb} МБ")
                            }
                        }
                        Text(
                            text = trafficLine,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    val existingGroup = groups.find { it.name.equals(folderNameInput.trim(), ignoreCase = true) }
                    val isSubscriptionFolder = existingGroup != null && subscriptionGroupIds.contains(existingGroup.id)
                    if (isSubscriptionFolder) {
                        Text(
                            text = "«${existingGroup!!.name}» — папка подписки. Добавлять профили вручную нельзя.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    } else if (existingGroup != null) {
                        Text(
                            text = "Папка «${existingGroup.name}» уже есть — старые профили в ней будут заменены.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                    OutlinedTextField(
                        value = folderNameInput,
                        onValueChange = { folderNameInput = it },
                        label = { Text("Название папки") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        scope.launch {
                            val finalName = folderNameInput.trim()
                            if (finalName.isEmpty()) {
                                Toast.makeText(context, "Укажите название папки", Toast.LENGTH_SHORT).show()
                                return@launch
                            }
                            val targetGroup = groups.find { it.name.equals(finalName, ignoreCase = true) }
                            if (targetGroup != null && subscriptionGroupIds.contains(targetGroup.id)) {
                                Toast.makeText(context, "«$finalName» — подписка, импорт запрещён", Toast.LENGTH_LONG).show()
                                return@launch
                            }
                            try {
                                profilesStore.importProfilesToGroup(finalName, list)
                            } catch (e: Exception) {
                                Toast.makeText(context, e.message ?: "Ошибка импорта", Toast.LENGTH_LONG).show()
                                return@launch
                            }
                            val replaced = groups.any { it.name.equals(finalName, ignoreCase = true) }
                            Toast.makeText(
                                context,
                                if (replaced) "Папка «$finalName» заменена (${list.size} проф.)"
                                else "Импортировано профилей: ${list.size}",
                                Toast.LENGTH_SHORT
                            ).show()
                            scannedMultipleProfiles = null
                        }
                    },
                    enabled = !importBlocked,
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text("Импортировать")
                }
            },
            dismissButton = {
                TextButton(onClick = { scannedMultipleProfiles = null }) {
                    Text("Отмена")
                }
            }
        )
    }

    if (showFormatsInfoDialog) {
        AlertDialog(
            onDismissRequest = { showFormatsInfoDialog = false },
            title = {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Info,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(24.dp)
                    )
                    Text(
                        "Поддерживаемые форматы",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                    )
                }
            },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Text(
                        "RTpTUN автоматически считывает и импортирует настройки из ссылок, файлов и QR-кодов.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    // 1. URI ссылки
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("1. Ссылки / QR-коды", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                "rtptun://config?peer=IP:порт&pass=пароль&workers=потоки&port=локальный_порт&name=имя&hashes=vk_хеши",
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.padding(12.dp).horizontalScroll(rememberScrollState()),
                                fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace,
                                maxLines = 1
                            )
                        }
                    }

                    // 2. Файлы
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("2. Файлы конфигурации", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                        Text(
                            "Могут иметь любое расширение. Внутри должна быть конфигурация в виде URI-ссылки или JSON-структуры.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    // 3. JSON структура
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("3. JSON структура", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                        Text(
                            "Поддерживаются как стандартные ключи, так и альтернативные (pass, vkHashes, workersPerHash, listenPort):",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                "{\n" +
                                "  \"name\": \"Имя профиля\",\n" +
                                "  \"peer\": \"IP_сервера\",\n" +
                                "  \"password\": \"пароль\",\n" +
                                "  \"hashes\": \"vk_хеши\",\n" +
                                "  \"workers\": 9,\n" +
                                "  \"port\": 9000\n" +
                                "}",
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.padding(12.dp).horizontalScroll(rememberScrollState()),
                                fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace
                            )
                        }
                    }

                    // 4. Группы / подписки
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("4. Подписки", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                        Text(
                            "JSON на HTTPS: subscriptionName, description, trafficUsedMb, trafficLimitMb, profiles[]. Добавление: + → Подписка.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                "{\n" +
                                "  \"subscriptionName\": \"Моя группа\",\n" +
                                "  \"description\": \"Описание для пользователя\",\n" +
                                "  \"trafficUsedMb\": 512.5,\n" +
                                "  \"trafficLimitMb\": 10240,\n" +
                                "  \"updatedAt\": \"2026-06-24\",\n" +
                                "  \"profiles\": [\n" +
                                "    { \"name\": \"Сервер 1\", \"peer\": \"IP:56000\", \"password\": \"...\" }\n" +
                                "  ]\n" +
                                "}",
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.padding(12.dp).horizontalScroll(rememberScrollState()),
                                fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showFormatsInfoDialog = false }) {
                    Text("Понятно", fontWeight = FontWeight.Bold)
                }
            },
            shape = RoundedCornerShape(28.dp),
            properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = true)
        )
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 88.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
        if (multiSelectMode) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.secondaryContainer
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        "Выбрано: ${selectedProfileIds.size}",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        TextButton(onClick = {
                            selectedProfileIds = if (selectedProfileIds.size == visibleProfiles.size) emptySet() else visibleProfiles.map { it.id }.toSet()
                        }) {
                            Text(if (selectedProfileIds.size == visibleProfiles.size) "Снять" else "Все", fontWeight = FontWeight.Bold)
                        }
                        IconButton(
                            onClick = { if (selectedProfileIds.isNotEmpty()) showBatchDeleteDialog = true },
                            enabled = selectedProfileIds.isNotEmpty()
                        ) {
                            Icon(Icons.Default.Delete, contentDescription = "Удалить выбранные", tint = MaterialTheme.colorScheme.error)
                        }
                        IconButton(onClick = {
                            multiSelectMode = false
                            selectedProfileIds = emptySet()
                        }) {
                            Icon(Icons.Default.Close, contentDescription = "Выйти из мультивыбора")
                        }
                    }
                }
            }
        } else {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Text(
                        text = "Профили",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    IconButton(
                        onClick = { showFormatsInfoDialog = true },
                        modifier = Modifier.size(24.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Info,
                            contentDescription = "Справка",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(0.dp)) {
                    IconButton(
                        onClick = {
                            multiSelectMode = true
                            selectedProfileIds = emptySet()
                        }
                    ) {
                        Icon(
                            imageVector = Icons.Default.Checklist,
                            contentDescription = "Мультивыбор для удаления",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }

                    IconButton(
                        onClick = { pingAllProfiles(profiles) }
                    ) {
                        Icon(
                            imageVector = Icons.Filled.SignalCellularAlt,
                            contentDescription = "Проверить пинг",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }

                    IconButton(
                        onClick = {
                            scope.launch { settingsStore.saveSortProfilesByPing(!sortByPing) }
                        },
                        modifier = Modifier.background(
                            color = if (sortByPing) MaterialTheme.colorScheme.primaryContainer else Color.Transparent,
                            shape = androidx.compose.foundation.shape.CircleShape
                        )
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Sort,
                            contentDescription = "Сортировать по пингу",
                            tint = if (sortByPing) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Box {
                    IconButton(
                        onClick = { showMoreMenu = true }
                    ) {
                        Icon(
                            imageVector = Icons.Filled.MoreVert,
                            contentDescription = "Дополнительно",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    DropdownMenu(
                        expanded = showMoreMenu,
                        onDismissRequest = { showMoreMenu = false }
                    ) {
                        DropdownMenuItem(
                            text = { Text("Управление папками") },
                            leadingIcon = {
                                Icon(
                                    Icons.Filled.Folder,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            },
                            onClick = {
                                showGroupManagement = true
                                showMoreMenu = false
                            }
                        )
                        


                        DropdownMenuItem(
                            text = { Text("Экспорт всех профилей (ZIP)") },
                            onClick = {
                                showMoreMenu = false
                                exportZipLauncher.launch("rtptun_profiles_export.zip")
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Импорт профилей (ZIP)") },
                            onClick = {
                                showMoreMenu = false
                                importZipLauncher.launch("application/zip")
                            }
                        )
                    }
                }
            }
        }

        // Быстрые действия импорта и создания
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Button(
                onClick = { importFromClipboard() },
                modifier = Modifier.weight(1f).height(42.dp),
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                shape = RoundedCornerShape(14.dp),
                contentPadding = PaddingValues(horizontal = 6.dp)
            ) {
                Icon(Icons.Default.ContentCopy, null, modifier = Modifier.size(15.dp), tint = MaterialTheme.colorScheme.onPrimaryContainer)
                Spacer(Modifier.width(4.dp))
                Text(
                    "Из буфера",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    maxLines = 1
                )
            }

            OutlinedButton(
                onClick = { filePickerLauncher.launch("*/*") },
                modifier = Modifier.weight(1f).height(42.dp),
                shape = RoundedCornerShape(14.dp),
                contentPadding = PaddingValues(horizontal = 6.dp)
            ) {
                Icon(Icons.Filled.Folder, null, modifier = Modifier.size(15.dp))
                Spacer(Modifier.width(4.dp))
                Text(
                    "Из файла",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1
                )
            }

            Button(
                onClick = { openEditor(null) },
                modifier = Modifier.weight(1f).height(42.dp),
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                shape = RoundedCornerShape(14.dp),
                contentPadding = PaddingValues(horizontal = 6.dp)
            ) {
                Icon(Icons.Filled.Add, null, modifier = Modifier.size(15.dp))
                Spacer(Modifier.width(4.dp))
                Text(
                    "Новый",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1
                )
            }
        }

        // Чипы фильтрации по папкам и категориям
        val hasGroupChips = groups.isNotEmpty() || subscriptions.isNotEmpty()
        if (hasGroupChips) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                FilterChip(
                    selected = selectedFilterGroup == null,
                    onClick = { selectedFilterGroup = null },
                    label = { Text("Все") },
                    leadingIcon = if (selectedFilterGroup == null) {
                        { Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp)) }
                    } else null
                )

                FilterChip(
                    selected = selectedFilterGroup == "local",
                    onClick = { selectedFilterGroup = "local" },
                    label = { Text("📱 Локальные") },
                    leadingIcon = if (selectedFilterGroup == "local") {
                        { Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp)) }
                    } else null
                )

                groups.forEach { group ->
                    val isSub = subscriptionGroupIds.contains(group.id)
                    FilterChip(
                        selected = selectedFilterGroup == group.id,
                        onClick = {
                            selectedFilterGroup = if (selectedFilterGroup == group.id) null else group.id
                        },
                        label = { Text(group.name) },
                        leadingIcon = {
                            Icon(
                                if (isSub) Icons.Filled.RssFeed else Icons.Filled.Folder,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    )
                }
            }
        }

        if (visibleSubscriptions.isNotEmpty()) {
            Text(
                "Источники и подписки",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(top = 4.dp)
            )

            visibleSubscriptions.forEach { sub ->
                SubscriptionInfoCard(
                    sub = sub,
                    isRefreshing = refreshingSubId == sub.id,
                    isProfilesHidden = collapsedGroupIds.contains(sub.groupId),
                    onToggleHideProfiles = {
                        collapsedGroupIds = if (collapsedGroupIds.contains(sub.groupId)) {
                            collapsedGroupIds - sub.groupId
                        } else {
                            collapsedGroupIds + sub.groupId
                        }
                    },
                    onRefresh = {
                        refreshingSubId = sub.id
                        scope.launch {
                            val result = profilesStore.refreshSubscription(sub.id)
                            refreshingSubId = null
                            result.fold(
                                onSuccess = { count ->
                                    Toast.makeText(context, "Обновлено профилей: $count", Toast.LENGTH_SHORT).show()
                                },
                                onFailure = { e ->
                                    Toast.makeText(context, "Ошибка: ${e.message}", Toast.LENGTH_LONG).show()
                                }
                            )
                        }
                    },
                    onEditSub = { name, url ->
                        scope.launch {
                            profilesStore.saveSubscription(sub.copy(name = name, url = url))
                            Toast.makeText(context, "Подписка обновлена!", Toast.LENGTH_SHORT).show()
                        }
                    },
                    onDelete = { deleteSubTarget = sub }
                )
            }
        }

        if (isLoadingData) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 48.dp, horizontal = 16.dp),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
            }
        } else if (profiles.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 48.dp, horizontal = 16.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Folder,
                        contentDescription = null,
                        modifier = Modifier.size(64.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                    )
                    Text(
                        text = "Пока нет сохранённых профилей",

                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center
                    )
                    Text(
                        text = "Нажмите + внизу экрана, чтобы добавить профиль",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center
                    )
                }
            }
        } else if (visibleProfiles.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(32.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = if (isSubscriptionFilter) {
                        "Профилей пока нет. Нажмите обновить на карточке подписки."
                    } else {
                        "Папка пуста"
                    },
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center
                )
            }
        } else {
            val hasLocalAndSub = selectedFilterGroup == null && draggingList.any { it.groupId.isBlank() } && draggingList.any { it.groupId.isNotBlank() }
            val firstLocalId = if (hasLocalAndSub) draggingList.firstOrNull { it.groupId.isBlank() }?.id else null
            val firstSubId = if (hasLocalAndSub) draggingList.firstOrNull { it.groupId.isNotBlank() }?.id else null

            draggingList.forEachIndexed { index, profile ->
                if (hasLocalAndSub && profile.id == firstLocalId) {
                    Text(
                        text = "📱 Локальные профили",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(top = 8.dp, bottom = 4.dp)
                    )
                }
                if (hasLocalAndSub && profile.id == firstSubId) {
                    Spacer(Modifier.height(12.dp))
                    Text(
                        text = "📡 Из подписок и групп",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(top = 8.dp, bottom = 4.dp)
                    )
                }

                androidx.compose.runtime.key(profile.id) {
                    val isActive = profile.id == currentProfileId
                    val effectiveHashes = if (profile.useGlobalHashes) globalHashes.ifEmpty { profile.vkHashes } else profile.vkHashes
                    val hasIssue = effectiveHashes.isBlank() || profile.password.isBlank()

                    AppSectionCard(
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                        border = if (isActive) BorderStroke(2.dp, MaterialTheme.colorScheme.primary)
                        else if (hasIssue) BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.5f))
                        else null,
                        color = if (hasIssue) MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.05f)
                        else null,
                        shadowElevation = if (isActive || hasIssue) 0.dp else null,
                        tonalElevation = if (isActive || hasIssue) 0.dp else null,
                        modifier = Modifier.combinedClickable(
                            onClick = {
                                if (multiSelectMode) {
                                    selectedProfileIds = if (selectedProfileIds.contains(profile.id)) selectedProfileIds - profile.id else selectedProfileIds + profile.id
                                } else {
                                    scope.launch {
                                        profilesStore.applyProfile(context = context, id = profile.id)
                                        Toast.makeText(context, "Применено", Toast.LENGTH_SHORT).show()
                                        onProfileApplied()
                                    }
                                }
                            },
                            onLongClick = {
                                if (!multiSelectMode) {
                                    multiSelectMode = true
                                    selectedProfileIds = setOf(profile.id)
                                } else {
                                    selectedProfileIds = if (selectedProfileIds.contains(profile.id)) selectedProfileIds - profile.id else selectedProfileIds + profile.id
                                }
                            }
                        )
                    ) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.Top
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    if (multiSelectMode) {
                                        Checkbox(
                                            checked = selectedProfileIds.contains(profile.id),
                                            onCheckedChange = { checked ->
                                                selectedProfileIds = if (checked) selectedProfileIds + profile.id else selectedProfileIds - profile.id
                                            }
                                        )
                                    }
                                    com.wdtt.client.CountryFlagBadge(peer = profile.peer, name = profile.name)
                                    val flag = getCountryFlag(profile.name)
                                    val displayName = if (flag.isNotEmpty()) "$flag ${profile.name}" else profile.name
                                    Text(
                                        text = displayName,
                                        style = MaterialTheme.typography.titleMedium.copy(
                                            platformStyle = PlatformTextStyle(includeFontPadding = false)
                                        ),
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 2,
                                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f, fill = false).basicMarquee()
                                    )
                                    if (profile.isReadOnly || profile.groupId.isNotBlank()) {
                                        Icon(
                                            imageVector = Icons.Default.Lock,
                                            contentDescription = "Защищенный профиль",
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(14.dp)
                                        )
                                    }
                                }
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = obfuscatePeer(profile.peer, profile.isReadOnly || profile.groupId.isNotBlank()),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f, fill = false)
                                    )
                                    val pingMs = pingResults[profile.id]
                                    if (pingMs != null) {
                                        val color = when {
                                            pingMs < 0 -> MaterialTheme.colorScheme.error
                                            pingMs < 700 -> Color(0xFF4CAF50)
                                            pingMs < 1000 -> Color(0xFFFFA000)
                                            else -> MaterialTheme.colorScheme.error
                                        }
                                        Box(modifier = Modifier.size(6.dp).clip(androidx.compose.foundation.shape.CircleShape).background(color))
                                        Text(
                                            text = if (pingMs < 0) "Ошибка" else "${pingMs} мс",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = color,
                                            maxLines = 1,
                                            softWrap = false
                                        )
                                    }
                                }

                                val status = deviceStatuses[profile.id]
                                if (status != null && !status.isError && !profile.password.isBlank() && !profile.peer.isBlank()) {
                                    Spacer(Modifier.height(8.dp))
                                    Column(
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        if (status.isLoading) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                CircularProgressIndicator(
                                                    modifier = Modifier.size(10.dp),
                                                    strokeWidth = 1.dp,
                                                    color = MaterialTheme.colorScheme.primary
                                                )
                                                Text(
                                                    "Загрузка статуса...",
                                                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp),
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                        } else {
                                            val isExpired = status.expiresAt > 0L && System.currentTimeMillis() > status.expiresAt * 1000L
                                            if (isExpired) {
                                                Text(
                                                    "⏰ Пароль истёк",
                                                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp, fontWeight = FontWeight.Bold),
                                                    color = MaterialTheme.colorScheme.error
                                                )
                                            } else {
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                                ) {
                                                    val isFull = status.boundDevices >= status.maxDevices && !status.isCurrentBound
                                                    Surface(
                                                        shape = RoundedCornerShape(6.dp),
                                                        color = if (isFull) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.4f),
                                                        contentColor = if (isFull) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onSecondaryContainer
                                                    ) {
                                                        Text(
                                                            text = "Устройства: ${status.boundDevices} из ${status.maxDevices}",
                                                            style = MaterialTheme.typography.labelSmall,
                                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                        )
                                                    }
                                                    if (status.boundDevices > 0 && status.isCurrentBound) {
                                                        Box(
                                                            modifier = Modifier
                                                                .size(20.dp)
                                                                .clip(androidx.compose.foundation.shape.CircleShape)
                                                                .background(MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.2f))
                                                                .clickable {
                                                                    unbindOnlyCurrent = true
                                                                    unbindTarget = profile
                                                                },
                                                            contentAlignment = Alignment.Center
                                                        ) {
                                                            Icon(
                                                                imageVector = Icons.Filled.Delete,
                                                                contentDescription = "Отвязать это устройство",
                                                                tint = MaterialTheme.colorScheme.error,
                                                                modifier = Modifier.size(12.dp)
                                                            )
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                            
                            Spacer(Modifier.width(8.dp))
                            
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                androidx.compose.material3.FilledIconButton(
                                    onClick = { pingProfile(profile) },
                                    modifier = Modifier.size(28.dp),
                                    colors = androidx.compose.material3.IconButtonDefaults.filledIconButtonColors(
                                        containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                                        contentColor = MaterialTheme.colorScheme.primary
                                    ),
                                    enabled = pingingState[profile.id] != true
                                ) {
                                    if (pingingState[profile.id] == true) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(14.dp),
                                            strokeWidth = 1.5.dp,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    } else {
                                        Icon(
                                            imageVector = Icons.Filled.SignalCellularAlt,
                                            contentDescription = "Проверить пинг",
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }

                                Spacer(Modifier.width(8.dp))

                                androidx.compose.material3.FilledIconButton(
                                    onClick = { showExportSheet = profile },
                                    modifier = Modifier.size(28.dp),
                                    colors = androidx.compose.material3.IconButtonDefaults.filledIconButtonColors(
                                        containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                                        contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                ) {
                                    Icon(
                                        Icons.Filled.Share,
                                        contentDescription = "Поделиться",
                                        modifier = Modifier.size(16.dp)
                                    )
                                }

                                Spacer(Modifier.width(8.dp))

                                androidx.compose.material3.FilledIconButton(
                                    onClick = { openEditor(profile) },
                                    modifier = Modifier.size(28.dp),
                                    colors = androidx.compose.material3.IconButtonDefaults.filledIconButtonColors(
                                        containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                                        contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                ) {
                                    Icon(
                                        Icons.Filled.Edit,
                                        contentDescription = if (profile.isReadOnly || profile.groupId.isNotBlank()) "Изменить хеши" else "Изменить",
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }

                        if (hasIssue) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                val warnings = mutableListOf<String>()
                                if (effectiveHashes.isBlank()) warnings.add("хеш не указан")
                                if (profile.password.isBlank()) warnings.add("пароль не указан")
                                Surface(
                                    color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.5f),
                                    shape = RoundedCornerShape(8.dp)
                                ) {
                                    Text(
                                        text = "⚠️ " + warnings.joinToString(", ").replaceFirstChar { it.uppercase() },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.error,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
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
        
    SnackbarHost(hostState = snackbarHostState, modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 92.dp))

    if (!isSubscriptionFilter) {
        FloatingActionButton(
            onClick = { showCreateSheet = true },
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(16.dp),
            containerColor = MaterialTheme.colorScheme.primary
        ) {
            Icon(Icons.Filled.Add, contentDescription = "Добавить")
        }
    }



    if (showCreateSheet) {
        ModalBottomSheet(
            onDismissRequest = { showCreateSheet = false },
            sheetState = sheetState,
            containerColor = MaterialTheme.colorScheme.surface,
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 32.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "Импорт и Создание профилей",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(bottom = 4.dp)
                )

                // 1. Вставить из буфера обмена (Главная акцентная карточка)
                Surface(
                    onClick = {
                        showCreateSheet = false
                        try {
                            val clipboard = context.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
                            val clipData = clipboard.primaryClip
                            if (clipData != null && clipData.itemCount > 0) {
                                val text = clipData.getItemAt(0).text?.toString()?.trim() ?: ""
                                
                                if ((text.startsWith("http://", ignoreCase = true) || text.startsWith("https://", ignoreCase = true)) &&
                                    !text.contains("rtptun://config", ignoreCase = true)
                                ) {
                                    savingSubscription = true
                                    Toast.makeText(context, "Загрузка подписки по ссылке...", Toast.LENGTH_SHORT).show()
                                    scope.launch {
                                        val result = profilesStore.addSubscription(text)
                                        savingSubscription = false
                                        result.fold(
                                            onSuccess = { sub ->
                                                Toast.makeText(context, "Подписка «${sub.name}» добавлена ✓", Toast.LENGTH_SHORT).show()
                                                selectedFilterGroup = sub.groupId
                                            },
                                            onFailure = { e ->
                                                val parsed = parseMultipleConfigs(text)
                                                if (parsed != null) {
                                                    if (parsed.profiles.size == 1) {
                                                        scannedProfile = parsed.profiles.first()
                                                    } else {
                                                        scannedMultipleProfiles = parsed
                                                    }
                                                    Toast.makeText(context, "Конфигурация успешно распознана", Toast.LENGTH_SHORT).show()
                                                } else {
                                                    Toast.makeText(context, "Ошибка добавления подписки: ${e.message}", Toast.LENGTH_LONG).show()
                                                }
                                            }
                                        )
                                    }
                                } else {
                                    val parsed = parseMultipleConfigs(text)
                                    if (parsed != null) {
                                        if (parsed.profiles.size == 1) {
                                            scannedProfile = parsed.profiles.first()
                                        } else {
                                            scannedMultipleProfiles = parsed
                                        }
                                        Toast.makeText(context, "Конфигурация успешно распознана!", Toast.LENGTH_SHORT).show()
                                    } else {
                                        Toast.makeText(context, "В буфере обмена нет подходящей конфигурации", Toast.LENGTH_LONG).show()
                                    }
                                }
                            } else {
                                Toast.makeText(context, "Буфер обмена пуст", Toast.LENGTH_SHORT).show()
                            }
                        } catch (e: Exception) {
                            Toast.makeText(context, "Не удалось прочитать буфер: ${e.message}", Toast.LENGTH_SHORT).show()
                        }
                    },
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Icon(Icons.Filled.ContentCopy, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(24.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Вставить из буфера", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                            Text("Авто-импорт ключей, Base64 XOR и ссылок", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }

                // 2. Подписка по URL
                Surface(
                    onClick = {
                        showCreateSheet = false
                        showAddSubscriptionDialog = true
                    },
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Icon(Icons.Filled.RssFeed, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(22.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Подписка по URL", style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface)
                            Text("Профили по HTTP/HTTPS адресу на сервере", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }

                // 3. Из файла
                Surface(
                    onClick = {
                        showCreateSheet = false
                        filePickerLauncher.launch("*/*")
                    },
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Icon(Icons.Filled.FileOpen, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(22.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Из файла", style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface)
                            Text("Выбрать файл конфигурации (.conf, .json)", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }

                // 4. Сканировать QR-код
                Surface(
                    onClick = {
                        showCreateSheet = false
                        try {
                            val activity = run {
                                val currentAct = com.wdtt.client.MainActivity.currentActivity
                                if (currentAct != null) return@run currentAct
                                var c = context
                                while (c is android.content.ContextWrapper) {
                                    if (c is android.app.Activity) return@run c
                                    c = c.baseContext
                                }
                                context
                            }
                            val scanner = com.google.mlkit.vision.codescanner.GmsBarcodeScanning.getClient(activity)
                            scanner.startScan()
                                .addOnSuccessListener { barcode ->
                                    val rawText = barcode.rawValue ?: ""
                                    val parsed = parseMultipleConfigs(rawText)
                                    if (parsed != null) {
                                        if (parsed.profiles.size == 1) {
                                            scannedProfile = parsed.profiles.first()
                                        } else {
                                            scannedMultipleProfiles = parsed
                                        }
                                    } else {
                                        Toast.makeText(context, "Неверный формат QR-кода", Toast.LENGTH_LONG).show()
                                    }
                                }
                                .addOnFailureListener { e ->
                                    Toast.makeText(context, "Ошибка сканирования: ${e.message}", Toast.LENGTH_SHORT).show()
                                }
                        } catch (e: Exception) {
                            val msg = e.message ?: "неизвестная ошибка"
                            if (msg.contains("null", ignoreCase = true) || msg.contains("NullPointerException", ignoreCase = true)) {
                                Toast.makeText(context, "Не удалось запустить сканер: отсутствует Google Play Services", Toast.LENGTH_LONG).show()
                            } else {
                                Toast.makeText(context, "Не удалось запустить сканер: $msg", Toast.LENGTH_SHORT).show()
                            }
                        }
                    },
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Icon(Icons.Filled.QrCodeScanner, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(22.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Сканировать QR-код", style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface)
                            Text("Считать профиль с другого экрана", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }

                // 5. Вручную
                Surface(
                    onClick = {
                        showCreateSheet = false
                        openEditor()
                    },
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(22.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Создать вручную", style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface)
                            Text("Настроить новый профиль с нуля", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
    }

    showExportSheet?.let { profile ->
        val exportDtlsPort = if (savedManualPortsEnabled) savedServerDtlsPort else 56000
        ExportProfileSheet(
            profile = profile,
            serverDtlsPort = exportDtlsPort,
            onDismissRequest = { showExportSheet = null }
        )
    }
}
}


private fun parseQrConfig(rawText: String): ConnectionProfile? {
    val trimmed = rawText.trim()
    if (trimmed.isEmpty()) return null

    // 0. Оригинальный двоеточный формат: wdtt://, qwdtt://, ptvb://
    if (trimmed.startsWith("wdtt://") || trimmed.startsWith("qwdtt://") || trimmed.startsWith("ptvb://")) {
        try {
            val schemePrefix = trimmed.substringBefore("://") + "://"
            val parts = trimmed.removePrefix(schemePrefix).split(":")
            if (parts.size >= 5) {
                val ip = parts[0]
                val dtlsPort = parts[1]
                val localPort = parts.getOrNull(3)?.toIntOrNull() ?: 9000
                val pass = parts[4]
                val hash = parts.drop(5).joinToString(":")
                return ConnectionProfile(
                    id = UUID.randomUUID().toString(),
                    name = "Сервер $ip",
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

    // 1. URI config схемы: ptvb://, wdtt://, qwdtt://
    if (trimmed.startsWith("ptvb://config") || trimmed.startsWith("ptvb:config") ||
        trimmed.startsWith("wdtt://config") || trimmed.startsWith("wdtt:config") ||
        trimmed.startsWith("qwdtt://config") || trimmed.startsWith("qwdtt:config")) {
        try {
            val normalized = trimmed
                .replace("ptvb:config", "ptvb://config")
                .replace("wdtt:config", "wdtt://config")
                .replace("qwdtt:config", "qwdtt://config")
            val uri = android.net.Uri.parse(normalized)
            val name = uri.getQueryParameter("name") ?: "Импортированный профиль"
            val peerRaw = uri.getQueryParameter("peer") ?: return null
            val dtlsPortParam = uri.getQueryParameter("dtls_port") ?: uri.getQueryParameter("server_port")
            val peer = if (dtlsPortParam != null) {
                PeerAddress.ensurePort(peerRaw, dtlsPortParam.toIntOrNull()?.coerceIn(1, 65535) ?: 56000)
            } else {
                peerRaw
            }
            val hashes = uri.getQueryParameter("hashes") ?: ""
            val workers = uri.getQueryParameter("workers")?.toIntOrNull() ?: 18
            val port = uri.getQueryParameter("port")?.toIntOrNull() ?: 9000
            val pass = uri.getQueryParameter("pass") ?: ""
            return ConnectionProfile(
                id = UUID.randomUUID().toString(),
                name = name,
                peer = peer,
                vkHashes = hashes,
                workersPerHash = workers,
                listenPort = port,
                password = pass,
                useGlobalHashes = hashes.isBlank()
            )
        } catch (_: Exception) {}
    }

    // 2. JSON (raw или base64)
    var jsonStr = trimmed
    if (!trimmed.startsWith("{")) {
        try {
            val decodedBytes = android.util.Base64.decode(trimmed, android.util.Base64.DEFAULT)
            jsonStr = String(decodedBytes, Charsets.UTF_8).trim()
        } catch (_: Exception) {}
    }

    if (jsonStr.startsWith("{")) {
        try {
            val jsonObj = JSONObject(jsonStr)
            val name = jsonObj.optString("name", "Импортированный профиль")
            val peer = jsonObj.getString("peer")
            val hashes = jsonObj.optString("hashes", jsonObj.optString("vkHashes", ""))
            val workers = jsonObj.optInt("workers", jsonObj.optInt("workersPerHash", 18))
            val port = jsonObj.optInt("port", jsonObj.optInt("listenPort", 9000))
            val pass = jsonObj.optString("password", jsonObj.optString("pass", ""))
            return ConnectionProfile(
                id = UUID.randomUUID().toString(),
                name = name,
                peer = peer,
                vkHashes = hashes,
                workersPerHash = workers,
                listenPort = port,
                password = pass,
                useGlobalHashes = hashes.isBlank()
            )
        } catch (_: Exception) {}
    }

    return null
}

private data class ParsedSubscription(
    val profiles: List<ConnectionProfile>,
    val suggestedName: String? = null,
    val description: String = "",
    val trafficUsedMb: Double = 0.0,
    val trafficLimitMb: Double = 0.0,
    val updatedAt: String = ""
)

private fun parseMultipleConfigs(rawText: String): ParsedSubscription? {
    val parsed = com.wdtt.client.SubscriptionImport.parsePayload(rawText) ?: run {
        val single = parseQrConfig(rawText) ?: return null
        return ParsedSubscription(profiles = listOf(single), suggestedName = single.name)
    }
    return ParsedSubscription(
        profiles = parsed.profiles,
        suggestedName = parsed.subscriptionName,
        description = parsed.description,
        trafficUsedMb = parsed.trafficUsedMb,
        trafficLimitMb = parsed.trafficLimitMb,
        updatedAt = parsed.updatedAt
    )
}

// ==================== Profile Device Management API Client ====================

data class ProfileDeviceStatus(
    val maxDevices: Int = 1,
    val boundDevices: Int = 0,
    val activeDevices: Int = 0,
    val isCurrentBound: Boolean = false,
    val expiresAt: Long = 0L,
    val isError: Boolean = false,
    val isLoading: Boolean = false
)

private suspend fun fetchProfileStatus(
    peer: String,
    dtlsPort: Int,
    password: String,
    deviceId: String
): ProfileDeviceStatus? = withContext(Dispatchers.IO) {
	var conn: HttpURLConnection? = null
	try {
		val endpoint = "http://${PeerAddress.httpEndpoint(peer, dtlsPort)}"
		val nonce = requestProfileChallenge(endpoint) ?: return@withContext null
		val url = URL("$endpoint/api/profile/status")
		conn = url.openConnection() as HttpURLConnection
		conn.requestMethod = "POST"
		conn.connectTimeout = 4000
		conn.readTimeout = 4000
		conn.useCaches = false
		conn.doOutput = true
		conn.setRequestProperty("Content-Type", "application/x-www-form-urlencoded")
		conn.setRequestProperty("Accept", "application/json")
		val postData = profileProofBody("status", password, deviceId, nonce)
		conn.outputStream.use { it.write(postData.toByteArray(Charsets.UTF_8)) }

        val responseCode = conn.responseCode
        if (responseCode == 200) {
            val text = conn.inputStream.bufferedReader().use { it.readText() }
            val json = JSONObject(text)
            ProfileDeviceStatus(
                maxDevices = json.optInt("max_devices", 1),
                boundDevices = json.optInt("bound_devices", 0),
                activeDevices = json.optInt("active_devices", 0),
                isCurrentBound = json.optBoolean("is_current_bound", false),
                expiresAt = json.optLong("expires_at", 0L)
            )
        } else {
            null
        }
    } catch (e: Exception) {
        e.printStackTrace()
        null
    } finally {
        conn?.disconnect()
    }
}

private suspend fun sendUnbindRequest(
    peer: String,
    dtlsPort: Int,
    password: String,
    deviceId: String
): Boolean = withContext(Dispatchers.IO) {
    var conn: HttpURLConnection? = null
	try {
		val endpoint = "http://${PeerAddress.httpEndpoint(peer, dtlsPort)}"
		val nonce = requestProfileChallenge(endpoint) ?: return@withContext false
		val url = URL("$endpoint/api/profile/unbind")
        conn = url.openConnection() as HttpURLConnection
        conn.requestMethod = "POST"
        conn.connectTimeout = 4000
        conn.readTimeout = 4000
        conn.doOutput = true
        conn.setRequestProperty("Content-Type", "application/x-www-form-urlencoded")

		val postData = profileProofBody("unbind", password, deviceId, nonce)
        conn.outputStream.use { os ->
            os.write(postData.toByteArray(Charsets.UTF_8))
        }

        val responseCode = conn.responseCode
        responseCode == 200
    } catch (e: Exception) {
        e.printStackTrace()
        false
    } finally {
        conn?.disconnect()
	}
}

private fun requestProfileChallenge(endpoint: String): String? {
	var conn: HttpURLConnection? = null
	return try {
		conn = URL("$endpoint/api/profile/challenge").openConnection() as HttpURLConnection
		conn.requestMethod = "POST"
		conn.connectTimeout = 4000
		conn.readTimeout = 4000
		conn.doOutput = true
		conn.outputStream.use { it.write(ByteArray(0)) }
		if (conn.responseCode != 200) null
		else JSONObject(conn.inputStream.bufferedReader().use { it.readText() }).optString("nonce").takeIf { it.isNotBlank() }
	} catch (_: Exception) {
		null
	} finally {
		conn?.disconnect()
	}
}

private fun profileProofBody(action: String, password: String, deviceId: String, nonce: String): String {
	val idHash = MessageDigest.getInstance("SHA-256")
		.digest(("WDTT-PROFILE-ID-v1\u0000" + password).toByteArray(Charsets.UTF_8))
	val keyId = idHash.joinToString("") { "%02x".format(it.toInt() and 0xff) }
	val mac = Mac.getInstance("HmacSHA256")
	mac.init(SecretKeySpec(password.toByteArray(Charsets.UTF_8), "HmacSHA256"))
	val proof = mac.doFinal("$action\n$deviceId\n$nonce".toByteArray(Charsets.UTF_8))
		.joinToString("") { "%02x".format(it.toInt() and 0xff) }
	return "device_id=${URLEncoder.encode(deviceId, "UTF-8")}" +
		"&nonce=${URLEncoder.encode(nonce, "UTF-8")}" +
		"&key_id=$keyId&proof=$proof"
}

fun getCountryFlag(profileName: String): String {
    val name = profileName.lowercase()
    return when {
        name.contains("герман") || name.contains("germany") -> "🇩🇪"
        name.contains("финлянд") || name.contains("finland") -> "🇫🇮"
        name.contains("нидерланд") || name.contains("netherlands") -> "🇳🇱"
        name.contains("сша") || name.contains("usa") || name.contains("америк") -> "🇺🇸"
        name.contains("росси") || name.contains("russia") || name.contains("рф") -> "🇷🇺"
        name.contains("франци") || name.contains("france") -> "🇫🇷"
        name.contains("швеци") || name.contains("sweden") -> "🇸🇪"
        name.contains("англи") || name.contains("великобритани") || name.contains("uk") -> "🇬🇧"
        name.contains("польш") || name.contains("poland") -> "🇵🇱"
        name.contains("турци") || name.contains("turkey") -> "🇹🇷"
        name.contains("канад") || name.contains("canada") -> "🇨🇦"
        name.contains("япони") || name.contains("japan") -> "🇯🇵"
        name.contains("украин") || name.contains("ukraine") -> "🇺🇦"
        name.contains("казахстан") || name.contains("kazakhstan") -> "🇰🇿"
        name.contains("испани") || name.contains("spain") -> "🇪🇸"
        name.contains("итали") || name.contains("italy") -> "🇮🇹"
        else -> ""
    }
}

private fun obfuscatePeer(peer: String, isReadOnly: Boolean = false): String {
    if (isReadOnly) {
        val host = PeerAddress.host(peer)
        val port = PeerAddress.port(peer) ?: 56000
        val parts = host.split('.')
        if (parts.size == 4) {
            return "🔒 ${parts[0]}.***.***.${parts[3]}:$port"
        }
        return "🔒 Защищенный сервер (IP скрыт)"
    }
    val ipv4Regex = Regex("^(\\d{1,3}\\.\\d{1,3}\\.)\\d{1,3}\\.\\d{1,3}(:\\d+)?$")
    if (ipv4Regex.matches(peer)) {
        return ipv4Regex.replace(peer, "$1***.***$2")
    }
    return peer
}
