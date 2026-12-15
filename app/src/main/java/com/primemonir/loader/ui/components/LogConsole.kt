package com.primemonir.loader.ui.components

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.primemonir.loader.BuildConfig
import com.primemonir.loader.core.LogEntry
import com.primemonir.loader.core.LogLevel
import com.primemonir.loader.core.SpeedPreset
import com.primemonir.loader.ui.theme.LocalPrimeBorderWidth
import com.primemonir.loader.ui.theme.LocalPrimeCardRadius
import com.primemonir.loader.ui.theme.LocalPrimePalette
import kotlinx.coroutines.delay

@Composable
fun LiveLogConsoleCard(
    logs: List<LogEntry>,
    title: String,
    expandLabel: String,
    collapseLabel: String,
    typingSpeed: SpeedPreset,
    showMilliseconds: Boolean,
    fontSizeSp: Int = 11,
    expanded: Boolean,
    hapticsEnabled: Boolean,
    onToggleExpand: () -> Unit,
    onClear: () -> Unit,
    onSaveToFile: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val palette = LocalPrimePalette.current
    val radius = LocalPrimeCardRadius.current
    val borderW = LocalPrimeBorderWidth.current
    val context = LocalContext.current
    var selectedFilter by remember { mutableStateOf<LogLevel?>(null) }
    var searchQuery by remember { mutableStateOf("") }
    var autoScroll by remember { mutableStateOf(true) }

    val pulse = rememberInfiniteTransition(label = "consoleDot")
    val dotAlpha by pulse.animateFloat(
        initialValue = 0.35f, targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1100, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "dotAlpha"
    )

    val filtered = remember(logs, selectedFilter, searchQuery) {
        logs.filter { entry ->
            (selectedFilter == null || entry.level == selectedFilter) &&
                (searchQuery.isBlank() || entry.message.contains(searchQuery, ignoreCase = true))
        }
    }

    val listState = rememberLazyListState()
    LaunchedEffect(filtered.size, autoScroll) {
        if (autoScroll && filtered.isNotEmpty()) listState.animateScrollToItem(filtered.lastIndex)
    }

    // Isolated Scroll Trap: consumes ALL leftover vertical scroll & fling so parent HomeScreen NEVER scrolls!
    val isolatedScrollConnection = remember {
        object : NestedScrollConnection {
            override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
                return Offset(0f, available.y)
            }

            override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
                return Velocity(0f, available.y)
            }
        }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .animateContentSize(tween(200, easing = FastOutSlowInEasing))
            .clip(RoundedCornerShape(radius))
            .background(palette.surface)
            .border(borderW, palette.borderStrong, RoundedCornerShape(radius))
    ) {
        // Row 1: Crisp IDE Title + Single-Line Expand Pill
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(palette.surfaceElevated)
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(palette.success.copy(alpha = dotAlpha)))
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = title.uppercase(), color = palette.textPrimary,
                fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.8.sp,
                fontFamily = FontFamily.Monospace, maxLines = 1, softWrap = false
            )
            Spacer(modifier = Modifier.width(6.dp))
            Box(modifier = Modifier.clip(RoundedCornerShape(5.dp)).background(palette.background).padding(horizontal = 6.dp, vertical = 1.dp)) {
                Text("${filtered.size}", color = palette.accent, fontSize = 10.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
            }
            Spacer(modifier = Modifier.weight(1f))
            Row(
                modifier = Modifier
                    .primeClickable(shape = CircleShape, hapticsEnabled = hapticsEnabled, pressScale = 0.94f, onClick = onToggleExpand)
                    .background(palette.surface, CircleShape)
                    .border(1.dp, palette.borderStrong, CircleShape)
                    .padding(horizontal = 11.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (expanded) collapseLabel else expandLabel,
                    color = palette.textPrimary, fontSize = 11.sp, fontWeight = FontWeight.SemiBold,
                    maxLines = 1, softWrap = false
                )
                Spacer(modifier = Modifier.width(2.dp))
                Icon(
                    imageVector = if (expanded) Icons.Rounded.KeyboardArrowDown else Icons.Rounded.KeyboardArrowUp,
                    contentDescription = null, tint = palette.accent, modifier = Modifier.size(16.dp)
                )
            }
        }

        // Row 2: Level Filter Chips + Copy / Share / Pin / Clear Actions
        Row(
            modifier = Modifier.fillMaxWidth().padding(start = 12.dp, end = 12.dp, top = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(modifier = Modifier.weight(1f).horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                FilterChipItem("ALL", selectedFilter == null, hapticsEnabled) { selectedFilter = null }
                LogLevel.entries.forEach { lvl ->
                    FilterChipItem(lvl.name, selectedFilter == lvl, hapticsEnabled) { selectedFilter = lvl }
                }
            }
            ConsoleActionIcon(Icons.Rounded.ContentCopy, false, hapticsEnabled) {
                val full = filtered.joinToString("\n") { "[${it.timestamp}] [${it.level.name}] ${it.message}" }
                (context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager).setPrimaryClip(ClipData.newPlainText("PrimeLogs", full))
                Toast.makeText(context, "Copied ${filtered.size} lines", Toast.LENGTH_SHORT).show()
            }
            ConsoleActionIcon(Icons.Rounded.Share, false, hapticsEnabled) {
                val full = filtered.joinToString("\n") { "[${it.timestamp}] [${it.level.name}] ${it.message}" }
                val send = Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_SUBJECT, "Prime Loader v${BuildConfig.VERSION_NAME} Runtime Log")
                    putExtra(Intent.EXTRA_TEXT, full)
                }
                context.startActivity(Intent.createChooser(send, "Export Log"))
            }
            if (onSaveToFile != null) ConsoleActionIcon(Icons.Rounded.Save, false, hapticsEnabled) { onSaveToFile() }
            ConsoleActionIcon(Icons.Rounded.PushPin, autoScroll, hapticsEnabled) { autoScroll = !autoScroll }
            ConsoleActionIcon(Icons.Rounded.DeleteOutline, false, hapticsEnabled) { onClear() }
        }

        Column(modifier = Modifier.padding(12.dp)) {
            if (expanded) {
                Row(
                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(palette.background)
                        .border(1.dp, palette.border, RoundedCornerShape(12.dp)).padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Rounded.Search, null, tint = palette.textMuted, modifier = Modifier.size(15.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Box(modifier = Modifier.weight(1f)) {
                        if (searchQuery.isEmpty()) Text("Search runtime output...", color = palette.textMuted, fontSize = 12.sp)
                        BasicTextField(
                            value = searchQuery, onValueChange = { searchQuery = it }, singleLine = true,
                            textStyle = TextStyle(color = palette.textPrimary, fontSize = 12.sp, fontFamily = FontFamily.Monospace),
                            cursorBrush = SolidColor(palette.accent), modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
            }

            // Fixed-height isolated scroll viewport
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(if (expanded) 380.dp else 172.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(palette.background)
                    .border(1.dp, palette.border, RoundedCornerShape(14.dp))
                    .nestedScroll(isolatedScrollConnection)
                    .padding(8.dp)
            ) {
                if (filtered.isEmpty()) {
                    Text(
                        text = "› Ready — instant kernel telemetry active...",
                        color = palette.textMuted, fontSize = 11.sp, fontFamily = FontFamily.Monospace,
                        modifier = Modifier.align(Alignment.Center)
                    )
                } else {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        itemsIndexed(filtered, key = { _, e -> e.id }) { idx, entry ->
                            LogLineRow(entry, idx % 2 == 1, typingSpeed, showMilliseconds, fontSizeSp) {
                                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                cm.setPrimaryClip(ClipData.newPlainText("PrimeLogLine", "[${entry.timestamp}] [${entry.level.name}] ${entry.message}"))
                                HapticEngine.fire(context, hapticsEnabled, PrimeHaptic.TICK)
                                Toast.makeText(context, "Line copied", Toast.LENGTH_SHORT).show()
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ConsoleActionIcon(icon: ImageVector, active: Boolean, hapticsEnabled: Boolean, onClick: () -> Unit) {
    val palette = LocalPrimePalette.current
    Box(
        modifier = Modifier
            .size(28.dp)
            .primeClickable(shape = CircleShape, hapticsEnabled = hapticsEnabled, pressScale = 0.90f, onClick = onClick)
            .background(if (active) palette.accentSoft else palette.surfaceElevated, CircleShape)
            .border(1.dp, if (active) palette.accent.copy(alpha = 0.5f) else palette.border, CircleShape),
        contentAlignment = Alignment.Center
    ) { Icon(icon, null, tint = if (active) palette.accent else palette.textMuted, modifier = Modifier.size(14.dp)) }
}

@Composable
private fun FilterChipItem(label: String, selected: Boolean, hapticsEnabled: Boolean, onClick: () -> Unit) {
    val palette = LocalPrimePalette.current
    Box(
        modifier = Modifier
            .primeClickable(shape = CircleShape, hapticsEnabled = hapticsEnabled, pressScale = 0.94f, onClick = onClick)
            .background(if (selected) palette.accentSoft else palette.surfaceElevated, CircleShape)
            .border(1.dp, if (selected) palette.accent else palette.border, CircleShape)
            .padding(horizontal = 9.dp, vertical = 4.dp)
    ) {
        Text(
            text = label, color = if (selected) palette.accent else palette.textSecondary,
            fontSize = 10.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace, maxLines = 1
        )
    }
}

@Composable
private fun LogLineRow(entry: LogEntry, alternate: Boolean, typingSpeed: SpeedPreset, showMs: Boolean, fontSizeSp: Int, onLongCopy: () -> Unit) {
    val palette = LocalPrimePalette.current
    val (railColor, badgeBg) = when (entry.level) {
        LogLevel.OK -> palette.success to palette.successSoft
        LogLevel.WARN -> palette.warning to palette.warningSoft
        LogLevel.ERR -> palette.danger to palette.dangerSoft
        LogLevel.SYS -> palette.textMuted to palette.surfaceElevated
    }

    var shownText by remember(entry.id) { mutableStateOf(if (typingSpeed == SpeedPreset.INSTANT) entry.message else "") }
    LaunchedEffect(entry.id, typingSpeed) {
        if (typingSpeed == SpeedPreset.INSTANT || shownText == entry.message) shownText = entry.message
        else {
            val stepMs = if (typingSpeed == SpeedPreset.FAST) 4L else 11L
            val chunk = if (entry.message.length > 44) 4 else 2
            var i = shownText.length
            while (i < entry.message.length) {
                i = (i + chunk).coerceAtMost(entry.message.length)
                shownText = entry.message.substring(0, i)
                delay(stepMs)
            }
        }
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(if (alternate) palette.surface.copy(alpha = 0.7f) else palette.background)
            .combinedClickable(onClick = {}, onLongClick = onLongCopy)
            .padding(horizontal = 6.dp, vertical = 5.dp),
        verticalAlignment = Alignment.Top
    ) {
        Box(modifier = Modifier.width(3.dp).height(14.dp).clip(CircleShape).background(railColor))
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = if (showMs) entry.timestamp else entry.timestamp.substringBeforeLast('.'),
            color = palette.textMuted, fontSize = 9.sp, fontFamily = FontFamily.Monospace
        )
        Spacer(modifier = Modifier.width(5.dp))
        Box(modifier = Modifier.clip(RoundedCornerShape(4.dp)).background(badgeBg).padding(horizontal = 4.dp, vertical = 1.dp)) {
            Text(entry.level.name, color = railColor, fontSize = 9.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
        }
        Spacer(modifier = Modifier.width(6.dp))
        Text(shownText, color = palette.textPrimary, fontSize = fontSizeSp.sp, lineHeight = (fontSizeSp + 4).sp, fontFamily = FontFamily.Monospace, modifier = Modifier.weight(1f))
    }
}
