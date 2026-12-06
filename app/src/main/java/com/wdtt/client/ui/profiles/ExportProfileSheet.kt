// ##################################################
// FILE: ExportProfileSheet.kt
// FULL PATH: app/src/main/java/com/wdtt/client/ui/profiles/ExportProfileSheet.kt
// ##################################################

package com.wdtt.client.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.graphics.Bitmap
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Save
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import com.wdtt.client.ConfigCipher
import com.wdtt.client.ConnectionProfile
import com.wdtt.client.PeerAddress
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.net.URLEncoder

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExportProfileSheet(
    profile: ConnectionProfile,
    serverDtlsPort: Int = 56000,
    onDismissRequest: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var qrBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var selectedFormatIndex by remember { mutableIntStateOf(0) }
    val isProtected = profile.isReadOnly || profile.groupId.isNotBlank()

    val settingsStore = remember(context) { com.wdtt.client.SettingsStore(context) }
    val globalVkCookies by settingsStore.vkCookies.collectAsState(initial = "")
    val globalVkAuthMode by settingsStore.vkAuthMode.collectAsState(initial = "anonymous")
    val globalVkHashes by settingsStore.globalVkHashes.collectAsState(initial = "")
    val effectiveHashes = remember(profile.vkHashes, profile.useGlobalHashes, globalVkHashes) {
        profile.vkHashes.ifBlank { if (profile.useGlobalHashes) globalVkHashes else "" }
    }
    val effectiveCookies = remember(profile.vkCookies, globalVkCookies, globalVkAuthMode) {
        profile.vkCookies.ifBlank {
            if (globalVkAuthMode.equals("cookies", ignoreCase = true)) globalVkCookies else ""
        }
    }
    var includeEncryptedCookies by remember(effectiveCookies) { mutableStateOf(effectiveCookies.isNotBlank()) }

    val formats = remember(profile, serverDtlsPort, isProtected, effectiveHashes, effectiveCookies, includeEncryptedCookies) {
        val cookiesToExport = if (includeEncryptedCookies) effectiveCookies else ""
        val authModeToExport = if (cookiesToExport.isNotBlank()) profile.vkAuthMode.ifBlank { "cookies" } else ""
        val exportProfile = if (effectiveHashes != profile.vkHashes) profile.copy(vkHashes = effectiveHashes) else profile
        val cipherBlob = ConfigCipher.encryptProfileToBlob(
            exportProfile,
            cookiesOverride = cookiesToExport,
            authModeOverride = authModeToExport
        )

        if (isProtected) {
            listOf(
                "🔒 Зашифрованный XOR ключ" to cipherBlob
            )
        } else {
            val exportPeer = PeerAddress.ensurePort(profile.peer, serverDtlsPort)
            val nameEsc = URLEncoder.encode(profile.name, "UTF-8")
            val peerEsc = URLEncoder.encode(exportPeer, "UTF-8")
            val hashesEsc = URLEncoder.encode(effectiveHashes, "UTF-8")
            val passEsc = URLEncoder.encode(profile.password, "UTF-8")
            val encCookiesToken = ConfigCipher.encryptCookiesToken(cookiesToExport)
            val cookiesParam = if (encCookiesToken.isNotEmpty()) {
                "&vkc=${URLEncoder.encode(encCookiesToken, "UTF-8")}&vkAuth=cookies&locked=1"
            } else ""
            val baseQuery = "name=$nameEsc&peer=$peerEsc&hashes=$hashesEsc&workers=${profile.workersPerHash}&port=${profile.listenPort}&pass=$passEsc$cookiesParam"

            listOf(
                "ptvb://" to "ptvb://config?$baseQuery",
                "wdtt://" to "wdtt://config?$baseQuery",
                "qwdtt://" to "qwdtt://config?$baseQuery",
                "🔒 XOR Blob" to cipherBlob
            )
        }
    }

    val activeLink = formats.getOrNull(selectedFormatIndex)?.second ?: formats[0].second

    LaunchedEffect(activeLink) {
        scope.launch(Dispatchers.Default) {
            val bmp = generateQrCode(activeLink, 600)
            withContext(Dispatchers.Main) {
                qrBitmap = bmp
            }
        }
    }

    val createDocumentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/octet-stream")
    ) { uri ->
        if (uri != null) {
            if (isProtected) {
                Toast.makeText(context, "🔒 Экспорт открытого конфига заблокирован автором", Toast.LENGTH_LONG).show()
                return@rememberLauncherForActivityResult
            }
            try {
                val json = """
                    {
                        "name": "${profile.name.replace("\"", "\\\"")}",
                        "peer": "${PeerAddress.ensurePort(profile.peer, serverDtlsPort).replace("\"", "\\\"")}",
                        "vkHashes": "${profile.vkHashes.replace("\"", "\\\"")}",
                        "workersPerHash": ${profile.workersPerHash},
                        "listenPort": ${profile.listenPort},
                        "password": "${profile.password.replace("\"", "\\\"")}"
                    }
                """.trimIndent()
                context.contentResolver.openOutputStream(uri)?.use {
                    it.write(json.toByteArray())
                }
                Toast.makeText(context, "Файл сохранен", Toast.LENGTH_SHORT).show()
            } catch (e: Exception) {
                Toast.makeText(context, "Ошибка сохранения", Toast.LENGTH_SHORT).show()
            }
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismissRequest,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .padding(bottom = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = if (isProtected) "🔒 Экспорт защищённого профиля" else "Экспорт профиля",
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = profile.name,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(modifier = Modifier.height(16.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                formats.forEachIndexed { index, pair ->
                    FilterChip(
                        selected = selectedFormatIndex == index,
                        onClick = { selectedFormatIndex = index },
                        label = { Text(pair.first, fontWeight = FontWeight.Bold) }
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            if (qrBitmap != null) {
                Box(
                    modifier = Modifier
                        .size(200.dp)
                        .background(Color.White, RoundedCornerShape(16.dp))
                        .padding(12.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Image(
                        bitmap = qrBitmap!!.asImageBitmap(),
                        contentDescription = "QR Code",
                        modifier = Modifier.fillMaxSize()
                    )
                }
            } else {
                Box(
                    modifier = Modifier
                        .size(200.dp)
                        .background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(16.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator()
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = activeLink,
                    style = MaterialTheme.typography.bodySmall,
                    fontFamily = FontFamily.Monospace,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    modifier = Modifier.padding(10.dp)
                )
            }

            Spacer(modifier = Modifier.height(20.dp))

            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Button(
                        onClick = {
                            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            clipboard.setPrimaryClip(ClipData.newPlainText("Profile Link", activeLink))
                            Toast.makeText(context, "Зашифрованный ключ скопирован", Toast.LENGTH_SHORT).show()
                        },
                        modifier = Modifier.weight(1f).height(48.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Icon(Icons.Default.ContentCopy, null, tint = MaterialTheme.colorScheme.onPrimaryContainer, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Скопировать ключ", color = MaterialTheme.colorScheme.onPrimaryContainer, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    }

                    if (!isProtected) {
                        Button(
                            onClick = {
                                createDocumentLauncher.launch("${profile.name}.conf")
                            },
                            modifier = Modifier.height(48.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Icon(Icons.Default.Save, null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("В файл", fontSize = 13.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }

                if (!isProtected) {
                    Button(
                        onClick = {
                            val allText = buildString {
                                appendLine("=== Профиль: ${profile.name} ===")
                                formats.forEach { (title, valLink) ->
                                    appendLine("• $title: $valLink")
                                }
                            }.trim()
                            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            clipboard.setPrimaryClip(ClipData.newPlainText("Profile Links", allText))
                            Toast.makeText(context, "Все варианты ссылок скопированы!", Toast.LENGTH_SHORT).show()
                        },
                        modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondary)
                    ) {
                        Icon(Icons.Default.ContentCopy, null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Скопировать ВСЕ варианты ссылок", fontSize = 14.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

internal fun generateQrCode(text: String, size: Int): Bitmap? {
    return try {
        val hints = mapOf(EncodeHintType.MARGIN to 1)
        val bitMatrix = QRCodeWriter().encode(text, BarcodeFormat.QR_CODE, size, size, hints)
        val width = bitMatrix.width
        val height = bitMatrix.height
        val pixels = IntArray(width * height)
        for (y in 0 until height) {
            val offset = y * width
            for (x in 0 until width) {
                pixels[offset + x] = if (bitMatrix.get(x, y)) android.graphics.Color.BLACK else android.graphics.Color.WHITE
            }
        }
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        bitmap.setPixels(pixels, 0, width, 0, 0, width, height)
        bitmap
    } catch (e: Exception) {
        null
    }
}