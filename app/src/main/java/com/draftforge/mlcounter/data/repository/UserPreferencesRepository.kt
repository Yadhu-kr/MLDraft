package com.draftforge.mlcounter.data.repository

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.draftforge.mlcounter.data.model.DraftSide
import com.draftforge.mlcounter.data.model.MatrixThemeMode
import com.draftforge.mlcounter.data.model.OverlayCalibration
import com.draftforge.mlcounter.data.model.UserProfile
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.json.Json

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "draftforge_prefs")

class UserPreferencesRepository(private val context: Context) {

    private val json = Json { ignoreUnknownKeys = true }

    private object Keys {
        val MASTERED_HERO_IDS = stringSetPreferencesKey("mastered_hero_ids")
        val PREFERRED_LANES = stringSetPreferencesKey("preferred_lanes")
        val DRAFT_SIDE = stringPreferencesKey("draft_side")
        val THEME_MODE = stringPreferencesKey("matrix_theme_mode")
        val OVERLAY_CALIBRATION = stringPreferencesKey("overlay_calibration_json")
        val LAST_CLOUD_SYNC_MS = longPreferencesKey("last_cloud_sync_ms")
    }

    val userProfile: Flow<UserProfile> = context.dataStore.data.map { prefs ->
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
        val calibration = prefs[Keys.OVERLAY_CALIBRATION]
            ?.let { runCatching { json.decodeFromString(OverlayCalibration.serializer(), it) }.getOrNull() }
            ?: OverlayCalibration()
        val lastSync = prefs[Keys.LAST_CLOUD_SYNC_MS] ?: 0L

        UserProfile(
            masteredHeroIds = mastered,
            preferredLanes = lanes,
            draftSide = side,
            themeMode = theme,
            overlayCalibration = calibration,
            lastCloudSyncEpochMs = lastSync
        )
    }

    suspend fun toggleMasteredHero(heroId: Int) {
        context.dataStore.edit { prefs ->
            val current = prefs[Keys.MASTERED_HERO_IDS]?.toMutableSet() ?: mutableSetOf()
            val key = heroId.toString()
            if (!current.add(key)) {
                current.remove(key)
            }
            prefs[Keys.MASTERED_HERO_IDS] = current
        }
    }

    suspend fun togglePreferredLane(lane: String) {
        context.dataStore.edit { prefs ->
            val current = prefs[Keys.PREFERRED_LANES]?.toMutableSet() ?: mutableSetOf()
            if (!current.add(lane)) {
                current.remove(lane)
            }
            prefs[Keys.PREFERRED_LANES] = current
        }
    }

    suspend fun setDraftSide(side: DraftSide) {
        context.dataStore.edit { prefs ->
            prefs[Keys.DRAFT_SIDE] = side.name
        }
    }

    suspend fun setThemeMode(mode: MatrixThemeMode) {
        context.dataStore.edit { prefs ->
            prefs[Keys.THEME_MODE] = mode.name
        }
    }

    suspend fun updateCalibration(calibration: OverlayCalibration) {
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
        context.dataStore.edit { prefs ->
            prefs[Keys.MASTERED_HERO_IDS] = masteredHeroIds.map { it.toString() }.toSet()
            prefs[Keys.PREFERRED_LANES] = preferredLanes
            prefs[Keys.DRAFT_SIDE] = draftSide.name
            prefs[Keys.LAST_CLOUD_SYNC_MS] = syncedAtEpochMs
        }
    }
}
