package com.draftforge.mlcounter.ui.mastery

import android.app.Activity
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableFloatState
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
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
import com.draftforge.mlcounter.ui.components.DottedLeaderRow
import com.draftforge.mlcounter.ui.components.HairShape
import com.draftforge.mlcounter.ui.components.HeroAvatar
import com.draftforge.mlcounter.ui.components.MatrixActionButton
import com.draftforge.mlcounter.ui.components.MatrixFilterRow
import com.draftforge.mlcounter.ui.components.MatrixScrollGridContainer
import com.draftforge.mlcounter.ui.components.MatrixSearchInput
import com.draftforge.mlcounter.ui.components.MatrixSectionLabel
import com.draftforge.mlcounter.ui.components.MatrixSubScreenHeader
import com.draftforge.mlcounter.ui.components.ReticleViewport
import com.draftforge.mlcounter.ui.theme.TuiTheme
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val MASTERY_ROLES = listOf(
    "ALL" to "ALL",
    "MASTERED" to "★ MASTERED",
    "Tank" to "TANK",
    "Fighter" to "FIGHTER",
    "Assassin" to "ASSASSIN",
    "Marksman" to "MM",
    "Mage" to "MAGE",
    "Support" to "SUPPORT"
)

private val HERO_LANE_FILTERS = listOf(
    "ALL" to "ALL LANES",
    "Gold Lane" to "GOLD",
    "Mid Lane" to "MID",
    "Exp Lane" to "EXP",
    "Jungle" to "JUNGLE",
    "Roam" to "ROAM"
)

private val PREFERRED_LANE_OPTIONS = DraftRecommendationEngine.CORE_LANES.map {
    it to it.replace(" Lane", "").uppercase()
}

@Composable
fun MasteryScreen(
    container: AppContainer,
    profile: UserProfile,
    listState: LazyListState,
    gridOffsetY: MutableFloatState,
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
    val p = TuiTheme.palette
    val db by container.mlbbRepository.database.collectAsState()
    val syncState by container.cloudSyncManager.state.collectAsState()

    val allHeroes = db?.heroes.orEmpty()

    // Stable alphabetical order so toggling ★ updates in-place with ZERO teleporting or scroll jumps.
    val filteredHeroes = remember(allHeroes, query, selectedRole, selectedLane, if (selectedRole == "MASTERED") profile.masteredHeroIds else Unit) {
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

    // Only scroll back to top when the user explicitly changes a filter/search — NEVER when returning from detail!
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

    MatrixScrollGridContainer(gridOffsetY = gridOffsetY) {
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 18.dp, vertical = 14.dp)
        ) {
            item(key = "header", contentType = "header") {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    // Cloud sync section
                    MatrixSectionLabel(text = "CLOUD SYNC")
                    val syncStatusText = when (syncState) {
                        CloudSyncState.NotConfigured -> "LOCAL ONLY"
                        CloudSyncState.SignedOut -> "SIGNED OUT"
                        CloudSyncState.Syncing -> "SYNCING..."
                        is CloudSyncState.SignedIn -> {
                            val s = syncState as CloudSyncState.SignedIn
                            val ts = if (s.lastSyncedEpochMs > 0L) s.lastSyncedEpochMs else profile.lastCloudSyncEpochMs
                            if (ts > 0L) SimpleDateFormat("MMM d HH:mm", Locale.getDefault()).format(Date(ts)).uppercase()
                            else "SIGNED IN"
                        }
                        is CloudSyncState.Error -> "ERROR"
                    }
                    val syncSubtitle = when (syncState) {
                        CloudSyncState.NotConfigured -> "Add app/google-services.json to enable Firebase sync."
                        is CloudSyncState.Error -> (syncState as CloudSyncState.Error).message
                        is CloudSyncState.SignedIn -> (syncState as CloudSyncState.SignedIn).email
                        else -> "Sync mastered heroes across devices."
                    }
                    DottedLeaderRow(
                        label = "GOOGLE SYNC",
                        value = syncStatusText,
                        valueColor = when (syncState) {
                            is CloudSyncState.SignedIn -> p.ok
                            is CloudSyncState.Error -> p.err
                            else -> p.inkMuted
                        },
                        subtitle = syncSubtitle,
                        minHeight = 42.dp
                    )
                    when (syncState) {
                        CloudSyncState.SignedOut, is CloudSyncState.Error -> {
                            MatrixActionButton(
                                label = "SIGN IN WITH GOOGLE",
                                primary = false,
                                onClick = {
                                    val act = context as? Activity ?: return@MatrixActionButton
                                    scope.launch { container.cloudSyncManager.signInWithGoogle(act) }
                                },
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        is CloudSyncState.SignedIn -> {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                MatrixActionButton(
                                    label = "SYNC NOW",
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
                                MatrixActionButton(
                                    label = "SIGN OUT",
                                    primary = false,
                                    onClick = { container.cloudSyncManager.signOut() },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                        else -> Unit
                    }

                    HorizontalDivider(thickness = 1.dp, color = p.border)

                    // Collapsible Draft Preferred Lanes (kept separate from Hero Pool filters)
                    DottedLeaderRow(
                        label = "DRAFT PREFERRED LANES (${profile.preferredLanes.size})",
                        value = if (showPreferredLanes) "HIDE" else "EDIT",
                        showChevron = !showPreferredLanes,
                        subtitle = if (profile.preferredLanes.isEmpty()) "Optional draft score bonus" else profile.preferredLanes.joinToString(", ") { it.replace(" Lane", "").uppercase() },
                        minHeight = 42.dp,
                        onClick = onToggleShowPreferredLanes
                    )
                    if (showPreferredLanes) {
                        MatrixFilterRow(
                            options = PREFERRED_LANE_OPTIONS,
                            selectedKeys = profile.preferredLanes,
                            onToggle = { lane ->
                                scope.launch { container.preferencesRepository.togglePreferredLane(lane) }
                            }
                        )
                    }

                    // Hero pool filters
                    MatrixSearchInput(
                        query = query,
                        onQueryChange = onQueryChange,
                        placeholder = "SEARCH HERO, ROLE, OR LANE..."
                    )
                    MatrixFilterRow(
                        options = MASTERY_ROLES,
                        selectedKeys = setOf(selectedRole),
                        onToggle = onRoleChange
                    )
                    MatrixFilterRow(
                        options = HERO_LANE_FILTERS,
                        selectedKeys = setOf(selectedLane),
                        onToggle = onLaneChange
                    )
                    MatrixSectionLabel(
                        text = "HERO POOL · ${profile.masteredHeroIds.size} STARRED",
                        trailing = if (hasActiveFilter) "${filteredHeroes.size}/${allHeroes.size} · CLEAR" else "${allHeroes.size}",
                        trailingColor = if (hasActiveFilter) p.warn else p.ink,
                        onTrailingClick = if (hasActiveFilter) {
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
                    Text(
                        text = if (selectedRole == "MASTERED" && profile.masteredHeroIds.isEmpty()) {
                            "No heroes starred yet. Switch to ALL and tap ☆ beside heroes you play."
                        } else {
                            "No heroes match current filters."
                        },
                        fontFamily = FontFamily.Monospace,
                        fontSize = 12.sp,
                        lineHeight = 18.sp,
                        color = p.inkMuted,
                        modifier = Modifier.padding(vertical = 20.dp)
                    )
                }
            } else {
                items(
                    items = filteredHeroes,
                    key = { it.id },
                    contentType = { "mastery_hero" }
                ) { hero ->
                    val isMastered = hero.id in profile.masteredHeroIds
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 60.dp)
                            .clickable { onOpenHeroDetail(hero) }
                            .padding(vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        HeroAvatar(
                            hero = hero,
                            size = 42.dp,
                            borderColor = if (isMastered) p.warn else p.borderStrong
                        )
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = hero.name.uppercase(),
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp,
                                color = p.ink,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${hero.tier} · ${hero.roles.joinToString("/").uppercase()} · ${hero.lanes.joinToString("/") { it.replace(" Lane", "").uppercase() }}",
                                fontFamily = FontFamily.Monospace,
                                fontSize = 10.sp,
                                color = p.inkMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Text(
                            text = "${"%.1f".format(hero.winRatePct)}%",
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.5.sp,
                            color = if (hero.winRatePct >= 50.0) p.ok else p.inkMuted
                        )
                        Spacer(Modifier.width(6.dp))
                        // Dedicated generous 50x48dp star button isolated from row click
                        Box(
                            modifier = Modifier
                                .defaultMinSize(minWidth = 50.dp, minHeight = 48.dp)
                                .clip(HairShape)
                                .background(if (isMastered) p.surfaceAlt else p.bg.copy(alpha = 0f))
                                .border(1.dp, if (isMastered) p.warn else p.border, HairShape)
                                .clickable {
                                    scope.launch { container.preferencesRepository.toggleMasteredHero(hero.id) }
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = if (isMastered) "★" else "☆",
                                fontFamily = FontFamily.Monospace,
                                fontSize = 18.sp,
                                color = if (isMastered) p.warn else p.inkMuted
                            )
                        }
                    }
                    HorizontalDivider(thickness = 1.dp, color = p.border)
                }
            }
        }
    }
}

/**
 * Full-screen pushed Hero Detail screen with scrolling coordinate grid.
 */
@Composable
fun HeroDetailScreen(
    hero: Hero,
    isMastered: Boolean,
    onToggleMastered: () -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    val p = TuiTheme.palette
    val gridOffsetY = remember { mutableFloatStateOf(0f) }

    MatrixScrollGridContainer(gridOffsetY = gridOffsetY) {
        Column(modifier = Modifier.fillMaxSize()) {
            MatrixSubScreenHeader(
                title = hero.name.uppercase(),
                trailing = hero.tier,
                onBack = onBack
            )

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 18.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                item(key = "summary") {
                    ReticleViewport(contentPadding = 12.dp) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            HeroAvatar(
                                hero = hero,
                                size = 56.dp,
                                borderColor = if (isMastered) p.warn else p.borderStrong
                            )
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = hero.name.uppercase(),
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 16.sp,
                                    color = p.ink
                                )
                                Text(
                                    text = "${hero.roles.joinToString("/").uppercase()} · ${hero.lanes.joinToString("/").uppercase()}",
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 10.5.sp,
                                    color = p.inkMuted
                                )
                                if (hero.threatTags.isNotEmpty()) {
                                    Spacer(Modifier.height(4.dp))
                                    Text(
                                        text = hero.threatTags.joinToString(" · ") {
                                            CounterItemEngine.threatLabel(it).uppercase()
                                        },
                                        fontFamily = FontFamily.Monospace,
                                        fontSize = 10.sp,
                                        color = p.err,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }

                item(key = "stats") {
                    Column {
                        MatrixActionButton(
                            label = if (isMastered) "★ MASTERED — REMOVE" else "☆ ADD TO MASTERED POOL",
                            primary = !isMastered,
                            onClick = onToggleMastered,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(Modifier.height(14.dp))
                        MatrixSectionLabel(text = "RANKED STATS")
                        DottedLeaderRow("WIN RATE", "${"%.2f".format(hero.winRatePct)}%", valueColor = if (hero.winRatePct >= 50.0) p.ok else p.err, minHeight = 40.dp)
                        DottedLeaderRow("PICK RATE", "${"%.2f".format(hero.pickRatePct)}%", minHeight = 40.dp)
                        DottedLeaderRow("BAN RATE", "${"%.2f".format(hero.banRatePct)}%", valueColor = p.err, minHeight = 40.dp)
                    }
                }

                if (hero.counteredBy.isNotEmpty()) {
                    item(key = "countered_by") {
                        Column {
                            MatrixSectionLabel(text = "COUNTERED BY")
                            hero.counteredBy.take(8).forEach { m ->
                                DottedLeaderRow(
                                    label = m.name.uppercase(),
                                    value = "+${"%.1f".format(m.increaseWinRatePct)}%",
                                    valueColor = p.err,
                                    minHeight = 38.dp
                                )
                            }
                        }
                    }
                }

                if (hero.strongAgainst.isNotEmpty()) {
                    item(key = "strong_against") {
                        Column {
                            MatrixSectionLabel(text = "STRONG AGAINST")
                            hero.strongAgainst.take(8).forEach { m ->
                                DottedLeaderRow(
                                    label = m.name.uppercase(),
                                    value = "+${"%.1f".format(m.increaseWinRatePct)}%",
                                    valueColor = p.ok,
                                    minHeight = 38.dp
                                )
                            }
                        }
                    }
                }

                if (hero.synergies.isNotEmpty()) {
                    item(key = "synergies") {
                        Column {
                            MatrixSectionLabel(text = "BEST SYNERGIES")
                            hero.synergies.take(8).forEach { m ->
                                DottedLeaderRow(
                                    label = m.name.uppercase(),
                                    value = "+${"%.1f".format(m.increaseWinRatePct)}%",
                                    valueColor = p.warn,
                                    minHeight = 38.dp
                                )
                            }
                        }
                    }
                }

                if (hero.skills.isNotEmpty()) {
                    item(key = "skills_header") {
                        MatrixSectionLabel(text = "SKILLS")
                    }
                    items(
                        items = hero.skills,
                        key = { "${it.id}_${it.name}" },
                        contentType = { "skill_row" }
                    ) { skill ->
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp)
                        ) {
                            Text(
                                text = skill.name.uppercase(),
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp,
                                color = p.ink
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = skill.desc,
                                fontFamily = FontFamily.Monospace,
                                fontSize = 11.sp,
                                lineHeight = 16.sp,
                                color = p.inkMuted
                            )
                            Spacer(Modifier.height(8.dp))
                            HorizontalDivider(thickness = 1.dp, color = p.border)
                        }
                    }
                }
            }
        }
    }
}
