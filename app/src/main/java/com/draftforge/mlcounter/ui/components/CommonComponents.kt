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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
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
import androidx.compose.ui.text.font.FontFamily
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
import com.draftforge.mlcounter.ui.theme.TuiTheme

/**
 * Square hairline-bordered portrait (zero circular alpha mask) with explicit pixel decode size
 * and RGB_565 / crossfade(false) via DraftForgeApplication's shared ImageLoader.
 */
@Composable
fun HeroAvatar(
    hero: Hero?,
    size: Dp = 40.dp,
    borderColor: Color? = null,
    modifier: Modifier = Modifier
) {
    val p = TuiTheme.palette
    val resolvedBorder = borderColor ?: p.borderStrong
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

    Box(
        modifier = modifier
            .size(size)
            .clip(HairShape)
            .background(p.surfaceAlt)
            .border(1.dp, resolvedBorder, HairShape),
        contentAlignment = Alignment.Center
    ) {
        if (request != null) {
            AsyncImage(
                model = request,
                contentDescription = hero?.name,
                contentScale = ContentScale.Crop,
                modifier = Modifier.size(size)
            )
        } else {
            Text(
                text = hero?.name?.take(2)?.uppercase() ?: "+",
                fontFamily = FontFamily.Monospace,
                color = if (hero != null) p.ink else p.inkMuted,
                fontSize = (size.value * 0.30f).sp,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
fun ItemAvatar(
    item: Item,
    size: Dp = 38.dp,
    modifier: Modifier = Modifier
) {
    val p = TuiTheme.palette
    val context = LocalContext.current
    val sizePx = with(LocalDensity.current) { size.roundToPx() }.coerceAtLeast(32)

    val accent = when (item.category.lowercase()) {
        "attack" -> p.err
        "magic" -> p.ink
        "defense" -> p.warn
        "movement" -> p.ok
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
        when (item.category.lowercase()) {
            "attack" -> "ATK"
            "magic" -> "MAG"
            "defense" -> "DEF"
            "movement" -> "MOV"
            "jungling" -> "JNG"
            "roaming" -> "ROM"
            else -> "ITM"
        }
    }

    Box(
        modifier = modifier
            .size(size)
            .clip(HairShape)
            .background(p.surfaceAlt)
            .border(1.dp, accent.copy(alpha = 0.65f), HairShape),
        contentAlignment = Alignment.Center
    ) {
        if (request != null) {
            AsyncImage(
                model = request,
                contentDescription = item.name,
                contentScale = ContentScale.Crop,
                modifier = Modifier.size(size)
            )
        } else {
            Text(
                text = code,
                fontFamily = FontFamily.Monospace,
                color = accent,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.4.sp
            )
        }
    }
}

private val PICKER_ROLES = listOf(
    "ALL" to "ALL",
    "Tank" to "TANK",
    "Fighter" to "FIGHTER",
    "Assassin" to "ASSASSIN",
    "Marksman" to "MM",
    "Mage" to "MAGE",
    "Support" to "SUPPORT"
)

/**
 * Full-screen pushed hero picker — replaces janky ModalBottomSheet with a virtualized LazyColumn.
 */
@Composable
fun HeroPickerScreen(
    title: String,
    heroes: List<Hero>,
    masteredIds: Set<Int>,
    disabledIds: Set<Int>,
    onSelect: (Hero) -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    val p = TuiTheme.palette
    var query by remember { mutableStateOf("") }
    var selectedRole by remember { mutableStateOf("ALL") }

    val filtered = remember(heroes, query, selectedRole, masteredIds) {
        val q = query.trim()
        heroes.filter { h ->
            val roleOk = selectedRole == "ALL" || h.roles.any { it.equals(selectedRole, true) }
            val qOk = q.isEmpty() || h.name.contains(q, ignoreCase = true)
            roleOk && qOk
        }.sortedWith(compareByDescending<Hero> { it.id in masteredIds }.thenBy { it.name })
    }

    Column(modifier = Modifier.fillMaxSize()) {
        MatrixSubScreenHeader(
            title = title,
            trailing = "${filtered.size}",
            onBack = onBack
        )

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            MatrixSearchInput(
                query = query,
                onQueryChange = { query = it },
                placeholder = "SEARCH HERO..."
            )
            MatrixFilterRow(
                options = PICKER_ROLES,
                selectedKeys = setOf(selectedRole),
                onToggle = { selectedRole = it }
            )
        }

        HorizontalDivider(thickness = 1.dp, color = p.border)

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp)
        ) {
            items(
                items = filtered,
                key = { it.id },
                contentType = { "picker_hero" }
            ) { hero ->
                val isDisabled = hero.id in disabledIds
                val isMastered = hero.id in masteredIds
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 56.dp)
                        .clickable(enabled = !isDisabled) { onSelect(hero) }
                        .padding(vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    HeroAvatar(
                        hero = hero,
                        size = 40.dp,
                        borderColor = when {
                            isDisabled -> p.border
                            isMastered -> p.warn
                            else -> p.borderStrong
                        }
                    )
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = hero.name.uppercase(),
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp,
                            color = if (isDisabled) p.inkSubtle else p.ink,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${hero.tier} · ${hero.lanes.joinToString("/") { it.replace(" Lane", "").uppercase() }}",
                            fontFamily = FontFamily.Monospace,
                            fontSize = 10.5.sp,
                            color = p.inkMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    when {
                        isDisabled -> Text(
                            text = "PICKED",
                            fontFamily = FontFamily.Monospace,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = p.inkSubtle
                        )
                        isMastered -> Text(
                            text = "★ MASTERED",
                            fontFamily = FontFamily.Monospace,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = p.warn
                        )
                        else -> Text(
                            text = "${"%.1f".format(hero.winRatePct)}%",
                            fontFamily = FontFamily.Monospace,
                            fontSize = 11.5.sp,
                            color = p.inkMuted
                        )
                    }
                }
                HorizontalDivider(thickness = 1.dp, color = p.border)
            }
        }
    }
}
