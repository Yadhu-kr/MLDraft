package com.draftforge.mlcounter.domain

import androidx.compose.runtime.Immutable
import com.draftforge.mlcounter.data.model.DraftState
import com.draftforge.mlcounter.data.model.Hero
import com.draftforge.mlcounter.data.model.MlbbDatabase
import com.draftforge.mlcounter.data.model.UserProfile
import kotlin.math.abs
import kotlin.math.roundToInt

@Immutable
data class MatchupReason(
    val heroName: String,
    val deltaPct: Double,
    val isPositive: Boolean,
    val label: String
)

@Immutable
data class HeroRecommendation(
    val hero: Hero,
    val totalScore: Double,
    val counterScore: Double,
    val synergyScore: Double,
    val metaScore: Double,
    val masteryBonus: Double,
    val isMastered: Boolean,
    val fillsMissingLane: Boolean,
    val counterReasons: List<MatchupReason>,
    val synergyReasons: List<MatchupReason>,
    val tacticalTags: List<String>,
    val metaLine: String = "",
    val primaryReasonLine: String = "",
    val hasNegativeMatchup: Boolean = false
)

@Immutable
data class DraftAnalysis(
    val recommendations: List<HeroRecommendation>,
    val allyAdvantageScore: Double,
    val missingLanes: List<String>,
    val teamWarnings: List<String>
)

object DraftRecommendationEngine {

    val CORE_LANES = listOf("Gold Lane", "Mid Lane", "Exp Lane", "Jungle", "Roam")

    private val ANTI_DASH_HEROES = setOf("khufra", "minsitthar", "phoveus")
    private val ANTI_SUSTAIN_HEROES = setOf("baxia", "dyrroth", "belerick", "karrie", "valir")
    private val CC_CLEANSE_HEROES = setOf("diggie", "akai", "valir", "faramis")
    private val TANK_BUSTER_HEROES = setOf("karrie", "dyrroth", "lunox", "claude", "lesley", "alpha", "x.borg")
    private val BURST_PICKOFF_HEROES = setOf("saber", "eudora", "aurora", "natalia", "helcurt", "harley", "gusion", "kadita")

    fun normalizeLane(lane: String): String {
        val l = lane.trim().lowercase()
        return when {
            "gold" in l -> "Gold Lane"
            "mid" in l -> "Mid Lane"
            "exp" in l -> "Exp Lane"
            "jung" in l -> "Jungle"
            "roam" in l -> "Roam"
            else -> lane
        }
    }

    fun recommendPicks(
        database: MlbbDatabase,
        draftState: DraftState,
        userProfile: UserProfile,
        laneFilter: String = "ALL",
        onlyMastered: Boolean = false,
        limit: Int = 15
    ): DraftAnalysis {
        val heroesById = database.heroesById
        val enemies = draftState.pickedEnemies.mapNotNull { heroesById[it] }
        val allies = draftState.pickedAllies.mapNotNull { heroesById[it] }
        val unavailable = draftState.unavailableIds

        val filledLanes = computeFilledLanes(allies)
        val missingLanes = CORE_LANES.filter { it !in filledLanes }
        val teamWarnings = computeTeamWarnings(allies, missingLanes)
        val preferredNorm = userProfile.preferredLanes.map { normalizeLane(it) }.toSet()
        val laneFilterNorm = if (laneFilter == "ALL") null else normalizeLane(laneFilter)

        val recommendations = database.heroes.asSequence()
            .filter { it.id !in unavailable }
            .filter { !onlyMastered || it.id in userProfile.masteredHeroIds }
            .filter { hero ->
                laneFilterNorm == null || hero.lanes.any { normalizeLane(it) == laneFilterNorm }
            }
            .map { candidate ->
                scoreCandidate(
                    candidate = candidate,
                    enemies = enemies,
                    allies = allies,
                    filledLanes = filledLanes,
                    missingLanes = missingLanes,
                    preferredLanes = preferredNorm,
                    isMastered = candidate.id in userProfile.masteredHeroIds
                )
            }
            .sortedByDescending { it.totalScore }
            .take(limit)
            .toList()

        val advantage = computeCurrentAdvantage(allies, enemies)

        return DraftAnalysis(
            recommendations = recommendations,
            allyAdvantageScore = advantage,
            missingLanes = missingLanes,
            teamWarnings = teamWarnings
        )
    }

    private fun scoreCandidate(
        candidate: Hero,
        enemies: List<Hero>,
        allies: List<Hero>,
        filledLanes: Set<String>,
        missingLanes: List<String>,
        preferredLanes: Set<String>,
        isMastered: Boolean
    ): HeroRecommendation {
        var counterScore = 0.0
        val counterReasons = mutableListOf<MatchupReason>()
        val tacticalTags = mutableSetOf<String>()
        val candNameLower = candidate.name.lowercase()

        for (enemy in enemies) {
            val beatsEntry = enemy.counteredBy.firstOrNull { it.heroId == candidate.id }
            if (beatsEntry != null) {
                counterScore += beatsEntry.increaseWinRatePct * 12.0
                counterReasons += MatchupReason(
                    heroName = enemy.name,
                    deltaPct = beatsEntry.increaseWinRatePct,
                    isPositive = true,
                    label = "Counters ${enemy.name}"
                )
            }

            val losesEntry = enemy.strongAgainst.firstOrNull { it.heroId == candidate.id }
            if (losesEntry != null) {
                counterScore -= losesEntry.increaseWinRatePct * 10.0
                counterReasons += MatchupReason(
                    heroName = enemy.name,
                    deltaPct = -losesEntry.increaseWinRatePct,
                    isPositive = false,
                    label = "Weak vs ${enemy.name}"
                )
            }

            val eTags = enemy.threatTags.toSet()
            if ("high_mobility_dash" in eTags && candNameLower in ANTI_DASH_HEROES) {
                counterScore += 7.0
                tacticalTags += "Anti-Dash"
            }
            if (("high_regen" in eTags || "shield_heavy" in eTags) && candNameLower in ANTI_SUSTAIN_HEROES) {
                counterScore += 6.0
                tacticalTags += "Anti-Heal"
            }
            if ("hard_cc" in eTags && candNameLower in CC_CLEANSE_HEROES) {
                counterScore += 6.5
                tacticalTags += "CC Cleanse"
            }
            if ("high_hp_tank" in eTags && candNameLower in TANK_BUSTER_HEROES) {
                counterScore += 5.5
                tacticalTags += "Tank Buster"
            }
            val isSquishyEnemy = enemy.roles.any { it.equals("Marksman", true) || it.equals("Mage", true) } &&
                enemy.roles.none { it.equals("Tank", true) }
            if (isSquishyEnemy && candNameLower in BURST_PICKOFF_HEROES) {
                counterScore += 4.5
                tacticalTags += "Burst Pickoff"
            }
        }

        var synergyScore = 0.0
        val synergyReasons = mutableListOf<MatchupReason>()
        for (ally in allies) {
            val syn = ally.synergies.firstOrNull { it.heroId == candidate.id }
            if (syn != null) {
                synergyScore += syn.increaseWinRatePct * 8.0
                synergyReasons += MatchupReason(
                    heroName = ally.name,
                    deltaPct = syn.increaseWinRatePct,
                    isPositive = true,
                    label = "Synergy w/ ${ally.name}"
                )
            }
        }

        val candLanesNorm = candidate.lanes.map { normalizeLane(it) }.toSet()
        val fillsMissingLane = candLanesNorm.any { it in missingLanes }
        if (allies.isNotEmpty()) {
            if (fillsMissingLane) {
                synergyScore += 5.0
                tacticalTags += "Fills Role"
            } else if (candLanesNorm.isNotEmpty() && candLanesNorm.all { it in filledLanes }) {
                synergyScore -= 6.0
            }
        }

        val tierBonus = when (candidate.tier.uppercase()) {
            "S+", "S" -> 4.0
            "A" -> 2.0
            "B" -> 0.0
            "C" -> -1.5
            "D" -> -3.0
            else -> 0.0
        }
        val metaScore = (candidate.winRatePct - 50.0) * 1.5 + tierBonus

        var masteryBonus = 0.0
        if (isMastered) masteryBonus += 8.0
        if (preferredLanes.isNotEmpty() && candLanesNorm.any { it in preferredLanes }) {
            masteryBonus += 3.0
        }

        val totalScore = counterScore + synergyScore + metaScore + masteryBonus
        val sortedCounters = counterReasons.sortedByDescending { abs(it.deltaPct) }
        val sortedSynergies = synergyReasons.sortedByDescending { it.deltaPct }
        val tagsList = tacticalTags.toList()

        // Precompute display strings on background thread so LazyColumn rows allocate zero garbage.
        val lanesShort = candidate.lanes.joinToString("/") { it.replace(" Lane", "").uppercase() }
        val rolesShort = candidate.roles.joinToString("/").uppercase()
        val metaLine = "${candidate.tier} · $rolesShort · $lanesShort · ${"%.1f".format(candidate.winRatePct)}% WR"

        val parts = ArrayList<String>(3)
        tagsList.firstOrNull()?.let { parts.add(it.uppercase()) }
        sortedCounters.take(2).forEach { r ->
            val sign = if (r.deltaPct >= 0) "+" else ""
            val prefix = if (r.isPositive) "VS" else "WEAK"
            parts.add("$prefix ${r.heroName.uppercase()} $sign${"%.1f".format(r.deltaPct)}%")
        }
        if (parts.size < 3) {
            sortedSynergies.take(3 - parts.size).forEach { s ->
                parts.add("W/ ${s.heroName.uppercase()} +${"%.1f".format(s.deltaPct)}%")
            }
        }
        val primaryReasonLine = parts.joinToString(" · ")
        val hasNegative = sortedCounters.firstOrNull()?.isPositive == false

        return HeroRecommendation(
            hero = candidate,
            totalScore = round1(totalScore),
            counterScore = round1(counterScore),
            synergyScore = round1(synergyScore),
            metaScore = round1(metaScore),
            masteryBonus = round1(masteryBonus),
            isMastered = isMastered,
            fillsMissingLane = fillsMissingLane,
            counterReasons = sortedCounters,
            synergyReasons = sortedSynergies,
            tacticalTags = tagsList,
            metaLine = metaLine,
            primaryReasonLine = primaryReasonLine,
            hasNegativeMatchup = hasNegative
        )
    }

    private fun computeFilledLanes(allies: List<Hero>): Set<String> {
        val filled = mutableSetOf<String>()
        for (ally in allies) {
            val primary = ally.lanes.firstOrNull()?.let { normalizeLane(it) }
            if (primary != null && primary in CORE_LANES) {
                filled += primary
            }
        }
        return filled
    }

    private fun computeTeamWarnings(allies: List<Hero>, missingLanes: List<String>): List<String> {
        if (allies.isEmpty()) return emptyList()
        val warnings = mutableListOf<String>()
        val hasFrontline = allies.any { h ->
            h.roles.any { it.equals("Tank", true) || it.equals("Fighter", true) }
        }
        if (allies.size >= 3 && !hasFrontline) {
            warnings += "NO FRONTLINE TANK/FIGHTER"
        }
        val hasMagic = allies.any { h ->
            h.roles.any { it.equals("Mage", true) } || h.specialities.any { it.contains("Magic", true) }
        }
        if (allies.size >= 3 && !hasMagic) {
            warnings += "ALL-PHYSICAL — CONSIDER MAGIC"
        }
        if (allies.size == 4 && missingLanes.size == 1) {
            warnings += "OPEN ROLE: ${missingLanes.first().replace(" Lane", "").uppercase()}"
        }
        return warnings
    }

    private fun computeCurrentAdvantage(allies: List<Hero>, enemies: List<Hero>): Double {
        if (allies.isEmpty() && enemies.isEmpty()) return 0.0
        var score = 0.0
        for (ally in allies) {
            score += (ally.winRatePct - 50.0) * 1.4
            for (enemy in enemies) {
                enemy.counteredBy.firstOrNull { it.heroId == ally.id }?.let {
                    score += it.increaseWinRatePct * 4.5
                }
                ally.counteredBy.firstOrNull { it.heroId == enemy.id }?.let {
                    score -= it.increaseWinRatePct * 4.5
                }
            }
        }
        for (enemy in enemies) {
            score -= (enemy.winRatePct - 50.0) * 1.4
        }
        for (i in allies.indices) {
            for (j in i + 1 until allies.size) {
                allies[i].synergies.firstOrNull { it.heroId == allies[j].id }?.let {
                    score += it.increaseWinRatePct * 2.5
                }
            }
        }
        return round1(score.coerceIn(-100.0, 100.0))
    }

    private fun round1(value: Double): Double = (value * 10.0).roundToInt() / 10.0
}
