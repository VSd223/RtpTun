package com.wdtt.client.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.List
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Notes
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.wdtt.client.ConnectionPipelineCard
import com.wdtt.client.LogEntry
import com.wdtt.client.RTpTUNColors
import com.wdtt.client.TunnelManager
import kotlinx.coroutines.delay

private data class GroupedLogItem(
    val uid: String,
    val entry: LogEntry,
    val totalCount: Int
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LogsTab() {
    val context = LocalContext.current
    val currentLogs by TunnelManager.logs.collectAsStateWithLifecycle()
    val lastFatalError by TunnelManager.lastFatalError.collectAsStateWithLifecycle()
    val statsText by TunnelManager.stats.collectAsStateWithLifecycle()
    val isRunning by TunnelManager.running.collectAsStateWithLifecycle()
    val isConnecting by TunnelManager.isConnecting.collectAsStateWithLifecycle()
    val connectedSinceMs by TunnelManager.connectedSinceMs.collectAsStateWithLifecycle()
    val pipelineState by TunnelManager.connectionPipeline.collectAsStateWithLifecycle()
    val listState = rememberLazyListState()

    var activeFilter by remember { mutableStateOf("all") }
    var searchVisible by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }

    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(isRunning, connectedSinceMs) {
        if (!isRunning || connectedSinceMs <= 0L) return@LaunchedEffect
        while (true) {
            nowMs = System.currentTimeMillis()
            delay(1000)
        }
    }
    val uptimeText = if (isRunning && connectedSinceMs > 0L) {
        TunnelManager.formatUptime(nowMs - connectedSinceMs)
    } else null

    val topLogs = remember(currentLogs) {
        currentLogs.filter { it.key != "stats" }.reversed()
    }

    // Группировка повторяющихся сообщений в одну строку с общим счётчиком xN
    val groupedLogs = remember(topLogs, activeFilter, searchQuery) {
        val filtered = when (activeFilter) {
            "errors" -> topLogs.filter { it.isError }
            "net" -> topLogs.filter {
                it.key.contains("dns", ignoreCase = true) ||
                    it.key.contains("conn", ignoreCase = true) ||
                    it.key.contains("socks", ignoreCase = true) ||
                    it.key.contains("turn", ignoreCase = true)
            }
            "vk" -> topLogs.filter {
                it.key.contains("vk", ignoreCase = true) ||
                    it.key.contains("captcha", ignoreCase = true)
            }
            else -> topLogs
        }.let { list ->
            val q = searchQuery.trim()
            if (q.isEmpty()) list else list.filter { it.message.contains(q, ignoreCase = true) }
        }

        val map = LinkedHashMap<String, GroupedLogItem>()
        for (entry in filtered) {
            val normMsg = entry.message.trim()
            val existing = map[normMsg]
            if (existing == null) {
                map[normMsg] = GroupedLogItem(
                    uid = "${entry.key}_$normMsg",
                    entry = entry,
                    totalCount = entry.count.coerceAtLeast(1)
                )
            } else {
                map[normMsg] = existing.copy(totalCount = existing.totalCount + entry.count.coerceAtLeast(1))
            }
        }
        map.values.toList()
    }

    val pinnedStatsMessage = remember(statsText, isRunning, isConnecting, currentLogs) {
        val fromLog = currentLogs.firstOrNull { it.key == "stats" }?.message
        val message = when {
            !fromLog.isNullOrBlank() -> fromLog
            (isRunning || isConnecting) && statsText.isNotBlank() -> "[СТАТИСТИКА] $statsText"
            else -> null
        }
        message?.replace(
            Regex("""\s*\|\s*↓\s*[\d.,]+\s*МБ\s*/\s*↑\s*[\d.,]+\s*МБ"""),
            ""
        )
    }

    val isDark = isSystemInDarkTheme()
    val terminalBg = if (isDark) RTpTUNColors.terminalBgDark else RTpTUNColors.terminalBg

    val statusColor by animateColorAsState(
        targetValue = when {
            isRunning -> Color(0xFF00E676)
            isConnecting -> MaterialTheme.colorScheme.primary
            lastFatalError != null -> MaterialTheme.colorScheme.error
            else -> MaterialTheme.colorScheme.onSurfaceVariant
        },
        animationSpec = tween(250),
        label = "log_status_color"
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // ═══ Верхняя панель заголовка ═══
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(3.dp), modifier = Modifier.weight(1f)) {
                Text(
                    text = "Журнал событий",
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(statusColor)
                    )
                    Text(
                        text = when {
                            isRunning -> "Туннель активен"
                            isConnecting -> "Подключение..."
                            lastFatalError != null -> "Ошибка подключения"
                            else -> "Готов к работе"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = statusColor,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                IconButton(onClick = {
                    searchVisible = !searchVisible
                    if (!searchVisible) searchQuery = ""
                }) {
                    Icon(
                        imageVector = if (searchVisible) Icons.Rounded.Close else Icons.Rounded.Search,
                        contentDescription = "Поиск",
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
                IconButton(onClick = { TunnelManager.clearLogs() }) {
                    Icon(Icons.Rounded.Delete, contentDescription = "Очистить", tint = MaterialTheme.colorScheme.primary)
                }
                IconButton(onClick = {
                    val text = buildString {
                        if (pinnedStatsMessage != null) appendLine(pinnedStatsMessage)
                        groupedLogs.asReversed().forEach { item ->
                            val suffix = if (item.totalCount > 1) " (x${item.totalCount})" else ""
                            appendLine("${item.entry.message}$suffix")
                        }
                    }.trim()
                    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                    clipboard.setPrimaryClip(ClipData.newPlainText("RTpTUN Logs", text))
                    Toast.makeText(context, "Логи скопированы", Toast.LENGTH_SHORT).show()
                }) {
                    Icon(Icons.Rounded.ContentCopy, contentDescription = "Копировать", tint = MaterialTheme.colorScheme.primary)
                }
                IconButton(onClick = {
                    val uiLogText = buildString {
                        if (pinnedStatsMessage != null) appendLine(pinnedStatsMessage)
                        groupedLogs.asReversed().forEach { item ->
                            val suffix = if (item.totalCount > 1) " (x${item.totalCount})" else ""
                            appendLine("${item.entry.message}$suffix")
                        }
                    }.trim()
                    exportFullLog(context, uiLogText)
                }) {
                    Icon(Icons.Rounded.Share, contentDescription = "Поделиться", tint = MaterialTheme.colorScheme.primary)
                }
            }
        }

        AnimatedVisibility(
            visible = searchVisible,
            enter = fadeIn() + expandVertically(),
            exit = fadeOut() + shrinkVertically()
        ) {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Поиск по логам...") },
                leadingIcon = { Icon(Icons.Rounded.Search, null, modifier = Modifier.size(18.dp)) },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )
        }

        // ═══ Фатальная ошибка ═══
        AnimatedVisibility(
            visible = lastFatalError != null,
            enter = fadeIn() + expandVertically(),
            exit = fadeOut() + shrinkVertically()
        ) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
                shape = RoundedCornerShape(14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Rounded.Warning, contentDescription = null, tint = MaterialTheme.colorScheme.onErrorContainer, modifier = Modifier.size(20.dp))
                    Text(
                        text = lastFatalError.orEmpty(),
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        fontSize = 12.sp,
                        fontFamily = FontFamily.Monospace,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = {
                        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        clipboard.setPrimaryClip(ClipData.newPlainText("RTpTUN Error", lastFatalError.orEmpty()))
                        Toast.makeText(context, "Скопировано", Toast.LENGTH_SHORT).show()
                    }) {
                        Icon(Icons.Rounded.ContentCopy, contentDescription = "Copy error", tint = MaterialTheme.colorScheme.onErrorContainer)
                    }
                    IconButton(onClick = { TunnelManager.lastFatalError.value = null }) {
                        Icon(Icons.Rounded.Close, contentDescription = "Dismiss", tint = MaterialTheme.colorScheme.onErrorContainer)
                    }
                }
            }
        }

        // ═══ Фильтры с иконками в одну строку ═══
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            LogFilterPill("Все (${groupedLogs.size})", Icons.Rounded.List, activeFilter == "all") { activeFilter = "all" }
            LogFilterPill("Ошибки (${topLogs.count { it.isError }})", Icons.Rounded.ErrorOutline, activeFilter == "errors") { activeFilter = "errors" }
            LogFilterPill("Сеть & DNS", Icons.Rounded.Public, activeFilter == "net") { activeFilter = "net" }
            LogFilterPill("VK / Капча", Icons.Rounded.Lock, activeFilter == "vk") { activeFilter = "vk" }
        }

        // ═══ Терминал логов ═══
        Card(
            modifier = Modifier.fillMaxSize(),
            colors = CardDefaults.cardColors(containerColor = terminalBg),
            shape = RoundedCornerShape(20.dp),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f)),
            elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
        ) {
            Column(modifier = Modifier.fillMaxSize().animateContentSize()) {
                if (pinnedStatsMessage != null || uptimeText != null) {
                    Surface(
                        color = RTpTUNColors.terminalBlue.copy(alpha = if (isDark) 0.16f else 0.10f),
                        shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            if (pinnedStatsMessage != null) {
                                Text(
                                    text = pinnedStatsMessage
                                        .removePrefix("[СТАТИСТИКА] ")
                                        .removePrefix("[СТАТИСТИКА]"),
                                    color = RTpTUNColors.terminalBlue,
                                    fontSize = 12.sp,
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                            } else {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                            if (uptimeText != null) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(Icons.Rounded.Timer, contentDescription = null, tint = RTpTUNColors.terminalBlue, modifier = Modifier.size(14.dp))
                                    Text(
                                        text = uptimeText,
                                        color = RTpTUNColors.terminalBlue,
                                        fontSize = 12.sp,
                                        fontFamily = FontFamily.Monospace,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                    HorizontalDivider(color = RTpTUNColors.terminalBlue.copy(alpha = 0.28f), thickness = 1.dp)
                }

                AnimatedVisibility(
                    visible = pipelineState.visible || isConnecting || isRunning,
                    enter = fadeIn() + expandVertically(),
                    exit = fadeOut() + shrinkVertically()
                ) {
                    Column {
                        ConnectionPipelineCard(
                            state = pipelineState,
                            isDark = isDark,
                            logs = currentLogs
                        )
                        HorizontalDivider(color = RTpTUNColors.terminalBlue.copy(alpha = 0.18f), thickness = 1.dp)
                    }
                }

                if (groupedLogs.isEmpty() && pinnedStatsMessage == null && uptimeText == null && !pipelineState.visible) {
                    Box(
                        modifier = Modifier.fillMaxSize().padding(32.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Notes,
                                contentDescription = null,
                                modifier = Modifier.size(56.dp),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)
                            )
                            Text(
                                text = "Событий пока нет",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                            Text(
                                text = "Повторяющиеся сообщения автоматически объединяются в одну строку",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                } else {
                    val newestKey = groupedLogs.firstOrNull()?.uid
                    val newestCount = groupedLogs.firstOrNull()?.totalCount ?: 0
                    LaunchedEffect(Unit) {
                        if (groupedLogs.isNotEmpty()) {
                            listState.scrollToItem(0)
                        }
                    }
                    LaunchedEffect(newestKey, newestCount) {
                        if (groupedLogs.isNotEmpty() && listState.firstVisibleItemIndex <= 2) {
                            listState.animateScrollToItem(0)
                        }
                    }

                    LazyColumn(
                        state = listState,
                        modifier = Modifier.fillMaxSize().padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        contentPadding = PaddingValues(bottom = 12.dp)
                    ) {
                        items(groupedLogs, key = { it.uid }) { item ->
                            LogLineCard(
                                entry = item.entry,
                                count = item.totalCount,
                                modifier = Modifier.animateItem()
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LogFilterPill(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
        border = BorderStroke(
            1.dp,
            if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)
        )
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(14.dp)
            )
            Text(
                text = label,
                maxLines = 1,
                softWrap = false,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@Composable
private fun LogLineCard(entry: LogEntry, count: Int, modifier: Modifier = Modifier) {
    val accentColor = when {
        entry.isError -> RTpTUNColors.terminalRed
        entry.priority <= 2 -> RTpTUNColors.terminalGreen
        entry.priority == 3 -> RTpTUNColors.terminalBlue
        else -> RTpTUNColors.terminalText.copy(alpha = 0.85f)
    }

    var trigger by remember { mutableIntStateOf(0) }
    LaunchedEffect(count) { trigger++ }

    val animatedScale by animateFloatAsState(
        targetValue = if (trigger % 2 == 0) 1f else 1.08f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
        label = "count_bump"
    )

    Surface(
        shape = RoundedCornerShape(10.dp),
        color = accentColor.copy(alpha = if (entry.isError) 0.12f else 0.06f),
        modifier = modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Min)
                .padding(horizontal = 10.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .width(3.dp)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(2.dp))
                    .background(accentColor)
            )
            Text(
                text = entry.message,
                color = accentColor,
                fontSize = 12.sp,
                fontFamily = FontFamily.Monospace,
                lineHeight = 16.sp,
                modifier = Modifier.weight(1f)
            )
            if (count > 1) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = accentColor.copy(alpha = 0.22f),
                    modifier = Modifier.graphicsLayer {
                        scaleX = animatedScale
                        scaleY = animatedScale
                    }
                ) {
                    Text(
                        text = "×$count",
                        color = accentColor,
                        fontSize = 11.sp,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
            }
        }
    }
}

fun exportFullLog(context: Context, uiLogText: String) {
    try {
        val shareIntent = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(android.content.Intent.EXTRA_SUBJECT, "RTpTUN Diagnostic Logs")
            putExtra(android.content.Intent.EXTRA_TEXT, uiLogText)
        }
        context.startActivity(android.content.Intent.createChooser(shareIntent, "Поделиться логом"))
    } catch (_: Exception) {
        Toast.makeText(context, "Ошибка экспорта лога", Toast.LENGTH_SHORT).show()
    }
}
