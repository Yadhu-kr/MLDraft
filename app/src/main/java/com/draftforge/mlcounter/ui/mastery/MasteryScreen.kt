package com.draftforge.mlcounter.ui.mastery

import android.app.Activity
import androidx.activity.compose.BackHandler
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.draftforge.mlcounter.AppContainer
import com.draftforge.mlcounter.data.model.Hero
import com.draftforge.mlcounter.data.model.UserProfile
import com.draftforge.mlcounter.data.sync.CloudSyncState
import com.draftforge.mlcounter.domain.CounterItemEngine
import com.draftforge.mlcounter.domain.DraftRecommendationEngine
import com.draftforge.mlcounter.ui.components.HeroAvatar
import com.draftforge.mlcounter.ui.components.PillShape
import com.draftforge.mlcounter.ui.components.SageActionButton
import com.draftforge.mlcounter.ui.components.SageCapsuleBarChart
import com.draftforge.mlcounter.ui.components.SageCard
import com.draftforge.mlcounter.ui.components.SageCardDivider
import com.draftforge.mlcounter.ui.components.SageFilterPills
import com.draftforge.mlcounter.ui.components.SagePillBackHeader
import com.draftforge.mlcounter.ui.components.SagePillSearchBar
import com.draftforge.mlcounter.ui.components.SageProgressRing
import com.draftforge.mlcounter.ui.components.SageSectionHeader
import com.draftforge.mlcounter.ui.components.SageStatusDot
import com.draftforge.mlcounter.ui.theme.SageTheme
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val MASTERY_ROLES = listOf(
    "ALL" to "All",
    "MASTERED" to "★ Starred",
    "Tank" to "Tank",
    "Fighter" to "Fighter",
    "Assassin" to "Assassin",
    "Marksman" to "MM",
    "Mage" to "Mage",
    "Support" to "Support"
)

private val HERO_LANE_FILTERS = listOf(
    "ALL" to "All Lanes",
    "Gold Lane" to "Gold",
    "Mid Lane" to "Mid",
    "Exp Lane" to "Exp",
    "Jungle" to "Jungle",
    "Roam" to "Roam"
)

private val PREFERRED_LANE_OPTIONS = DraftRecommendationEngine.CORE_LANES.map {
    it to it.replace(" Lane", "")
}

@Composable
fun MasteryScreen(
    container: AppContainer,
    profile: UserProfile,
    listState: LazyListState,
    query: String,
    selectedRole: String,
    selectedLane: String,
    showPreferredLanes: Boolean,
    lastFilterKeyRef: MutableList<String>,
    onQueryChange: (String) -> Unit,
    onRoleChange: (String) -> Unit,
    onLaneChange: (String) -> Unit,
    onToggleShowPreferredLanes: () -> Unit,
    onOpenHeroDetail: (Hero) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val p = SageTheme.palette
    val db by container.mlbbRepository.database.collectAsState()
    val syncState by container.cloudSyncManager.state.collectAsState()
    val allHeroes = db?.heroes.orEmpty()

    // Stable alphabetical order so starring updates in-place without jumping.
    val filteredHeroes = remember(
        allHeroes,
        query,
        selectedRole,
        selectedLane,
        if (selectedRole == "MASTERED") profile.masteredHeroIds else Unit
    ) {
        val q = query.trim()
        val laneNorm = if (selectedLane == "ALL") null else DraftRecommendationEngine.normalizeLane(selectedLane)
        allHeroes.filter { h ->
            val roleOk = when (selectedRole) {
                "ALL" -> true
                "MASTERED" -> h.id in profile.masteredHeroIds
                else -> h.roles.any { it.equals(selectedRole, true) }
            }
            val laneOk = laneNorm == null || h.lanes.any {
                DraftRecommendationEngine.normalizeLane(it) == laneNorm
            }
            val qOk = q.isEmpty() ||
                h.name.contains(q, true) ||
                h.roles.any { it.contains(q, true) } ||
                h.lanes.any { it.contains(q, true) }
            roleOk && laneOk && qOk
        }.sortedBy { it.name }
    }

    val filterKey = "$query|$selectedRole|$selectedLane"
    LaunchedEffect(filterKey) {
        if (lastFilterKeyRef.firstOrNull() != filterKey) {
            lastFilterKeyRef[0] = filterKey
            if (listState.firstVisibleItemIndex > 0) {
                listState.scrollToItem(0)
            }
        }
    }

    val hasActiveFilter = query.isNotBlank() || selectedRole != "ALL" || selectedLane != "ALL"
    val masteryFraction = if (allHeroes.isNotEmpty()) {
        profile.masteredHeroIds.size.toFloat() / allHeroes.size.toFloat()
    } else 0f

    LazyColumn(
        state = listState,
        modifier = Modifier
            .fillMaxSize()
            .background(p.bg),
        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item(key = "summary_card", contentType = "summary") {
            SageCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "${profile.masteredHeroIds.size} Mastered Heroes",
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            color = p.ink
                        )
                        val syncSubtitle = when (syncState) {
                            CloudSyncState.NotConfigured -> "Local mode · Add google-services.json for sync"
                            CloudSyncState.SignedOut -> "Google Sync signed out"
                            CloudSyncState.Syncing -> "Syncing with Firestore..."
                            is CloudSyncState.Error -> (syncState as CloudSyncState.Error).message
                            is CloudSyncState.SignedIn -> {
                                val s = syncState as CloudSyncState.SignedIn
                                val ts = if (s.lastSyncedEpochMs > 0L) s.lastSyncedEpochMs else profile.lastCloudSyncEpochMs
                                val dateStr = if (ts > 0L) SimpleDateFormat("MMM d HH:mm", Locale.getDefault()).format(Date(ts)) else "Ready"
                                "${s.email} · $dateStr"
                            }
                        }
                        Text(
                            text = syncSubtitle,
                            fontSize = 11.5.sp,
                            color = p.inkMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    SageProgressRing(
                        fraction = masteryFraction.coerceAtLeast(if (profile.masteredHeroIds.isNotEmpty()) 0.08f else 0f),
                        color = p.pastelYellow,
                        size = 44.dp,
                        strokeWidth = 5.dp
                    )
                }

                when (syncState) {
                    CloudSyncState.SignedOut, is CloudSyncState.Error -> {
                        Spacer(Modifier.height(10.dp))
                        SageActionButton(
                            label = "Sign in with Google",
                            primary = false,
                            onClick = {
                                val act = context as? Activity ?: return@SageActionButton
                                scope.launch { container.cloudSyncManager.signInWithGoogle(act) }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(p.surfaceSubtle, PillShape)
                        )
                    }
                    is CloudSyncState.SignedIn -> {
                        Spacer(Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            SageActionButton(
                                label = "Sync Now",
                                primary = true,
                                onClick = {
                                    scope.launch {
                                        val result = container.cloudSyncManager.syncNow(profile)
                                        result.getOrNull()?.let { r ->
                                            container.preferencesRepository.replaceFromCloud(
                                                r.masteredHeroIds,
                                                r.preferredLanes,
                                                r.draftSide,
                                                r.syncedAtEpochMs
                                            )
                                        }
                                    }
                                },
                                modifier = Modifier.weight(1f)
                            )
                            SageActionButton(
                                label = "Sign Out",
                                primary = false,
                                onClick = { container.cloudSyncManager.signOut() },
                                modifier = Modifier
                                    .weight(1f)
                                    .background(p.surfaceSubtle, PillShape)
                            )
                        }
                    }
                    else -> Unit
                }

                Spacer(Modifier.height(12.dp))
                SageCardDivider()
                Spacer(Modifier.height(10.dp))

                SageSectionHeader(
                    title = "Preferred Lanes (${profile.preferredLanes.size})",
                    subtitle = if (profile.preferredLanes.isEmpty()) "Optional draft score boost" else profile.preferredLanes.joinToString(", ") { it.replace(" Lane", "") },
                    actionLabel = if (showPreferredLanes) "Hide" else "Edit",
                    onAction = onToggleShowPreferredLanes
                )
                if (showPreferredLanes) {
                    Spacer(Modifier.height(10.dp))
                    SageFilterPills(
                        options = PREFERRED_LANE_OPTIONS,
                        selectedKeys = profile.preferredLanes,
                        onToggle = { lane ->
                            scope.launch { container.preferencesRepository.togglePreferredLane(lane) }
                        }
                    )
                }
            }
        }

        item(key = "controls", contentType = "controls") {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SagePillSearchBar(
                    query = query,
                    onQueryChange = onQueryChange,
                    placeholder = "Search hero, role, or lane..."
                )
                SageFilterPills(
                    options = MASTERY_ROLES,
                    selectedKeys = setOf(selectedRole),
                    onToggle = onRoleChange
                )
                SageFilterPills(
                    options = HERO_LANE_FILTERS,
                    selectedKeys = setOf(selectedLane),
                    onToggle = onLaneChange
                )
                SageSectionHeader(
                    title = "Hero Pool",
                    subtitle = if (hasActiveFilter) "${filteredHeroes.size} of ${allHeroes.size} heroes" else "${allHeroes.size} heroes",
                    actionLabel = if (hasActiveFilter) "Clear" else null,
                    onAction = if (hasActiveFilter) {
                        {
                            onQueryChange("")
                            onRoleChange("ALL")
                            onLaneChange("ALL")
                        }
                    } else null
                )
            }
        }

        if (filteredHeroes.isEmpty()) {
            item(key = "empty_mastery", contentType = "empty") {
                SageCard {
                    Text(
                        text = if (selectedRole == "MASTERED" && profile.masteredHeroIds.isEmpty()) {
                            "No heroes starred yet. Switch to All and tap ☆ beside heroes you play."
                        } else {
                            "No heroes match current filters."
                        },
                        fontSize = 13.sp,
                        color = p.inkMuted
                    )
                }
            }
        } else {
            items(
                items = filteredHeroes,
                key = { it.id },
                contentType = { "mastery_hero" }
            ) { hero ->
                val isMastered = hero.id in profile.masteredHeroIds
                SageCard(
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                    modifier = Modifier.clickable { onOpenHeroDetail(hero) }
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 48.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        HeroAvatar(
                            hero = hero,
                            size = 44.dp,
                            borderColor = if (isMastered) p.pastelYellow else null,
                            borderWidth = 2.5.dp
                        )
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = hero.name,
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.5.sp,
                                color = p.ink,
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
                        Text(
                            text = "${"%.1f".format(hero.winRatePct)}%",
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.5.sp,
                            color = if (hero.winRatePct >= 50.0) p.okText else p.inkMuted
                        )
                        Spacer(Modifier.width(10.dp))
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                                .background(if (isMastered) p.pastelYellow.copy(alpha = 0.30f) else p.surfaceSubtle)
                                .clickable {
                                    scope.launch { container.preferencesRepository.toggleMasteredHero(hero.id) }
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = if (isMastered) "★" else "☆",
                                fontSize = 18.sp,
                                color = if (isMastered) p.warnText else p.inkMuted
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Inspired directly by the reference's right screen ("Outdoor run"):
 * Top white dual-tone capsule chart card + "Your Metrics" 2x3 card + matchup & skills cards.
 */
@Composable
fun HeroDetailScreen(
    hero: Hero,
    isMastered: Boolean,
    onToggleMastered: () -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    val p = SageTheme.palette

    val upperBars = remember(hero.strongAgainst) {
        hero.strongAgainst.take(10).map { it.increaseWinRatePct.toFloat().coerceAtLeast(0.4f) }
            .ifEmpty { listOf(1.2f, 2.1f, 1.5f, 2.8f, 1.9f, 2.4f) }
    }
    val lowerBars = remember(hero.synergies) {
        hero.synergies.take(10).map { it.increaseWinRatePct.toFloat().coerceAtLeast(0.4f) }
            .ifEmpty { listOf(0.9f, 1.4f, 1.0f, 1.8f, 1.2f, 1.6f) }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(p.bg)
    ) {
        SagePillBackHeader(title = hero.name, onBack = onBack)

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 18.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Top chart card echoing the "1883 Kcal" card
            item(key = "chart_card") {
                SageCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${"%.1f".format(hero.winRatePct)}% WR",
                                fontSize = 24.sp,
                                fontWeight = FontWeight.Bold,
                                color = p.ink
                            )
                            Text(
                                text = "${hero.roles.joinToString("/")} · ${hero.lanes.joinToString("/")}",
                                fontSize = 12.sp,
                                color = p.inkMuted
                            )
                        }
                        HeroAvatar(
                            hero = hero,
                            size = 52.dp,
                            borderColor = if (isMastered) p.pastelYellow else p.pastelGreen,
                            borderWidth = 2.5.dp
                        )
                    }

                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            SageStatusDot(color = p.pastelYellow, size = 8.dp)
                            Spacer(Modifier.width(5.dp))
                            Text("Synergy delta", fontSize = 11.5.sp, color = p.inkMuted)
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            SageStatusDot(color = p.pastelBlue, size = 8.dp)
                            Spacer(Modifier.width(5.dp))
                            Text("Counter delta", fontSize = 11.5.sp, color = p.inkMuted)
                        }
                    }

                    Spacer(Modifier.height(14.dp))
                    SageCapsuleBarChart(
                        upperValues = upperBars,
                        lowerValues = lowerBars,
                        upperColor = p.pastelBlue,
                        lowerColor = p.pastelYellow,
                        leftCaption = "Top 1",
                        rightCaption = "Top ${maxOf(upperBars.size, lowerBars.size)}"
                    )
                }
            }

            // "Your Metrics" 2x3 grid card
            item(key = "metrics_card") {
                SageCard {
                    SageSectionHeader(
                        title = "Hero Metrics",
                        subtitle = hero.threatTags.take(3).joinToString(" · ") { CounterItemEngine.threatLabel(it) }
                            .ifBlank { "Mythic 7d ranked snapshot" }
                    )
                    Spacer(Modifier.height(16.dp))
                    Row(modifier = Modifier.fillMaxWidth()) {
                        MetricCell("Win Rate", "${"%.1f".format(hero.winRatePct)}%", p.pastelGreen, Modifier.weight(1f))
                        MetricCell("Pick Rate", "${"%.1f".format(hero.pickRatePct)}%", p.pastelBlue, Modifier.weight(1f))
                        MetricCell("Ban Rate", "${"%.1f".format(hero.banRatePct)}%", p.pastelCoral, Modifier.weight(1f))
                    }
                    Spacer(Modifier.height(14.dp))
                    Row(modifier = Modifier.fillMaxWidth()) {
                        MetricCell("Meta Tier", hero.tier, p.pastelYellow, Modifier.weight(1f))
                        MetricCell("Score", "${"%.0f".format(hero.metaScore)}", p.pastelBlue, Modifier.weight(1f))
                        MetricCell("Role", hero.roles.firstOrNull() ?: "—", p.pastelGreen, Modifier.weight(1f))
                    }
                }
            }

            item(key = "mastery_cta") {
                SageActionButton(
                    label = if (isMastered) "★ Mastered — Remove from pool" else "☆ Add to Mastered Pool",
                    primary = !isMastered,
                    onClick = onToggleMastered,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            if (hero.counteredBy.isNotEmpty()) {
                item(key = "countered_by") {
                    MatchupListCard(
                        title = "Countered By",
                        entries = hero.counteredBy.take(8).map { it.name to "+${"%.1f".format(it.increaseWinRatePct)}%" },
                        valueColor = p.errText
                    )
                }
            }

            if (hero.strongAgainst.isNotEmpty()) {
                item(key = "strong_against") {
                    MatchupListCard(
                        title = "Strong Against",
                        entries = hero.strongAgainst.take(8).map { it.name to "+${"%.1f".format(it.increaseWinRatePct)}%" },
                        valueColor = p.okText
                    )
                }
            }

            if (hero.synergies.isNotEmpty()) {
                item(key = "synergies") {
                    MatchupListCard(
                        title = "Best Synergies",
                        entries = hero.synergies.take(8).map { it.name to "+${"%.1f".format(it.increaseWinRatePct)}%" },
                        valueColor = p.warnText
                    )
                }
            }

            if (hero.skills.isNotEmpty()) {
                item(key = "skills_card") {
                    SageCard {
                        SageSectionHeader(title = "Skills")
                        Spacer(Modifier.height(10.dp))
                        hero.skills.forEachIndexed { idx, skill ->
                            Text(
                                text = skill.name,
                                fontSize = 13.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = p.ink
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = skill.desc,
                                fontSize = 12.sp,
                                lineHeight = 17.sp,
                                color = p.inkMuted
                            )
                            if (idx < hero.skills.lastIndex) {
                                Spacer(Modifier.height(10.dp))
                                SageCardDivider()
                                Spacer(Modifier.height(10.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MetricCell(
    label: String,
    value: String,
    dotColor: Color,
    modifier: Modifier = Modifier
) {
    val p = SageTheme.palette
    Column(modifier = modifier) {
        SageStatusDot(color = dotColor, size = 10.dp)
        Spacer(Modifier.height(6.dp))
        Text(text = label, fontSize = 11.5.sp, color = p.inkMuted, maxLines = 1)
        Text(
            text = value,
            fontSize = 17.sp,
            fontWeight = FontWeight.Bold,
            color = p.ink,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun MatchupListCard(
    title: String,
    entries: List<Pair<String, String>>,
    valueColor: Color
) {
    val p = SageTheme.palette
    SageCard {
        SageSectionHeader(title = title)
        Spacer(Modifier.height(8.dp))
        entries.forEachIndexed { idx, (name, delta) ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 7.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(name, fontSize = 13.5.sp, fontWeight = FontWeight.Medium, color = p.ink)
                Text(delta, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = valueColor)
            }
            if (idx < entries.lastIndex) {
                SageCardDivider()
            }
        }
    }
}
