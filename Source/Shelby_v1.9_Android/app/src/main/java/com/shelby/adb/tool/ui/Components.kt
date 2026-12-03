package com.shelby.adb.tool.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shelby.adb.tool.core.ImageInspector

/** 1dp separator. Use instead of a Spacer so dividers stay exactly one pixel row. */
@Composable
fun HairLine(color: Color = ShelbyColors.Border) {
    Box(
        Modifier
            .fillMaxWidth()
            .height(1.dp)
            .background(color)
    )
}

/**
 * App bar. Title and subtitle share one left edge with the page gutter, and a hairline
 * closes the bar so scrolled content has a hard boundary to disappear behind.
 */
@Composable
fun ScreenHeader(
    title: String,
    subtitle: String? = null,
    onBack: (() -> Unit)? = null,
    trailing: @Composable (() -> Unit)? = null
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(
                    start = ShelbyDimens.Gutter,
                    end = ShelbyDimens.Gutter,
                    top = ShelbyDimens.SpaceMd,
                    bottom = ShelbyDimens.SpaceMd
                ),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (onBack != null) {
                Box(
                    modifier = Modifier
                        .size(ShelbyDimens.IconButton)
                        .clip(RoundedCornerShape(ShelbyDimens.RadiusButton))
                        .background(ShelbyColors.SurfaceRaised)
                        .border(
                            1.dp,
                            ShelbyColors.Border,
                            RoundedCornerShape(ShelbyDimens.RadiusButton)
                        )
                        .clickable { onBack() },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.ArrowBack,
                        contentDescription = "Back",
                        tint = ShelbyColors.TextPrimary,
                        modifier = Modifier.size(19.dp)
                    )
                }
                Spacer(Modifier.width(ShelbyDimens.SpaceMd))
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.headlineMedium,
                    color = ShelbyColors.TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (subtitle != null) {
                    Spacer(Modifier.height(1.dp))
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.labelSmall,
                        color = ShelbyColors.TextMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            if (trailing != null) {
                Spacer(Modifier.width(ShelbyDimens.SpaceMd))
                trailing()
            }
        }
        HairLine()
    }
}

@Composable
fun SectionCard(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(ShelbyDimens.RadiusCard))
            .background(ShelbyColors.Surface)
            .border(1.dp, ShelbyColors.Border, RoundedCornerShape(ShelbyDimens.RadiusCard))
            .padding(ShelbyDimens.CardPad)
    ) {
        content()
    }
}

@Composable
fun SectionLabel(text: String) {
    Text(
        text = text.uppercase(),
        style = MaterialTheme.typography.labelSmall,
        color = ShelbyColors.TextMuted,
        letterSpacing = 1.2.sp,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis
    )
}

/**
 * Navigation tile.
 *
 * Left-aligned row: white title, grey description, hairline chevron on the trailing edge.
 * No rail, no tint - the whole list reads as one uniform column.
 */
@Composable
fun ModeTile(
    title: String,
    description: String,
    badge: String? = null,
    onClick: () -> Unit
) {
    val shape = RoundedCornerShape(ShelbyDimens.RadiusCard)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(ShelbyColors.Surface)
            .border(1.dp, ShelbyColors.Border, shape)
            .clickable { onClick() }
            .height(IntrinsicSize.Min),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            modifier = Modifier
                .weight(1f)
                .padding(
                    start = ShelbyDimens.SpaceLg,
                    end = ShelbyDimens.SpaceLg,
                    top = ShelbyDimens.SpaceMd,
                    bottom = ShelbyDimens.SpaceMd
                ),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = ShelbyColors.TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodyMedium,
                    color = ShelbyColors.TextMuted,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (badge != null) {
                Spacer(Modifier.width(ShelbyDimens.SpaceSm))
                Text(
                    text = badge,
                    style = MaterialTheme.typography.labelSmall,
                    color = ShelbyColors.TextSecondary,
                    maxLines = 1,
                    modifier = Modifier
                        .clip(RoundedCornerShape(ShelbyDimens.RadiusChip))
                        .background(ShelbyColors.SurfaceRaised)
                        .border(
                            1.dp,
                            ShelbyColors.BorderStrong,
                            RoundedCornerShape(ShelbyDimens.RadiusChip)
                        )
                        .padding(horizontal = 7.dp, vertical = 3.dp)
                )
            }

            Spacer(Modifier.width(ShelbyDimens.SpaceSm))
            Icon(
                imageVector = Icons.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = ShelbyColors.TextMuted,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

/**
 * Two-column key/value row.
 *
 * Both columns use a 19sp line height so their first baselines coincide; the value column
 * is monospace and starts at a fixed fraction of the width, which makes a stack of rows
 * read as a real table instead of ragged text.
 */
@Composable
fun KeyValueRow(key: String, value: String, valueColor: Color = ShelbyColors.TextPrimary) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 5.dp),
        verticalAlignment = Alignment.Top
    ) {
        Text(
            text = key,
            style = MaterialTheme.typography.bodyMedium,
            color = ShelbyColors.TextMuted,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        Spacer(Modifier.width(ShelbyDimens.SpaceMd))
        Text(
            text = value,
            style = MonoValue,
            color = valueColor,
            maxLines = 4,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1.25f)
        )
    }
}

@Composable
fun Pill(text: String, color: Color) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelSmall,
        color = color,
        maxLines = 1,
        modifier = Modifier
            .clip(RoundedCornerShape(ShelbyDimens.RadiusChip))
            .background(color.copy(alpha = 0.12f))
            .border(1.dp, color.copy(alpha = 0.24f), RoundedCornerShape(ShelbyDimens.RadiusChip))
            .padding(horizontal = 7.dp, vertical = 3.dp)
    )
}

/**
 * Bulleted copy block. One implementation for every list in the app, with the text column
 * weighted so long lines wrap inside the card instead of running past its edge.
 */
@Composable
fun BulletList(
    items: List<String>,
    color: Color = ShelbyColors.TextSecondary,
    bulletColor: Color = ShelbyColors.TextMuted
) {
    Column(verticalArrangement = Arrangement.spacedBy(ShelbyDimens.SpaceTiny)) {
        items.forEach { line ->
            Row(verticalAlignment = Alignment.Top) {
                Text(
                    text = "·",
                    color = bulletColor,
                    style = MaterialTheme.typography.bodyMedium
                )
                Spacer(Modifier.width(ShelbyDimens.SpaceSm))
                Text(
                    text = line,
                    style = MaterialTheme.typography.bodyMedium,
                    color = color,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
fun EmptyHint(text: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = ShelbyDimens.SpaceSm),
        verticalAlignment = Alignment.Top
    ) {
        Box(
            modifier = Modifier
                .padding(top = 7.dp)
                .size(5.dp)
                .clip(RoundedCornerShape(3.dp))
                .background(ShelbyColors.BorderStrong)
        )
        Spacer(Modifier.width(ShelbyDimens.SpaceMd))
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            color = ShelbyColors.TextMuted,
            modifier = Modifier.weight(1f)
        )
    }
}

/**
 * Advisory block. Monochrome: a stronger hairline and full-white copy make it read as the
 * loudest thing in the card without introducing any hue.
 */
@Composable
fun DangerNote(text: String) {
    val shape = RoundedCornerShape(ShelbyDimens.RadiusControl)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(ShelbyColors.SurfaceRaised)
            .border(1.dp, ShelbyColors.BorderStrong, shape)
            .padding(horizontal = ShelbyDimens.SpaceMd, vertical = ShelbyDimens.SpaceMd)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            color = ShelbyColors.TextPrimary
        )
    }
}

/**
 * One image slot: label, staged filename, size and sniffed format, with SELECT and, once a
 * file is staged, CLEAR.
 *
 * Shared by the root, GSI and empty-partition screens so every picker in the app looks and
 * behaves the same way. A format that cannot belong to the slot is called out in white
 * rather than being silently accepted.
 */
@Composable
fun ImageSlotRow(
    slot: ImageSlot,
    staged: StagedImage?,
    onPick: () -> Unit,
    onClear: () -> Unit = {}
) {
    Column(modifier = Modifier.fillMaxWidth().padding(vertical = ShelbyDimens.SpaceSm)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = slot.label.uppercase(),
                    style = MaterialTheme.typography.labelSmall,
                    color = ShelbyColors.TextMuted,
                    letterSpacing = 1.2.sp,
                    maxLines = 1
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = staged?.file?.name ?: "none selected",
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (staged == null) ShelbyColors.TextMuted else ShelbyColors.TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (staged != null) {
                    Text(
                        text = "${staged.file.humanSize()}  ·  ${staged.format.label}",
                        style = MaterialTheme.typography.labelSmall,
                        color = ShelbyColors.TextMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Spacer(Modifier.width(ShelbyDimens.SpaceMd))
            SlotChip(
                text = "CLEAR",
                color = if (staged == null) ShelbyColors.TextMuted else ShelbyColors.TextSecondary,
                onClick = onClear,
                enabled = staged != null
            )
            Spacer(Modifier.width(ShelbyDimens.SpaceSm))
            SlotChip("SELECT", ShelbyColors.TextPrimary, onPick)
        }

        val note = staged?.let { ImageInspector.mismatchNote(slot, it.format) }
        if (note != null) {
            Spacer(Modifier.height(ShelbyDimens.SpaceTiny))
            Text(
                text = note,
                style = MaterialTheme.typography.labelSmall,
                color = ShelbyColors.TextPrimary,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

/** Compact chip sized for a row action. Disabled chips stay in place, just dimmed. */
@Composable
private fun SlotChip(
    text: String,
    color: Color,
    onClick: () -> Unit,
    enabled: Boolean = true
) {
    val shape = RoundedCornerShape(ShelbyDimens.RadiusChip)
    Box(
        modifier = Modifier
            .clip(shape)
            .background(ShelbyColors.SurfaceRaised)
            .border(1.dp, ShelbyColors.BorderStrong, shape)
            .clickable(enabled = enabled) { onClick() }
            .heightIn(min = 32.dp)
            .padding(horizontal = ShelbyDimens.SpaceMd),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge,
            color = color,
            maxLines = 1
        )
    }
}

/** Compact SELECT control sized for a row action. */
@Composable
fun SelectChip(onClick: () -> Unit) {
    SlotChip("SELECT", ShelbyColors.TextPrimary, onClick)
}

/**
 * One-tap reset for a whole slot list. Sits under the rows it clears and stays dimmed while
 * there is nothing to drop.
 */
@Composable
fun ClearAllChip(enabled: Boolean, onClick: () -> Unit) {
    SlotChip(
        text = "CLEAR ALL",
        color = if (enabled) ShelbyColors.TextSecondary else ShelbyColors.TextMuted,
        onClick = onClick,
        enabled = enabled
    )
}

/** One cell of a [StatusStrip]. */
data class StatusCell(
    val label: String,
    val value: String,
    val color: Color
)

/**
 * Four-up status readout.
 *
 * Equal weights plus hairline dividers mean the columns are always the same width and the
 * baselines always line up, no matter how long a label or value gets.
 */
@Composable
fun StatusStrip(cells: List<StatusCell>, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(ShelbyDimens.RadiusCard)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(ShelbyColors.Surface)
            .border(1.dp, ShelbyColors.Border, shape)
            .height(IntrinsicSize.Min)
    ) {
        cells.forEachIndexed { index, cell ->
            if (index > 0) {
                Box(
                    modifier = Modifier
                        .width(1.dp)
                        .fillMaxHeight()
                        .background(ShelbyColors.Border)
                )
            }
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .padding(horizontal = 4.dp, vertical = ShelbyDimens.SpaceMd),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = cell.value,
                    style = MonoValue,
                    color = cell.color,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(3.dp))
                Text(
                    text = cell.label,
                    style = MaterialTheme.typography.labelSmall,
                    color = ShelbyColors.TextMuted,
                    letterSpacing = 0.9.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
fun MonoText(text: String, color: Color = ShelbyColors.TextSecondary, weight: FontWeight? = null) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelSmall,
        color = color,
        fontWeight = weight,
        overflow = TextOverflow.Ellipsis
    )
}
