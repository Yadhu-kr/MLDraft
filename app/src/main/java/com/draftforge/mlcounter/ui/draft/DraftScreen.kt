package com.draftforge.mlcounter.ui.draft

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.draftforge.mlcounter.data.model.Hero
import com.draftforge.mlcounter.domain.CounterItemEngine
import com.draftforge.mlcounter.domain.HeroRecommendation
import com.draftforge.mlcounter.domain.ItemPriority
import com.draftforge.mlcounter.domain.ItemRecommendation
import com.draftforge.mlcounter.ui.components.HeroAvatar
import com.draftforge.mlcounter.ui.components.HeroPickerBottomSheet
import com.draftforge.mlcounter.ui.components.ItemAvatar
import com.draftforge.mlcounter.ui.components.TagChip
import com.draftforge.mlcounter.ui.components.TierBadge
import com.draftforge.mlcounter.ui.theme.TacticalColors

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DraftScreen(
    viewModel: DraftViewModel,
    onLaunchOverlay: () -> Unit
) {
    val state by viewModel.uiState.collectAsState()
    val db = state.database
    val heroesById = db?.heroesById.orEmpty()

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(TacticalColors.Background),
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Header
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "DraftForge",
                        color = TacticalColors.TextPrimary,
                        fontSize = 22.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Text(
                        text = if (db != null) "${db.heroes.size} heroes · ${db.rankTier}" else "Loading database...",
                        color = TacticalColors.TextSecondary,
                        fontSize = 11.5.sp
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { viewModel.resetDraft() }) {
                        Icon(Icons.Default.Refresh, contentDescription = "Reset Draft", tint = TacticalColors.TextSecondary)
                    }
                    Button(
                        onClick = onLaunchOverlay,
                        colors = ButtonDefaults.buttonColors(containerColor = TacticalColors.CyanDim),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Icon(Icons.Default.Layers, contentDescription = null, modifier = Modifier.size(16.dp), tint = Color.White)
                        Spacer(Modifier.width(5.dp))
                        Text("Live HUD", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        // Enemy team strip
        item {
            TeamStripCard(
                title = "ENEMY PICKS",
                accent = TacticalColors.Crimson,
                slotIds = state.draftState.enemyIds,
                heroesById = heroesById,
                onSlotTap = { idx -> viewModel.openPicker(PickerTargetType.ENEMY, idx) },
                onSlotClear = { idx -> viewModel.clearEnemySlot(idx) }
            )
        }

        // Ally team strip
        item {
            TeamStripCard(
                title = "ALLY PICKS",
                accent = TacticalColors.Cyan,
                slotIds = state.draftState.allyIds,
                heroesById = heroesById,
                onSlotTap = { idx -> viewModel.openPicker(PickerTargetType.ALLY, idx) },
                onSlotClear = { idx -> viewModel.clearAllySlot(idx) }
            )
        }

        // Collapsible Bans strip
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(TacticalColors.Surface)
                    .border(1.dp, TacticalColors.Border, RoundedCornerShape(12.dp))
                    .padding(horizontal = 12.dp, vertical = 8.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { viewModel.toggleShowBans() },
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "BANS (${state.draftState.banIds.size})",
                        color = TacticalColors.TextSecondary,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = if (state.showBans) "Hide" else "Edit",
                        color = TacticalColors.Cyan,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                if (state.showBans) {
                    Spacer(Modifier.height(8.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        state.draftState.banIds.forEach { banId ->
                            val hero = heroesById[banId]
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(20.dp))
                                    .background(TacticalColors.CardElevated)
                                    .padding(start = 4.dp, end = 6.dp, top = 3.dp, bottom = 3.dp)
                            ) {
                                HeroAvatar(hero = hero, size = 22.dp, borderColor = TacticalColors.TextMuted)
                                Spacer(Modifier.width(5.dp))
                                Text(hero?.name ?: "#$banId", color = TacticalColors.TextPrimary, fontSize = 11.sp)
                                Spacer(Modifier.width(4.dp))
                                Icon(
                                    Icons.Default.Close,
                                    contentDescription = "Remove ban",
                                    tint = TacticalColors.TextMuted,
                                    modifier = Modifier
                                        .size(14.dp)
                                        .clickable { viewModel.removeBan(banId) }
                                )
                            }
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .clip(RoundedCornerShape(20.dp))
                                .border(1.dp, TacticalColors.Border, RoundedCornerShape(20.dp))
                                .clickable { viewModel.openPicker(PickerTargetType.BAN, 0) }
                                .padding(horizontal = 10.dp, vertical = 5.dp)
                        ) {
                            Icon(Icons.Default.Add, contentDescription = null, tint = TacticalColors.Cyan, modifier = Modifier.size(14.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Add Ban", color = TacticalColors.Cyan, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
        }

        // Advantage gauge & warnings
        item {
            AdvantageCard(
                advantage = state.analysis.allyAdvantageScore,
                missingLanes = state.analysis.missingLanes,
                warnings = state.analysis.teamWarnings
            )
        }

        // Toggle between Counter Picks & Counter Items
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(TacticalColors.Surface)
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                SegmentedTabButton(
                    text = "Counter Picks (${state.analysis.recommendations.size})",
                    selected = state.activeResultTab == DraftResultTab.COUNTERS,
                    onClick = { viewModel.setResultTab(DraftResultTab.COUNTERS) },
                    modifier = Modifier.weight(1f)
                )
                SegmentedTabButton(
                    text = "Counter Items (${state.itemRecommendations.size})",
                    selected = state.activeResultTab == DraftResultTab.ITEMS,
                    onClick = { viewModel.setResultTab(DraftResultTab.ITEMS) },
                    modifier = Modifier.weight(1f)
                )
            }
        }

        if (state.activeResultTab == DraftResultTab.COUNTERS) {
            item {
                val lanes = listOf("ALL", "Gold Lane", "Mid Lane", "Exp Lane", "Jungle", "Roam")
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    item {
                        FilterChip(
                            selected = state.onlyMastered,
                            onClick = { viewModel.toggleOnlyMastered() },
                            leadingIcon = {
                                Icon(
                                    Icons.Default.Star,
                                    contentDescription = null,
                                    modifier = Modifier.size(14.dp),
                                    tint = if (state.onlyMastered) TacticalColors.Gold else TacticalColors.TextMuted
                                )
                            },
                            label = { Text("Mastered", fontSize = 11.sp) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = TacticalColors.GoldDim,
                                selectedLabelColor = TacticalColors.Gold
                            )
                        )
                    }
                    items(lanes) { lane ->
                        FilterChip(
                            selected = state.laneFilter == lane,
                            onClick = { viewModel.setLaneFilter(lane) },
                            label = { Text(if (lane == "ALL") "All Lanes" else lane.replace(" Lane", ""), fontSize = 11.sp) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = TacticalColors.CyanDim,
                                selectedLabelColor = Color.White
                            )
                        )
                    }
                }
            }

            if (state.analysis.recommendations.isEmpty()) {
                item {
                    EmptyHintCard("No heroes match the current filters. Pick enemy heroes or clear the Mastered filter.")
                }
            } else {
                items(state.analysis.recommendations, key = { it.hero.id }) { rec ->
                    CounterPickCard(
                        rec = rec,
                        onToggleMastered = { viewModel.toggleMasteredHero(rec.hero.id) }
                    )
                }
            }
        } else {
            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(CounterItemEngine.ROLE_FILTERS) { role ->
                        FilterChip(
                            selected = state.itemRoleFilter == role,
                            onClick = { viewModel.setItemRoleFilter(role) },
                            label = { Text(if (role == "ALL") "Your Role: All" else role, fontSize = 11.sp) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = TacticalColors.CyanDim,
                                selectedLabelColor = Color.White
                            )
                        )
                    }
                }
            }

            if (state.itemRecommendations.isEmpty()) {
                item {
                    EmptyHintCard("Pick at least 1 enemy hero above to get smart counter-item suggestions.")
                }
            } else {
                items(state.itemRecommendations, key = { it.item.slug }) { rec ->
                    CounterItemCard(rec = rec)
                }
            }
        }
    }

    state.pickerTarget?.let { target ->
        if (db != null) {
            val title = when (target.type) {
                PickerTargetType.ENEMY -> "Pick Enemy #${target.slotIndex + 1}"
                PickerTargetType.ALLY -> "Pick Ally #${target.slotIndex + 1}"
                PickerTargetType.BAN -> "Ban a Hero"
            }
            HeroPickerBottomSheet(
                title = title,
                heroes = db.heroes,
                masteredIds = state.userProfile.masteredHeroIds,
                disabledIds = state.draftState.unavailableIds,
                onSelect = { hero -> viewModel.assignHero(hero.id) },
                onDismiss = { viewModel.closePicker() }
            )
        }
    }
}

@Composable
private fun TeamStripCard(
    title: String,
    accent: Color,
    slotIds: List<Int?>,
    heroesById: Map<Int, Hero>,
    onSlotTap: (Int) -> Unit,
    onSlotClear: (Int) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(TacticalColors.Surface)
            .border(1.dp, accent.copy(alpha = 0.4f), RoundedCornerShape(14.dp))
            .padding(12.dp)
    ) {
        Text(
            text = title,
            color = accent,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.8.sp
        )
        Spacer(Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            slotIds.forEachIndexed { idx, heroId ->
                val hero = heroId?.let { heroesById[it] }
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(10.dp))
                        .background(TacticalColors.Card)
                        .clickable { onSlotTap(idx) }
                        .padding(vertical = 7.dp, horizontal = 2.dp)
                ) {
                    Box {
                        HeroAvatar(
                            hero = hero,
                            size = 42.dp,
                            borderColor = if (hero != null) accent else TacticalColors.Border
                        )
                        if (hero != null) {
                            Box(
                                modifier = Modifier
                                    .size(16.dp)
                                    .align(Alignment.TopEnd)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(TacticalColors.Background)
                                    .clickable { onSlotClear(idx) },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    Icons.Default.Close,
                                    contentDescription = "Clear",
                                    tint = TacticalColors.TextPrimary,
                                    modifier = Modifier.size(10.dp)
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = hero?.name ?: "Slot ${idx + 1}",
                        color = if (hero != null) TacticalColors.TextPrimary else TacticalColors.TextMuted,
                        fontSize = 10.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun AdvantageCard(
    advantage: Double,
    missingLanes: List<String>,
    warnings: List<String>
) {
    val progress = ((advantage + 100.0) / 200.0).toFloat().coerceIn(0f, 1f)
    val labelColor = when {
        advantage > 6.0 -> TacticalColors.Emerald
        advantage < -6.0 -> TacticalColors.Crimson
        else -> TacticalColors.Cyan
    }
    val statusLabel = when {
        advantage > 6.0 -> "Ally Favored (+${"%.1f".format(advantage)})"
        advantage < -6.0 -> "Enemy Favored (${"%.1f".format(advantage)})"
        else -> "Even Draft (${"%.1f".format(advantage)})"
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(TacticalColors.Surface)
            .border(1.dp, TacticalColors.Border, RoundedCornerShape(12.dp))
            .padding(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("DRAFT ADVANTAGE", color = TacticalColors.TextMuted, fontSize = 10.sp, fontWeight = FontWeight.Bold)
            Text(statusLabel, color = labelColor, fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.height(6.dp))
        LinearProgressIndicator(
            progress = { progress },
            color = labelColor,
            trackColor = TacticalColors.CrimsonDim,
            modifier = Modifier
                .fillMaxWidth()
                .height(7.dp)
                .clip(RoundedCornerShape(4.dp))
        )
        if (missingLanes.isNotEmpty() && missingLanes.size < 5) {
            Spacer(Modifier.height(6.dp))
            Text(
                text = "Open roles: ${missingLanes.joinToString(", ") { it.replace(" Lane", "") }}",
                color = TacticalColors.TextSecondary,
                fontSize = 10.5.sp
            )
        }
        warnings.forEach { warning ->
            Spacer(Modifier.height(4.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Warning, contentDescription = null, tint = TacticalColors.Gold, modifier = Modifier.size(13.dp))
                Spacer(Modifier.width(5.dp))
                Text(warning, color = TacticalColors.Gold, fontSize = 11.sp)
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CounterPickCard(
    rec: HeroRecommendation,
    onToggleMastered: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(TacticalColors.Card)
            .border(
                1.dp,
                if (rec.isMastered) TacticalColors.Gold.copy(alpha = 0.6f) else TacticalColors.Border,
                RoundedCornerShape(14.dp)
            )
            .padding(12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            HeroAvatar(
                hero = rec.hero,
                size = 50.dp,
                borderColor = if (rec.isMastered) TacticalColors.Gold else TacticalColors.Cyan
            )
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = rec.hero.name,
                        color = TacticalColors.TextPrimary,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold
                    )
                    TierBadge(rec.hero.tier)
                }
                Spacer(Modifier.height(2.dp))
                Text(
                    text = "${rec.hero.roles.joinToString("/")} · ${rec.hero.lanes.joinToString("/") { it.replace(" Lane", "") }} · WR ${"%.1f".format(rec.hero.winRatePct)}%",
                    color = TacticalColors.TextSecondary,
                    fontSize = 11.sp
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = "${"%.0f".format(rec.totalScore)}",
                    color = TacticalColors.Emerald,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.ExtraBold
                )
                Text("SCORE", color = TacticalColors.TextMuted, fontSize = 9.sp, fontWeight = FontWeight.Bold)
            }
            IconButton(onClick = onToggleMastered, modifier = Modifier.size(32.dp)) {
                Icon(
                    imageVector = if (rec.isMastered) Icons.Default.Star else Icons.Default.StarBorder,
                    contentDescription = "Toggle mastered",
                    tint = if (rec.isMastered) TacticalColors.Gold else TacticalColors.TextMuted,
                    modifier = Modifier.size(20.dp)
                )
            }
        }

        val chips = buildList {
            rec.tacticalTags.forEach { add(Triple(it, TacticalColors.CyanDim.copy(alpha = 0.55f), TacticalColors.Cyan)) }
            rec.counterReasons.take(3).forEach { r ->
                val sign = if (r.deltaPct >= 0) "+" else ""
                val bg = if (r.isPositive) TacticalColors.EmeraldDim else TacticalColors.CrimsonDim
                val fg = if (r.isPositive) TacticalColors.Emerald else TacticalColors.Crimson
                add(Triple("${r.label} $sign${"%.1f".format(r.deltaPct)}%", bg, fg))
            }
            rec.synergyReasons.take(2).forEach { s ->
                add(Triple("${s.label} +${"%.1f".format(s.deltaPct)}%", TacticalColors.GoldDim, TacticalColors.Gold))
            }
        }

        if (chips.isNotEmpty()) {
            Spacer(Modifier.height(8.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                chips.forEach { (label, bg, fg) -> TagChip(label, bg, fg) }
            }
        }
    }
}

@Composable
private fun CounterItemCard(rec: ItemRecommendation) {
    val isCore = rec.priority == ItemPriority.CORE
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(TacticalColors.Card)
            .border(
                1.dp,
                if (isCore) TacticalColors.Gold.copy(alpha = 0.6f) else TacticalColors.Border,
                RoundedCornerShape(14.dp)
            )
            .padding(12.dp),
        verticalAlignment = Alignment.Top
    ) {
        ItemAvatar(item = rec.item, size = 46.dp)
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = rec.item.name,
                    color = TacticalColors.TextPrimary,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold
                )
                TagChip(
                    text = if (isCore) "CORE" else "SITUATIONAL",
                    bg = if (isCore) TacticalColors.GoldDim else TacticalColors.CardElevated,
                    fg = if (isCore) TacticalColors.Gold else TacticalColors.TextSecondary
                )
            }
            Spacer(Modifier.height(2.dp))
            Text(
                text = "${rec.item.category} · ${rec.item.price}g · For ${rec.item.suitableRoles.joinToString(", ")}",
                color = TacticalColors.Cyan,
                fontSize = 10.5.sp
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = rec.reason,
                color = TacticalColors.TextSecondary,
                fontSize = 11.5.sp,
                lineHeight = 15.sp
            )
        }
    }
}

@Composable
private fun SegmentedTabButton(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(if (selected) TacticalColors.CyanDim else Color.Transparent)
            .clickable { onClick() }
            .padding(vertical = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            color = if (selected) Color.White else TacticalColors.TextSecondary,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
private fun EmptyHintCard(text: String) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(TacticalColors.Surface)
            .border(1.dp, TacticalColors.Border, RoundedCornerShape(12.dp))
            .padding(20.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(text = text, color = TacticalColors.TextSecondary, fontSize = 12.5.sp)
    }
}
