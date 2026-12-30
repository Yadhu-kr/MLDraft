package com.draftforge.mlcounter.data.model

import androidx.compose.runtime.Immutable
import kotlinx.serialization.Serializable

@Immutable
@Serializable
data class MlbbDatabase(
    val schemaVersion: Int = 1,
    val updatedAt: String = "",
    val rankTier: String = "Mythic (7d)",
    val sources: List<String> = emptyList(),
    val heroes: List<Hero> = emptyList(),
    val items: List<Item> = emptyList()
) {
    @kotlinx.serialization.Transient
    val heroesById: Map<Int, Hero> = heroes.associateBy { it.id }

    @kotlinx.serialization.Transient
    val itemsByNameLower: Map<String, Item> = items.associateBy { it.name.lowercase() }
}

@Immutable
@Serializable
data class Hero(
    val id: Int,
    val name: String,
    val roles: List<String> = emptyList(),
    val lanes: List<String> = emptyList(),
    val specialities: List<String> = emptyList(),
    val headUrl: String = "",
    val smallmapUrl: String = "",
    val paintingUrl: String = "",
    val winRatePct: Double = 50.0,
    val pickRatePct: Double = 0.0,
    val banRatePct: Double = 0.0,
    val metaScore: Double = 50.0,
    val tier: String = "B",
    val threatTags: List<String> = emptyList(),
    val strongAgainst: List<MatchupEntry> = emptyList(),
    val counteredBy: List<MatchupEntry> = emptyList(),
    val synergies: List<MatchupEntry> = emptyList(),
    val skills: List<HeroSkill> = emptyList()
)

@Immutable
@Serializable
data class HeroSkill(
    val id: Int = 0,
    val name: String = "",
    val desc: String = "",
    val iconUrl: String = ""
)

@Immutable
@Serializable
data class MatchupEntry(
    val heroId: Int,
    val name: String = "",
    val headUrl: String = "",
    val increaseWinRatePct: Double = 0.0
)

@Immutable
@Serializable
data class Item(
    val slug: String,
    val name: String,
    val summary: String = "",
    val category: String = "Other",
    val price: Int = 0,
    val bonus: String = "",
    val unique: String = "",
    val passive: String = "",
    val active: String = "",
    val recipe: List<String> = emptyList(),
    val bestFor: String = "",
    val iconUrl: String = "",
    val countersThreats: List<String> = emptyList(),
    val suitableRoles: List<String> = emptyList(),
    val counterTip: String = ""
)

@Serializable
enum class DraftSide {
    BLUE,
    RED
}

@Serializable
enum class MatrixThemeMode {
    ESPRESSO,
    PARCHMENT
}

@Serializable
enum class AppThemeMode {
    SAGE_LIGHT,
    SAGE_DARK
}

@Serializable
enum class AspectPreset(val label: String) {
    RATIO_16_9("16:9"),
    RATIO_20_9("20:9"),
    CUSTOM("CUSTOM")
}

/**
 * Normalized (0..1) coordinates for sampling enemy hero portrait slots in landscape draft screen.
 */
@Immutable
@Serializable
data class OverlayCalibration(
    val preset: AspectPreset = AspectPreset.RATIO_20_9,
    val enemyColumnX: Float = 0.945f,
    val blueEnemyColumnX: Float = 0.945f,
    val redEnemyColumnX: Float = 0.055f,
    val firstSlotY: Float = 0.19f,
    val slotSpacingY: Float = 0.155f,
    val slotWidthFrac: Float = 0.052f,
    val slotHeightFrac: Float = 0.095f
) {
    companion object {
        fun forPreset(preset: AspectPreset): OverlayCalibration = when (preset) {
            AspectPreset.RATIO_16_9 -> OverlayCalibration(
                preset = AspectPreset.RATIO_16_9,
                enemyColumnX = 0.935f,
                blueEnemyColumnX = 0.935f,
                redEnemyColumnX = 0.065f,
                firstSlotY = 0.20f,
                slotSpacingY = 0.150f,
                slotWidthFrac = 0.062f,
                slotHeightFrac = 0.105f
            )
            AspectPreset.RATIO_20_9 -> OverlayCalibration(
                preset = AspectPreset.RATIO_20_9,
                enemyColumnX = 0.945f,
                blueEnemyColumnX = 0.945f,
                redEnemyColumnX = 0.055f,
                firstSlotY = 0.19f,
                slotSpacingY = 0.155f,
                slotWidthFrac = 0.052f,
                slotHeightFrac = 0.095f
            )
            AspectPreset.CUSTOM -> OverlayCalibration(preset = AspectPreset.CUSTOM)
        }
    }
}

@Immutable
@Serializable
data class UserProfile(
    val masteredHeroIds: Set<Int> = emptySet(),
    val preferredLanes: Set<String> = emptySet(),
    val draftSide: DraftSide = DraftSide.BLUE,
    val themeMode: MatrixThemeMode = MatrixThemeMode.ESPRESSO,
    val appThemeMode: AppThemeMode = AppThemeMode.SAGE_LIGHT,
    val overlayCalibration: OverlayCalibration = OverlayCalibration(),
    val lastCloudSyncEpochMs: Long = 0L
)

@Immutable
data class DraftState(
    val enemyIds: List<Int?> = List(5) { null },
    val allyIds: List<Int?> = List(5) { null },
    val banIds: List<Int> = emptyList()
) {
    val pickedEnemies: List<Int> get() = enemyIds.filterNotNull()
    val pickedAllies: List<Int> get() = allyIds.filterNotNull()
    val unavailableIds: Set<Int> get() = (pickedEnemies + pickedAllies + banIds).toSet()
}
