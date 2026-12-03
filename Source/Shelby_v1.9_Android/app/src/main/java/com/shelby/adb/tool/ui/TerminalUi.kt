package com.shelby.adb.tool.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.shelby.adb.tool.core.LogEntry
import com.shelby.adb.tool.core.LogLevel

/**
 * Monochrome log colouring. Level is carried by luminance alone - an error is the
 * brightest line in the list, a skip the dimmest - so nothing introduces a hue.
 */
fun logColor(level: LogLevel): Color = when (level) {
    LogLevel.ERROR -> ShelbyColors.TextPrimary
    LogLevel.WARN -> ShelbyColors.Warning
    LogLevel.SUCCESS -> ShelbyColors.TextPrimary
    LogLevel.INFO -> ShelbyColors.TextSecondary
    LogLevel.SKIP -> ShelbyColors.Skip
}

@Composable
fun TerminalView(
    logs: List<LogEntry>,
    modifier: Modifier = Modifier,
    maxHeight: Dp = 420.dp,
    onClear: () -> Unit = {},
    onExport: () -> Unit = {}
) {
    val listState = rememberLazyListState()

    // Jump straight to the newest line. `scrollToItem` is used rather than
    // `animateScrollToItem` because the animated variant is cancelled when the panel is
    // first laid out, which left the list parked at the top of a long log.
    LaunchedEffect(logs.size) {
        if (logs.isNotEmpty()) {
            listState.scrollToItem(logs.size - 1)
        }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(ShelbyDimens.RadiusCard))
            .background(ShelbyColors.Background)
            .border(1.dp, ShelbyColors.Border, RoundedCornerShape(ShelbyDimens.RadiusCard))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(ShelbyColors.SurfaceRaised)
                .padding(horizontal = ShelbyDimens.CardPad, vertical = ShelbyDimens.SpaceSm),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "TERMINAL",
                style = MaterialTheme.typography.labelSmall,
                color = ShelbyColors.TextSecondary
            )
            Spacer(Modifier.width(ShelbyDimens.SpaceSm))
            Text(
                text = logs.size.toString(),
                style = MaterialTheme.typography.labelSmall,
                color = ShelbyColors.TextMuted
            )
            Spacer(Modifier.weight(1f))
            TermChip(text = "CLR", onClick = onClear)
            Spacer(Modifier.width(ShelbyDimens.SpaceSm))
            TermChip(text = "SAVE", onClick = onExport)
        }

        if (logs.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 120.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "No events yet.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = ShelbyColors.TextMuted
                )
            }
        } else {
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 120.dp, max = maxHeight)
                    .padding(horizontal = ShelbyDimens.CardPad, vertical = ShelbyDimens.SpaceSm),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                items(logs) { entry ->
                    Row(verticalAlignment = Alignment.Top) {
                        Text(
                            text = entry.timestamp.substringAfter(' '),
                            style = MaterialTheme.typography.labelSmall,
                            color = ShelbyColors.TextMuted,
                            maxLines = 1,
                            // Fixed gutter so every message starts on the same column,
                            // and wide enough that HH:mm:ss never clips.
                            modifier = Modifier.width(62.dp)
                        )
                        Spacer(Modifier.width(ShelbyDimens.SpaceSm))
                        Text(
                            text = entry.message,
                            style = MaterialTheme.typography.labelSmall,
                            color = logColor(entry.level),
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun BusyOverlay(label: String, progress: Float?) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ShelbyColors.Scrim),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .padding(32.dp)
                .clip(RoundedCornerShape(18.dp))
                .background(ShelbyColors.Surface)
                .border(1.dp, ShelbyColors.BorderStrong, RoundedCornerShape(18.dp))
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            if (progress == null) {
                CircularProgressIndicator(
                    color = ShelbyColors.Accent,
                    strokeWidth = 2.dp,
                    modifier = Modifier.size(34.dp)
                )
            } else {
                LinearProgressIndicator(
                    progress = { progress.coerceIn(0f, 1f) },
                    color = ShelbyColors.Accent,
                    trackColor = ShelbyColors.Border,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(RoundedCornerShape(3.dp))
                )
                Spacer(Modifier.height(10.dp))
                Text(
                    text = "${(progress * 100).toInt()}%",
                    style = MaterialTheme.typography.titleLarge,
                    color = ShelbyColors.Accent
                )
            }
            Spacer(Modifier.height(14.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium,
                color = ShelbyColors.TextSecondary
            )
        }
    }
}

@Composable
fun TerminalSheetSurface(content: @Composable () -> Unit) {
    Surface(color = ShelbyColors.Surface) {
        Column(modifier = Modifier.padding(16.dp)) {
            content()
        }
    }
}
