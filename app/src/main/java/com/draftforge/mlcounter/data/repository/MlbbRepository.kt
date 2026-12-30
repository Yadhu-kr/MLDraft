package com.draftforge.mlcounter.data.repository

import android.content.Context
import com.draftforge.mlcounter.data.model.Hero
import com.draftforge.mlcounter.data.model.HeroSkill
import com.draftforge.mlcounter.data.model.Item
import com.draftforge.mlcounter.data.model.MatchupEntry
import com.draftforge.mlcounter.data.model.MlbbDatabase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLDecoder
import java.time.Instant

class MlbbRepository(private val context: Context) {

    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        encodeDefaults = true
    }

    private val cacheFile: File
        get() = File(context.filesDir, "mlbb_database_cached.json")

    private val _database = MutableStateFlow<MlbbDatabase?>(null)
    val database: StateFlow<MlbbDatabase?> = _database.asStateFlow()

    suspend fun loadInitial(): MlbbDatabase = withContext(Dispatchers.IO) {
        val loaded = loadFromCache() ?: loadFromAssets()
        _database.value = loaded
        loaded
    }

    private fun loadFromCache(): MlbbDatabase? {
        return runCatching {
            if (!cacheFile.exists() || cacheFile.length() < 1000L) return null
            val text = cacheFile.readText(Charsets.UTF_8)
            val db = json.decodeFromString(MlbbDatabase.serializer(), text)
            db.takeIf { it.heroes.isNotEmpty() && it.items.isNotEmpty() }
        }.getOrNull()
    }

    private fun loadFromAssets(): MlbbDatabase {
        val text = context.assets.open("mlbb_database.json").bufferedReader(Charsets.UTF_8).use {
            it.readText()
        }
        return json.decodeFromString(MlbbDatabase.serializer(), text)
    }

    suspend fun refreshFromRemote(): Result<MlbbDatabase> = withContext(Dispatchers.IO) {
        runCatching {
            val catalog = json.parseToJsonElement(httpGet(URL_CATALOG)).jsonArray
            val rankStats = json.parseToJsonElement(httpGet(URL_MYTHIC_7D)).jsonArray
            val countersRaw = json.parseToJsonElement(httpGet(URL_COUNTERS)).jsonObject
            val synergiesRaw = json.parseToJsonElement(httpGet(URL_SYNERGIES)).jsonObject
            val itemsPayload = json.parseToJsonElement(httpGet(URL_ITEMS))
            val itemsRaw = if (itemsPayload is JsonObject) {
                itemsPayload["data"]?.jsonArray ?: JsonArray(emptyList())
            } else {
                itemsPayload.jsonArray
            }

            val updatedAt = runCatching {
                json.parseToJsonElement(httpGet(URL_SUMMARY))
                    .jsonObject["updated_at"]?.jsonPrimitive?.contentOrNull
            }.getOrNull() ?: Instant.now().toString()

            val iconByName = mutableMapOf<String, String>()
            runCatching {
                val equipObj = json.parseToJsonElement(httpGet(URL_ITEM_ICONS, timeoutMs = 10_000)).jsonObject
                val records = equipObj["data"]?.jsonObject?.get("records")?.jsonArray ?: return@runCatching
                for (rec in records) {
                    val data = rec.jsonObject["data"]?.jsonObject ?: continue
                    val name = normalizeName(data["equipname"]?.jsonPrimitive?.contentOrNull.orEmpty())
                    val icon = unwrapIconUrl(data["equipicon"]?.jsonPrimitive?.contentOrNull.orEmpty())
                    if (name.isNotEmpty() && icon.isNotEmpty() && name !in iconByName) {
                        iconByName[name] = icon
                    }
                }
            }

            val db = buildDatabaseFromRaw(
                catalog = catalog,
                rankStats = rankStats,
                countersRaw = countersRaw,
                synergiesRaw = synergiesRaw,
                itemsRaw = itemsRaw,
                iconByName = iconByName,
                updatedAt = updatedAt
            )

            require(db.heroes.size >= 100 && db.items.size >= 60) {
                "Remote database returned incomplete payload (${db.heroes.size} heroes, ${db.items.size} items)"
            }

            cacheFile.writeText(json.encodeToString(MlbbDatabase.serializer(), db), Charsets.UTF_8)
            _database.value = db
            db
        }
    }

    private fun httpGet(url: String, timeoutMs: Int = 20_000): String {
        val conn = (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = timeoutMs
            readTimeout = timeoutMs
            setRequestProperty("User-Agent", "DraftForgeAndroid/1.0 (+https://github.com/draftforge/ml-draft-counter)")
        }
        return try {
            val code = conn.responseCode
            if (code !in 200..299) {
                error("HTTP $code for $url")
            }
            conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
        } finally {
            conn.disconnect()
        }
    }

    private fun buildDatabaseFromRaw(
        catalog: JsonArray,
        rankStats: JsonArray,
        countersRaw: JsonObject,
        synergiesRaw: JsonObject,
        itemsRaw: JsonArray,
        iconByName: Map<String, String>,
        updatedAt: String
    ): MlbbDatabase {
        val catalogById = mutableMapOf<Int, JsonObject>()
        for (el in catalog) {
            val obj = el.jsonObject
            val hid = obj["heroid"]?.jsonPrimitive?.intOrNull ?: continue
            catalogById[hid] = obj
        }

        val statsById = mutableMapOf<Int, JsonObject>()
        for (el in rankStats) {
            val obj = el.jsonObject
            val hid = obj["heroid"]?.jsonPrimitive?.intOrNull ?: continue
            statsById[hid] = obj
        }

        fun entryFor(targetId: Int, raw: JsonObject): MatchupEntry {
            val meta = catalogById[targetId]
            val pct = raw["increase_win_rate_pct"]?.jsonPrimitive?.doubleOrNull
                ?: ((raw["increase_win_rate"]?.jsonPrimitive?.doubleOrNull ?: 0.0) * 100.0)
            return MatchupEntry(
                heroId = targetId,
                name = meta?.get("name")?.jsonPrimitive?.contentOrNull
                    ?: raw["name"]?.jsonPrimitive?.contentOrNull
                    ?: "Hero #$targetId",
                headUrl = meta?.get("head")?.jsonPrimitive?.contentOrNull
                    ?: raw["head"]?.jsonPrimitive?.contentOrNull.orEmpty(),
                increaseWinRatePct = Math.round(pct * 100.0) / 100.0
            )
        }

        // Direct strongAgainst and inverted counteredBy
        // counters_matrix[A] = heroes B where A BEATS B.
        val strongMap = catalogById.keys.associateWith { mutableMapOf<Int, MatchupEntry>() }
        val counteredByMap = catalogById.keys.associateWith { mutableMapOf<Int, MatchupEntry>() }

        for ((attackerKey, listEl) in countersRaw) {
            val attackerId = attackerKey.toIntOrNull() ?: continue
            val victims = listEl as? JsonArray ?: continue
            for (el in victims) {
                val raw = el as? JsonObject ?: continue
                val victimId = raw["heroid"]?.jsonPrimitive?.intOrNull ?: continue
                if (victimId == attackerId) continue
                val ab = entryFor(victimId, raw)
                strongMap[attackerId]?.let { m ->
                    val prev = m[victimId]
                    if (prev == null || ab.increaseWinRatePct > prev.increaseWinRatePct) {
                        m[victimId] = ab
                    }
                }
                val attackerMeta = catalogById[attackerId]
                val ba = MatchupEntry(
                    heroId = attackerId,
                    name = attackerMeta?.get("name")?.jsonPrimitive?.contentOrNull ?: "Hero #$attackerId",
                    headUrl = attackerMeta?.get("head")?.jsonPrimitive?.contentOrNull.orEmpty(),
                    increaseWinRatePct = ab.increaseWinRatePct
                )
                counteredByMap[victimId]?.let { m ->
                    val prev = m[attackerId]
                    if (prev == null || ba.increaseWinRatePct > prev.increaseWinRatePct) {
                        m[attackerId] = ba
                    }
                }
            }
        }

        val synergyMap = catalogById.keys.associateWith { mutableMapOf<Int, MatchupEntry>() }
        for ((heroKey, listEl) in synergiesRaw) {
            val hid = heroKey.toIntOrNull() ?: continue
            val partners = listEl as? JsonArray ?: continue
            for (el in partners) {
                val raw = el as? JsonObject ?: continue
                val pid = raw["heroid"]?.jsonPrimitive?.intOrNull ?: continue
                if (pid == hid) continue
                val hp = entryFor(pid, raw)
                synergyMap[hid]?.let { m ->
                    val prev = m[pid]
                    if (prev == null || hp.increaseWinRatePct > prev.increaseWinRatePct) {
                        m[pid] = hp
                    }
                }
                val hMeta = catalogById[hid]
                val ph = MatchupEntry(
                    heroId = hid,
                    name = hMeta?.get("name")?.jsonPrimitive?.contentOrNull ?: "Hero #$hid",
                    headUrl = hMeta?.get("head")?.jsonPrimitive?.contentOrNull.orEmpty(),
                    increaseWinRatePct = hp.increaseWinRatePct
                )
                synergyMap[pid]?.let { m ->
                    val prev = m[hid]
                    if (prev == null || ph.increaseWinRatePct > prev.increaseWinRatePct) {
                        m[hid] = ph
                    }
                }
            }
        }

        val heroes = catalogById.entries
            .sortedBy { it.value["name"]?.jsonPrimitive?.contentOrNull?.lowercase().orEmpty() }
            .map { (hid, h) ->
                val st = statsById[hid]
                val roles = h["roles"].toStringList()
                val lanes = h["lanes"].toStringList()
                val specs = h["speciality"].toStringList()
                val skills = (h["skills"] as? JsonArray).orEmpty().mapNotNull { sEl ->
                    val s = sEl as? JsonObject ?: return@mapNotNull null
                    val sName = s["name"]?.jsonPrimitive?.contentOrNull.orEmpty()
                    if (sName.isBlank()) return@mapNotNull null
                    HeroSkill(
                        id = s["id"]?.jsonPrimitive?.intOrNull ?: 0,
                        name = sName,
                        desc = s["desc"]?.jsonPrimitive?.contentOrNull.orEmpty(),
                        iconUrl = s["icon"]?.jsonPrimitive?.contentOrNull.orEmpty()
                    )
                }
                val name = h["name"]?.jsonPrimitive?.contentOrNull ?: "Hero #$hid"
                Hero(
                    id = hid,
                    name = name,
                    roles = roles,
                    lanes = resolveLanes(name, roles, lanes),
                    specialities = specs,
                    headUrl = h["head"]?.jsonPrimitive?.contentOrNull.orEmpty(),
                    smallmapUrl = h["smallmap"]?.jsonPrimitive?.contentOrNull.orEmpty(),
                    paintingUrl = h["painting"]?.jsonPrimitive?.contentOrNull.orEmpty(),
                    winRatePct = st?.get("win_rate_pct")?.jsonPrimitive?.doubleOrNull ?: 50.0,
                    pickRatePct = st?.get("pick_rate_pct")?.jsonPrimitive?.doubleOrNull ?: 0.0,
                    banRatePct = st?.get("ban_rate_pct")?.jsonPrimitive?.doubleOrNull ?: 0.0,
                    metaScore = st?.get("meta_score")?.jsonPrimitive?.doubleOrNull ?: 50.0,
                    tier = st?.get("tier")?.jsonPrimitive?.contentOrNull ?: "B",
                    threatTags = deriveThreatTags(name, roles, specs, skills),
                    strongAgainst = strongMap[hid]?.values?.sortedByDescending { it.increaseWinRatePct }?.take(25).orEmpty(),
                    counteredBy = counteredByMap[hid]?.values?.sortedByDescending { it.increaseWinRatePct }?.take(25).orEmpty(),
                    synergies = synergyMap[hid]?.values?.sortedByDescending { it.increaseWinRatePct }?.take(25).orEmpty(),
                    skills = skills
                )
            }

        val items = itemsRaw.mapNotNull { el ->
            val obj = el as? JsonObject ?: return@mapNotNull null
            val name = obj["name"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
            if (name.isEmpty()) return@mapNotNull null
            val norm = normalizeName(name)
            val rule = COUNTER_ITEM_RULES[name.lowercase()] ?: COUNTER_ITEM_RULES[norm]
            Item(
                slug = obj["slug"]?.jsonPrimitive?.contentOrNull ?: norm.replace(" ", "-"),
                name = name,
                summary = obj["summary"]?.jsonPrimitive?.contentOrNull.orEmpty(),
                category = obj["category"]?.jsonPrimitive?.contentOrNull ?: "Other",
                price = obj["price"]?.jsonPrimitive?.intOrNull ?: 0,
                bonus = obj["bonus"]?.jsonPrimitive?.contentOrNull.orEmpty(),
                unique = obj["unique"]?.jsonPrimitive?.contentOrNull.orEmpty(),
                passive = obj["passive"]?.jsonPrimitive?.contentOrNull.orEmpty(),
                active = obj["active"]?.jsonPrimitive?.contentOrNull.orEmpty(),
                recipe = obj["recipe"].toStringList(),
                bestFor = obj["bestFor"]?.jsonPrimitive?.contentOrNull.orEmpty(),
                iconUrl = iconByName[norm].orEmpty(),
                countersThreats = rule?.threats.orEmpty(),
                suitableRoles = rule?.roles.orEmpty(),
                counterTip = rule?.tip.orEmpty()
            )
        }.sortedWith(compareBy({ it.category }, { it.name }))

        return MlbbDatabase(
            schemaVersion = 1,
            updatedAt = updatedAt,
            rankTier = "Mythic (7d)",
            sources = listOf(
                "MLBB Meta Analyser (github.com/lnsdeep/MLBB-Meta-Analyser)",
                "MLBBDex API (mlbbdex.com)",
                "Rone Arena API (arena.rone.dev)"
            ),
            heroes = heroes,
            items = items
        )
    }

    private fun JsonElement?.toStringList(): List<String> =
        (this as? JsonArray)?.mapNotNull { (it as? JsonPrimitive)?.contentOrNull }.orEmpty()

    private fun normalizeName(raw: String): String =
        raw.lowercase().replace(Regex("[^a-z0-9]+"), " ").trim()

    private fun unwrapIconUrl(url: String): String {
        if (!url.contains("wsrv.nl/?url=")) return url
        val encoded = url.substringAfter("url=", "").substringBefore("&")
        return if (encoded.isNotEmpty()) URLDecoder.decode(encoded, "UTF-8") else url
    }

    private fun resolveLanes(name: String, roles: List<String>, rawLanes: List<String>): List<String> {
        val cleaned = rawLanes.filter { it.isNotBlank() }
        if (cleaned.isNotEmpty()) return cleaned
        LANE_OVERRIDES[name.trim().lowercase()]?.let { return it }
        val rSet = roles.map { it.lowercase() }.toSet()
        val fallback = mutableListOf<String>()
        if ("marksman" in rSet) fallback += "Gold Lane"
        if ("mage" in rSet) fallback += "Mid Lane"
        if ("assassin" in rSet) fallback += "Jungle"
        if ("fighter" in rSet) fallback += "Exp Lane"
        if ("tank" in rSet || "support" in rSet) fallback += "Roam"
        return fallback
    }

    private fun deriveThreatTags(
        name: String,
        roles: List<String>,
        specs: List<String>,
        skills: List<HeroSkill>
    ): List<String> {
        val tags = mutableSetOf<String>()
        THREAT_OVERRIDES[name.trim().lowercase()]?.let { tags.addAll(it) }
        val rSet = roles.map { it.lowercase() }.toSet()
        val sSet = specs.map { it.lowercase() }.toSet()
        val text = skills.joinToString(" ") { "${it.name} ${it.desc}" }.lowercase()

        if ("tank" in rSet) tags.add("high_hp_tank")
        if ("regen" in sSet || listOf("spell vamp", "lifesteal", "restores hp", "recovers hp").any { it in text }) {
            tags.add("high_regen")
        }
        if ("shield" in text && listOf("gains a shield", "gain a shield", "absorbs", "shields allied").any { it in text }) {
            tags.add("shield_heavy")
        }
        if ("control" in sSet || listOf("suppress", "airborne", "stunned", "stuns", "immobilize", "freeze").any { it in text }) {
            tags.add("hard_cc")
        }
        if ("true damage" in text) tags.add("true_damage")
        if ("attack speed" in text) tags.add("attack_speed")
        if ("crit" in text && ("marksman" in rSet || "assassin" in rSet || "fighter" in rSet)) tags.add("crit_dps")
        if ("chase" in sSet && ("assassin" in rSet || "fighter" in rSet)) tags.add("high_mobility_dash")

        val isMagic = "magic damage" in sSet || "mage" in rSet || "magic damage" in text
        if ("burst" in sSet) {
            tags.add(if (isMagic && "physical damage" !in text) "magic_burst" else "physical_burst")
        }
        if (isMagic && listOf("continuously", "every 0.", "per second", "stacks").any { it in text }) {
            tags.add("magic_dps")
        }
        return tags.sorted()
    }

    private data class ItemRule(val threats: List<String>, val roles: List<String>, val tip: String)

    companion object {
        private const val URL_CATALOG =
            "https://raw.githubusercontent.com/lnsdeep/MLBB-Meta-Analyser/main/data/processed/heroes_catalog.json"
        private const val URL_MYTHIC_7D =
            "https://raw.githubusercontent.com/lnsdeep/MLBB-Meta-Analyser/main/data/processed/ranks/mythic_7d.json"
        private const val URL_COUNTERS =
            "https://raw.githubusercontent.com/lnsdeep/MLBB-Meta-Analyser/main/data/processed/matrices/counters_matrix.json"
        private const val URL_SYNERGIES =
            "https://raw.githubusercontent.com/lnsdeep/MLBB-Meta-Analyser/main/data/processed/matrices/synergies_matrix.json"
        private const val URL_SUMMARY =
            "https://raw.githubusercontent.com/lnsdeep/MLBB-Meta-Analyser/main/data/processed/meta_summary.json"
        private const val URL_ITEMS = "https://mlbbdex.com/api/v1/items"
        private const val URL_ITEM_ICONS = "https://arena.rone.dev/api/academy/equipment"

        private val ALL_ROLES = listOf("Tank", "Fighter", "Assassin", "Marksman", "Mage", "Support")

        private val COUNTER_ITEM_RULES = mapOf(
            "dominance ice" to ItemRule(
                listOf("high_regen", "shield_heavy", "attack_speed"),
                listOf("Tank", "Fighter", "Support"),
                "Cuts nearby enemy healing/shields by 50% and slows attack speed."
            ),
            "sea halberd" to ItemRule(
                listOf("high_regen", "shield_heavy", "high_hp_tank"),
                listOf("Marksman", "Assassin", "Fighter"),
                "Inflicts Lifebane anti-heal and boosts damage vs higher-HP foes."
            ),
            "glowing wand" to ItemRule(
                listOf("high_regen", "shield_heavy", "high_hp_tank"),
                listOf("Mage", "Support"),
                "Applies anti-heal (Lifebane) plus max-HP burn on skill hits."
            ),
            "athena's shield" to ItemRule(
                listOf("magic_burst"),
                ALL_ROLES,
                "Reduces incoming magic damage by 25% for 3s to survive burst combos."
            ),
            "radiant armor" to ItemRule(
                listOf("magic_dps"),
                listOf("Tank", "Fighter", "Support"),
                "Stacks magic defense against repeated hits from continuous magic DPS."
            ),
            "antique cuirass" to ItemRule(
                listOf("physical_burst"),
                listOf("Tank", "Fighter", "Support"),
                "Reduces attacker's physical damage when struck by physical skills."
            ),
            "blade armor" to ItemRule(
                listOf("attack_speed", "crit_dps"),
                listOf("Tank", "Fighter"),
                "Reflects basic attack damage, slows attackers, and lowers crit damage."
            ),
            "twilight armor" to ItemRule(
                listOf("physical_burst", "true_damage", "crit_dps"),
                listOf("Tank", "Fighter"),
                "Caps excessive single-hit burst damage from crit, burst, or true damage."
            ),
            "wind of nature" to ItemRule(
                listOf("physical_burst", "attack_speed", "crit_dps"),
                listOf("Marksman"),
                "Active grants 2s physical damage immunity to outplay physical dives."
            ),
            "winter crown" to ItemRule(
                listOf("magic_burst", "physical_burst", "hard_cc"),
                listOf("Mage", "Marksman", "Assassin", "Fighter", "Support"),
                "Active freezes you in invulnerability to dodge lethal burst or CC."
            ),
            "tough boots" to ItemRule(
                listOf("hard_cc", "magic_dps"),
                ALL_ROLES,
                "Reduces CC duration and slow effects by 30% plus adds magic defense."
            ),
            "warrior boots" to ItemRule(
                listOf("physical_burst", "attack_speed"),
                listOf("Tank", "Fighter"),
                "Stacks extra physical defense when taking repeated basic attacks."
            ),
            "demon hunter sword" to ItemRule(
                listOf("high_hp_tank"),
                listOf("Marksman", "Fighter", "Assassin"),
                "Deals % current HP bonus physical damage to shred tanks."
            ),
            "malefic roar" to ItemRule(
                listOf("high_hp_tank"),
                listOf("Marksman", "Assassin", "Fighter"),
                "Scales physical penetration based on enemy physical defense."
            ),
            "malefic gun" to ItemRule(
                listOf("high_hp_tank"),
                listOf("Marksman"),
                "Extends basic attack range and adds % physical penetration vs tanks."
            ),
            "divine glaive" to ItemRule(
                listOf("high_hp_tank"),
                listOf("Mage"),
                "High % magic penetration that scales up against magic defense builders."
            ),
            "wishing lantern" to ItemRule(
                listOf("high_hp_tank"),
                listOf("Mage"),
                "Deals % current HP magic damage after dealing burst to tanky targets."
            ),
            "immortality" to ItemRule(
                listOf("physical_burst", "magic_burst"),
                ALL_ROLES,
                "Revives you once on death for a second chance in late-game fights."
            )
        )

        private val LANE_OVERRIDES = mapOf(
            "balmond" to listOf("Jungle", "Exp Lane"),
            "jawhead" to listOf("Exp Lane", "Roam", "Jungle"),
            "kimmy" to listOf("Gold Lane", "Mid Lane"),
            "selena" to listOf("Mid Lane", "Roam")
        )

        private val THREAT_OVERRIDES = mapOf(
            "estes" to setOf("high_regen"),
            "floryn" to setOf("high_regen", "shield_heavy"),
            "rafaela" to setOf("high_regen"),
            "angela" to setOf("shield_heavy", "high_regen"),
            "uranus" to setOf("high_regen", "high_hp_tank"),
            "yu zhong" to setOf("high_regen"),
            "ruby" to setOf("high_regen", "hard_cc"),
            "esmeralda" to setOf("shield_heavy", "high_regen"),
            "fanny" to setOf("high_mobility_dash", "physical_burst"),
            "ling" to setOf("high_mobility_dash", "crit_dps", "physical_burst"),
            "lancelot" to setOf("high_mobility_dash", "physical_burst"),
            "joy" to setOf("high_mobility_dash", "magic_burst"),
            "tigreal" to setOf("high_hp_tank", "hard_cc"),
            "atlas" to setOf("high_hp_tank", "hard_cc"),
            "khufra" to setOf("high_hp_tank", "hard_cc"),
            "miya" to setOf("attack_speed", "crit_dps"),
            "layla" to setOf("attack_speed", "crit_dps"),
            "karrie" to setOf("attack_speed", "true_damage"),
            "eudora" to setOf("magic_burst", "hard_cc"),
            "kagura" to setOf("magic_burst"),
            "pharsa" to setOf("magic_burst")
        )
    }
}
