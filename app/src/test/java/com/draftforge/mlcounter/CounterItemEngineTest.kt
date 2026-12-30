package com.draftforge.mlcounter

import com.draftforge.mlcounter.data.model.Hero
import com.draftforge.mlcounter.data.model.Item
import com.draftforge.mlcounter.data.model.MlbbDatabase
import com.draftforge.mlcounter.domain.CounterItemEngine
import com.draftforge.mlcounter.domain.ItemPriority
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CounterItemEngineTest {

    private fun sampleDb(): MlbbDatabase {
        val estes = Hero(id = 34, name = "Estes", roles = listOf("Support"), threatTags = listOf("high_regen"))
        val uranus = Hero(id = 59, name = "Uranus", roles = listOf("Tank"), threatTags = listOf("high_regen", "high_hp_tank"))
        val eudora = Hero(id = 15, name = "Eudora", roles = listOf("Mage"), threatTags = listOf("magic_burst", "hard_cc"))

        val dominanceIce = Item(
            slug = "dominance-ice",
            name = "Dominance Ice",
            countersThreats = listOf("high_regen", "shield_heavy", "attack_speed"),
            suitableRoles = listOf("Tank", "Fighter", "Support"),
            counterTip = "Cuts healing by 50%."
        )
        val seaHalberd = Item(
            slug = "sea-halberd",
            name = "Sea Halberd",
            countersThreats = listOf("high_regen", "shield_heavy", "high_hp_tank"),
            suitableRoles = listOf("Marksman", "Assassin", "Fighter"),
            counterTip = "Applies anti-heal."
        )
        val glowingWand = Item(
            slug = "glowing-wand",
            name = "Glowing Wand",
            countersThreats = listOf("high_regen", "shield_heavy", "high_hp_tank"),
            suitableRoles = listOf("Mage", "Support"),
            counterTip = "Applies anti-heal burn."
        )
        val athenas = Item(
            slug = "athenas-shield",
            name = "Athena's Shield",
            countersThreats = listOf("magic_burst"),
            suitableRoles = listOf("Tank", "Fighter", "Marksman", "Mage", "Assassin", "Support"),
            counterTip = "Reduces magic burst."
        )

        return MlbbDatabase(
            heroes = listOf(estes, uranus, eudora),
            items = listOf(dominanceIce, seaHalberd, glowingWand, athenas)
        )
    }

    @Test
    fun antiHealItemsSurfaceAsCoreAgainstEstesAndUranus() {
        val recs = CounterItemEngine.recommendItems(
            database = sampleDb(),
            enemyHeroIds = listOf(34, 59),
            targetRoleFilter = "ALL"
        )
        val names = recs.map { it.item.name }
        assertTrue("Dominance Ice" in names)
        assertTrue("Sea Halberd" in names)
        assertTrue("Glowing Wand" in names)
        assertEquals(ItemPriority.CORE, recs.first().priority)
    }

    @Test
    fun roleFilterSelectsCorrectAntiHealItem() {
        val mmRecs = CounterItemEngine.recommendItems(sampleDb(), listOf(34, 59), "Marksman")
        assertEquals("Sea Halberd", mmRecs.first().item.name)

        val tankRecs = CounterItemEngine.recommendItems(sampleDb(), listOf(34, 59), "Tank")
        assertEquals("Dominance Ice", tankRecs.first().item.name)
    }

    @Test
    fun athenasShieldSurfacesAgainstMagicBurst() {
        val recs = CounterItemEngine.recommendItems(sampleDb(), listOf(15), "Marksman")
        assertEquals("Athena's Shield", recs.first().item.name)
        assertTrue(recs.first().triggeredByEnemies.contains("Eudora"))
    }
}
