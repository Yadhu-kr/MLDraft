package com.draftforge.mlcounter.ui.draft

import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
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
import com.draftforge.mlcounter.ui.components.ArchIconType
import com.draftforge.mlcounter.ui.components.ArchMetricPillar
import com.draftforge.mlcounter.ui.components.HeroAvatar
import com.draftforge.mlcounter.ui.components.ItemAvatar
import com.draftforge.mlcounter.ui.components.PillShape
import com.draftforge.mlcounter.ui.components.SageActionButton
import com.draftforge.mlcounter.ui.components.SageCard
import com.draftforge.mlcounter.ui.components.SageCardDivider
import com.draftforge.mlcounter.ui.components.SageFilterPills
import com.draftforge.mlcounter.ui.components.SageProgressRing
import com.draftforge.mlcounter.ui.components.SageSectionHeader
import com.draftforge.mlcounter.ui.components.SageSegmentedToggle
import com.draftforge.mlcounter.ui.theme.SageTheme

private val LANE_FILTER_OPTIONS = listOf(
    "ALL" to "All",
    "Gold Lane" to "Gold",
    "Mid Lane" to "Mid",
    "Exp Lane" to "Exp",
    "Jungle" to "Jungle",
    "Roam" to "Roam"
)

private val ROLE_FILTER_OPTIONS = CounterItemEngine.ROLE_FILTERS.map { role ->
    role to if (role == "ALL") "All" else role
}

@Composable
fun DraftScreen(
    state: DraftUiState,
    viewModel: DraftViewModel,
    listState: LazyListState,
    onLaunchOverlay: () -> Unit,
    onOpenMasteryTab: () -> Unit
) {
    val p = SageTheme.palette
    val db = state.database
    val heroesById = db?.heroesById.orEmpty()

    val enemyCount = state.draftState.pickedEnemies.size
    val advantage = state.analysis.allyAdvantageScore
    val advantageFraction = ((advantage + 100.0) / 200.0).toFloat().coerceIn(0f, 1f)
    val advantageShort = remember(advantage) {
        when {
            advantage > 0.0 -> "+${"%.1f".format(advantage)}"
            advantage < 0.0 -> "${"%.1f".format(advantage)}"
            else -> "0.0"
        }
    }
    val advantageSubtitle = when {
        advantage > 6.0 -> "Ally edge"
        advantage < -6.0 -> "Enemy edge"
        else -> "Balanced"
    }

    LazyColumn(
        state = listState,
        modifier = Modifier
            .fillMaxSize()
            .background(p.bg),
        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Signature 3-arch pastel metric trio inspired directly by the reference screen
        item(key = "arch_trio", contentType = "arch_trio") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                ArchMetricPillar(
                    label = "Enemies",
                    value = "$enemyCount/5",
                    unit = "Picked",
                    containerColor = p.pastelBlue,
                    iconType = ArchIconType.SHIELD,
                    modifier = Modifier.weight(1f),
                    onClick = {
                        val nextEmpty = state.draftState.enemyIds.indexOfFirst { it == null }.takeIf { it >= 0 } ?: 0
                        viewModel.openPicker(PickerTargetType.ENEMY, nextEmpty)
                    }
                )
                ArchMetricPillar(
                    label = "Draft Edge",
                    value = advantageShort,
                    unit = advantageSubtitle,
                    containerColor = p.pastelGreen,
                    iconType = ArchIconType.PULSE,
                    modifier = Modifier.weight(1f)
                )
                ArchMetricPillar(
                    label = "Mastered",
                    value = "${state.userProfile.masteredHeroIds.size}",
                    unit = "Starred",
                    containerColor = p.pastelYellow,
                    iconType = ArchIconType.STAR,
                    modifier = Modifier.weight(1f),
                    onClick = onOpenMasteryTab
                )
            }
        }

        // Clean Draft Board Card (resembling "Start new activity" circular avatar strip)
        item(key = "draft_board", contentType = "draft_board") {
            SageCard {
                SageSectionHeader(
                    title = "Draft Board",
                    subtitle = "Tap any slot to pick, replace, or clear",
                    actionLabel = "Reset",
                    onAction = { viewModel.resetDraft() }
                )

                Spacer(Modifier.height(14.dp))

                Text(
                    text = "Enemy Team",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = p.errText
                )
                Spacer(Modifier.height(8.dp))
                TeamAvatarRow(
                    slotIds = state.draftState.enemyIds,
                    heroesById = heroesById,
                    ringColor = p.pastelCoral,
                    onSlotTap = { idx -> viewModel.openPicker(PickerTargetType.ENEMY, idx) }
                )

                Spacer(Modifier.height(14.dp))

                Text(
                    text = "Ally Team",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = p.okText
                )
                Spacer(Modifier.height(8.dp))
                TeamAvatarRow(
                    slotIds = state.draftState.allyIds,
                    heroesById = heroesById,
                    ringColor = p.pastelGreen,
                    onSlotTap = { idx -> viewModel.openPicker(PickerTargetType.ALLY, idx) }
                )

                Spacer(Modifier.height(12.dp))
                SageCardDivider()
                Spacer(Modifier.height(10.dp))

                SageSectionHeader(
                    title = "Bans (${state.draftState.banIds.size})",
                    subtitle = if (state.draftState.banIds.isEmpty()) "Optional excluded heroes" else state.draftState.banIds.mapNotNull { heroesById[it]?.name }.joinToString(", "),
                    actionLabel = if (state.showBans) "Hide" else "Edit",
                    onAction = { viewModel.toggleShowBans() }
                )

                if (state.showBans) {
                    Spacer(Modifier.height(10.dp))
                    state.draftState.banIds.forEach { banId ->
                        val hero = heroesById[banId]
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 40.dp)
                                .clickable { viewModel.removeBan(banId) }
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                HeroAvatar(hero = hero, size = 30.dp)
                                Spacer(Modifier.width(10.dp))
                                Text(hero?.name ?: "#$banId", fontSize = 13.sp, fontWeight = FontWeight.Medium, color = p.ink)
                            }
                            Text("Remove", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = p.errText)
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    SageActionButton(
                        label = "+ Add Ban",
                        primary = false,
                        onClick = { viewModel.openPicker(PickerTargetType.BAN, 0) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(p.surfaceSubtle, PillShape)
                    )
                }
            }
        }

        // Compact draft balance ring & warnings card (echoing "Your daily goal" ring card)
        if (state.analysis.missingLanes.size < 5 || state.analysis.teamWarnings.isNotEmpty()) {
            item(key = "balance_card", contentType = "balance_card") {
                SageCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Team Balance",
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold,
                                color = p.ink
                            )
                            Text(
                                text = if (state.analysis.missingLanes.isEmpty()) "All 5 lanes covered"
                                else "Open: ${state.analysis.missingLanes.joinToString(", ") { it.replace(" Lane", "") }}",
                                fontSize = 12.sp,
                                color = p.inkMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        SageProgressRing(
                            fraction = advantageFraction,
                            color = when {
                                advantage > 6.0 -> p.pastelGreen
                                advantage < -6.0 -> p.pastelCoral
                                else -> p.pastelBlue
                            },
                            size = 40.dp,
                            strokeWidth = 5.dp
                        )
                    }
                    state.analysis.teamWarnings.forEach { warning ->
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = warning,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                            color = p.warnText
                        )
                    }
                }
            }
        }

        // Launch Live HUD pill button
        item(key = "launch_hud", contentType = "launch_hud") {
            SageActionButton(
                label = "Start Live Draft HUD",
                primary = true,
                onClick = onLaunchOverlay,
                modifier = Modifier.fillMaxWidth()
            )
        }

        // Segmented toggle: Counter Picks vs Counter Items
        item(key = "result_toggle", contentType = "result_toggle") {
            SageSegmentedToggle(
                options = listOf(
                    DraftResultTab.COUNTERS to "Counters (${state.analysis.recommendations.size})",
                    DraftResultTab.ITEMS to "Items (${state.itemRecommendations.size})"
                ),
                selected = state.activeResultTab,
                onSelect = { viewModel.setResultTab(it) }
            )
        }

        if (state.activeResultTab == DraftResultTab.COUNTERS) {
            item(key = "counter_filters", contentType = "filters") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SageFilterPills(
                        options = LANE_FILTER_OPTIONS,
                        selectedKeys = setOf(state.laneFilter),
                        onToggle = { viewModel.setLaneFilter(it) }
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Top Counter Picks",
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            color = p.ink
                        )
                        Box(
                            modifier = Modifier
                                .clip(PillShape)
                                .background(if (state.onlyMastered) p.pastelYellow else p.surface)
                                .clickable { viewModel.toggleOnlyMastered() }
                                .padding(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Text(
                                text = if (state.onlyMastered) "★ Mastered only" else "☆ Mastered only",
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = if (state.onlyMastered) Color(0xFF111615) else p.inkMuted
                            )
                        }
                    }
                }
            }

            if (state.analysis.recommendations.isEmpty()) {
                item(key = "empty_counters", contentType = "empty") {
                    SageCard {
                        Text(
                            text = if (state.onlyMastered && state.userProfile.masteredHeroIds.isEmpty()) {
                                "No mastered heroes starred yet. Star heroes in the Mastery tab or turn off Mastered only."
                            } else {
                                "No heroes match the current filters. Pick enemy heroes or adjust lane filters."
                            },
                            fontSize = 13.sp,
                            color = p.inkMuted
                        )
                        if (state.onlyMastered && state.userProfile.masteredHeroIds.isEmpty()) {
                            Spacer(Modifier.height(10.dp))
                            SageActionButton(
                                label = "Open Mastery Tab",
                                primary = false,
                                onClick = onOpenMasteryTab,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(p.surfaceSubtle, PillShape)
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
                    CounterPickCard(
                        rec = rec,
                        onToggleMastered = { viewModel.toggleMasteredHero(rec.hero.id) }
                    )
                }
            }
        } else {
            item(key = "item_filters", contentType = "filters") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SageFilterPills(
                        options = ROLE_FILTER_OPTIONS,
                        selectedKeys = setOf(state.itemRoleFilter),
                        onToggle = { viewModel.setItemRoleFilter(it) }
                    )
                    Text(
                        text = "Recommended Counter Items",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        color = p.ink
                    )
                }
            }

            if (state.itemRecommendations.isEmpty()) {
                item(key = "empty_items", contentType = "empty") {
                    SageCard {
                        Text(
                            text = "Pick at least 1 enemy hero above to get smart counter-item suggestions.",
                            fontSize = 13.sp,
                            color = p.inkMuted
                        )
                    }
                }
            } else {
                items(
                    items = state.itemRecommendations,
                    key = { it.item.slug },
                    contentType = { "item_row" }
                ) { rec ->
                    CounterItemCard(rec = rec)
                }
            }
        }
    }
}

@Composable
private fun TeamAvatarRow(
    slotIds: List<Int?>,
    heroesById: Map<Int, Hero>,
    ringColor: Color,
    onSlotTap: (Int) -> Unit
) {
    val p = SageTheme.palette
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        slotIds.forEachIndexed { idx, heroId ->
            val hero = heroId?.let { heroesById[it] }
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .weight(1f)
                    .clickable { onSlotTap(idx) }
                    .padding(vertical = 2.dp)
            ) {
                HeroAvatar(
                    hero = hero,
                    size = 48.dp,
                    borderColor = if (hero != null) ringColor else null,
                    borderWidth = 2.5.dp
                )
                Spacer(Modifier.height(5.dp))
                Text(
                    text = hero?.name ?: "Slot ${idx + 1}",
                    fontSize = 11.sp,
                    fontWeight = if (hero != null) FontWeight.SemiBold else FontWeight.Normal,
                    color = if (hero != null) p.ink else p.inkMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun CounterPickCard(
    rec: HeroRecommendation,
    onToggleMastered: () -> Unit
) {
    val p = SageTheme.palette
    SageCard(contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = 52.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            HeroAvatar(
                hero = rec.hero,
                size = 46.dp,
                borderColor = if (rec.isMastered) p.pastelYellow else null,
                borderWidth = 2.5.dp
            )
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = rec.hero.name,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.5.sp,
                    color = p.ink,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${rec.hero.tier} · ${rec.hero.lanes.joinToString("/") { it.replace(" Lane", "") }} · ${"%.1f".format(rec.hero.winRatePct)}% WR",
                    fontSize = 11.5.sp,
                    color = p.inkMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (rec.primaryReasonLine.isNotEmpty()) {
                    Text(
                        text = rec.primaryReasonLine,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = if (rec.hasNegativeMatchup) p.errText else p.okText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Spacer(Modifier.width(8.dp))
            Text(
                text = "${"%.0f".format(rec.totalScore)}",
                fontWeight = FontWeight.Bold,
                fontSize = 18.sp,
                color = if (rec.totalScore >= 0) p.okText else p.errText
            )
            Spacer(Modifier.width(4.dp))
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(if (rec.isMastered) p.pastelYellow.copy(alpha = 0.28f) else p.surfaceSubtle)
                    .clickable(onClick = onToggleMastered),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = if (rec.isMastered) "★" else "☆",
                    fontSize = 17.sp,
                    color = if (rec.isMastered) p.warnText else p.inkMuted
                )
            }
        }
    }
}

@Composable
private fun CounterItemCard(rec: ItemRecommendation) {
    val p = SageTheme.palette
    val isCore = rec.priority == ItemPriority.CORE
    SageCard(contentPadding = PaddingValues(14.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Top
        ) {
            ItemAvatar(item = rec.item, size = 44.dp)
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = rec.item.name,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp,
                        color = p.ink,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(Modifier.width(8.dp))
                    Box(
                        modifier = Modifier
                            .clip(PillShape)
                            .background(if (isCore) p.pastelYellow.copy(alpha = 0.35f) else p.surfaceSubtle)
                            .padding(horizontal = 8.dp, vertical = 3.dp)
                    ) {
                        Text(
                            text = if (isCore) "Core" else "Situational",
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (isCore) p.warnText else p.inkMuted
                        )
                    }
                }
                Text(
                    text = "${rec.item.category} · ${rec.item.price}g",
                    fontSize = 11.5.sp,
                    color = p.blueText,
                    fontWeight = FontWeight.Medium
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = rec.reason,
                    fontSize = 12.sp,
                    lineHeight = 16.sp,
                    color = p.inkMuted,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
