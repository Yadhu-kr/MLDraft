package com.draftforge.mlcounter.data.repository

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.draftforge.mlcounter.data.model.AppThemeMode
import com.draftforge.mlcounter.data.model.DraftSide
import com.draftforge.mlcounter.data.model.MatrixThemeMode
import com.draftforge.mlcounter.data.model.OverlayCalibration
import com.draftforge.mlcounter.data.model.UserProfile
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "draftforge_prefs")

class UserPreferencesRepository(private val context: Context) {

    private val json = Json { ignoreUnknownKeys = true }
    private val ioScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private object Keys {
        val MASTERED_HERO_IDS = stringSetPreferencesKey("mastered_hero_ids")
        val PREFERRED_LANES = stringSetPreferencesKey("preferred_lanes")
        val DRAFT_SIDE = stringPreferencesKey("draft_side")
        val THEME_MODE = stringPreferencesKey("matrix_theme_mode")
        val APP_THEME_MODE_V2 = stringPreferencesKey("app_theme_mode_v2")
        val OVERLAY_CALIBRATION = stringPreferencesKey("overlay_calibration_json")
        val LAST_CLOUD_SYNC_MS = longPreferencesKey("last_cloud_sync_ms")
    }

    private val _userProfile = MutableStateFlow(UserProfile())
    val userProfile: StateFlow<UserProfile> = _userProfile.asStateFlow()

    init {
        // Hydrate once from DataStore without overwriting subsequent optimistic in-memory updates.
        ioScope.launch {
            val prefs = runCatching { context.dataStore.data.first() }.getOrNull() ?: return@launch
            val loaded = parseProfile(prefs)
            _userProfile.update { current ->
                if (current == UserProfile()) loaded else current
            }
        }
    }

    private fun parseProfile(prefs: Preferences): UserProfile {
        val mastered = prefs[Keys.MASTERED_HERO_IDS]
            ?.mapNotNull { it.toIntOrNull() }
            ?.toSet()
            ?: emptySet()
        val lanes = prefs[Keys.PREFERRED_LANES] ?: emptySet()
        val side = prefs[Keys.DRAFT_SIDE]
            ?.let { runCatching { DraftSide.valueOf(it) }.getOrNull() }
            ?: DraftSide.BLUE
        val theme = prefs[Keys.THEME_MODE]
            ?.let { runCatching { MatrixThemeMode.valueOf(it) }.getOrNull() }
            ?: MatrixThemeMode.ESPRESSO
        val appTheme = prefs[Keys.APP_THEME_MODE_V2]
            ?.let { runCatching { AppThemeMode.valueOf(it) }.getOrNull() }
            ?: AppThemeMode.SAGE_LIGHT
        val calibration = prefs[Keys.OVERLAY_CALIBRATION]
            ?.let { runCatching { json.decodeFromString(OverlayCalibration.serializer(), it) }.getOrNull() }
            ?: OverlayCalibration()
        val lastSync = prefs[Keys.LAST_CLOUD_SYNC_MS] ?: 0L

        return UserProfile(
            masteredHeroIds = mastered,
            preferredLanes = lanes,
            draftSide = side,
            themeMode = theme,
            appThemeMode = appTheme,
            overlayCalibration = calibration,
            lastCloudSyncEpochMs = lastSync
        )
    }

    suspend fun toggleMasteredHero(heroId: Int) {
        var nextMastered: Set<Int> = emptySet()
        _userProfile.update { profile ->
            val updated = if (heroId in profile.masteredHeroIds) {
                profile.masteredHeroIds - heroId
            } else {
                profile.masteredHeroIds + heroId
            }
            nextMastered = updated
            profile.copy(masteredHeroIds = updated)
        }
        context.dataStore.edit { prefs ->
            prefs[Keys.MASTERED_HERO_IDS] = nextMastered.map { it.toString() }.toSet()
        }
    }

    suspend fun togglePreferredLane(lane: String) {
        var nextLanes: Set<String> = emptySet()
        _userProfile.update { profile ->
            val updated = if (lane in profile.preferredLanes) {
                profile.preferredLanes - lane
            } else {
                profile.preferredLanes + lane
            }
            nextLanes = updated
            profile.copy(preferredLanes = updated)
        }
        context.dataStore.edit { prefs ->
            prefs[Keys.PREFERRED_LANES] = nextLanes
        }
    }

    suspend fun setDraftSide(side: DraftSide) {
        _userProfile.update { it.copy(draftSide = side) }
        context.dataStore.edit { prefs ->
            prefs[Keys.DRAFT_SIDE] = side.name
        }
    }

    suspend fun setThemeMode(mode: MatrixThemeMode) {
        _userProfile.update { it.copy(themeMode = mode) }
        context.dataStore.edit { prefs ->
            prefs[Keys.THEME_MODE] = mode.name
        }
    }

    suspend fun setAppThemeMode(mode: AppThemeMode) {
        _userProfile.update { it.copy(appThemeMode = mode) }
        context.dataStore.edit { prefs ->
            prefs[Keys.APP_THEME_MODE_V2] = mode.name
        }
    }

    suspend fun updateCalibration(calibration: OverlayCalibration) {
        _userProfile.update { it.copy(overlayCalibration = calibration) }
        context.dataStore.edit { prefs ->
            prefs[Keys.OVERLAY_CALIBRATION] = json.encodeToString(OverlayCalibration.serializer(), calibration)
        }
    }

    suspend fun replaceFromCloud(
        masteredHeroIds: Set<Int>,
        preferredLanes: Set<String>,
        draftSide: DraftSide,
        syncedAtEpochMs: Long
    ) {
        _userProfile.update {
            it.copy(
                masteredHeroIds = masteredHeroIds,
                preferredLanes = preferredLanes,
                draftSide = draftSide,
                lastCloudSyncEpochMs = syncedAtEpochMs
            )
        }
        context.dataStore.edit { prefs ->
            prefs[Keys.MASTERED_HERO_IDS] = masteredHeroIds.map { it.toString() }.toSet()
            prefs[Keys.PREFERRED_LANES] = preferredLanes
            prefs[Keys.DRAFT_SIDE] = draftSide.name
            prefs[Keys.LAST_CLOUD_SYNC_MS] = syncedAtEpochMs
        }
    }
}
