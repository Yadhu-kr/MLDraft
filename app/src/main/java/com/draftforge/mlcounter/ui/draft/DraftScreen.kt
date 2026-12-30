package com.draftforge.mlcounter.ui.draft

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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableFloatState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.draftforge.mlcounter.data.model.Hero
import com.draftforge.mlcounter.domain.CounterItemEngine
import com.draftforge.mlcounter.domain.HeroRecommendation
import com.draftforge.mlcounter.domain.ItemPriority
import com.draftforge.mlcounter.domain.ItemRecommendation
import com.draftforge.mlcounter.ui.components.DottedLeaderRow
import com.draftforge.mlcounter.ui.components.DottedLeaderToggleRow
import com.draftforge.mlcounter.ui.components.HairShape
import com.draftforge.mlcounter.ui.components.HeroAvatar
import com.draftforge.mlcounter.ui.components.ItemAvatar
import com.draftforge.mlcounter.ui.components.MatrixActionButton
import com.draftforge.mlcounter.ui.components.MatrixFilterRow
import com.draftforge.mlcounter.ui.components.MatrixScrollGridContainer
import com.draftforge.mlcounter.ui.components.MatrixSectionLabel
import com.draftforge.mlcounter.ui.components.MatrixSegmentedChoice
import com.draftforge.mlcounter.ui.components.ReticleViewport
import com.draftforge.mlcounter.ui.components.SegmentedMeterBar
import com.draftforge.mlcounter.ui.theme.TuiTheme

private val LANE_FILTER_OPTIONS = listOf(
    "ALL" to "ALL",
    "Gold Lane" to "GOLD",
    "Mid Lane" to "MID",
    "Exp Lane" to "EXP",
    "Jungle" to "JUNGLE",
    "Roam" to "ROAM"
)

private val ROLE_FILTER_OPTIONS = CounterItemEngine.ROLE_FILTERS.map { role ->
    role to if (role == "ALL") "ALL" else role.uppercase()
}

@Composable
fun DraftScreen(
    state: DraftUiState,
    viewModel: DraftViewModel,
    listState: LazyListState,
    gridOffsetY: MutableFloatState,
    onLaunchOverlay: () -> Unit,
    onOpenMasteryTab: () -> Unit
) {
    val p = TuiTheme.palette
    val db = state.database
    val heroesById = db?.heroesById.orEmpty()

    val advantage = state.analysis.allyAdvantageScore
    val advantageFraction = ((advantage + 100.0) / 200.0).toFloat().coerceIn(0f, 1f)
    val advantageColor = when {
        advantage > 6.0 -> p.ok
        advantage < -6.0 -> p.err
        else -> p.ink
    }
    val advantageLabel = remember(advantage) {
        when {
            advantage > 6.0 -> "ALLY +${"%.1f".format(advantage)}"
            advantage < -6.0 -> "ENEMY ${"%.1f".format(advantage)}"
            else -> "EVEN ${"%.1f".format(advantage)}"
        }
    }

    MatrixScrollGridContainer(gridOffsetY = gridOffsetY) {
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 18.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Draft Board inside open L-shaped corner reticles
            item(key = "board", contentType = "board") {
                ReticleViewport(contentPadding = 12.dp) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = if (db != null) "${db.heroes.size} HEROES · ${db.rankTier.uppercase()}" else "LOADING DATABASE...",
                                fontFamily = FontFamily.Monospace,
                                fontSize = 10.sp,
                                letterSpacing = 0.8.sp,
                                color = p.inkMuted
                            )
                            Text(
                                text = "RESET",
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold,
                                fontSize = 10.5.sp,
                                letterSpacing = 0.6.sp,
                                color = p.inkMuted,
                                modifier = Modifier
                                    .clickable { viewModel.resetDraft() }
                                    .padding(horizontal = 4.dp, vertical = 2.dp)
                            )
                        }

                        // Enemy row (tap any slot to pick, replace, or clear inside picker)
                        Text(
                            text = "ENEMY PICKS",
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold,
                            fontSize = 10.sp,
                            letterSpacing = 1.2.sp,
                            color = p.err
                        )
                        TeamSlotRow(
                            slotIds = state.draftState.enemyIds,
                            heroesById = heroesById,
                            accent = p.err,
                            onSlotTap = { idx -> viewModel.openPicker(PickerTargetType.ENEMY, idx) }
                        )

                        // Ally row
                        Text(
                            text = "ALLY PICKS",
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold,
                            fontSize = 10.sp,
                            letterSpacing = 1.2.sp,
                            color = p.ok
                        )
                        TeamSlotRow(
                            slotIds = state.draftState.allyIds,
                            heroesById = heroesById,
                            accent = p.ok,
                            onSlotTap = { idx -> viewModel.openPicker(PickerTargetType.ALLY, idx) }
                        )

                        HorizontalDivider(thickness = 1.dp, color = p.border)

                        // Inline Bans strip
                        DottedLeaderRow(
                            label = "BANS (${state.draftState.banIds.size})",
                            value = if (state.showBans) "HIDE" else "EDIT",
                            showChevron = !state.showBans,
                            minHeight = 36.dp,
                            onClick = { viewModel.toggleShowBans() }
                        )
                        if (state.showBans) {
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                state.draftState.banIds.forEach { banId ->
                                    val hero = heroesById[banId]
                                    DottedLeaderRow(
                                        label = hero?.name?.uppercase() ?: "#$banId",
                                        value = "REMOVE",
                                        valueColor = p.err,
                                        minHeight = 36.dp,
                                        onClick = { viewModel.removeBan(banId) }
                                    )
                                }
                                MatrixActionButton(
                                    label = "+ ADD BAN",
                                    primary = false,
                                    onClick = { viewModel.openPicker(PickerTargetType.BAN, 0) },
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                    }
                }
            }

            // Advantage readout + segmented meter
            item(key = "advantage", contentType = "advantage") {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    DottedLeaderRow(
                        label = "ADVANTAGE",
                        value = advantageLabel,
                        valueColor = advantageColor,
                        minHeight = 32.dp
                    )
                    SegmentedMeterBar(
                        fraction = advantageFraction,
                        cellCount = 28,
                        heightDp = 12.dp,
                        activeColor = advantageColor
                    )
                    if (state.analysis.missingLanes.isNotEmpty() && state.analysis.missingLanes.size < 5) {
                        Text(
                            text = "OPEN: ${state.analysis.missingLanes.joinToString(", ") { it.replace(" Lane", "").uppercase() }}",
                            fontFamily = FontFamily.Monospace,
                            fontSize = 10.5.sp,
                            color = p.inkMuted
                        )
                    }
                    state.analysis.teamWarnings.forEach { warning ->
                        Text(
                            text = "! $warning",
                            fontFamily = FontFamily.Monospace,
                            fontSize = 10.5.sp,
                            color = p.warn
                        )
                    }
                }
            }

            // Quick overlay launch button
            item(key = "launch_hud", contentType = "launch_hud") {
                MatrixActionButton(
                    label = "LAUNCH LIVE DRAFT HUD",
                    primary = true,
                    onClick = onLaunchOverlay,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            // Segmented toggle: Counters vs Items
            item(key = "tab_toggle", contentType = "tab_toggle") {
                MatrixSegmentedChoice(
                    options = listOf(
                        DraftResultTab.COUNTERS to "COUNTERS (${state.analysis.recommendations.size})",
                        DraftResultTab.ITEMS to "ITEMS (${state.itemRecommendations.size})"
                    ),
                    selected = state.activeResultTab,
                    onSelect = { viewModel.setResultTab(it) }
                )
            }

            if (state.activeResultTab == DraftResultTab.COUNTERS) {
                item(key = "counter_filters", contentType = "filters") {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        MatrixFilterRow(
                            options = LANE_FILTER_OPTIONS,
                            selectedKeys = setOf(state.laneFilter),
                            onToggle = { viewModel.setLaneFilter(it) }
                        )
                        DottedLeaderToggleRow(
                            label = "MASTERED ONLY",
                            checked = state.onlyMastered,
                            onCheckedChange = { viewModel.toggleOnlyMastered() }
                        )
                        MatrixSectionLabel(text = "RECOMMENDED PICKS")
                    }
                }

                if (state.analysis.recommendations.isEmpty()) {
                    item(key = "empty_counters", contentType = "empty") {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.padding(vertical = 12.dp)
                        ) {
                            Text(
                                text = if (state.onlyMastered && state.userProfile.masteredHeroIds.isEmpty()) {
                                    "No mastered heroes saved yet. Star heroes in the Mastery tab or turn off MASTERED ONLY."
                                } else {
                                    "No heroes match current filters. Pick enemy heroes or adjust lane/mastered filters."
                                },
                                fontFamily = FontFamily.Monospace,
                                fontSize = 12.sp,
                                lineHeight = 18.sp,
                                color = p.inkMuted
                            )
                            if (state.onlyMastered && state.userProfile.masteredHeroIds.isEmpty()) {
                                MatrixActionButton(
                                    label = "OPEN MASTERY TAB",
                                    primary = false,
                                    onClick = onOpenMasteryTab,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                    }
                } else {
                    items(
                        items = state.analysis.recommendations,
                        key = { it.hero.id },
                        contentType = { "counter_row" }
                    ) { rec ->
                        CounterPickRow(
                            rec = rec,
                            onToggleMastered = { viewModel.toggleMasteredHero(rec.hero.id) }
                        )
                    }
                }
            } else {
                item(key = "item_filters", contentType = "filters") {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        MatrixFilterRow(
                            options = ROLE_FILTER_OPTIONS,
                            selectedKeys = setOf(state.itemRoleFilter),
                            onToggle = { viewModel.setItemRoleFilter(it) }
                        )
                        MatrixSectionLabel(text = "COUNTER ITEMS")
                    }
                }

                if (state.itemRecommendations.isEmpty()) {
                    item(key = "empty_items", contentType = "empty") {
                        Text(
                            text = "Pick at least 1 enemy hero above to compute counter-item recommendations.",
                            fontFamily = FontFamily.Monospace,
                            fontSize = 12.sp,
                            lineHeight = 18.sp,
                            color = p.inkMuted,
                            modifier = Modifier.padding(vertical = 12.dp)
                        )
                    }
                } else {
                    items(
                        items = state.itemRecommendations,
                        key = { it.item.slug },
                        contentType = { "item_row" }
                    ) { rec ->
                        CounterItemRow(rec = rec)
                    }
                }
            }
        }
    }
}

@Composable
private fun TeamSlotRow(
    slotIds: List<Int?>,
    heroesById: Map<Int, Hero>,
    accent: Color,
    onSlotTap: (Int) -> Unit
) {
    val p = TuiTheme.palette
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        slotIds.forEachIndexed { idx, heroId ->
            val hero = heroId?.let { heroesById[it] }
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .weight(1f)
                    .defaultMinSize(minHeight = 64.dp)
                    .clip(HairShape)
                    .background(if (hero != null) p.surfaceAlt else p.surface)
                    .border(1.dp, if (hero != null) accent else p.border, HairShape)
                    .clickable { onSlotTap(idx) }
                    .padding(vertical = 6.dp, horizontal = 2.dp)
            ) {
                HeroAvatar(
                    hero = hero,
                    size = 38.dp,
                    borderColor = if (hero != null) accent else p.border
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = hero?.name?.uppercase() ?: "S${idx + 1}",
                    fontFamily = FontFamily.Monospace,
                    fontWeight = if (hero != null) FontWeight.Bold else FontWeight.Normal,
                    fontSize = 9.5.sp,
                    color = if (hero != null) p.ink else p.inkMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun CounterPickRow(
    rec: HeroRecommendation,
    onToggleMastered: () -> Unit
) {
    val p = TuiTheme.palette
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = 60.dp)
                .padding(vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            HeroAvatar(
                hero = rec.hero,
                size = 42.dp,
                borderColor = if (rec.isMastered) p.warn else p.borderStrong
            )
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = rec.hero.name.uppercase(),
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp,
                    color = p.ink,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = rec.metaLine,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 10.sp,
                    color = p.inkMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (rec.primaryReasonLine.isNotEmpty()) {
                    Text(
                        text = rec.primaryReasonLine,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Medium,
                        fontSize = 10.sp,
                        color = if (rec.hasNegativeMatchup) p.err else p.ok,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Spacer(Modifier.width(8.dp))
            Text(
                text = "${"%.0f".format(rec.totalScore)}",
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold,
                fontSize = 16.sp,
                color = if (rec.totalScore >= 0) p.ok else p.err
            )
            Box(
                modifier = Modifier
                    .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                    .clickable(onClick = onToggleMastered),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = if (rec.isMastered) "★" else "☆",
                    fontFamily = FontFamily.Monospace,
                    fontSize = 17.sp,
                    color = if (rec.isMastered) p.warn else p.inkSubtle
                )
            }
        }
        HorizontalDivider(thickness = 1.dp, color = p.border)
    }
}

@Composable
private fun CounterItemRow(rec: ItemRecommendation) {
    val p = TuiTheme.palette
    val isCore = rec.priority == ItemPriority.CORE
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 10.dp),
            verticalAlignment = Alignment.Top
        ) {
            ItemAvatar(item = rec.item, size = 40.dp)
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = rec.item.name.uppercase(),
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.5.sp,
                        color = p.ink,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = if (isCore) "CORE" else "SIT",
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        fontSize = 10.5.sp,
                        color = if (isCore) p.warn else p.inkMuted
                    )
                }
                Text(
                    text = rec.metaLine,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 10.sp,
                    color = p.inkMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(3.dp))
                Text(
                    text = rec.reason,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 11.sp,
                    lineHeight = 15.sp,
                    color = p.ink.copy(alpha = 0.85f),
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        HorizontalDivider(thickness = 1.dp, color = p.border)
    }
}
