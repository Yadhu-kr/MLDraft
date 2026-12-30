package com.draftforge.mlcounter.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import coil.size.Precision
import com.draftforge.mlcounter.data.model.Hero
import com.draftforge.mlcounter.data.model.Item
import com.draftforge.mlcounter.ui.theme.SageTheme

/**
 * Circular portrait matching the reference's airy circular activity avatars.
 * Uses explicit pixel decode size + RGB_565 + crossfade(false) for zero scroll jank.
 */
@Composable
fun HeroAvatar(
    hero: Hero?,
    size: Dp = 44.dp,
    borderColor: Color? = null,
    borderWidth: Dp = 2.dp,
    modifier: Modifier = Modifier
) {
    val p = SageTheme.palette
    val context = LocalContext.current
    val sizePx = with(LocalDensity.current) { size.roundToPx() }.coerceAtLeast(32)
    val url = hero?.headUrl.orEmpty()

    val request = remember(url, sizePx) {
        if (url.isNotBlank()) {
            ImageRequest.Builder(context)
                .data(url)
                .size(sizePx, sizePx)
                .precision(Precision.INEXACT)
                .crossfade(false)
                .build()
        } else null
    }

    val ringMod = if (borderColor != null) {
        Modifier.border(borderWidth, borderColor, CircleShape)
    } else {
        Modifier
    }

    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(p.surfaceSubtle)
            .then(ringMod),
        contentAlignment = Alignment.Center
    ) {
        if (request != null) {
            AsyncImage(
                model = request,
                contentDescription = hero?.name,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(size)
                    .clip(CircleShape)
            )
        } else {
            Text(
                text = hero?.name?.take(2)?.uppercase() ?: "+",
                color = if (hero != null) p.ink else p.inkMuted,
                fontSize = (size.value * 0.34f).sp,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
fun ItemAvatar(
    item: Item,
    size: Dp = 42.dp,
    modifier: Modifier = Modifier
) {
    val p = SageTheme.palette
    val context = LocalContext.current
    val sizePx = with(LocalDensity.current) { size.roundToPx() }.coerceAtLeast(32)

    val tintBg = when {
        item.category.contains("Attack", true) -> p.pastelCoral.copy(alpha = 0.22f)
        item.category.contains("Magic", true) -> p.pastelBlue.copy(alpha = 0.24f)
        item.category.contains("Defense", true) -> p.pastelYellow.copy(alpha = 0.26f)
        item.category.contains("Movement", true) -> p.pastelGreen.copy(alpha = 0.22f)
        else -> p.surfaceSubtle
    }
    val tintFg = when {
        item.category.contains("Attack", true) -> p.errText
        item.category.contains("Magic", true) -> p.blueText
        item.category.contains("Defense", true) -> p.warnText
        item.category.contains("Movement", true) -> p.okText
        else -> p.inkMuted
    }

    val request = remember(item.iconUrl, sizePx) {
        if (item.iconUrl.isNotBlank()) {
            ImageRequest.Builder(context)
                .data(item.iconUrl)
                .size(sizePx, sizePx)
                .precision(Precision.INEXACT)
                .crossfade(false)
                .build()
        } else null
    }

    val code = remember(item.category) {
        when {
            item.category.contains("Attack", true) && item.category.contains("Magic", true) -> "HYB"
            item.category.contains("Attack", true) -> "ATK"
            item.category.contains("Magic", true) -> "MAG"
            item.category.contains("Defense", true) -> "DEF"
            item.category.contains("Movement", true) -> "MOV"
            else -> "ITM"
        }
    }

    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(tintBg),
        contentAlignment = Alignment.Center
    ) {
        if (request != null) {
            AsyncImage(
                model = request,
                contentDescription = item.name,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(size)
                    .clip(CircleShape)
            )
        } else {
            Text(
                text = code,
                color = tintFg,
                fontSize = 10.5.sp,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

private val PICKER_ROLES = listOf(
    "ALL" to "All",
    "MASTERED" to "★ Starred",
    "Tank" to "Tank",
    "Fighter" to "Fighter",
    "Assassin" to "Assassin",
    "Marksman" to "MM",
    "Mage" to "Mage",
    "Support" to "Support"
)

@Composable
fun HeroPickerScreen(
    title: String,
    heroes: List<Hero>,
    masteredIds: Set<Int>,
    disabledIds: Set<Int>,
    currentHeroId: Int? = null,
    onSelect: (Hero) -> Unit,
    onClearSlot: (() -> Unit)? = null,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    val p = SageTheme.palette
    var query by remember { mutableStateOf("") }
    var selectedRole by remember { mutableStateOf("ALL") }

    val filtered = remember(heroes, query, selectedRole, masteredIds) {
        val q = query.trim()
        heroes.filter { h ->
            val roleOk = when (selectedRole) {
                "ALL" -> true
                "MASTERED" -> h.id in masteredIds
                else -> h.roles.any { it.equals(selectedRole, true) }
            }
            val qOk = q.isEmpty() ||
                h.name.contains(q, ignoreCase = true) ||
                h.roles.any { it.contains(q, ignoreCase = true) } ||
                h.lanes.any { it.contains(q, ignoreCase = true) }
            roleOk && qOk
        }.sortedBy { it.name }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(p.bg)
    ) {
        SagePillBackHeader(title = title, onBack = onBack)

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (currentHeroId != null && onClearSlot != null) {
                SageActionButton(
                    label = "Clear this slot",
                    primary = false,
                    onClick = onClearSlot,
                    modifier = Modifier.fillMaxWidth()
                )
            }
            SagePillSearchBar(
                query = query,
                onQueryChange = { query = it },
                placeholder = "Search hero, role, or lane..."
            )
            SageFilterPills(
                options = PICKER_ROLES,
                selectedKeys = setOf(selectedRole),
                onToggle = { selectedRole = it }
            )
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 18.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(
                items = filtered,
                key = { it.id },
                contentType = { "picker_hero" }
            ) { hero ->
                val isCurrent = hero.id == currentHeroId
                val isDisabled = hero.id in disabledIds && !isCurrent
                val isMastered = hero.id in masteredIds

                SageCard(
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                    modifier = Modifier.clickable(enabled = !isDisabled) { onSelect(hero) }
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 46.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        HeroAvatar(
                            hero = hero,
                            size = 44.dp,
                            borderColor = when {
                                isCurrent -> p.pastelGreen
                                isMastered -> p.pastelYellow
                                else -> null
                            }
                        )
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = hero.name,
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.5.sp,
                                color = if (isDisabled) p.inkMuted else p.ink,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${hero.tier} · ${hero.roles.joinToString("/")} · ${hero.lanes.joinToString("/") { it.replace(" Lane", "") }}",
                                fontSize = 11.5.sp,
                                color = p.inkMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        when {
                            isCurrent -> Text("Selected", fontSize = 11.5.sp, fontWeight = FontWeight.Bold, color = p.okText)
                            isDisabled -> Text("Picked", fontSize = 11.5.sp, fontWeight = FontWeight.Medium, color = p.inkMuted)
                            isMastered -> Text("★", fontSize = 17.sp, color = p.warnText)
                            else -> Text("${"%.1f".format(hero.winRatePct)}%", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = p.inkMuted)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun SageCardDivider(modifier: Modifier = Modifier) {
    HorizontalDivider(
        thickness = 1.dp,
        color = SageTheme.palette.divider,
        modifier = modifier
    )
}
