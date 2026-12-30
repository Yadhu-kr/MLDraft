package com.draftforge.mlcounter.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.compose.viewModel
import com.draftforge.mlcounter.AppContainer
import com.draftforge.mlcounter.data.model.Hero
import com.draftforge.mlcounter.data.model.UserProfile
import com.draftforge.mlcounter.overlay.DraftOverlayService
import com.draftforge.mlcounter.ui.components.HeroPickerScreen
import com.draftforge.mlcounter.ui.components.SageBottomNavIcon
import com.draftforge.mlcounter.ui.components.SageNavIconType
import com.draftforge.mlcounter.ui.components.SageStatusDot
import com.draftforge.mlcounter.ui.draft.DraftScreen
import com.draftforge.mlcounter.ui.draft.DraftViewModel
import com.draftforge.mlcounter.ui.draft.PickerTargetType
import com.draftforge.mlcounter.ui.items.ItemsScreen
import com.draftforge.mlcounter.ui.mastery.HeroDetailScreen
import com.draftforge.mlcounter.ui.mastery.MasteryScreen
import com.draftforge.mlcounter.ui.overlay.OverlayScreen
import com.draftforge.mlcounter.ui.theme.SageTheme
import kotlinx.coroutines.launch

private enum class RootTab(val label: String, val iconType: SageNavIconType) {
    DRAFT("Draft", SageNavIconType.DRAFT),
    ITEMS("Items", SageNavIconType.ITEMS),
    MASTERY("Mastery", SageNavIconType.MASTERY),
    OVERLAY("Overlay", SageNavIconType.OVERLAY)
}

private sealed interface NavState {
    data class Tab(val tab: RootTab) : NavState
    data object HeroPicker : NavState
    data class HeroDetail(val hero: Hero) : NavState
}

@Composable
fun DraftForgeApp(
    container: AppContainer,
    profile: UserProfile,
    onRequestStartOverlay: () -> Unit
) {
    val p = SageTheme.palette
    val scope = rememberCoroutineScope()
    var currentTab by remember { mutableStateOf(RootTab.DRAFT) }
    var detailHero by remember { mutableStateOf<Hero?>(null) }

    // Hoisted scroll states & filter states so switching tabs or returning from details
    // ALWAYS keeps your exact scroll position and filters.
    val draftListState = rememberLazyListState()
    val itemsListState = rememberLazyListState()
    val masteryListState = rememberLazyListState()
    val overlayListState = rememberLazyListState()

    var itemsQuery by remember { mutableStateOf("") }
    var itemsCategory by remember { mutableStateOf("All") }
    val itemsLastFilterKey = remember { mutableListOf("|All") }

    var masteryQuery by remember { mutableStateOf("") }
    var masteryRole by remember { mutableStateOf("ALL") }
    var masteryLane by remember { mutableStateOf("ALL") }
    var masteryShowPreferredLanes by remember { mutableStateOf(false) }
    val masteryLastFilterKey = remember { mutableListOf("|ALL|ALL") }

    LaunchedEffect(Unit) {
        container.mlbbRepository.loadInitial()
    }

    val draftViewModel: DraftViewModel = viewModel(
        factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                return DraftViewModel(container) as T
            }
        }
    )

    val draftState by draftViewModel.uiState.collectAsState()
    val overlayRunning by DraftOverlayService.isRunning.collectAsState()

    val navState: NavState = when {
        draftState.pickerTarget != null -> NavState.HeroPicker
        detailHero != null -> NavState.HeroDetail(detailHero!!)
        else -> NavState.Tab(currentTab)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(p.bg)
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding()
    ) {
        // Airy reference-style top header ("Activities" + green dot "Connected: ...")
        if (navState is NavState.Tab) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text(
                        text = if (currentTab == RootTab.DRAFT) "MLDraft" else currentTab.label,
                        fontSize = 23.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = (-0.4).sp,
                        color = p.ink
                    )
                    Spacer(Modifier.height(2.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        SageStatusDot(
                            color = if (overlayRunning) p.pastelGreen else p.pastelBlue,
                            size = 7.dp
                        )
                        Spacer(Modifier.width(6.dp))
                        val heroCount = draftState.database?.heroes?.size ?: 0
                        Text(
                            text = if (overlayRunning) "Live HUD connected"
                            else if (heroCount > 0) "Ready · $heroCount heroes"
                            else "Loading database...",
                            fontSize = 12.sp,
                            color = p.inkMuted
                        )
                    }
                }
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(p.surface)
                        .clickable {
                            if (currentTab == RootTab.OVERLAY) onRequestStartOverlay()
                            else currentTab = RootTab.OVERLAY
                        },
                    contentAlignment = Alignment.Center
                ) {
                    SageStatusDot(
                        color = if (overlayRunning) p.pastelGreen else p.ink,
                        size = 8.dp
                    )
                }
            }
        }

        // Silky directional transitions
        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            AnimatedContent(
                targetState = navState,
                transitionSpec = {
                    val forward = when {
                        initialState is NavState.Tab && targetState !is NavState.Tab -> true
                        initialState !is NavState.Tab && targetState is NavState.Tab -> false
                        initialState is NavState.Tab && targetState is NavState.Tab ->
                            (targetState as NavState.Tab).tab.ordinal >= (initialState as NavState.Tab).tab.ordinal
                        else -> true
                    }
                    val slidePx: (Int) -> Int = { full ->
                        val dist = (full * 0.08f).toInt().coerceAtLeast(18)
                        if (forward) dist else -dist
                    }
                    (fadeIn(tween(180, easing = FastOutSlowInEasing)) +
                        slideInHorizontally(tween(190, easing = FastOutSlowInEasing), slidePx))
                        .togetherWith(
                            fadeOut(tween(130, easing = FastOutSlowInEasing)) +
                                slideOutHorizontally(tween(140, easing = FastOutSlowInEasing)) { -slidePx(it) / 2 }
                        )
                },
                label = "mldraft_nav_transition"
            ) { target ->
                when (target) {
                    NavState.HeroPicker -> {
                        val picker = draftState.pickerTarget
                        val db = draftState.database
                        if (picker != null && db != null) {
                            val title = when (picker.type) {
                                PickerTargetType.ENEMY -> "Enemy Slot ${picker.slotIndex + 1}"
                                PickerTargetType.ALLY -> "Ally Slot ${picker.slotIndex + 1}"
                                PickerTargetType.BAN -> "Add Ban"
                            }
                            val currentHeroId = when (picker.type) {
                                PickerTargetType.ENEMY -> draftState.draftState.enemyIds.getOrNull(picker.slotIndex)
                                PickerTargetType.ALLY -> draftState.draftState.allyIds.getOrNull(picker.slotIndex)
                                PickerTargetType.BAN -> null
                            }
                            val clearAction: (() -> Unit)? = when (picker.type) {
                                PickerTargetType.ENEMY -> {
                                    {
                                        draftViewModel.clearEnemySlot(picker.slotIndex)
                                        draftViewModel.closePicker()
                                    }
                                }
                                PickerTargetType.ALLY -> {
                                    {
                                        draftViewModel.clearAllySlot(picker.slotIndex)
                                        draftViewModel.closePicker()
                                    }
                                }
                                PickerTargetType.BAN -> null
                            }
                            HeroPickerScreen(
                                title = title,
                                heroes = db.heroes,
                                masteredIds = profile.masteredHeroIds,
                                disabledIds = draftState.draftState.unavailableIds,
                                currentHeroId = currentHeroId,
                                onSelect = { hero -> draftViewModel.assignHero(hero.id) },
                                onClearSlot = clearAction,
                                onBack = { draftViewModel.closePicker() }
                            )
                        }
                    }
                    is NavState.HeroDetail -> {
                        HeroDetailScreen(
                            hero = target.hero,
                            isMastered = target.hero.id in profile.masteredHeroIds,
                            onToggleMastered = {
                                scope.launch { container.preferencesRepository.toggleMasteredHero(target.hero.id) }
                            },
                            onBack = { detailHero = null }
                        )
                    }
                    is NavState.Tab -> when (target.tab) {
                        RootTab.DRAFT -> DraftScreen(
                            state = draftState,
                            viewModel = draftViewModel,
                            listState = draftListState,
                            onLaunchOverlay = onRequestStartOverlay,
                            onOpenMasteryTab = { currentTab = RootTab.MASTERY }
                        )
                        RootTab.ITEMS -> ItemsScreen(
                            container = container,
                            listState = itemsListState,
                            query = itemsQuery,
                            selectedCategory = itemsCategory,
                            lastFilterKeyRef = itemsLastFilterKey,
                            onQueryChange = { itemsQuery = it },
                            onCategoryChange = { itemsCategory = it }
                        )
                        RootTab.MASTERY -> MasteryScreen(
                            container = container,
                            profile = profile,
                            listState = masteryListState,
                            query = masteryQuery,
                            selectedRole = masteryRole,
                            selectedLane = masteryLane,
                            showPreferredLanes = masteryShowPreferredLanes,
                            lastFilterKeyRef = masteryLastFilterKey,
                            onQueryChange = { masteryQuery = it },
                            onRoleChange = { masteryRole = it },
                            onLaneChange = { masteryLane = it },
                            onToggleShowPreferredLanes = { masteryShowPreferredLanes = !masteryShowPreferredLanes },
                            onOpenHeroDetail = { detailHero = it }
                        )
                        RootTab.OVERLAY -> OverlayScreen(
                            container = container,
                            profile = profile,
                            listState = overlayListState,
                            onRequestStartOverlay = onRequestStartOverlay
                        )
                    }
                }
            }
        }

        // Clean pure-white bottom navigation bar matching reference
        if (navState is NavState.Tab) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(p.navBar)
                    .height(62.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                RootTab.entries.forEach { tab ->
                    val selected = currentTab == tab
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .defaultMinSize(minHeight = 48.dp)
                            .clickable { currentTab = tab },
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        SageBottomNavIcon(
                            type = tab.iconType,
                            selected = selected,
                            tint = if (selected) p.ink else p.inkMuted
                        )
                        Spacer(Modifier.height(3.dp))
                        Text(
                            text = tab.label,
                            fontSize = 10.5.sp,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            color = if (selected) p.ink else p.inkMuted,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}
