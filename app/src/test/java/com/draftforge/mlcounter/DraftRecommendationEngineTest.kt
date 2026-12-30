package com.draftforge.mlcounter

import com.draftforge.mlcounter.data.model.DraftState
import com.draftforge.mlcounter.data.model.Hero
import com.draftforge.mlcounter.data.model.MatchupEntry
import com.draftforge.mlcounter.data.model.MlbbDatabase
import com.draftforge.mlcounter.data.model.UserProfile
import com.draftforge.mlcounter.domain.DraftRecommendationEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DraftRecommendationEngineTest {

    private fun sampleDb(): MlbbDatabase {
        val fanny = Hero(
            id = 17,
            name = "Fanny",
            roles = listOf("Assassin"),
            lanes = listOf("Jungle"),
            threatTags = listOf("high_mobility_dash", "physical_burst"),
            winRatePct = 49.0,
            tier = "A",
            counteredBy = listOf(MatchupEntry(78, "Khufra", increaseWinRatePct = 3.8))
        )
        val khufra = Hero(
            id = 78,
            name = "Khufra",
            roles = listOf("Tank"),
            lanes = listOf("Roam"),
            threatTags = listOf("high_hp_tank", "hard_cc"),
            winRatePct = 51.5,
            tier = "A",
            strongAgainst = listOf(MatchupEntry(17, "Fanny", increaseWinRatePct = 3.8)),
            synergies = listOf(MatchupEntry(1, "Miya", increaseWinRatePct = 2.5))
        )
        val tigreal = Hero(
            id = 6,
            name = "Tigreal",
            roles = listOf("Tank"),
            lanes = listOf("Roam"),
            threatTags = listOf("high_hp_tank", "hard_cc"),
            winRatePct = 50.0,
            tier = "B",
            counteredBy = listOf(MatchupEntry(48, "Diggie", increaseWinRatePct = 4.2))
        )
        val diggie = Hero(
            id = 48,
            name = "Diggie",
            roles = listOf("Support"),
            lanes = listOf("Roam"),
            threatTags = listOf("shield_heavy"),
            winRatePct = 53.0,
            tier = "S",
            strongAgainst = listOf(MatchupEntry(6, "Tigreal", increaseWinRatePct = 4.2))
        )
        val miya = Hero(
            id = 1,
            name = "Miya",
            roles = listOf("Marksman"),
            lanes = listOf("Gold Lane"),
            threatTags = listOf("attack_speed", "crit_dps"),
            winRatePct = 50.5,
            tier = "B",
            synergies = listOf(MatchupEntry(78, "Khufra", increaseWinRatePct = 2.5))
        )
        val layla = Hero(
            id = 18,
            name = "Layla",
            roles = listOf("Marksman"),
            lanes = listOf("Gold Lane"),
            threatTags = listOf("attack_speed", "crit_dps"),
            winRatePct = 50.0,
            tier = "B"
        )
        return MlbbDatabase(heroes = listOf(fanny, khufra, tigreal, diggie, miya, layla))
    }

    @Test
    fun khufraRanksFirstAgainstFanny() {
        val analysis = DraftRecommendationEngine.recommendPicks(
            database = sampleDb(),
            draftState = DraftState(enemyIds = listOf(17, null, null, null, null)),
            userProfile = UserProfile()
        )
        assertEquals("Khufra", analysis.recommendations.first().hero.name)
        assertTrue(analysis.recommendations.first().tacticalTags.contains("Anti-Dash"))
    }

    @Test
    fun diggieRanksFirstAgainstTigreal() {
        val analysis = DraftRecommendationEngine.recommendPicks(
            database = sampleDb(),
            draftState = DraftState(enemyIds = listOf(6, null, null, null, null)),
            userProfile = UserProfile()
        )
        assertEquals("Diggie", analysis.recommendations.first().hero.name)
        assertTrue(analysis.recommendations.first().tacticalTags.contains("CC Cleanse"))
    }

    @Test
    fun excludesPickedAndBannedHeroes() {
        val analysis = DraftRecommendationEngine.recommendPicks(
            database = sampleDb(),
            draftState = DraftState(
                enemyIds = listOf(17, null, null, null, null),
                allyIds = listOf(1, null, null, null, null),
                banIds = listOf(78)
            ),
            userProfile = UserProfile()
        )
        val ids = analysis.recommendations.map { it.hero.id }
        assertFalse(17 in ids)
        assertFalse(1 in ids)
        assertFalse(78 in ids)
    }

    @Test
    fun masteryAndSynergyBoostRecommendation() {
        val analysis = DraftRecommendationEngine.recommendPicks(
            database = sampleDb(),
            draftState = DraftState(allyIds = listOf(78, null, null, null, null)),
            userProfile = UserProfile(masteredHeroIds = setOf(1)),
            laneFilter = "Gold Lane"
        )
        assertEquals("Miya", analysis.recommendations.first().hero.name)
        assertTrue(analysis.recommendations.first().isMastered)
        assertTrue(analysis.recommendations.first().synergyScore > 0.0)
    }
}
