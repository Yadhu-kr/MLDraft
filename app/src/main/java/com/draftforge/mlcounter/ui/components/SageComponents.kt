package com.draftforge.mlcounter.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.draftforge.mlcounter.ui.theme.SageTheme

val SageCardShape = RoundedCornerShape(24.dp)
val ArchPillarShape = RoundedCornerShape(
    topStart = 999.dp,
    topEnd = 999.dp,
    bottomStart = 22.dp,
    bottomEnd = 22.dp
)
val PillShape = RoundedCornerShape(999.dp)

enum class ArchIconType {
    SHIELD,
    PULSE,
    STAR
}

enum class SageNavIconType {
    DRAFT,
    ITEMS,
    MASTERY,
    OVERLAY
}

/**
 * Clean tonal rounded card matching the reference Soft Sage layout (zero shadow overdraw).
 */
@Composable
fun SageCard(
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(16.dp),
    color: Color? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val p = SageTheme.palette
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(SageCardShape)
            .background(color ?: p.surface)
            .padding(contentPadding),
        content = content
    )
}

/**
 * Signature tall arch-topped pastel metric column from the reference home screen.
 */
@Composable
fun ArchMetricPillar(
    label: String,
    value: String,
    unit: String,
    containerColor: Color,
    iconType: ArchIconType,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null
) {
    // Dark ink stays crisp on all three soft pastel arches in both light & dark modes.
    val archInk = Color(0xFF111615)
    val archMuted = Color(0xFF1F2B28)
    val badgeBg = Color(0xFF111615)
    val badgeFg = Color.White

    Column(
        modifier = modifier
            .height(166.dp)
            .clip(ArchPillarShape)
            .background(containerColor)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(top = 16.dp, bottom = 16.dp, start = 6.dp, end = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Box(
            modifier = Modifier
                .size(42.dp)
                .clip(CircleShape)
                .background(badgeBg),
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.size(18.dp)) {
                val sw = 1.9.dp.toPx()
                val w = size.width
                val h = size.height
                when (iconType) {
                    ArchIconType.SHIELD -> {
                        val path = Path().apply {
                            moveTo(w * 0.5f, h * 0.08f)
                            lineTo(w * 0.88f, h * 0.24f)
                            lineTo(w * 0.82f, h * 0.62f)
                            quadraticTo(w * 0.5f, h * 0.92f, w * 0.5f, h * 0.92f)
                            quadraticTo(w * 0.5f, h * 0.92f, w * 0.18f, h * 0.62f)
                            lineTo(w * 0.12f, h * 0.24f)
                            close()
                        }
                        drawPath(path, badgeFg, style = Stroke(sw, join = StrokeJoin.Round))
                    }
                    ArchIconType.PULSE -> {
                        val path = Path().apply {
                            moveTo(w * 0.05f, h * 0.55f)
                            lineTo(w * 0.30f, h * 0.55f)
                            lineTo(w * 0.44f, h * 0.20f)
                            lineTo(w * 0.58f, h * 0.82f)
                            lineTo(w * 0.72f, h * 0.55f)
                            lineTo(w * 0.95f, h * 0.55f)
                        }
                        drawPath(path, badgeFg, style = Stroke(sw, cap = StrokeCap.Round, join = StrokeJoin.Round))
                    }
                    ArchIconType.STAR -> {
                        val path = Path().apply {
                            moveTo(w * 0.5f, h * 0.08f)
                            lineTo(w * 0.62f, h * 0.37f)
                            lineTo(w * 0.94f, h * 0.39f)
                            lineTo(w * 0.69f, h * 0.60f)
                            lineTo(w * 0.77f, h * 0.91f)
                            lineTo(w * 0.5f, h * 0.74f)
                            lineTo(w * 0.23f, h * 0.91f)
                            lineTo(w * 0.31f, h * 0.60f)
                            lineTo(w * 0.06f, h * 0.39f)
                            lineTo(w * 0.38f, h * 0.37f)
                            close()
                        }
                        drawPath(path, badgeFg, style = Stroke(sw, join = StrokeJoin.Round))
                    }
                }
            }
        }

        Text(
            text = label,
            fontFamily = FontFamily.SansSerif,
            fontWeight = FontWeight.Medium,
            fontSize = 11.5.sp,
            color = archMuted,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )

        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = value,
                fontFamily = FontFamily.SansSerif,
                fontWeight = FontWeight.Bold,
                fontSize = 21.sp,
                letterSpacing = (-0.5).sp,
                color = archInk,
                maxLines = 1,
                style = TextStyle(fontFeatureSettings = "tnum")
            )
            Text(
                text = unit,
                fontFamily = FontFamily.SansSerif,
                fontWeight = FontWeight.Normal,
                fontSize = 11.sp,
                color = archMuted,
                maxLines = 1
            )
        }
    }
}

@Composable
fun SageSectionHeader(
    title: String,
    subtitle: String? = null,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val p = SageTheme.palette
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                fontFamily = FontFamily.SansSerif,
                fontWeight = FontWeight.Bold,
                fontSize = 15.5.sp,
                color = p.ink,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    fontFamily = FontFamily.SansSerif,
                    fontSize = 12.sp,
                    color = p.inkMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        if (onAction != null) {
            Spacer(Modifier.width(8.dp))
            if (actionLabel != null) {
                Box(
                    modifier = Modifier
                        .clip(PillShape)
                        .background(p.surfaceSubtle)
                        .clickable(onClick = onAction)
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = actionLabel,
                        fontFamily = FontFamily.SansSerif,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 11.5.sp,
                        color = p.ink
                    )
                }
            } else {
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(CircleShape)
                        .background(p.surfaceSubtle)
                        .clickable(onClick = onAction),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "›",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Medium,
                        color = p.ink
                    )
                }
            }
        }
    }
}

/**
 * Reference's exact pushed-screen header: white "< Back" capsule pill on left + bold title on right.
 */
@Composable
fun SagePillBackHeader(
    title: String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val p = SageTheme.palette
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 18.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            modifier = Modifier
                .defaultMinSize(minHeight = 40.dp)
                .clip(PillShape)
                .background(p.surface)
                .clickable(onClick = onBack)
                .padding(horizontal = 14.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "‹  Back",
                fontFamily = FontFamily.SansSerif,
                fontWeight = FontWeight.SemiBold,
                fontSize = 13.5.sp,
                color = p.ink
            )
        }
        Spacer(Modifier.width(12.dp))
        Text(
            text = title,
            fontFamily = FontFamily.SansSerif,
            fontWeight = FontWeight.Bold,
            fontSize = 19.sp,
            color = p.ink,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun SagePillSearchBar(
    query: String,
    onQueryChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier
) {
    val p = SageTheme.palette
    Row(
        modifier = modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 48.dp)
            .clip(PillShape)
            .background(p.surface)
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Canvas(modifier = Modifier.size(16.dp)) {
            val r = size.minDimension * 0.34f
            val c = Offset(r + 1.dp.toPx(), r + 1.dp.toPx())
            drawCircle(
                color = p.inkMuted,
                radius = r,
                center = c,
                style = Stroke(width = 1.7.dp.toPx())
            )
            drawLine(
                color = p.inkMuted,
                start = Offset(c.x + r * 0.72f, c.y + r * 0.72f),
                end = Offset(size.width - 1.dp.toPx(), size.height - 1.dp.toPx()),
                strokeWidth = 1.7.dp.toPx(),
                cap = StrokeCap.Round
            )
        }
        Spacer(Modifier.width(10.dp))
        Box(modifier = Modifier.weight(1f)) {
            if (query.isEmpty()) {
                Text(
                    text = placeholder,
                    fontFamily = FontFamily.SansSerif,
                    fontSize = 13.5.sp,
                    color = p.inkMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            BasicTextField(
                value = query,
                onValueChange = onQueryChange,
                singleLine = true,
                textStyle = TextStyle(
                    fontFamily = FontFamily.SansSerif,
                    fontSize = 13.5.sp,
                    color = p.ink
                ),
                cursorBrush = SolidColor(p.ink),
                modifier = Modifier.fillMaxWidth()
            )
        }
        if (query.isNotEmpty()) {
            Box(
                modifier = Modifier
                    .clip(PillShape)
                    .background(p.surfaceSubtle)
                    .clickable { onQueryChange("") }
                    .padding(horizontal = 10.dp, vertical = 4.dp)
            ) {
                Text(
                    text = "Clear",
                    fontFamily = FontFamily.SansSerif,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 11.sp,
                    color = p.ink
                )
            }
        }
    }
}

@Composable
fun SageFilterPills(
    options: List<Pair<String, String>>,
    selectedKeys: Set<String>,
    onToggle: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val p = SageTheme.palette
    LazyRow(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        items(options, key = { it.first }, contentType = { "sage_pill" }) { (key, label) ->
            val selected = key in selectedKeys
            Box(
                modifier = Modifier
                    .defaultMinSize(minHeight = 36.dp)
                    .clip(PillShape)
                    .background(if (selected) p.ink else p.surface)
                    .clickable { onToggle(key) }
                    .padding(horizontal = 14.dp, vertical = 8.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = label,
                    fontFamily = FontFamily.SansSerif,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                    fontSize = 12.5.sp,
                    color = if (selected) p.onInk else p.inkMuted,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
fun <T> SageSegmentedToggle(
    options: List<Pair<T, String>>,
    selected: T,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier
) {
    val p = SageTheme.palette
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(PillShape)
            .background(p.surface)
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        options.forEach { (value, label) ->
            val isSelected = value == selected
            Box(
                modifier = Modifier
                    .weight(1f)
                    .defaultMinSize(minHeight = 40.dp)
                    .clip(PillShape)
                    .background(if (isSelected) p.ink else Color.Transparent)
                    .clickable { onSelect(value) }
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = label,
                    fontFamily = FontFamily.SansSerif,
                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                    fontSize = 12.5.sp,
                    color = if (isSelected) p.onInk else p.inkMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
fun SageActionButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    primary: Boolean = true,
    danger: Boolean = false,
    enabled: Boolean = true
) {
    val p = SageTheme.palette
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && enabled) 0.98f else 1f,
        animationSpec = tween(durationMillis = 90),
        label = "sage_btn_scale"
    )

    val bg = when {
        !enabled -> p.surfaceSubtle
        danger -> p.pastelCoral
        primary -> p.ink
        else -> p.surface
    }
    val fg = when {
        !enabled -> p.inkMuted
        danger -> Color(0xFF111615)
        primary -> p.onInk
        else -> p.ink
    }

    Box(
        modifier = modifier
            .defaultMinSize(minHeight = 50.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(PillShape)
            .background(bg)
            .clickable(
                enabled = enabled,
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            )
            .padding(horizontal = 18.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            fontFamily = FontFamily.SansSerif,
            fontWeight = FontWeight.Bold,
            fontSize = 13.5.sp,
            color = fg,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/**
 * Circular goal-style progress ring matching the reference's Mon..Sun ring row.
 */
@Composable
fun SageProgressRing(
    fraction: Float,
    color: Color,
    trackColor: Color? = null,
    size: Dp = 36.dp,
    strokeWidth: Dp = 4.dp,
    modifier: Modifier = Modifier
) {
    val p = SageTheme.palette
    val clamped = fraction.coerceIn(0f, 1f)
    val track = trackColor ?: p.surfaceSubtle
    Canvas(modifier = modifier.size(size)) {
        val sw = strokeWidth.toPx()
        val inset = sw / 2f
        val arcSize = Size(this.size.width - sw, this.size.height - sw)
        drawArc(
            color = track,
            startAngle = 0f,
            sweepAngle = 360f,
            useCenter = false,
            topLeft = Offset(inset, inset),
            size = arcSize,
            style = Stroke(sw, cap = StrokeCap.Round)
        )
        if (clamped > 0f) {
            drawArc(
                color = color,
                startAngle = -90f,
                sweepAngle = clamped * 360f,
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = arcSize,
                style = Stroke(sw, cap = StrokeCap.Round)
            )
        }
    }
}

/**
 * Reference's exact dual-tone rounded vertical capsule bar chart (Steel Blue + Honey Ochre).
 */
@Composable
fun SageCapsuleBarChart(
    upperValues: List<Float>,
    lowerValues: List<Float>,
    upperColor: Color,
    lowerColor: Color,
    leftCaption: String,
    rightCaption: String,
    modifier: Modifier = Modifier
) {
    val p = SageTheme.palette
    val count = maxOf(upperValues.size, lowerValues.size).coerceAtLeast(1)
    val maxVal = (upperValues.indices.maxOfOrNull {
        (upperValues.getOrElse(it) { 0f } + lowerValues.getOrElse(it) { 0f })
    } ?: 1f).coerceAtLeast(1f)

    Column(modifier = modifier.fillMaxWidth()) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(126.dp)
        ) {
            val barWidth = (size.width / (count * 2.2f)).coerceIn(8.dp.toPx(), 16.dp.toPx())
            val slot = size.width / count
            val usableH = size.height - 8.dp.toPx()

            for (i in 0 until count) {
                val u = upperValues.getOrElse(i) { 0f }.coerceAtLeast(0f)
                val l = lowerValues.getOrElse(i) { 0f }.coerceAtLeast(0f)
                val totalH = (((u + l) / maxVal) * usableH).coerceAtLeast(12.dp.toPx())
                val lowerH = if (u + l > 0f) totalH * (l / (u + l)) else totalH * 0.45f
                val upperH = (totalH - lowerH).coerceAtLeast(0f)
                val cx = i * slot + slot / 2f
                val left = cx - barWidth / 2f
                val bottom = size.height - 4.dp.toPx()
                val top = bottom - totalH
                val corner = CornerRadius(barWidth / 2f, barWidth / 2f)

                // Draw lower rounded pill and upper rounded pill seamlessly.
                drawRoundRect(
                    color = upperColor,
                    topLeft = Offset(left, top),
                    size = Size(barWidth, totalH),
                    cornerRadius = corner
                )
                if (lowerH > 2f) {
                    drawRoundRect(
                        color = lowerColor,
                        topLeft = Offset(left, bottom - lowerH),
                        size = Size(barWidth, lowerH),
                        cornerRadius = corner
                    )
                    // Flat seam blend between upper & lower segments
                    if (upperH > barWidth * 0.4f && lowerH > barWidth * 0.4f) {
                        drawRect(
                            color = lowerColor,
                            topLeft = Offset(left, bottom - lowerH),
                            size = Size(barWidth, (lowerH * 0.45f).coerceAtMost(barWidth / 2f))
                        )
                    }
                }
            }
        }
        Spacer(Modifier.height(6.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(p.divider)
        )
        Spacer(Modifier.height(6.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(leftCaption, fontSize = 11.5.sp, color = p.inkMuted)
            Text(rightCaption, fontSize = 11.5.sp, color = p.inkMuted)
        }
    }
}

@Composable
fun SageSliderControl(
    label: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    valueLabel: String,
    onValueChange: (Float) -> Unit,
    onValueChangeFinished: () -> Unit,
    accentColor: Color? = null,
    modifier: Modifier = Modifier
) {
    val p = SageTheme.palette
    val span = (valueRange.endInclusive - valueRange.start).coerceAtLeast(0.001f)
    val fraction = ((value - valueRange.start) / span).coerceIn(0f, 1f)
    val trackFill = accentColor ?: p.pastelGreen
    val currentOnChange by rememberUpdatedState(onValueChange)
    val currentOnFinished by rememberUpdatedState(onValueChangeFinished)

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(label, fontSize = 13.sp, fontWeight = FontWeight.Medium, color = p.ink)
            Text(
                text = valueLabel,
                fontSize = 12.5.sp,
                fontWeight = FontWeight.Bold,
                color = p.inkMuted,
                style = TextStyle(fontFeatureSettings = "tnum")
            )
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(40.dp)
                .pointerInput(valueRange) {
                    detectTapGestures { offset ->
                        val f = (offset.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                        currentOnChange(valueRange.start + f * span)
                        currentOnFinished()
                    }
                }
                .pointerInput(valueRange) {
                    detectHorizontalDragGestures(
                        onDragEnd = { currentOnFinished() },
                        onDragCancel = { currentOnFinished() }
                    ) { change, _ ->
                        change.consume()
                        val f = (change.position.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                        currentOnChange(valueRange.start + f * span)
                    }
                },
            contentAlignment = Alignment.Center
        ) {
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(22.dp)
            ) {
                val trackH = 8.dp.toPx()
                val cy = size.height / 2f
                val corner = CornerRadius(trackH / 2f, trackH / 2f)
                drawRoundRect(
                    color = p.surfaceSubtle,
                    topLeft = Offset(0f, cy - trackH / 2f),
                    size = Size(size.width, trackH),
                    cornerRadius = corner
                )
                val fillW = (size.width * fraction).coerceAtLeast(trackH)
                drawRoundRect(
                    color = trackFill,
                    topLeft = Offset(0f, cy - trackH / 2f),
                    size = Size(fillW, trackH),
                    cornerRadius = corner
                )
                val thumbX = (size.width * fraction).coerceIn(10.dp.toPx(), size.width - 10.dp.toPx())
                drawCircle(color = p.ink, radius = 9.dp.toPx(), center = Offset(thumbX, cy))
                drawCircle(color = Color.White, radius = 3.5.dp.toPx(), center = Offset(thumbX, cy))
            }
        }
    }
}

@Composable
fun SageStatusDot(color: Color, size: Dp = 8.dp, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(color)
    )
}

@Composable
fun SageBottomNavIcon(
    type: SageNavIconType,
    selected: Boolean,
    tint: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier.size(22.dp)) {
        val w = size.width
        val h = size.height
        val sw = 1.8.dp.toPx()
        when (type) {
            SageNavIconType.DRAFT -> {
                val path = Path().apply {
                    moveTo(w * 0.5f, h * 0.10f)
                    lineTo(w * 0.88f, h * 0.28f)
                    lineTo(w * 0.82f, h * 0.64f)
                    quadraticTo(w * 0.5f, h * 0.92f, w * 0.5f, h * 0.92f)
                    quadraticTo(w * 0.5f, h * 0.92f, w * 0.18f, h * 0.64f)
                    lineTo(w * 0.12f, h * 0.28f)
                    close()
                }
                if (selected) {
                    drawPath(path, tint)
                } else {
                    drawPath(path, tint, style = Stroke(sw, join = StrokeJoin.Round))
                }
            }
            SageNavIconType.ITEMS -> {
                val r = CornerRadius(4.dp.toPx(), 4.dp.toPx())
                drawRoundRect(
                    color = tint,
                    topLeft = Offset(w * 0.14f, h * 0.16f),
                    size = Size(w * 0.72f, h * 0.68f),
                    cornerRadius = r,
                    style = Stroke(sw)
                )
                drawLine(tint, Offset(w * 0.34f, h * 0.62f), Offset(w * 0.34f, h * 0.48f), sw, StrokeCap.Round)
                drawLine(tint, Offset(w * 0.50f, h * 0.62f), Offset(w * 0.50f, h * 0.34f), sw, StrokeCap.Round)
                drawLine(tint, Offset(w * 0.66f, h * 0.62f), Offset(w * 0.66f, h * 0.42f), sw, StrokeCap.Round)
            }
            SageNavIconType.MASTERY -> {
                val path = Path().apply {
                    moveTo(w * 0.5f, h * 0.10f)
                    lineTo(w * 0.62f, h * 0.38f)
                    lineTo(w * 0.92f, h * 0.40f)
                    lineTo(w * 0.69f, h * 0.60f)
                    lineTo(w * 0.76f, h * 0.90f)
                    lineTo(w * 0.5f, h * 0.74f)
                    lineTo(w * 0.24f, h * 0.90f)
                    lineTo(w * 0.31f, h * 0.60f)
                    lineTo(w * 0.08f, h * 0.40f)
                    lineTo(w * 0.38f, h * 0.38f)
                    close()
                }
                if (selected) {
                    drawPath(path, tint)
                } else {
                    drawPath(path, tint, style = Stroke(sw, join = StrokeJoin.Round))
                }
            }
            SageNavIconType.OVERLAY -> {
                drawRoundRect(
                    color = tint,
                    topLeft = Offset(w * 0.14f, h * 0.20f),
                    size = Size(w * 0.72f, h * 0.26f),
                    cornerRadius = CornerRadius(3.dp.toPx(), 3.dp.toPx()),
                    style = Stroke(sw)
                )
                drawRoundRect(
                    color = tint,
                    topLeft = Offset(w * 0.14f, h * 0.56f),
                    size = Size(w * 0.72f, h * 0.26f),
                    cornerRadius = CornerRadius(3.dp.toPx(), 3.dp.toPx()),
                    style = Stroke(sw)
                )
            }
        }
    }
}
