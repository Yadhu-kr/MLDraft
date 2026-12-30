package com.draftforge.mlcounter.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableFloatState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.draftforge.mlcounter.ui.theme.TuiTheme

val HairShape = RoundedCornerShape(2.dp)

/**
 * Draws a faint hairline coordinate grid directly behind content at zero recomposition cost.
 * Reading [scrollOffsetY] exclusively inside drawBehind shifts horizontal lines 1:1 with scroll.
 */
fun Modifier.matrixGridBackground(
    gridColor: Color,
    cellDp: Dp = 24.dp,
    scrollOffsetY: () -> Float = { 0f }
): Modifier = drawBehind {
    val step = cellDp.toPx()
    if (step <= 0f) return@drawBehind
    val stroke = 0.6.dp.toPx()
    var x = 0f
    while (x <= size.width) {
        drawLine(
            color = gridColor,
            start = Offset(x, 0f),
            end = Offset(x, size.height),
            strokeWidth = stroke
        )
        x += step
    }
    val offsetY = scrollOffsetY()
    val modY = ((offsetY % step) + step) % step
    var y = modY - step
    while (y <= size.height) {
        if (y >= 0f) {
            drawLine(
                color = gridColor,
                start = Offset(0f, y),
                end = Offset(size.width, y),
                strokeWidth = stroke
            )
        }
        y += step
    }
}

/**
 * Wraps any scrollable screen so the 24dp Espresso/Parchment coordinate grid scrolls smoothly
 * 1:1 with nested vertical scroll deltas without triggering recompositions.
 */
@Composable
fun MatrixScrollGridContainer(
    gridOffsetY: MutableFloatState,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    val p = TuiTheme.palette
    val nestedConnection = remember(gridOffsetY) {
        object : NestedScrollConnection {
            override fun onPostScroll(
                consumed: Offset,
                available: Offset,
                source: NestedScrollSource
            ): Offset {
                if (consumed.y != 0f) {
                    gridOffsetY.floatValue += consumed.y
                }
                return Offset.Zero
            }
        }
    }
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(p.bg)
            .matrixGridBackground(
                gridColor = p.gridLine,
                cellDp = 24.dp,
                scrollOffsetY = { gridOffsetY.floatValue }
            )
            .nestedScroll(nestedConnection),
        content = content
    )
}

/**
 * Open L-shaped corner reticles framing a viewport canvas — no closed boxy card border.
 */
@Composable
fun ReticleViewport(
    modifier: Modifier = Modifier,
    borderColor: Color? = null,
    contentPadding: Dp = 14.dp,
    content: @Composable BoxScope.() -> Unit
) {
    val p = TuiTheme.palette
    val strokeColor = borderColor ?: p.borderStrong
    Box(
        modifier = modifier
            .fillMaxWidth()
            .drawBehind {
                val arm = 14.dp.toPx()
                val sw = 1.dp.toPx()
                val w = size.width
                val h = size.height
                drawLine(strokeColor, Offset(0f, 0f), Offset(arm, 0f), sw)
                drawLine(strokeColor, Offset(0f, 0f), Offset(0f, arm), sw)
                drawLine(strokeColor, Offset(w - arm, 0f), Offset(w, 0f), sw)
                drawLine(strokeColor, Offset(w, 0f), Offset(w, arm), sw)
                drawLine(strokeColor, Offset(0f, h - arm), Offset(0f, h), sw)
                drawLine(strokeColor, Offset(0f, h), Offset(arm, h), sw)
                drawLine(strokeColor, Offset(w, h - arm), Offset(w, h), sw)
                drawLine(strokeColor, Offset(w - arm, h), Offset(w, h), sw)
            }
            .padding(contentPadding),
        content = content
    )
}

/**
 * Signature unboxed tabular row with dynamically drawn dotted leader (never wraps or overflows).
 */
@Composable
fun DottedLeaderRow(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    valueColor: Color? = null,
    subtitle: String? = null,
    showChevron: Boolean = false,
    minHeight: Dp = 48.dp,
    onClick: (() -> Unit)? = null
) {
    val p = TuiTheme.palette
    val resolvedValueColor = valueColor ?: p.ink
    val rowMod = modifier
        .fillMaxWidth()
        .defaultMinSize(minHeight = minHeight)
        .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
        .padding(vertical = 6.dp)

    Column(modifier = rowMod, verticalArrangement = Arrangement.Center) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = label,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Medium,
                fontSize = 12.5.sp,
                letterSpacing = 0.4.sp,
                color = p.ink,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Canvas(
                modifier = Modifier
                    .weight(1f)
                    .height(10.dp)
                    .padding(horizontal = 8.dp)
            ) {
                val dotGap = 5.dp.toPx()
                val dotR = 1.dp.toPx()
                val cy = size.height * 0.72f
                var x = dotGap * 0.5f
                while (x < size.width - dotGap * 0.3f) {
                    drawCircle(
                        color = p.inkSubtle,
                        radius = dotR,
                        center = Offset(x, cy)
                    )
                    x += dotGap
                }
            }
            Text(
                text = if (showChevron) "$value ›" else value,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold,
                fontSize = 12.5.sp,
                letterSpacing = 0.3.sp,
                color = resolvedValueColor,
                maxLines = 1,
                softWrap = false
            )
        }
        if (!subtitle.isNullOrBlank()) {
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = subtitle,
                fontFamily = FontFamily.Monospace,
                fontSize = 11.sp,
                lineHeight = 14.sp,
                color = p.inkMuted,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun DottedLeaderToggleRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null
) {
    val p = TuiTheme.palette
    DottedLeaderRow(
        label = label,
        value = if (checked) "ON" else "OFF",
        valueColor = if (checked) p.ok else p.inkMuted,
        subtitle = subtitle,
        onClick = { onCheckedChange(!checked) },
        modifier = modifier
    )
}

/**
 * Iconic vertical-cell segmented meter bar echoing Bubble's bottom scale.
 */
@Composable
fun SegmentedMeterBar(
    fraction: Float,
    modifier: Modifier = Modifier,
    cellCount: Int = 26,
    heightDp: Dp = 14.dp,
    activeColor: Color? = null,
    inactiveColor: Color? = null
) {
    val p = TuiTheme.palette
    val clamped = fraction.coerceIn(0f, 1f)
    val fillCol = activeColor ?: p.ink
    val emptyCol = inactiveColor ?: p.inkSubtle

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(heightDp)
    ) {
        val count = cellCount.coerceAtLeast(4)
        val gap = 2.dp.toPx()
        val cw = ((size.width - gap * (count - 1)) / count).coerceAtLeast(1f)
        val filledCount = (clamped * count).toInt()
        val stroke = Stroke(width = 0.8.dp.toPx())
        for (i in 0 until count) {
            val left = i * (cw + gap)
            if (i < filledCount) {
                drawRect(
                    color = fillCol,
                    topLeft = Offset(left, 0f),
                    size = Size(cw, size.height)
                )
            } else {
                drawRect(
                    color = emptyCol.copy(alpha = 0.22f),
                    topLeft = Offset(left, 0f),
                    size = Size(cw, size.height)
                )
                drawRect(
                    color = emptyCol,
                    topLeft = Offset(left, 0f),
                    size = Size(cw, size.height),
                    style = stroke
                )
            }
        }
    }
}

/**
 * Interactive drag/tap segmented meter slider (commits on release).
 */
@Composable
fun SegmentedSliderControl(
    label: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    valueLabel: String,
    onValueChange: (Float) -> Unit,
    onValueChangeFinished: () -> Unit,
    modifier: Modifier = Modifier,
    cellCount: Int = 24
) {
    val span = (valueRange.endInclusive - valueRange.start).coerceAtLeast(0.001f)
    val fraction = ((value - valueRange.start) / span).coerceIn(0f, 1f)
    val currentOnChange by rememberUpdatedState(onValueChange)
    val currentOnFinished by rememberUpdatedState(onValueChangeFinished)

    Column(modifier = modifier.fillMaxWidth()) {
        DottedLeaderRow(label = label, value = valueLabel, minHeight = 36.dp)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(44.dp)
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
            SegmentedMeterBar(
                fraction = fraction,
                cellCount = cellCount,
                heightDp = 16.dp
            )
        }
    }
}

@Composable
fun <T> MatrixSegmentedChoice(
    options: List<Pair<T, String>>,
    selected: T,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier
) {
    val p = TuiTheme.palette
    Row(
        modifier = modifier
            .fillMaxWidth()
            .border(1.dp, p.borderStrong, HairShape)
            .background(p.surface, HairShape)
            .padding(3.dp),
        horizontalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        options.forEach { (value, label) ->
            val isSelected = value == selected
            Box(
                modifier = Modifier
                    .weight(1f)
                    .defaultMinSize(minHeight = 40.dp)
                    .clip(HairShape)
                    .background(if (isSelected) p.accent else Color.Transparent)
                    .clickable { onSelect(value) }
                    .padding(horizontal = 6.dp, vertical = 8.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = label,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                    fontSize = 11.5.sp,
                    letterSpacing = 0.5.sp,
                    color = if (isSelected) p.onAccent else p.inkMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
fun MatrixActionButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    primary: Boolean = true,
    danger: Boolean = false,
    enabled: Boolean = true
) {
    val p = TuiTheme.palette
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && enabled) 0.98f else 1f,
        animationSpec = tween(durationMillis = 90),
        label = "matrix_btn_scale"
    )

    val bg = when {
        !enabled -> p.surface
        danger -> p.err
        primary -> p.accent
        else -> Color.Transparent
    }
    val fg = when {
        !enabled -> p.inkMuted
        danger -> p.onAccent
        primary -> p.onAccent
        else -> p.ink
    }
    val stroke = when {
        !enabled -> p.border
        danger -> p.err
        primary -> p.accent
        else -> p.borderStrong
    }

    Box(
        modifier = modifier
            .defaultMinSize(minHeight = 48.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(HairShape)
            .background(bg)
            .border(1.dp, stroke, HairShape)
            .clickable(
                enabled = enabled,
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            )
            .padding(horizontal = 14.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.Bold,
            fontSize = 12.sp,
            letterSpacing = 0.8.sp,
            color = fg,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun MatrixSectionLabel(
    text: String,
    modifier: Modifier = Modifier,
    trailing: String? = null,
    trailingColor: Color? = null,
    onTrailingClick: (() -> Unit)? = null
) {
    val p = TuiTheme.palette
    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = text,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold,
                fontSize = 10.5.sp,
                letterSpacing = 1.4.sp,
                color = p.inkMuted
            )
            if (!trailing.isNullOrBlank()) {
                Text(
                    text = trailing,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    fontSize = 10.5.sp,
                    letterSpacing = 0.6.sp,
                    color = trailingColor ?: p.ink,
                    modifier = if (onTrailingClick != null) {
                        Modifier
                            .clickable(onClick = onTrailingClick)
                            .padding(vertical = 4.dp, horizontal = 4.dp)
                    } else Modifier
                )
            }
        }
        Spacer(modifier = Modifier.height(6.dp))
        HorizontalDivider(thickness = 1.dp, color = p.border)
    }
}

@Composable
fun MatrixSubScreenHeader(
    title: String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    trailing: String? = null
) {
    val p = TuiTheme.palette
    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = 52.dp)
                .padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                    .clickable(onClick = onBack)
                    .padding(horizontal = 8.dp),
                contentAlignment = Alignment.CenterStart
            ) {
                Text(
                    text = "‹ BACK",
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp,
                    letterSpacing = 0.5.sp,
                    color = p.inkMuted
                )
            }
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = title,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold,
                fontSize = 14.sp,
                letterSpacing = 0.8.sp,
                color = p.ink,
                modifier = Modifier.weight(1f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (!trailing.isNullOrBlank()) {
                Text(
                    text = trailing,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 11.sp,
                    color = p.inkMuted,
                    modifier = Modifier.padding(end = 8.dp)
                )
            }
        }
        HorizontalDivider(thickness = 1.dp, color = p.border)
    }
}

@Composable
fun MatrixSearchInput(
    query: String,
    onQueryChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier
) {
    val p = TuiTheme.palette
    Row(
        modifier = modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 46.dp)
            .border(1.dp, p.borderStrong, HairShape)
            .background(p.surface, HairShape)
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = "/",
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.Bold,
            fontSize = 13.sp,
            color = p.inkMuted
        )
        Spacer(modifier = Modifier.width(8.dp))
        Box(modifier = Modifier.weight(1f)) {
            if (query.isEmpty()) {
                Text(
                    text = placeholder,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 12.5.sp,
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
                    fontFamily = FontFamily.Monospace,
                    fontSize = 12.5.sp,
                    color = p.ink
                ),
                cursorBrush = SolidColor(p.ink),
                modifier = Modifier.fillMaxWidth()
            )
        }
        if (query.isNotEmpty()) {
            Text(
                text = "CLEAR",
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold,
                fontSize = 10.sp,
                color = p.inkMuted,
                modifier = Modifier
                    .clickable { onQueryChange("") }
                    .padding(horizontal = 6.dp, vertical = 10.dp)
            )
        }
    }
}

@Composable
fun MatrixFilterRow(
    options: List<Pair<String, String>>,
    selectedKeys: Set<String>,
    onToggle: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val p = TuiTheme.palette
    LazyRow(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        items(options, key = { it.first }, contentType = { "filter_tab" }) { (key, label) ->
            val selected = key in selectedKeys
            Box(
                modifier = Modifier
                    .defaultMinSize(minHeight = 36.dp)
                    .clip(HairShape)
                    .background(if (selected) p.accent else p.surface)
                    .border(1.dp, if (selected) p.accent else p.border, HairShape)
                    .clickable { onToggle(key) }
                    .padding(horizontal = 10.dp, vertical = 7.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = label,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                    fontSize = 11.sp,
                    letterSpacing = 0.4.sp,
                    color = if (selected) p.onAccent else p.inkMuted,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
fun StatusDot(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier.size(6.dp)) {
        drawRoundRect(
            color = color,
            cornerRadius = CornerRadius(1.dp.toPx(), 1.dp.toPx())
        )
    }
}
