#!/usr/bin/env python3
"""Build the bundled MLBB hero, counter, synergy, and item JSON database.

Sources (all public, no API key required):
- Heroes catalog, Mythic 7d rank stats, counters_matrix, synergies_matrix:
  https://github.com/lnsdeep/MLBB-Meta-Analyser (data/processed/)
- Items database:
  https://mlbbdex.com/api/v1/items
- Optional item icons (non-fatal if unavailable or rate-limited):
  https://arena.rone.dev/api/academy/equipment

IMPORTANT counter matrix direction:
  In lnsdeep's counters_matrix, counters_matrix[A] lists heroes B where A BEATS B
  (A's win rate increases against B). We store BOTH:
    - strongAgainst: direct counters_matrix[heroId]
    - counteredBy:   inverted lookup (all C where C beats heroId)
"""

from __future__ import annotations

import argparse
import json
import re
import sys
import urllib.error
import urllib.parse
import urllib.request
from datetime import datetime, timezone
from pathlib import Path
from typing import Any

USER_AGENT = "DraftForgeDBBuilder/1.0 (+https://github.com/draftforge/ml-draft-counter)"

URLS = {
    "catalog": "https://raw.githubusercontent.com/lnsdeep/MLBB-Meta-Analyser/main/data/processed/heroes_catalog.json",
    "mythic_7d": "https://raw.githubusercontent.com/lnsdeep/MLBB-Meta-Analyser/main/data/processed/ranks/mythic_7d.json",
    "counters": "https://raw.githubusercontent.com/lnsdeep/MLBB-Meta-Analyser/main/data/processed/matrices/counters_matrix.json",
    "synergies": "https://raw.githubusercontent.com/lnsdeep/MLBB-Meta-Analyser/main/data/processed/matrices/synergies_matrix.json",
    "summary": "https://raw.githubusercontent.com/lnsdeep/MLBB-Meta-Analyser/main/data/processed/meta_summary.json",
    "items": "https://mlbbdex.com/api/v1/items",
    "item_icons": "https://arena.rone.dev/api/academy/equipment",
}

# Curated overrides to ensure high-signal threat tags even if skill text phrasing shifts.
THREAT_OVERRIDES: dict[str, set[str]] = {
    "estes": {"high_regen"},
    "floryn": {"high_regen", "shield_heavy"},
    "rafaela": {"high_regen"},
    "angela": {"shield_heavy", "high_regen"},
    "mathilda": {"shield_heavy", "high_mobility_dash"},
    "diggie": {"shield_heavy"},
    "uranus": {"high_regen", "high_hp_tank"},
    "yu zhong": {"high_regen"},
    "ruby": {"high_regen", "hard_cc"},
    "esmeralda": {"shield_heavy", "high_regen"},
    "alice": {"high_regen", "magic_dps"},
    "carmilla": {"high_regen", "high_hp_tank", "hard_cc"},
    "alucard": {"high_regen"},
    "alpha": {"high_regen", "true_damage"},
    "dyrroth": {"high_regen", "physical_burst"},
    "balmond": {"high_regen", "true_damage"},
    "hilda": {"high_regen", "shield_heavy"},
    "thamuz": {"high_regen", "true_damage"},
    "terizla": {"high_regen", "hard_cc"},
    "lapu-lapu": {"shield_heavy", "physical_burst"},
    "fredrinn": {"high_hp_tank", "high_regen", "hard_cc"},
    "hylos": {"high_hp_tank", "magic_dps"},
    "belerick": {"high_hp_tank", "high_regen", "hard_cc"},
    "barats": {"high_hp_tank", "hard_cc"},
    "tigreal": {"high_hp_tank", "hard_cc"},
    "atlas": {"high_hp_tank", "hard_cc"},
    "minotaur": {"high_hp_tank", "high_regen", "hard_cc"},
    "khufra": {"high_hp_tank", "hard_cc"},
    "akai": {"high_hp_tank", "hard_cc"},
    "baxia": {"high_hp_tank", "hard_cc"},
    "grock": {"high_hp_tank", "hard_cc"},
    "lolita": {"shield_heavy", "hard_cc"},
    "gatotkaca": {"high_hp_tank", "hard_cc", "magic_dps"},
    "franco": {"high_hp_tank", "hard_cc"},
    "kaja": {"hard_cc"},
    "fanny": {"high_mobility_dash", "physical_burst"},
    "ling": {"high_mobility_dash", "crit_dps", "physical_burst"},
    "lancelot": {"high_mobility_dash", "physical_burst"},
    "joy": {"high_mobility_dash", "magic_burst"},
    "benedetta": {"high_mobility_dash", "physical_burst"},
    "hayabusa": {"high_mobility_dash", "physical_burst"},
    "nolan": {"high_mobility_dash", "physical_burst"},
    "harith": {"high_mobility_dash", "shield_heavy", "magic_dps"},
    "wanwan": {"high_mobility_dash", "attack_speed"},
    "chou": {"high_mobility_dash", "hard_cc"},
    "gusion": {"high_mobility_dash", "magic_burst"},
    "karina": {"magic_burst", "true_damage"},
    "aamon": {"magic_burst"},
    "saber": {"physical_burst", "hard_cc"},
    "helcurt": {"physical_burst", "high_mobility_dash"},
    "natalia": {"physical_burst", "crit_dps"},
    "eudora": {"magic_burst", "hard_cc"},
    "aurora": {"magic_burst", "hard_cc"},
    "kagura": {"magic_burst"},
    "kadita": {"magic_burst", "high_mobility_dash"},
    "pharsa": {"magic_burst"},
    "xavier": {"magic_burst", "hard_cc"},
    "novaria": {"magic_burst"},
    "vale": {"magic_burst", "hard_cc"},
    "vexana": {"magic_burst", "hard_cc"},
    "nana": {"magic_burst", "hard_cc"},
    "lunox": {"magic_burst", "magic_dps"},
    "chang'e": {"magic_dps", "shield_heavy"},
    "yve": {"magic_dps"},
    "zhuxin": {"magic_dps", "hard_cc"},
    "valir": {"magic_dps", "hard_cc"},
    "kimmy": {"magic_dps", "attack_speed"},
    "cecilion": {"magic_burst", "magic_dps"},
    "cyclops": {"magic_dps"},
    "zhask": {"magic_dps"},
    "odette": {"magic_burst", "magic_dps"},
    "miya": {"attack_speed", "crit_dps"},
    "layla": {"attack_speed", "crit_dps"},
    "moskov": {"attack_speed", "crit_dps"},
    "hanabi": {"attack_speed", "shield_heavy"},
    "claude": {"attack_speed", "high_mobility_dash"},
    "karrie": {"attack_speed", "true_damage"},
    "bruno": {"crit_dps", "physical_burst"},
    "clint": {"crit_dps", "physical_burst"},
    "lesley": {"crit_dps", "true_damage", "physical_burst"},
    "brody": {"physical_burst"},
    "granger": {"physical_burst"},
    "beatrix": {"physical_burst", "attack_speed"},
    "melissa": {"attack_speed", "crit_dps"},
    "ixia": {"attack_speed"},
    "popol and kupa": {"attack_speed", "hard_cc"},
    "irithel": {"crit_dps", "attack_speed"},
    "natan": {"magic_dps", "attack_speed"},
    "badang": {"attack_speed", "hard_cc"},
    "sun": {"attack_speed", "high_regen"},
    "argus": {"attack_speed", "crit_dps"},
    "zilong": {"attack_speed", "crit_dps"},
    "x.borg": {"true_damage", "shield_heavy"},
    "martis": {"true_damage", "physical_burst"},
    "gord": {"true_damage", "magic_dps"},
    "paquito": {"physical_burst", "shield_heavy", "high_mobility_dash"},
    "arlott": {"high_mobility_dash", "high_regen", "hard_cc"},
    "guinevere": {"magic_burst", "hard_cc", "high_mobility_dash"},
    "phoveus": {"shield_heavy", "high_regen"},
    "lukas": {"high_regen", "physical_burst"},
    "suyou": {"physical_burst", "high_mobility_dash"},
    "kalea": {"high_regen", "hard_cc", "high_hp_tank"},
}

ALL_ROLES = ["Tank", "Fighter", "Assassin", "Marksman", "Mage", "Support"]

# Counter-item rules keyed by normalized lowercase item name.
COUNTER_ITEM_RULES: dict[str, dict[str, Any]] = {
    "dominance ice": {
        "countersThreats": ["high_regen", "shield_heavy", "attack_speed"],
        "suitableRoles": ["Tank", "Fighter", "Support"],
        "counterTip": "Cuts nearby enemy healing/shields by 50% and slows attack speed.",
    },
    "sea halberd": {
        "countersThreats": ["high_regen", "shield_heavy", "high_hp_tank"],
        "suitableRoles": ["Marksman", "Assassin", "Fighter"],
        "counterTip": "Inflicts Lifebane anti-heal and boosts damage vs higher-HP foes.",
    },
    "glowing wand": {
        "countersThreats": ["high_regen", "shield_heavy", "high_hp_tank"],
        "suitableRoles": ["Mage", "Support"],
        "counterTip": "Applies anti-heal (Lifebane) plus max-HP burn on skill hits.",
    },
    "athena's shield": {
        "countersThreats": ["magic_burst"],
        "suitableRoles": ALL_ROLES,
        "counterTip": "Reduces incoming magic damage by 25% for 3s to survive burst combos.",
    },
    "radiant armor": {
        "countersThreats": ["magic_dps"],
        "suitableRoles": ["Tank", "Fighter", "Support"],
        "counterTip": "Stacks magic defense against repeated hits from continuous magic DPS.",
    },
    "antique cuirass": {
        "countersThreats": ["physical_burst"],
        "suitableRoles": ["Tank", "Fighter", "Support"],
        "counterTip": "Reduces attacker's physical damage when struck by physical skills.",
    },
    "blade armor": {
        "countersThreats": ["attack_speed", "crit_dps"],
        "suitableRoles": ["Tank", "Fighter"],
        "counterTip": "Reflects basic attack damage, slows attackers, and lowers crit damage.",
    },
    "twilight armor": {
        "countersThreats": ["physical_burst", "true_damage", "crit_dps"],
        "suitableRoles": ["Tank", "Fighter"],
        "counterTip": "Caps excessive single-hit burst damage from crit, burst, or true damage.",
    },
    "wind of nature": {
        "countersThreats": ["physical_burst", "attack_speed", "crit_dps"],
        "suitableRoles": ["Marksman"],
        "counterTip": "Active grants 2s physical damage immunity to outplay physical dives.",
    },
    "winter crown": {
        "countersThreats": ["magic_burst", "physical_burst", "hard_cc"],
        "suitableRoles": ["Mage", "Marksman", "Assassin", "Fighter", "Support"],
        "counterTip": "Active freezes you in invulnerability to dodge lethal burst or CC.",
    },
    "tough boots": {
        "countersThreats": ["hard_cc", "magic_dps"],
        "suitableRoles": ALL_ROLES,
        "counterTip": "Reduces CC duration and slow effects by 30% plus adds magic defense.",
    },
    "warrior boots": {
        "countersThreats": ["physical_burst", "attack_speed"],
        "suitableRoles": ["Tank", "Fighter"],
        "counterTip": "Stacks extra physical defense when taking repeated basic attacks.",
    },
    "demon hunter sword": {
        "countersThreats": ["high_hp_tank"],
        "suitableRoles": ["Marksman", "Fighter", "Assassin"],
        "counterTip": "Deals % current HP bonus physical damage to shred tanks.",
    },
    "malefic roar": {
        "countersThreats": ["high_hp_tank"],
        "suitableRoles": ["Marksman", "Assassin", "Fighter"],
        "counterTip": "Scales physical penetration based on enemy physical defense.",
    },
    "malefic gun": {
        "countersThreats": ["high_hp_tank"],
        "suitableRoles": ["Marksman"],
        "counterTip": "Extends basic attack range and adds % physical penetration vs tanks.",
    },
    "divine glaive": {
        "countersThreats": ["high_hp_tank"],
        "suitableRoles": ["Mage"],
        "counterTip": "High % magic penetration that scales up against magic defense builders.",
    },
    "wishing lantern": {
        "countersThreats": ["high_hp_tank"],
        "suitableRoles": ["Mage"],
        "counterTip": "Deals % current HP magic damage after dealing burst to tanky targets.",
    },
    "immortality": {
        "countersThreats": ["physical_burst", "magic_burst"],
        "suitableRoles": ALL_ROLES,
        "counterTip": "Revives you once on death for a second chance in late-game fights.",
    },
}


def fetch_json(url: str, timeout: int = 20) -> Any:
    req = urllib.request.Request(url, headers={"User-Agent": USER_AGENT})
    with urllib.request.urlopen(req, timeout=timeout) as resp:
        return json.loads(resp.read().decode("utf-8"))


def normalize_name(name: str) -> str:
    return re.sub(r"[^a-z0-9]+", " ", (name or "").lower()).strip()


def unwrap_icon_url(url: str) -> str:
    if not url:
        return ""
    if "wsrv.nl/?url=" in url:
        parsed = urllib.parse.urlparse(url)
        qs = urllib.parse.parse_qs(parsed.query)
        inner = qs.get("url", [""])[0]
        if inner:
            return urllib.parse.unquote(inner)
    return url


def derive_threat_tags(hero: dict[str, Any]) -> list[str]:
    name_key = (hero.get("name") or "").strip().lower()
    tags: set[str] = set(THREAT_OVERRIDES.get(name_key, set()))

    roles = {r.lower() for r in (hero.get("roles") or [])}
    specs = {s.lower() for s in (hero.get("speciality") or [])}
    skill_text = " ".join(
        f"{s.get('name', '')} {s.get('desc', '')}" for s in (hero.get("skills") or [])
    ).lower()

    if "tank" in roles:
        tags.add("high_hp_tank")
    if "regen" in specs or any(k in skill_text for k in ("spell vamp", "lifesteal", "restores hp", "recovers hp")):
        tags.add("high_regen")
    if "shield" in skill_text and any(k in skill_text for k in ("gains a shield", "gain a shield", "absorbs", "shields allied")):
        tags.add("shield_heavy")
    if "control" in specs or any(k in skill_text for k in ("suppress", "airborne", "stunned", "stuns", "immobilize", "freeze")):
        tags.add("hard_cc")
    if "true damage" in skill_text:
        tags.add("true_damage")
    if "attack speed" in skill_text or ("marksman" in roles and "dps" in skill_text):
        tags.add("attack_speed")
    if "crit" in skill_text and ("marksman" in roles or "assassin" in roles or "fighter" in roles):
        tags.add("crit_dps")
    if "chase" in specs and ("assassin" in roles or "fighter" in roles):
        tags.add("high_mobility_dash")

    is_magic = "magic damage" in specs or "mage" in roles or "magic damage" in skill_text
    if "burst" in specs:
        tags.add("magic_burst" if is_magic and "physical damage" not in skill_text else "physical_burst")
    if is_magic and any(k in skill_text for k in ("continuously", "every 0.", "per second", "stacks")):
        tags.add("magic_dps")

    return sorted(tags)


LANE_OVERRIDES: dict[str, list[str]] = {
    "balmond": ["Jungle", "Exp Lane"],
    "jawhead": ["Exp Lane", "Roam", "Jungle"],
    "kimmy": ["Gold Lane", "Mid Lane"],
    "selena": ["Mid Lane", "Roam"],
}


def resolve_lanes(name: str, roles: list[str], raw_lanes: list[str] | None) -> list[str]:
    cleaned = [l for l in (raw_lanes or []) if l and l.strip()]
    if cleaned:
        return cleaned
    override = LANE_OVERRIDES.get(name.strip().lower())
    if override:
        return list(override)
    role_lower = {r.lower() for r in roles}
    fallback: list[str] = []
    if "marksman" in role_lower:
        fallback.append("Gold Lane")
    if "mage" in role_lower:
        fallback.append("Mid Lane")
    if "assassin" in role_lower:
        fallback.append("Jungle")
    if "fighter" in role_lower:
        fallback.append("Exp Lane")
    if "tank" in role_lower or "support" in role_lower:
        fallback.append("Roam")
    return fallback


def build_database() -> dict[str, Any]:
    print("Fetching heroes catalog...")
    catalog = fetch_json(URLS["catalog"])
    print(f"  -> {len(catalog)} catalog heroes")

    print("Fetching Mythic 7d stats...")
    rank_stats_list = fetch_json(URLS["mythic_7d"])
    stats_by_id = {int(r["heroid"]): r for r in rank_stats_list if r.get("heroid") is not None}
    print(f"  -> {len(stats_by_id)} stat entries")

    print("Fetching counters matrix...")
    counters_raw = fetch_json(URLS["counters"])
    print(f"  -> {len(counters_raw)} counter keys")

    print("Fetching synergies matrix...")
    synergies_raw = fetch_json(URLS["synergies"])
    print(f"  -> {len(synergies_raw)} synergy keys")

    meta_updated = datetime.now(timezone.utc).isoformat()
    try:
        summary = fetch_json(URLS["summary"])
        meta_updated = summary.get("updated_at") or meta_updated
    except Exception as exc:
        print(f"  (summary fetch skipped: {exc})")

    print("Fetching items database from MLBBDex...")
    items_payload = fetch_json(URLS["items"])
    items_raw = items_payload.get("data", []) if isinstance(items_payload, dict) else items_payload
    print(f"  -> {len(items_raw)} items")

    # Optional item icon enrichment (non-fatal if blocked/rate-limited)
    icon_by_name: dict[str, str] = {}
    try:
        print("Fetching optional item icons from Rone Academy...")
        equip_payload = fetch_json(URLS["item_icons"], timeout=12)
        records = equip_payload.get("data", {}).get("records", []) if isinstance(equip_payload, dict) else []
        for rec in records:
            data = rec.get("data") or {}
            ename = normalize_name(data.get("equipname", ""))
            eicon = unwrap_icon_url(data.get("equipicon", ""))
            if ename and eicon and ename not in icon_by_name:
                icon_by_name[ename] = eicon
        print(f"  -> {len(icon_by_name)} item icons matched")
    except Exception as exc:
        print(f"  (optional item icons skipped: {exc})")

    # Hero lookup for names/heads
    catalog_by_id: dict[int, dict[str, Any]] = {}
    for h in catalog:
        hid = h.get("heroid")
        if hid is None:
            continue
        catalog_by_id[int(hid)] = h

    def make_entry(target_id: int, raw: dict[str, Any]) -> dict[str, Any]:
        meta = catalog_by_id.get(target_id, {})
        inc_pct = raw.get("increase_win_rate_pct")
        if inc_pct is None:
            inc_pct = round(float(raw.get("increase_win_rate") or 0.0) * 100.0, 2)
        return {
            "heroId": target_id,
            "name": meta.get("name") or raw.get("name") or f"Hero #{target_id}",
            "headUrl": meta.get("head") or raw.get("head") or "",
            "increaseWinRatePct": round(float(inc_pct), 2),
        }

    # Build direct strongAgainst and inverted counteredBy
    # counters_matrix[A] contains B where A BEATS B.
    strong_against: dict[int, dict[int, dict[str, Any]]] = {hid: {} for hid in catalog_by_id}
    countered_by: dict[int, dict[int, dict[str, Any]]] = {hid: {} for hid in catalog_by_id}

    for attacker_key, victims in counters_raw.items():
        try:
            attacker_id = int(attacker_key)
        except (ValueError, TypeError):
            continue
        if not isinstance(victims, list):
            continue
        for raw in victims:
            victim_id = raw.get("heroid")
            if victim_id is None:
                continue
            victim_id = int(victim_id)
            if victim_id == attacker_id:
                continue
            entry_ab = make_entry(victim_id, raw)
            if attacker_id in strong_against:
                prev = strong_against[attacker_id].get(victim_id)
                if prev is None or entry_ab["increaseWinRatePct"] > prev["increaseWinRatePct"]:
                    strong_against[attacker_id][victim_id] = entry_ab

            # Inverted: attacker beats victim => victim is counteredBy attacker
            if victim_id in countered_by:
                entry_ba = {
                    "heroId": attacker_id,
                    "name": catalog_by_id.get(attacker_id, {}).get("name") or f"Hero #{attacker_id}",
                    "headUrl": catalog_by_id.get(attacker_id, {}).get("head") or "",
                    "increaseWinRatePct": entry_ab["increaseWinRatePct"],
                }
                prev_inv = countered_by[victim_id].get(attacker_id)
                if prev_inv is None or entry_ba["increaseWinRatePct"] > prev_inv["increaseWinRatePct"]:
                    countered_by[victim_id][attacker_id] = entry_ba

    # Merge bidirectional synergies
    synergies: dict[int, dict[int, dict[str, Any]]] = {hid: {} for hid in catalog_by_id}
    for hero_key, partners in synergies_raw.items():
        try:
            hid = int(hero_key)
        except (ValueError, TypeError):
            continue
        if not isinstance(partners, list):
            continue
        for raw in partners:
            pid = raw.get("heroid")
            if pid is None:
                continue
            pid = int(pid)
            if pid == hid:
                continue
            entry_hp = make_entry(pid, raw)
            if hid in synergies:
                prev = synergies[hid].get(pid)
                if prev is None or entry_hp["increaseWinRatePct"] > prev["increaseWinRatePct"]:
                    synergies[hid][pid] = entry_hp
            if pid in synergies:
                entry_ph = {
                    "heroId": hid,
                    "name": catalog_by_id.get(hid, {}).get("name") or f"Hero #{hid}",
                    "headUrl": catalog_by_id.get(hid, {}).get("head") or "",
                    "increaseWinRatePct": entry_hp["increaseWinRatePct"],
                }
                prev_rev = synergies[pid].get(hid)
                if prev_rev is None or entry_ph["increaseWinRatePct"] > prev_rev["increaseWinRatePct"]:
                    synergies[pid][hid] = entry_ph

    heroes_out: list[dict[str, Any]] = []
    for hid, h in sorted(catalog_by_id.items(), key=lambda kv: (kv[1].get("name") or "").lower()):
        st = stats_by_id.get(hid, {})
        skills = [
            {
                "id": int(s["id"]) if s.get("id") is not None else 0,
                "name": s.get("name") or "",
                "desc": s.get("desc") or "",
                "iconUrl": s.get("icon") or "",
            }
            for s in (h.get("skills") or [])
            if s.get("name")
        ]
        sa_sorted = sorted(
            strong_against.get(hid, {}).values(),
            key=lambda x: x["increaseWinRatePct"],
            reverse=True,
        )[:25]
        cb_sorted = sorted(
            countered_by.get(hid, {}).values(),
            key=lambda x: x["increaseWinRatePct"],
            reverse=True,
        )[:25]
        syn_sorted = sorted(
            synergies.get(hid, {}).values(),
            key=lambda x: x["increaseWinRatePct"],
            reverse=True,
        )[:25]

        h_name = h.get("name") or f"Hero #{hid}"
        h_roles = list(h.get("roles") or [])
        heroes_out.append({
            "id": hid,
            "name": h_name,
            "roles": h_roles,
            "lanes": resolve_lanes(h_name, h_roles, h.get("lanes")),
            "specialities": list(h.get("speciality") or []),
            "headUrl": h.get("head") or "",
            "smallmapUrl": h.get("smallmap") or "",
            "paintingUrl": h.get("painting") or "",
            "winRatePct": round(float(st.get("win_rate_pct") or 50.0), 2),
            "pickRatePct": round(float(st.get("pick_rate_pct") or 0.0), 2),
            "banRatePct": round(float(st.get("ban_rate_pct") or 0.0), 2),
            "metaScore": round(float(st.get("meta_score") or 50.0), 2),
            "tier": str(st.get("tier") or "B"),
            "threatTags": derive_threat_tags(h),
            "strongAgainst": sa_sorted,
            "counteredBy": cb_sorted,
            "synergies": syn_sorted,
            "skills": skills,
        })

    items_out: list[dict[str, Any]] = []
    for raw_item in sorted(items_raw, key=lambda x: (x.get("category") or "", x.get("name") or "")):
        name = (raw_item.get("name") or "").strip()
        if not name:
            continue
        norm = normalize_name(name)
        rule = COUNTER_ITEM_RULES.get(name.lower()) or COUNTER_ITEM_RULES.get(norm)
        icon_url = icon_by_name.get(norm, "")
        if not icon_url:
            # Fuzzy prefix match for renamed items like "Tough Boots - Conceal"
            for k, v in icon_by_name.items():
                if k == norm:
                    icon_url = v
                    break

        items_out.append({
            "slug": raw_item.get("slug") or norm.replace(" ", "-"),
            "name": name,
            "summary": raw_item.get("summary") or "",
            "category": raw_item.get("category") or "Other",
            "price": int(raw_item.get("price") or 0),
            "bonus": raw_item.get("bonus") or "",
            "unique": raw_item.get("unique") or "",
            "passive": raw_item.get("passive") or "",
            "active": raw_item.get("active") or "",
            "recipe": list(raw_item.get("recipe") or []),
            "bestFor": raw_item.get("bestFor") or "",
            "iconUrl": icon_url,
            "countersThreats": list(rule["countersThreats"]) if rule else [],
            "suitableRoles": list(rule["suitableRoles"]) if rule else [],
            "counterTip": str(rule["counterTip"]) if rule else "",
        })

    return {
        "schemaVersion": 1,
        "updatedAt": meta_updated,
        "rankTier": "Mythic (7d)",
        "sources": [
            "MLBB Meta Analyser (github.com/lnsdeep/MLBB-Meta-Analyser)",
            "MLBBDex API (mlbbdex.com)",
            "Rone Arena API (arena.rone.dev)",
        ],
        "heroes": heroes_out,
        "items": items_out,
    }


def main() -> int:
    parser = argparse.ArgumentParser(description="Build bundled MLBB database JSON.")
    parser.add_argument(
        "--output",
        default=str(
            Path(__file__).resolve().parent.parent
            / "app"
            / "src"
            / "main"
            / "assets"
            / "mlbb_database.json"
        ),
        help="Output JSON file path",
    )
    args = parser.parse_args()

    db = build_database()
    out_path = Path(args.output)
    out_path.parent.mkdir(parents=True, exist_ok=True)
    out_path.write_text(json.dumps(db, ensure_ascii=False, separators=(",", ":")), encoding="utf-8")

    heroes = db["heroes"]
    items = db["items"]
    with_cb = sum(1 for h in heroes if h["counteredBy"])
    with_sa = sum(1 for h in heroes if h["strongAgainst"])
    with_syn = sum(1 for h in heroes if h["synergies"])
    with_tags = sum(1 for h in heroes if h["threatTags"])
    counter_items = sum(1 for i in items if i["countersThreats"])
    item_icons = sum(1 for i in items if i["iconUrl"])
    size_kb = out_path.stat().st_size / 1024.0

    print("\n=== DATABASE SUMMARY ===")
    print(f"Output:         {out_path} ({size_kb:.1f} KB)")
    print(f"Updated at:     {db['updatedAt']}")
    print(f"Heroes:         {len(heroes)}")
    print(f"  strongAgainst:{with_sa}")
    print(f"  counteredBy:  {with_cb}")
    print(f"  synergies:    {with_syn}")
    print(f"  threatTags:   {with_tags}")
    print(f"Items:          {len(items)}")
    print(f"  counterItems: {counter_items}")
    print(f"  withIcons:    {item_icons}")

    if len(heroes) < 120 or len(items) < 80:
        print("ERROR: Unexpectedly small dataset!", file=sys.stderr)
        return 1
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
