package com.draftforge.mlcounter.ui.draft

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.draftforge.mlcounter.AppContainer
import com.draftforge.mlcounter.data.model.DraftState
import com.draftforge.mlcounter.data.model.MlbbDatabase
import com.draftforge.mlcounter.data.model.UserProfile
import com.draftforge.mlcounter.domain.CounterItemEngine
import com.draftforge.mlcounter.domain.DraftAnalysis
import com.draftforge.mlcounter.domain.DraftRecommendationEngine
import com.draftforge.mlcounter.domain.ItemRecommendation
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class DraftResultTab {
    COUNTERS,
    ITEMS
}

enum class PickerTargetType {
    ENEMY,
    ALLY,
    BAN
}

@Immutable
data class ActivePickerTarget(
    val type: PickerTargetType,
    val slotIndex: Int
)

@Immutable
data class DraftUiState(
    val database: MlbbDatabase? = null,
    val userProfile: UserProfile = UserProfile(),
    val draftState: DraftState = DraftState(),
    val laneFilter: String = "ALL",
    val onlyMastered: Boolean = false,
    val itemRoleFilter: String = "ALL",
    val activeResultTab: DraftResultTab = DraftResultTab.COUNTERS,
    val showBans: Boolean = false,
    val pickerTarget: ActivePickerTarget? = null,
    val analysis: DraftAnalysis = DraftAnalysis(emptyList(), 0.0, DraftRecommendationEngine.CORE_LANES, emptyList()),
    val itemRecommendations: List<ItemRecommendation> = emptyList()
)

class DraftViewModel(private val container: AppContainer) : ViewModel() {

    private val draftStateFlow = MutableStateFlow(DraftState())
    private val laneFilterFlow = MutableStateFlow("ALL")
    private val onlyMasteredFlow = MutableStateFlow(false)
    private val itemRoleFilterFlow = MutableStateFlow("ALL")
    private val activeTabFlow = MutableStateFlow(DraftResultTab.COUNTERS)
    private val showBansFlow = MutableStateFlow(false)
    private val pickerTargetFlow = MutableStateFlow<ActivePickerTarget?>(null)

    private val filterBundle = combine(
        laneFilterFlow,
        onlyMasteredFlow,
        itemRoleFilterFlow,
        activeTabFlow,
        showBansFlow
    ) { lane, mastered, itemRole, tab, bans ->
        FilterBundle(lane, mastered, itemRole, tab, bans)
    }

    val uiState: StateFlow<DraftUiState> = combine(
        container.mlbbRepository.database,
        container.preferencesRepository.userProfile,
        draftStateFlow,
        filterBundle,
        pickerTargetFlow
    ) { db, profile, draft, filters, picker ->
        val analysis = if (db != null) {
            DraftRecommendationEngine.recommendPicks(
                database = db,
                draftState = draft,
                userProfile = profile,
                laneFilter = filters.laneFilter,
                onlyMastered = filters.onlyMastered,
                limit = 18
            )
        } else {
            DraftAnalysis(emptyList(), 0.0, DraftRecommendationEngine.CORE_LANES, emptyList())
        }
        val items = if (db != null) {
            CounterItemEngine.recommendItems(
                database = db,
                enemyHeroIds = draft.pickedEnemies,
                targetRoleFilter = filters.itemRoleFilter
            )
        } else {
            emptyList()
        }
        DraftUiState(
            database = db,
            userProfile = profile,
            draftState = draft,
            laneFilter = filters.laneFilter,
            onlyMastered = filters.onlyMastered,
            itemRoleFilter = filters.itemRoleFilter,
            activeResultTab = filters.activeTab,
            showBans = filters.showBans,
            pickerTarget = picker,
            analysis = analysis,
            itemRecommendations = items
        )
    }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), DraftUiState())

    private data class FilterBundle(
        val laneFilter: String,
        val onlyMastered: Boolean,
        val itemRoleFilter: String,
        val activeTab: DraftResultTab,
        val showBans: Boolean
    )

    fun openPicker(type: PickerTargetType, slotIndex: Int) {
        pickerTargetFlow.value = ActivePickerTarget(type, slotIndex)
    }

    fun closePicker() {
        pickerTargetFlow.value = null
    }

    fun assignHero(heroId: Int) {
        val target = pickerTargetFlow.value ?: return
        val current = draftStateFlow.value
        draftStateFlow.value = when (target.type) {
            PickerTargetType.ENEMY -> current.copy(
                enemyIds = current.enemyIds.toMutableList().apply { set(target.slotIndex, heroId) }
            )
            PickerTargetType.ALLY -> current.copy(
                allyIds = current.allyIds.toMutableList().apply { set(target.slotIndex, heroId) }
            )
            PickerTargetType.BAN -> {
                val updated = current.banIds.toMutableList()
                if (heroId !in updated) updated.add(heroId)
                current.copy(banIds = updated)
            }
        }
        pickerTargetFlow.value = null
    }

    fun clearEnemySlot(idx: Int) {
        val cur = draftStateFlow.value
        draftStateFlow.value = cur.copy(enemyIds = cur.enemyIds.toMutableList().apply { set(idx, null) })
    }

    fun clearAllySlot(idx: Int) {
        val cur = draftStateFlow.value
        draftStateFlow.value = cur.copy(allyIds = cur.allyIds.toMutableList().apply { set(idx, null) })
    }

    fun removeBan(heroId: Int) {
        val cur = draftStateFlow.value
        draftStateFlow.value = cur.copy(banIds = cur.banIds.filterNot { it == heroId })
    }

    fun resetDraft() {
        draftStateFlow.value = DraftState()
    }

    fun setLaneFilter(lane: String) {
        laneFilterFlow.value = lane
    }

    fun toggleOnlyMastered() {
        onlyMasteredFlow.value = !onlyMasteredFlow.value
    }

    fun setItemRoleFilter(role: String) {
        itemRoleFilterFlow.value = role
    }

    fun setResultTab(tab: DraftResultTab) {
        activeTabFlow.value = tab
    }

    fun toggleShowBans() {
        showBansFlow.value = !showBansFlow.value
    }

    fun toggleMasteredHero(heroId: Int) {
        viewModelScope.launch {
            container.preferencesRepository.toggleMasteredHero(heroId)
        }
    }
}
