package com.draftforge.mlcounter.domain

import androidx.compose.runtime.Immutable
import com.draftforge.mlcounter.data.model.Item
import com.draftforge.mlcounter.data.model.MlbbDatabase

enum class ItemPriority {
    CORE,
    SITUATIONAL
}

@Immutable
data class ItemRecommendation(
    val item: Item,
    val score: Int,
    val priority: ItemPriority,
    val triggeredByEnemies: List<String>,
    val matchedThreats: List<String>,
    val reason: String,
    val metaLine: String = ""
)

object CounterItemEngine {

    val ROLE_FILTERS = listOf("ALL", "Tank", "Fighter", "Assassin", "Marksman", "Mage", "Support")

    private val THREAT_LABELS = mapOf(
        "high_regen" to "Healing/Regen",
        "shield_heavy" to "Heavy Shields",
        "magic_burst" to "Magic Burst",
        "magic_dps" to "Continuous Magic",
        "physical_burst" to "Physical Burst",
        "attack_speed" to "Attack Speed",
        "crit_dps" to "Critical DPS",
        "high_hp_tank" to "High HP Tank",
        "hard_cc" to "Hard CC",
        "true_damage" to "True Damage",
        "high_mobility_dash" to "Mobility/Dash"
    )

    fun threatLabel(tag: String): String = THREAT_LABELS[tag] ?: tag.replace('_', ' ')

    fun recommendItems(
        database: MlbbDatabase,
        enemyHeroIds: List<Int>,
        targetRoleFilter: String = "ALL"
    ): List<ItemRecommendation> {
        val enemies = enemyHeroIds.mapNotNull { database.heroesById[it] }
        if (enemies.isEmpty()) return emptyList()

        val threatToEnemies = mutableMapOf<String, MutableList<String>>()
        for (enemy in enemies) {
            for (tag in enemy.threatTags) {
                threatToEnemies.getOrPut(tag) { mutableListOf() }.add(enemy.name)
            }
        }

        val roleFilterNorm = targetRoleFilter.trim().takeIf { !it.equals("ALL", ignoreCase = true) }

        return database.items.asSequence()
            .filter { it.countersThreats.isNotEmpty() }
            .filter { item ->
                roleFilterNorm == null || item.suitableRoles.any { it.equals(roleFilterNorm, ignoreCase = true) }
            }
            .mapNotNull { item ->
                val matchedThreats = item.countersThreats.filter { it in threatToEnemies }
                if (matchedThreats.isEmpty()) return@mapNotNull null

                val triggeredEnemies = matchedThreats
                    .flatMap { threatToEnemies[it].orEmpty() }
                    .distinct()

                val isAntiHealCore = item.name.lowercase() in setOf(
                    "dominance ice", "sea halberd", "glowing wand"
                ) && ("high_regen" in matchedThreats || "shield_heavy" in matchedThreats)

                val score = triggeredEnemies.size * 10 +
                    matchedThreats.size * 4 +
                    if (isAntiHealCore) 6 else 0

                val priority = if (triggeredEnemies.size >= 2 || isAntiHealCore || score >= 20) {
                    ItemPriority.CORE
                } else {
                    ItemPriority.SITUATIONAL
                }

                val threatText = matchedThreats.joinToString(", ") { threatLabel(it) }
                val baseTip = item.counterTip.ifBlank { item.summary }
                val reason = "Counters $threatText (${triggeredEnemies.joinToString(", ")}). $baseTip".trim()
                val prioText = if (priority == ItemPriority.CORE) "CORE" else "SIT"
                val metaLine = "$prioText · ${item.category.uppercase()} · ${item.price}G · ${item.suitableRoles.joinToString("/").uppercase()}"

                ItemRecommendation(
                    item = item,
                    score = score,
                    priority = priority,
                    triggeredByEnemies = triggeredEnemies,
                    matchedThreats = matchedThreats,
                    reason = reason,
                    metaLine = metaLine
                )
            }
            .sortedWith(compareByDescending<ItemRecommendation> { it.score }.thenBy { it.item.name })
            .toList()
    }
}
