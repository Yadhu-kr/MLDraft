package com.draftforge.mlcounter.ui.mastery

import android.app.Activity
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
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
import com.draftforge.mlcounter.ui.components.StatPill
import com.draftforge.mlcounter.ui.components.TagChip
import com.draftforge.mlcounter.ui.components.TierBadge
import com.draftforge.mlcounter.ui.theme.TacticalColors
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MasteryScreen(container: AppContainer) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val db by container.mlbbRepository.database.collectAsState()
    val profile by container.preferencesRepository.userProfile.collectAsState(initial = UserProfile())
    val syncState by container.cloudSyncManager.state.collectAsState()

    var query by remember { mutableStateOf("") }
    var selectedRole by remember { mutableStateOf("ALL") }
    var detailHero by remember { mutableStateOf<Hero?>(null) }

    val roles = listOf("ALL", "Tank", "Fighter", "Assassin", "Marksman", "Mage", "Support")
    val filteredHeroes = remember(db, query, selectedRole, profile.masteredHeroIds) {
        db?.heroes.orEmpty().filter { h ->
            val roleOk = selectedRole == "ALL" || h.roles.any { it.equals(selectedRole, true) }
            val qOk = query.isBlank() || h.name.contains(query.trim(), true)
            roleOk && qOk
        }.sortedWith(compareByDescending<Hero> { it.id in profile.masteredHeroIds }.thenBy { it.name })
    }

    LazyVerticalGrid(
        columns = GridCells.Adaptive(minSize = 96.dp),
        modifier = Modifier
            .fillMaxSize()
            .background(TacticalColors.Background),
        contentPadding = PaddingValues(14.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        item(span = { GridItemSpan(maxLineSpan) }) {
            Column {
                Text(
                    text = "Hero Mastery",
                    color = TacticalColors.TextPrimary,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.ExtraBold
                )
                Text(
                    text = "${profile.masteredHeroIds.size} mastered · tap star to prioritize in drafts",
                    color = TacticalColors.TextSecondary,
                    fontSize = 11.5.sp
                )
                Spacer(Modifier.height(10.dp))

                // Cloud Sync Card
                CloudSyncCard(
                    syncState = syncState,
                    lastLocalSyncMs = profile.lastCloudSyncEpochMs,
                    onSignIn = {
                        val act = context as? Activity ?: return@CloudSyncCard
                        scope.launch { container.cloudSyncManager.signInWithGoogle(act) }
                    },
                    onSyncNow = {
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
                    onSignOut = { container.cloudSyncManager.signOut() }
                )

                Spacer(Modifier.height(10.dp))

                // Preferred lanes
                Text(
                    text = "PREFERRED LANES",
                    color = TacticalColors.TextMuted,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.height(4.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    DraftRecommendationEngine.CORE_LANES.forEach { lane ->
                        FilterChip(
                            selected = lane in profile.preferredLanes,
                            onClick = { scope.launch { container.preferencesRepository.togglePreferredLane(lane) } },
                            label = { Text(lane.replace(" Lane", ""), fontSize = 11.sp) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = TacticalColors.GoldDim,
                                selectedLabelColor = TacticalColors.Gold
                            )
                        )
                    }
                }

                Spacer(Modifier.height(8.dp))

                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text("Search heroes...", color = TacticalColors.TextMuted) },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = TacticalColors.TextMuted) },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = TacticalColors.Cyan,
                        unfocusedBorderColor = TacticalColors.Border,
                        focusedTextColor = TacticalColors.TextPrimary,
                        unfocusedTextColor = TacticalColors.TextPrimary
                    ),
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(Modifier.height(6.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(roles) { role ->
                        FilterChip(
                            selected = selectedRole == role,
                            onClick = { selectedRole = role },
                            label = { Text(if (role == "ALL") "All" else role, fontSize = 11.sp) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = TacticalColors.CyanDim,
                                selectedLabelColor = Color.White
                            )
                        )
                    }
                }
                Spacer(Modifier.height(4.dp))
            }
        }

        items(filteredHeroes, key = { it.id }) { hero ->
            val isMastered = hero.id in profile.masteredHeroIds
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .background(TacticalColors.Card)
                    .border(
                        1.dp,
                        if (isMastered) TacticalColors.Gold else TacticalColors.Border,
                        RoundedCornerShape(12.dp)
                    )
                    .clickable { detailHero = hero }
                    .padding(vertical = 10.dp, horizontal = 6.dp)
            ) {
                Box(modifier = Modifier.fillMaxWidth()) {
                    HeroAvatar(
                        hero = hero,
                        size = 48.dp,
                        borderColor = if (isMastered) TacticalColors.Gold else TacticalColors.Border,
                        modifier = Modifier.align(Alignment.Center)
                    )
                    Icon(
                        imageVector = if (isMastered) Icons.Default.Star else Icons.Default.StarBorder,
                        contentDescription = "Toggle mastered",
                        tint = if (isMastered) TacticalColors.Gold else TacticalColors.TextMuted,
                        modifier = Modifier
                            .size(20.dp)
                            .align(Alignment.TopEnd)
                            .clickable {
                                scope.launch { container.preferencesRepository.toggleMasteredHero(hero.id) }
                            }
                    )
                }
                Spacer(Modifier.height(5.dp))
                Text(
                    text = hero.name,
                    color = TacticalColors.TextPrimary,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(2.dp))
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    TierBadge(hero.tier)
                    Text(
                        text = "${"%.1f".format(hero.winRatePct)}%",
                        color = TacticalColors.TextSecondary,
                        fontSize = 10.sp
                    )
                }
            }
        }
    }

    detailHero?.let { hero ->
        HeroDetailSheet(
            hero = hero,
            isMastered = hero.id in profile.masteredHeroIds,
            onToggleMastered = { scope.launch { container.preferencesRepository.toggleMasteredHero(hero.id) } },
            onDismiss = { detailHero = null }
        )
    }
}

@Composable
private fun CloudSyncCard(
    syncState: CloudSyncState,
    lastLocalSyncMs: Long,
    onSignIn: () -> Unit,
    onSyncNow: () -> Unit,
    onSignOut: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(TacticalColors.Surface)
            .border(1.dp, TacticalColors.Border, RoundedCornerShape(12.dp))
            .padding(12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            val isConfigured = syncState !is CloudSyncState.NotConfigured
            Icon(
                imageVector = if (isConfigured) Icons.Default.CloudDone else Icons.Default.CloudOff,
                contentDescription = null,
                tint = if (syncState is CloudSyncState.SignedIn) TacticalColors.Emerald else TacticalColors.TextSecondary,
                modifier = Modifier.size(18.dp)
            )
            Spacer(Modifier.width(8.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text("Google Cloud Sync", color = TacticalColors.TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                val subtitle = when (syncState) {
                    CloudSyncState.NotConfigured -> "Local-only mode. Drop app/google-services.json to enable Firebase sync."
                    CloudSyncState.SignedOut -> "Signed out. Sign in with Google to back up your hero pool."
                    CloudSyncState.Syncing -> "Syncing with Firestore..."
                    is CloudSyncState.SignedIn -> {
                        val ts = if (syncState.lastSyncedEpochMs > 0L) syncState.lastSyncedEpochMs else lastLocalSyncMs
                        val fmt = if (ts > 0L) SimpleDateFormat("MMM d, HH:mm", Locale.getDefault()).format(Date(ts)) else "not synced yet"
                        "${syncState.email} · $fmt"
                    }
                    is CloudSyncState.Error -> syncState.message
                }
                Text(subtitle, color = TacticalColors.TextSecondary, fontSize = 10.5.sp)
            }
        }
        when (syncState) {
            CloudSyncState.SignedOut, is CloudSyncState.Error -> {
                Spacer(Modifier.height(8.dp))
                Button(
                    onClick = onSignIn,
                    colors = ButtonDefaults.buttonColors(containerColor = TacticalColors.CyanDim),
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text("Sign in with Google", fontSize = 12.sp, color = Color.White)
                }
            }
            is CloudSyncState.SignedIn -> {
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = onSyncNow,
                        colors = ButtonDefaults.buttonColors(containerColor = TacticalColors.CyanDim),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text("Sync Now", fontSize = 12.sp, color = Color.White)
                    }
                    OutlinedButton(onClick = onSignOut, shape = RoundedCornerShape(8.dp)) {
                        Text("Sign Out", fontSize = 12.sp, color = TacticalColors.TextSecondary)
                    }
                }
            }
            else -> Unit
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun HeroDetailSheet(
    hero: Hero,
    isMastered: Boolean,
    onToggleMastered: () -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = TacticalColors.Surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                HeroAvatar(hero = hero, size = 60.dp, borderColor = if (isMastered) TacticalColors.Gold else TacticalColors.Cyan)
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(hero.name, color = TacticalColors.TextPrimary, fontSize = 20.sp, fontWeight = FontWeight.ExtraBold)
                        TierBadge(hero.tier)
                    }
                    Text(
                        "${hero.roles.joinToString("/")} · ${hero.lanes.joinToString("/")}",
                        color = TacticalColors.TextSecondary,
                        fontSize = 12.sp
                    )
                }
                Icon(
                    imageVector = if (isMastered) Icons.Default.Star else Icons.Default.StarBorder,
                    contentDescription = "Mastered",
                    tint = if (isMastered) TacticalColors.Gold else TacticalColors.TextMuted,
                    modifier = Modifier
                        .size(28.dp)
                        .clickable { onToggleMastered() }
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                StatPill("WR", "${"%.1f".format(hero.winRatePct)}%", TacticalColors.Emerald)
                StatPill("Pick", "${"%.1f".format(hero.pickRatePct)}%")
                StatPill("Ban", "${"%.1f".format(hero.banRatePct)}%", TacticalColors.Crimson)
            }

            if (hero.threatTags.isNotEmpty()) {
                Text("THREAT PROFILE", color = TacticalColors.TextMuted, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    hero.threatTags.forEach { tag ->
                        TagChip(CounterItemEngine.threatLabel(tag), TacticalColors.CrimsonDim, TacticalColors.Crimson)
                    }
                }
            }

            if (hero.counteredBy.isNotEmpty()) {
                Text("COUNTERED BY", color = TacticalColors.TextMuted, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    hero.counteredBy.take(8).forEach { m ->
                        TagChip("${m.name} +${"%.1f".format(m.increaseWinRatePct)}%", TacticalColors.CrimsonDim, TacticalColors.Crimson)
                    }
                }
            }

            if (hero.strongAgainst.isNotEmpty()) {
                Text("STRONG AGAINST", color = TacticalColors.TextMuted, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    hero.strongAgainst.take(8).forEach { m ->
                        TagChip("${m.name} +${"%.1f".format(m.increaseWinRatePct)}%", TacticalColors.EmeraldDim, TacticalColors.Emerald)
                    }
                }
            }

            if (hero.synergies.isNotEmpty()) {
                Text("BEST SYNERGIES", color = TacticalColors.TextMuted, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    hero.synergies.take(8).forEach { m ->
                        TagChip("${m.name} +${"%.1f".format(m.increaseWinRatePct)}%", TacticalColors.GoldDim, TacticalColors.Gold)
                    }
                }
            }

            if (hero.skills.isNotEmpty()) {
                Text("SKILLS", color = TacticalColors.TextMuted, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                hero.skills.forEach { skill ->
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(TacticalColors.Card)
                            .padding(10.dp)
                    ) {
                        Text(skill.name, color = TacticalColors.Cyan, fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(2.dp))
                        Text(skill.desc, color = TacticalColors.TextSecondary, fontSize = 11.sp, lineHeight = 15.sp)
                    }
                }
            }
        }
    }
}
