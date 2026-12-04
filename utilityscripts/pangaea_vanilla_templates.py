"""
Generates Pangaea templates and presets from the vanilla biome JSONs.

Every vanilla biome becomes the template `minecraft:<biome>`, built from shared presets. The script:
  1. reads the vanilla biome JSONs (or runs the vanilla data generator to produce them),
  2. splits every biome into logical pieces and deduplicates them into presets,
  3. checks that every template, resolved with Pangaea's merge rules, equals its vanilla biome exactly,
  4. writes the templates and presets to common/src/main/resources/data/minecraft/pangaea/
     and the preset/template listing to docs/pangaea/vanilla.md.

Re-run it after a Minecraft version bump:
  python utilityscripts/pangaea_vanilla_templates.py --server-jar <path to the vanilla server.jar>
  python utilityscripts/pangaea_vanilla_templates.py --vanilla-dir <folder with the vanilla biome/*.json>

How biomes are split:
  - features (per step), spawners (per category) and ambience (sounds, music, particles) are split by usage: every
    feature, mob spawn or sound is put into one preset together with all entries used by exactly the same biomes.
    That gives a base preset for a whole family plus smaller variant presets, and every shared value exists once.
  - climate, sky colors, water colors, foliage colors, carvers and spawn costs are small values that only make sense
    as a whole: identical values become one preset. A value used by a single biome stays in its template.
  - presets build on presets: a preset that always follows the same other preset, and adds little to it, becomes
    [that preset, its own entries] (the jungles' farm animals are the overworld farm animals plus a second chicken);
    a preset that is another one with a few changed values becomes [that preset, the changes].
  - templates build on templates: a template that is mostly another template becomes {"template": <it>, changes}.
  "Little" and "mostly" mean the other preset or template covers at least --match (default 0.75) of it.
Preset names come from NAMES (anchored on one entry of the preset, so they survive version bumps) and otherwise
from the biomes that use them; auto-named presets are flagged in the report so they can be given a proper name.

The merge rules below mirror com.cobblemon.mod.common.world.pangaea.preset.PresetMergers. The Kotlin test
VanillaTemplatesTest resolves the generated files with the real resolver and compares them to vanilla as well.
"""

import argparse
import json
import os
import shutil
import subprocess
import sys
import tempfile
from collections import defaultdict
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
OUT = ROOT / "common/src/main/resources/data/minecraft/pangaea"
DOC = ROOT / "docs/pangaea/vanilla.md"
NS = "minecraft"

STEPS = ["raw_generation", "lakes", "local_modifications", "underground_structures", "surface_structures",
         "strongholds", "underground_ores", "underground_decoration", "fluid_springs", "vegetal_decoration",
         "top_layer_modification"]

FAMILIES = {
    "ocean": ["ocean", "deep_ocean", "cold_ocean", "deep_cold_ocean", "frozen_ocean", "deep_frozen_ocean",
              "lukewarm_ocean", "deep_lukewarm_ocean", "warm_ocean"],
    "river": ["river", "frozen_river"],
    "beach": ["beach", "snowy_beach", "stony_shore"],
    "plains": ["plains", "sunflower_plains", "snowy_plains", "ice_spikes"],
    "forest": ["forest", "flower_forest", "birch_forest", "old_growth_birch_forest", "dark_forest"],
    "taiga": ["taiga", "snowy_taiga", "old_growth_pine_taiga", "old_growth_spruce_taiga"],
    "jungle": ["jungle", "sparse_jungle", "bamboo_jungle"],
    "savanna": ["savanna", "savanna_plateau", "windswept_savanna"],
    "desert": ["desert"],
    "badlands": ["badlands", "eroded_badlands", "wooded_badlands"],
    "swamp": ["swamp", "mangrove_swamp"],
    "mountain": ["meadow", "cherry_grove", "grove", "snowy_slopes", "frozen_peaks", "jagged_peaks", "stony_peaks"],
    "windswept": ["windswept_hills", "windswept_gravelly_hills", "windswept_forest"],
    "mushroom": ["mushroom_fields"],
    "cave": ["dripstone_caves", "lush_caves", "deep_dark"],
    "nether": ["nether_wastes", "crimson_forest", "warped_forest", "soul_sand_valley", "basalt_deltas"],
    "end": ["the_end", "end_highlands", "end_midlands", "small_end_islands", "end_barrens"],
    "void": ["the_void"],
}
NOT_OVERWORLD = {"nether", "end", "void"}
# A group of entries used by a single biome only becomes a preset from this many entries on.
MIN_SINGLE_USE = 3
# Default for --match: a preset or template is built on another one when that one covers at least this share of it.
MATCH = 0.75

# Preset names, keyed by (preset folder, one entry the preset contains). Entries are feature ids, mob ids
# ("creature:minecraft:cow") or effect fields ("music:minecraft:music.overworld.forest"). Unknown groups are auto-named.
W = lambda fields: json.dumps(fields, sort_keys=True, separators=(",", ":"))
NAMES = {
    # features
    ("feature", "minecraft:amethyst_geode"): "overworld/base",
    ("feature", "minecraft:lake_lava_underground"): "overworld/lakes_and_springs",
    ("feature", "minecraft:ore_dirt"): "overworld/ores",
    ("feature", "minecraft:ore_emerald"): "overworld/mountain_ores",
    ("feature", "minecraft:fossil_upper"): "overworld/fossils",
    ("feature", "minecraft:trees_plains"): "overworld/plains_trees_and_flowers",
    ("feature", "minecraft:brown_mushroom_taiga"): "overworld/taiga_mushrooms",
    ("feature", "minecraft:brown_mushroom_normal"): "common/mushrooms",
    ("feature", "minecraft:iceberg_packed"): "ocean/icebergs",
    ("feature", "minecraft:brown_mushroom_old_growth"): "taiga/old_growth_mushrooms",
    ("feature", "minecraft:patch_tall_grass"): "savanna/trees_and_tall_grass",
    ("feature", "minecraft:ore_gravel_nether"): "nether/ores",
    ("feature", "minecraft:ore_ancient_debris_large"): "nether/ancient_debris",
    ("feature", "minecraft:glowstone_extra"): "nether/glowstone",
    ("feature", "minecraft:brown_mushroom_nether"): "nether/mushrooms",
    ("feature", "minecraft:basalt_blobs"): "nether/basalt_deltas_blobs",
    ("feature", "minecraft:spring_closed_double"): "nether/basalt_deltas_ores_and_springs",
    # spawners (anchor: category and the mobs in order)
    ("creature", "empty"): "empty",
    ("creature", "ambient:bat|underground_water_creature:glow_squid"): "overworld/cave_creatures",
    ("creature", "water_ambient:cod|water_creature:dolphin"): "ocean/cod_and_dolphins",
    ("creature", "water_ambient:salmon|water_creature:squid"): "river/salmon_and_squid",
    ("creature", "monster:zombie+zombie_villager"): "overworld/zombies",
    ("creature", "monster:creeper+slime+enderman+witch"): "overworld/monsters",
    ("creature", "creature:sheep+pig+chicken+cow"): "overworld/farm_animals",
    ("creature", "creature:rabbit+sheep"): "mountain/meadow_animals",
    ("creature", "creature:horse+donkey"): "plains/horses",
    ("creature", "creature:horse+donkey+armadillo"): "savanna/horses_and_armadillos",
    ("creature", "monster:slime+bogged"): "swamp/slime_and_bogged",
    # sky colors follow the temperature in vanilla
    ("color", "sky:" + W({"fog_color": 12638463, "sky_color": 7254527})): "sky/hot",
    ("color", "sky:" + W({"fog_color": 12638463, "sky_color": 7842047})): "sky/jungle",
    ("color", "sky:" + W({"fog_color": 12638463, "sky_color": 7907327})): "sky/warm",
    ("color", "sky:" + W({"fog_color": 12638463, "sky_color": 7972607})): "sky/forest",
    ("color", "sky:" + W({"fog_color": 12638463, "sky_color": 8037887})): "sky/birch_forest",
    ("color", "sky:" + W({"fog_color": 12638463, "sky_color": 8103167})): "sky/temperate",
    ("color", "sky:" + W({"fog_color": 12638463, "sky_color": 8233727})): "sky/windswept",
    ("color", "sky:" + W({"fog_color": 12638463, "sky_color": 8233983})): "sky/taiga",
    ("color", "sky:" + W({"fog_color": 12638463, "sky_color": 8364543})): "sky/snowy",
    ("color", "sky:" + W({"fog_color": 12638463, "sky_color": 8756735})): "sky/peaks",
    ("color", "sky:" + W({"fog_color": 10518688, "sky_color": 0})): "sky/end",
    ("color", "water:" + W({"water_color": 4159204, "water_fog_color": 329011})): "water/default",
    ("color", "water:" + W({"water_color": 4020182, "water_fog_color": 329011})): "water/cold",
    ("color", "water:" + W({"water_color": 3750089, "water_fog_color": 329011})): "water/frozen",
    ("color", "water:" + W({"water_color": 4566514, "water_fog_color": 267827})): "water/lukewarm",
    ("color", "foliage:" + W({"foliage_color": 10387789, "grass_color": 9470285})): "foliage/badlands",
    # carvers
    ("carver", "carvers:" + W({"air": ["minecraft:cave", "minecraft:cave_extra_underground", "minecraft:canyon"]})): "overworld",
    ("carver", "carvers:" + W({"air": "minecraft:nether_cave"})): "nether",
    # climate
    ("climate", "climate:" + W({"downfall": 0.0, "has_precipitation": False, "temperature": 2.0})): "hot_and_dry",
    ("climate", "climate:" + W({"downfall": 0.4, "has_precipitation": True, "temperature": 0.8})): "plains",
    ("climate", "climate:" + W({"downfall": 0.5, "has_precipitation": True, "temperature": 0.5})): "temperate",
    ("climate", "climate:" + W({"downfall": 0.5, "has_precipitation": True, "temperature": 0.0})): "snowy",
    ("climate", "climate:" + W({"downfall": 0.3, "has_precipitation": True, "temperature": 0.2})): "windswept",
    ("climate", "climate:" + W({"downfall": 0.8, "has_precipitation": True, "temperature": 0.7})): "forest",
    ("climate", "climate:" + W({"downfall": 0.6, "has_precipitation": True, "temperature": 0.6})): "birch_forest",
    ("climate", "climate:" + W({"downfall": 0.8, "has_precipitation": True, "temperature": 0.25})): "taiga",
    ("climate", "climate:" + W({"downfall": 0.9, "has_precipitation": True, "temperature": 0.95})): "jungle",
    ("climate", "climate:" + W({"downfall": 0.9, "has_precipitation": True, "temperature": 0.8})): "swamp",
    ("climate", "climate:" + W({"downfall": 0.8, "has_precipitation": True, "temperature": 0.5})): "meadow",
    ("climate", "climate:" + W({"downfall": 0.9, "has_precipitation": True, "temperature": -0.7})): "peaks",
    ("climate", "climate:" + W({"downfall": 0.5, "has_precipitation": False, "temperature": 0.5})): "end",
}

# Fields of the biome effects, split into the preset keys they go to.
SKY = ["sky_color", "fog_color"]
WATER = ["water_color", "water_fog_color"]
FOLIAGE = ["grass_color", "foliage_color", "grass_color_modifier"]
AMBIENCE = ["particle", "ambient_sound", "mood_sound", "additions_sound", "music"]
CLIMATE = ["temperature", "downfall", "has_precipitation", "temperature_modifier"]


def dump(value):
    return json.dumps(value, sort_keys=True, separators=(",", ":"))


# ---------------------------------------------------------------------------------------------------------------
# Pangaea's merge rules (mirror of PresetMergers / BiomeJsonResolver)
# ---------------------------------------------------------------------------------------------------------------

def is_tag(v):
    return isinstance(v, str) and v.startswith("#")


def items(v):
    return [] if v is None else v if isinstance(v, list) else [v]


def union(base, part, distinct):
    if is_tag(base) or is_tag(part):
        return part
    if base is None and not isinstance(part, (list, dict)):
        return part
    result = list(items(base))
    earlier = {dump(x) for x in result} if distinct else set()
    for item in items(part):
        if isinstance(item, dict) and list(item) == ["remove"]:
            ids = items(item["remove"])
            result = [x for x in result if not (x in ids or (isinstance(x, dict) and x.get("type") in ids))]
        elif isinstance(item, dict) and list(item) == ["add"]:
            result.extend(items(item["add"]))
        elif dump(item) not in earlier:
            result.append(item)
    return result


def steps(v):
    if v is None:
        return []
    if isinstance(v, list):
        return list(v)
    last = max((i for i, s in enumerate(STEPS) if s in v), default=-1)
    return [v.get(STEPS[i], []) for i in range(last + 1)]


def merge_features(base, part):
    a, b = steps(base), steps(part)
    return [union(a[i] if i < len(a) else None, b[i] if i < len(b) else [], True) for i in range(max(len(a), len(b)))]


def merge_map_of_lists(base, part):
    result = dict(base or {})
    for k, v in part.items():
        if v is None:
            result.pop(k, None)
        else:
            result[k] = union(result.get(k), v, True)
    return result


def deep_merge(base, part):
    result = dict(base or {})
    for k, v in part.items():
        old = result.get(k)
        if v is None:
            result.pop(k, None)
        elif isinstance(v, dict) and isinstance(old, dict) and ("type" not in v or v.get("type") == old.get("type")):
            result[k] = deep_merge(old, v)
        else:
            result[k] = v
    return result


# key, preset folder, target (None = biome root), merger, list valued
SECTIONS = [
    ("features", "feature", "features", merge_features, True),
    ("carvers", "carver", "carvers", merge_map_of_lists, False),
    ("effects", "effect", "effects", deep_merge, False),
    ("colors", "color", "effects", deep_merge, False),
    ("ambience", "ambience", "effects", deep_merge, False),
    ("spawners", "creature", "spawners", merge_map_of_lists, False),
    ("spawn_costs", "spawn_cost", "spawn_costs", deep_merge, False),
    ("climate", "climate", None, deep_merge, False),
]


SECTION_KEYS = [sec[0] for sec in SECTIONS]
SECTION = {sec[0]: sec for sec in SECTIONS}
SECTION_OF_FOLDER = {sec[1]: sec for sec in SECTIONS if sec[0] != "effects"}


def apply_parts(key, acc, parts):
    """Merges the expanded parts of one preset key onto acc, like BiomeJsonResolver.expand."""
    _, _, target, merger, _ = SECTION[key]
    for p in parts:
        if p is None:
            acc = acc if target is None else None
        else:
            acc = merger(acc, p)
    return acc


def apply_sections(out, sections):
    """sections: key -> list of expanded parts. Plain keys are copied over."""
    out = dict(out)
    for key in SECTION_KEYS:
        if key not in sections:
            continue
        target = SECTION[key][2]
        acc = apply_parts(key, out if target is None else out.get(target), sections[key])
        if target is None:
            out = acc
        elif acc is None:
            out.pop(target, None)
        else:
            out[target] = acc
    for k, v in sections.items():
        if k not in SECTION and k != "template":
            out[k] = v
    return out


def resolve(biome, presets, templates):
    """Resolves a template or biome JSON with preset and template files given as folder -> id -> JSON."""
    base = resolve(templates[biome["template"].split(":", 1)[1]], presets, templates) if "template" in biome else {}
    sections = {}
    for key, value in biome.items():
        if key not in SECTION:
            sections[key] = value
            continue
        folder, list_valued = SECTION[key][1], SECTION[key][4]
        parts = []

        def expand(v):
            split = isinstance(v, list) and (not list_valued or any(isinstance(x, str) or x is None for x in v))
            for e in (v if split else [v]):
                if isinstance(e, str):
                    expand(presets[folder][e.split(":", 1)[1]])
                else:
                    parts.append(e)

        expand(value)
        sections[key] = parts
    return apply_sections(base, sections)


# ---------------------------------------------------------------------------------------------------------------
# Splitting biomes into presets
# ---------------------------------------------------------------------------------------------------------------

FAMILY_OF = {b: f for f, bs in FAMILIES.items() for b in bs}


def scope(users, all_biomes):
    """A folder and name describing which biomes use a preset."""
    users = sorted(users)
    families = {FAMILY_OF.get(b, "other") for b in users}
    overworld = sorted(b for b in all_biomes if FAMILY_OF.get(b) not in NOT_OVERWORLD)
    if len(families) == 1:
        family = families.pop()
        if users == sorted(FAMILIES.get(family, [])) or len(users) == 1 and len(FAMILIES.get(family, [])) == 1:
            return family, family
        if len(users) == 1:
            return family, users[0]
        return family, common_name(users)
    if users == overworld:
        return "overworld", "overworld"
    if set(users) <= set(overworld):
        return "overworld", None
    return "shared", None


def common_name(names):
    parts = [n.split("_") for n in names]
    prefix = []
    for words in zip(*parts):
        if len(set(words)) > 1:
            break
        prefix.append(words[0])
    suffix = []
    for words in zip(*[p[::-1] for p in parts]):
        if len(set(words)) > 1:
            break
        suffix.insert(0, words[0])
    joined = "_".join(prefix + suffix)
    return joined if joined and joined not in ("deep",) else "_and_".join(names)


class Preset:
    def __init__(self, folder, value, users, anchor, kind):
        self.folder = folder  # preset type folder, e.g. "feature"
        self.value = value
        self.users = sorted(users)
        self.anchor = anchor
        self.kind = kind  # content hint used for auto names
        self.id = None
        self.auto = False
        self.parts = None  # set for a preset built on other presets: [base preset, additions...]

    def expanded(self):
        """The parts this preset stands for, with nested presets expanded."""
        if self.parts is None:
            return [self.value]
        return [x for p in self.parts for x in (p.expanded() if isinstance(p, Preset) else [p])]

    def size(self):
        return sum(entries(v) for v in self.expanded())

    def json(self):
        if self.parts is None:
            return self.value
        return [f"{NS}:{p.id}" if isinstance(p, Preset) else p for p in self.parts]


def entries(value):
    """How many entries a part holds: list items, or fields of an object."""
    if isinstance(value, dict):
        return sum(len(v) if isinstance(v, list) else 1 for v in value.values())
    return len(value) if isinstance(value, list) else 1


def expand_items(values):
    return [x for v in values for x in (v.expanded() if isinstance(v, Preset) else [v])]


def split_by_usage(lists, keys):
    """
    lists: biome -> {key: [entry, ...]}. Returns biome -> ordered [group], where every group is a dict
    {key: [entries]} shared by exactly the same biomes, contiguous in every biome's lists, and the groups of one
    biome are ordered so that appending them per key gives back the biome's lists.
    """
    token_users = defaultdict(set)
    seqs = {}
    for b, by_key in lists.items():
        seqs[b] = {}
        for k in keys:
            seen = defaultdict(int)
            seq = []
            for e in by_key.get(k, []):
                d = dump(e)
                t = (k, d, seen[d])  # the n-th copy of an entry is its own token
                seen[d] += 1
                seq.append(t)
                token_users[t].add(b)
            seqs[b][k] = seq
    sig = {t: frozenset(u) for t, u in token_users.items()}

    # Cut a usage group wherever some biome has another entry in between, giving runs.
    run_of = {}
    for k in keys:
        by_sig = defaultdict(list)
        for b in sorted(lists):
            for t in seqs[b][k]:
                if t not in by_sig[sig[t]]:
                    by_sig[sig[t]].append(t)
        for s, tokens in by_sig.items():
            pos = {b: {t: i for i, t in enumerate(seqs[b][k])} for b in s}
            run = 0
            for i, t in enumerate(tokens):
                if i and any(pos[b][t] != pos[b][tokens[i - 1]] + 1 for b in s):
                    run += 1
                run_of[t] = (s, k, run)

    # A group is one usage signature; keys with several runs put each run into its own group, and so do
    # signatures whose entries need different orders in different keys.
    multi = {(r[0], r[1]) for r in run_of.values() if r[2] > 0}
    per_key = set()

    def group_of(t):
        s, k, run = run_of[t]
        return (s, (k, run)) if (s, k) in multi or s in per_key else (s, None)

    while True:
        result = {}
        stuck = None
        for b in lists:
            order = []
            edges = defaultdict(set)
            for k in keys:
                prev = None
                for t in seqs[b][k]:
                    g = group_of(t)
                    if g not in order:
                        order.append(g)
                    if prev is not None and prev != g:
                        edges[prev].add(g)
                    prev = g
            first = {}
            for k_index, k in enumerate(keys):
                for t in seqs[b][k]:
                    first.setdefault(group_of(t), k_index)
            rank = lambda g: (first[g], -len(g[0]), sorted(g[0]), str(g[1]))
            sorted_groups = toposort(order, edges, rank)
            if sorted_groups is None:
                stuck = [g for g in order if g[1] is None and g not in toposort_partial(order, edges, rank)]
                break
            result[b] = sorted_groups
        if stuck is None:
            break
        if not stuck:
            raise RuntimeError("Order cycle that splitting groups per key can't solve")
        per_key.add(stuck[0][0])

    groups = defaultdict(lambda: defaultdict(list))
    for b in sorted(lists):
        for k in keys:
            for t in seqs[b][k]:
                g = group_of(t)
                if t not in groups[g][k]:
                    groups[g][k].append(t)
    # A second copy of an entry is added with "add", since a plain copy would be skipped as a duplicate.
    entry = lambda t: {"add": json.loads(t[1])} if t[2] else json.loads(t[1])
    return {b: [(g, {k: [entry(t) for t in ts] for k, ts in groups[g].items()}) for g in gs]
            for b, gs in result.items()}


def toposort_partial(nodes, edges, rank):
    indegree = {n: 0 for n in nodes}
    for a in nodes:
        for c in edges[a]:
            indegree[c] += 1
    ready = [n for n in nodes if indegree[n] == 0]
    out = []
    while ready:
        ready.sort(key=rank)  # earliest step first, then the most widely used
        n = ready.pop(0)
        out.append(n)
        for c in edges[n]:
            indegree[c] -= 1
            if indegree[c] == 0:
                ready.append(c)
    return out


def toposort(nodes, edges, rank):
    out = toposort_partial(nodes, edges, rank)
    return out if len(out) == len(nodes) else None


def build(biomes):
    presets = []  # Preset
    templates = {b: {} for b in biomes}

    def add_parts(key, folder, per_biome_groups, kind_of, anchor_of, size_of):
        by_group = {}
        for b, groups in per_biome_groups.items():
            refs = []
            for g, value in groups:
                if len(g[0]) == 1 and size_of(value) < MIN_SINGLE_USE:
                    refs.append(value)  # too small to be worth a preset of its own, stays in the template
                    continue
                if g not in by_group:
                    users = sorted(g[0])
                    by_group[g] = Preset(folder, value, users, anchor_of(value), kind_of(value))
                    presets.append(by_group[g])
                refs.append(by_group[g])
            templates[b].setdefault(key, []).extend(refs)

    # features: usage groups, as step-keyed objects
    feat = {b: {STEPS[i]: s for i, s in enumerate(v["features"])} for b, v in biomes.items()}
    split = split_by_usage(feat, STEPS)
    add_parts("features", "feature", split, feature_kind, lambda v: next(iter(v.values()))[0], count)
    for b in biomes:
        templates[b].setdefault("features", [])

    # spawners: usage groups per mob category
    cats = sorted({c for v in biomes.values() for c in v["spawners"]})
    split = split_by_usage({b: v["spawners"] for b, v in biomes.items()}, cats)
    add_parts("spawners", "creature", split, lambda v: "spawns",
              lambda v: "|".join(f"{c}:" + "+".join(short(mob(e)) for e in es) for c, es in v.items()), count)
    # Vanilla lists every mob category, also empty ones; one shared preset lists them all first.
    by_cats = defaultdict(list)
    for b, v in biomes.items():
        by_cats[tuple(v["spawners"])].append(b)
    for cat_keys, users in by_cats.items():
        empty = Preset("creature", {c: [] for c in cat_keys}, users, "empty", "spawns")
        presets.append(empty)
        for b in users:
            templates[b].setdefault("spawners", []).insert(0, empty)

    # ambience: usage groups over the effect fields
    amb = {b: {f: [v["effects"][f]] for f in AMBIENCE if f in v["effects"]} for b, v in biomes.items()}
    split = split_by_usage(amb, AMBIENCE)
    add_parts("ambience", "ambience", {b: [(g, {k: x[0] for k, x in val.items()}) for g, val in gs]
                                       for b, gs in split.items()},
              lambda v: "music" if list(v) == ["music"] else "mood" if list(v) == ["mood_sound"] else "ambience",
              lambda v: f"{next(iter(v))}:{ambience_anchor(next(iter(v.values())))}", len)

    # whole values: identical value -> one preset, single use -> stays in the template
    def whole(key, folder, value_of, kind):
        by_value = defaultdict(list)
        for b, v in biomes.items():
            val = value_of(v)
            if val not in (None, {}, []):
                by_value[dump(val)].append(b)
            elif val is not None:
                templates[b].setdefault(key, []).append(val)
        for d, users in by_value.items():
            val = json.loads(d)
            if len(users) == 1:
                templates[users[0]].setdefault(key, []).append(val)
                continue
            p = Preset(folder, val, users, f"{kind}:{d}", kind)
            presets.append(p)
            for b in users:
                templates[b].setdefault(key, []).append(p)

    pick = lambda fields: lambda v: {f: v["effects"][f] for f in fields if f in v["effects"]} or None
    whole("colors", "color", pick(SKY), "sky")
    whole("colors", "color", pick(WATER), "water")
    whole("colors", "color", pick(FOLIAGE), "foliage")
    whole("carvers", "carver", lambda v: v["carvers"], "carvers")
    whole("spawn_costs", "spawn_cost", lambda v: v["spawn_costs"], "spawn_costs")
    whole("climate", "climate", lambda v: {f: v[f] for f in CLIMATE if f in v}, "climate")
    for b, v in biomes.items():
        for k in v:
            if k not in ("features", "spawners", "effects", "carvers", "spawn_costs") and k not in CLIMATE:
                templates[b][k] = v[k]
    return presets, templates


# ---------------------------------------------------------------------------------------------------------------
# Building presets on presets and templates on templates
# ---------------------------------------------------------------------------------------------------------------

def resolve_parts(t, biomes):
    """Resolves a template given as parts (Presets and inline values); a parent template resolves to its biome."""
    base = biomes[t["template"]] if "template" in t else {}
    return apply_sections(base, {k: expand_items(v) if k in SECTION else v for k, v in t.items() if k != "template"})


def matches_vanilla(templates, biomes, users):
    return all(dump(resolve_parts(templates[b], biomes)) == dump(biomes[b]) for b in users)


def compose(presets, templates, biomes, match):
    """
    A preset that always comes right after the same other preset and adds little to it becomes one preset built on
    that one: [base, additions]. E.g. the jungles' farm animals are the overworld farm animals plus a second chicken.
    Repeats, so composed presets can be the base of further ones.
    """
    while True:
        pairs = defaultdict(set)
        for b, t in templates.items():
            for key in SECTION_KEYS:
                parts = t.get(key, [])
                for x, y in zip(parts, parts[1:]):
                    if isinstance(x, Preset) and isinstance(y, Preset):
                        pairs[(key, x, y)].add(b)
        best = None
        for (key, base, extra), users in pairs.items():
            # extra must always follow base, and be used by more than one biome (else the template holds it)
            if users != set(extra.users) or len(users) < 2:
                continue
            coverage = base.size() / (base.size() + extra.size())
            if coverage >= match and (best is None or coverage > best[0]):
                best = (coverage, key, base, extra, users)
        if best is None:
            return
        _, key, base, extra, users = best
        composite = Preset(base.folder, None, users, None, base.kind)
        composite.parts = [base] + (extra.parts or [extra.value])
        for b in users:
            parts = templates[b][key]
            i = next(i for i in range(len(parts) - 1) if parts[i] is base and parts[i + 1] is extra)
            parts[i:i + 2] = [composite]
        presets.remove(extra)
        presets.append(composite)
        if not matches_vanilla(templates, biomes, users):
            raise RuntimeError(f"Composing {base.anchor} + {extra.anchor} changed {sorted(users)}")


def diff_list(base, target):
    """Entries to union onto base to get target: new entries, with removals first if needed. None if impossible."""
    base, target = items(base), items(target)
    removed = [x for x in base if x not in target]
    kept = [x for x in base if x in target]
    if target[:len(kept)] != kept:
        return None
    ids = [x["type"] if isinstance(x, dict) else x for x in removed]
    seen = {dump(x) for x in kept}
    delta = ([{"remove": ids if len(ids) > 1 else ids[0]}] if ids else [])
    delta += [{"add": x} if dump(x) in seen else x for x in target[len(kept):]]
    return delta


def diff(key, base, target):
    """A part that merged onto base (with the key's merger) gives target, or None if none is found."""
    merger = SECTION[key][3]
    if base == target:
        return None
    if merger is deep_merge:
        out = {k: v for k, v in target.items() if base.get(k) != v}
        out.update({k: None for k in base if k not in target})
        part = out
    elif merger is merge_features:
        a, b = steps(base), steps(target)
        if len(b) < len(a):
            return None
        part = {}
        for i in range(len(b)):
            d = diff_list(a[i] if i < len(a) else [], b[i])
            if d is None:
                return None
            if d or (i == len(b) - 1 and len(b) > len(a)):
                part[STEPS[i]] = d
    else:  # map of lists
        part = {k: None for k in base if k not in target}
        for k, v in target.items():
            if k not in base:
                part[k] = v
            elif base[k] != v:
                d = diff_list(base[k], v)
                if d is None:
                    return None
                part[k] = d
    return part if dump(merger(base, part)) == dump(target) else None


def derive(presets, match):
    """A preset that is another preset of its type plus a few changes is written as [that preset, changes]."""
    def value(p):
        acc = None
        for v in p.expanded():
            acc = SECTION_OF_FOLDER[p.folder][3](acc, v)
        return acc

    def depends_on(p, q):
        return p is q or p.parts is not None and any(isinstance(x, Preset) and depends_on(x, q) for x in p.parts)

    for p in sorted(presets, key=lambda p: -p.size()):
        if p.parts is not None or p.anchor == "empty":
            continue
        best = None
        for q in presets:
            if q.folder != p.folder or q is p or q.anchor == "empty" or depends_on(q, p):
                continue
            part = diff(SECTION_OF_FOLDER[p.folder][0], value(q), value(p))
            if part is None:
                continue
            coverage = 1 - entries(part) / p.size()
            if coverage >= match and (best is None or coverage > best[0]):
                best = (coverage, q, part)
        if best:
            p.parts = [best[1], best[2]]


def inherit(templates, biomes, match):
    """
    A template that is mostly another template is built on it: {"template": parent, changes}. Coverage is the share
    of the template (presets and inline entries) that the parent provides, so the changes are the rest.
    """
    candidates = []
    for c in sorted(templates):
        size = weight(templates[c])
        for p in sorted(templates):
            delta = template_delta(templates[c], templates[p]) if c != p else None
            if delta is not None and 1 - weight(delta) / size >= match:
                candidates.append((1 - weight(delta) / size, c, p, delta))
    parent = {}
    for _, c, p, delta in sorted(candidates, key=lambda x: -x[0]):
        chain = p
        while chain in parent and chain != c:
            chain = parent[chain]
        if c in parent or chain == c:
            continue
        candidate = {"template": p, **delta}
        if dump(resolve_parts(candidate, biomes)) == dump(biomes[c]):
            parent[c] = p
            templates[c] = candidate
    return parent


def weight(t):
    """The size of a template or its changes: one per preset, inline entry, removed entry or plain value."""
    def of(v):
        if isinstance(v, Preset):
            return 1
        if v is None:
            return 0
        if isinstance(v, dict) and list(v) == ["remove"]:
            return len(items(v["remove"]))
        if isinstance(v, dict):
            return sum(sum(of(x) for x in x_) if isinstance(x_, list) else 1 for x_ in v.values())
        return 1
    return sum(sum(of(x) for x in v) if k in SECTION else 1 for k, v in t.items())


def template_delta(child, parent):
    out = {}
    for key in list(parent) + [k for k in child if k not in parent]:
        cp, pp = child.get(key), parent.get(key)
        if key not in SECTION:
            if cp is None:
                return None  # a plain value can't be removed
            if cp != pp:
                out[key] = cp
            continue
        cp, pp = cp or [], pp or []
        if len(cp) >= len(pp) and all(x is y if isinstance(x, Preset) else x == y for x, y in zip(cp, pp)):
            if cp[len(pp):]:
                out[key] = cp[len(pp):]
            continue
        merger = SECTION[key][3]
        alone = lambda parts: reduce_parts(merger, expand_items(parts))
        part = diff(key, alone(pp), alone(cp))
        if part is not None:
            out[key] = [part]
        elif SECTION[key][2] in ("features", "spawners", "carvers"):
            out[key] = [None] + cp  # start over: this key's target holds nothing else
        else:
            return None
    return out


def reduce_parts(merger, parts):
    acc = None
    for v in parts:
        acc = merger(acc, v)
    return acc


def mob(entry):
    return entry["add"]["type"] if "add" in entry else entry["type"]


def count(value):
    return sum(len(x) if isinstance(x, list) else 1 for x in value.values())


def ambience_anchor(value):
    if isinstance(value, dict):
        return value.get("sound") or value.get("options", {}).get("type")
    return value


def feature_kind(value):
    used = list(value)
    if used == ["underground_ores"]:
        return "ores"
    if used == ["vegetal_decoration"]:
        return "vegetation"
    if used == ["lakes"]:
        return "lakes"
    if used == ["fluid_springs"]:
        return "springs"
    if used == ["top_layer_modification"]:
        return "top_layer"
    if used == ["underground_decoration"]:
        return "underground_decoration"
    if used == ["local_modifications"]:
        return "local_modifications"
    if used == ["surface_structures"]:
        return "surface_structures"
    if used == ["raw_generation"]:
        return "raw_generation"
    if set(used) <= {"underground_ores", "underground_decoration", "underground_structures", "lakes",
                     "local_modifications", "fluid_springs", "raw_generation"}:
        return "underground"
    return "features"


def scope_folder(users, biomes):
    families = {FAMILY_OF.get(b, "other") for b in users}
    if len(families) == 1:
        return families.pop()
    if not families & NOT_OVERWORLD:
        return "overworld"
    return "common"


def short(id_):
    return id_.split(":", 1)[1].replace("/", "_")


def content_name(p):
    v = p.value
    if p.folder == "feature":
        ids = [x for l in v.values() for x in l]
        return short(ids[0]) if len(ids) == 1 else None
    if p.folder == "creature":
        mobs = [short(mob(e)) for l in v.values() for e in l]
        return mobs[0] if len(mobs) == 1 else None
    if p.folder == "ambience":
        if list(v) == ["music"]:
            return "music/" + short(v["music"]["sound"]).split(".")[-1]
        if list(v) == ["mood_sound"]:
            return "mood/" + short(v["mood_sound"]["sound"]).replace("ambient.", "").replace(".mood", "")
    return None


def name_presets(presets, biomes):
    taken = set()
    depth = lambda p: 0 if p.parts is None or p.anchor is not None else 1 + depth(p.parts[0])
    for p in sorted(presets, key=lambda p: (depth(p), -len(p.users))):
        folder = scope_folder(p.users, biomes)
        name = NAMES.get((p.folder, p.anchor))
        if p.anchor is None:  # composite: named after its base, in the folder of its users, plus what it adds
            name = f"{folder}/{p.parts[0].id.split('/')[-1]}"
            added = content_name(additions(p))
            if (p.folder, name) in taken and added:
                name = f"{name}_and_{added}"
        if name is None:
            what = content_name(p)
            if what is None and len(p.users) == 1:
                what = p.users[0]
            if what is None:
                p.auto = True
                what = common_name(p.users) if len(p.users) <= 3 else "_".join(p.users[:2]) + "_etc"
            name = what if what.startswith(("music/", "mood/")) else f"{folder}/{what}"
        if (p.folder, name) in taken:
            name = f"{name}_{common_name(p.users)}" if len(p.users) < 4 else f"{name}_{len(p.users)}_biomes"
        base, n = name, 2
        while (p.folder, name) in taken:
            name, n = f"{base}_{n}", n + 1
        taken.add((p.folder, name))
        p.id = name


# ---------------------------------------------------------------------------------------------------------------
# Output
# ---------------------------------------------------------------------------------------------------------------

def template_json(parts):
    out = {"template": f"{NS}:{parts['template']}"} if "template" in parts else {}
    foldable = lambda v: not isinstance(v, Preset) and v is not None and '{"add":' not in dump(v) \
        and '{"remove":' not in dump(v)
    for key, value in parts.items():
        if key == "template":
            continue
        if not isinstance(value, list) or key not in {s[0] for s in SECTIONS}:
            out[key] = value
            continue
        merger = next(sec[3] for sec in SECTIONS if sec[0] == key)
        folded = []
        for v in value:  # consecutive inline parts become one
            if foldable(v) and folded and foldable(folded[-1]):
                folded[-1] = merger(merger(None, folded[-1]), v)
            else:
                folded.append(v)
        if key == "features":
            folded = [v if v is None or isinstance(v, (Preset, dict)) else
                      {STEPS[i]: l for i, l in enumerate(v) if l or i == len(v) - 1} for v in folded]
        refs = [f"{NS}:{v.id}" if isinstance(v, Preset) else v for v in folded]
        if key == "features" and not refs:
            refs = [[]]
        if len(refs) == 1:
            out[key] = refs[0]
        else:
            out[key] = refs
    return out


def write_json(path, value):
    path.parent.mkdir(parents=True, exist_ok=True)
    with open(path, "w", encoding="utf-8", newline="\n") as f:
        json.dump(value, f, indent=2)
        f.write("\n")


def report(presets, templates, version):
    by_folder = defaultdict(list)
    for p in presets:
        by_folder[p.folder].append(p)
    lines = [
        "# Vanilla templates and presets",
        "",
        f"Generated by `utilityscripts/pangaea_vanilla_templates.py` from Minecraft {version}. Do not edit by hand,",
        "re-run the script instead (see the top of the script).",
        "",
        "Every vanilla biome is available as the template `minecraft:<biome>`, built from the presets below.",
        "Templates are never registered as biomes; they only exist to build your own biomes from. Resolved, each",
        "template is exactly the vanilla biome it came from (checked by the generator and by `VanillaTemplatesTest`).",
        "",
        "## Example",
        "",
        "A custom biome that starts from vanilla plains and adds the flower forest's flowers and trees, the forest",
        "music and the lukewarm ocean's water colors:",
        "",
        "```json",
        "{",
        '  "template": "minecraft:plains",',
        f'  "features": "{NS}:{example(presets, "feature", "forest/flower_forest")}",',
        f'  "colors": "{NS}:{example(presets, "color", "water/lukewarm")}",',
        f'  "ambience": "{NS}:{example(presets, "ambience", "music/forest")}",',
        '  "placement": { "temperature": "warm", "humidity": "wet", "terrain": "plains", "rarity": "rare" }',
        "}",
        "```",
        "",
        "Features are appended per step, so a feature preset adds to the template's features. Colors and ambience",
        "override single fields of the template's effects.",
        "",
        "Presets and templates build on each other where one mostly covers another: a preset listed as",
        "`` `X` + ... `` is preset X plus the entries shown, and a template with a **template** is that template",
        "plus its own changes.",
        "",
        "## Templates",
        "",
        "| Template | Presets |",
        "|---|---|",
    ]
    for b in sorted(templates):
        cells = [f"**template** `{NS}:{templates[b]['template']}`"] if "template" in templates[b] else []
        for key, value in templates[b].items():
            refs = [f"`{p.id}`" for p in value if isinstance(p, Preset)] if isinstance(value, list) else []
            if refs:
                cells.append(f"**{key}** {', '.join(refs)}")
        lines.append(f"| `{NS}:{b}` | {'<br>'.join(cells)} |")
    titles = {"feature": "Features (`features`)", "creature": "Spawners (`spawners`)", "ambience": "Ambience (`ambience`)",
              "color": "Colors (`colors`)", "climate": "Climate (`climate`)", "carver": "Carvers (`carvers`)",
              "spawn_cost": "Spawn costs (`spawn_costs`)"}
    for folder, title in titles.items():
        if folder not in by_folder:
            continue
        lines += ["", f"## {title}", "", "| Preset | Contents | Used by |", "|---|---|---|"]
        for p in sorted(by_folder[folder], key=lambda p: p.id):
            lines.append(f"| `{NS}:{p.id}`{' *' if p.auto else ''} | {summary(p)} | {', '.join(p.users)} |")
    if any(p.auto for p in presets):
        lines += ["", "\\* named automatically from the biomes that use it."]
    return "\n".join(lines) + "\n"


def example(presets, folder, id_):
    if not any(p.folder == folder and p.id == id_ for p in presets):
        raise RuntimeError(f"The docs example uses {folder} preset {id_}, which no longer exists; update report()")
    return id_


def additions(p):
    """What a preset built on another one adds to it, as a preset of its own."""
    value = reduce_parts(SECTION_OF_FOLDER[p.folder][3], p.parts[1:])
    if isinstance(value, list):  # features
        value = {STEPS[i]: l for i, l in enumerate(value) if l}
    return Preset(p.folder, value, [], None, None)


def summary(p):
    if p.parts is not None:
        return f"`{NS}:{p.parts[0].id}` + {summary(additions(p))}"
    v = p.value
    if p.folder == "feature":
        n = sum(len(x) for x in v.values())
        return f"{n} feature{'s' if n != 1 else ''} in {', '.join(f'`{k}`' for k in v)}"
    if p.folder == "creature":
        return ", ".join(f"{c}: {', '.join(short(mob(e)) for e in es)}" for c, es in v.items() if es)
    if p.folder == "ambience":
        return ", ".join(f"`{k}`" for k in v)
    return f"`{dump(v)}`" if len(dump(v)) < 120 else ", ".join(f"`{k}`" for k in v)


def main():
    parser = argparse.ArgumentParser()
    source = parser.add_mutually_exclusive_group(required=True)
    source.add_argument("--server-jar", help="vanilla server.jar; its data generator is run to get the biome files")
    source.add_argument("--vanilla-dir", help="folder with the vanilla biome json files")
    parser.add_argument("--version", default=None, help="Minecraft version for the docs (default: gradle.properties)")
    parser.add_argument("--match", type=float, default=MATCH,
                        help=f"build a preset or template on another one that covers this share of it (default {MATCH})")
    args = parser.parse_args()
    version = args.version or next(l.split("=")[1].strip() for l in open(ROOT / "gradle.properties")
                                   if l.startswith("mc_version"))

    tmp = None
    if args.server_jar:
        tmp = tempfile.mkdtemp()
        shutil.copy(args.server_jar, Path(tmp) / "server.jar")
        subprocess.run(["java", "-DbundlerMainClass=net.minecraft.data.Main", "-jar", "server.jar", "--server",
                        "--output", "generated"], cwd=tmp, check=True, stdout=subprocess.DEVNULL)
        vanilla_dir = Path(tmp) / "generated/data/minecraft/worldgen/biome"
    else:
        vanilla_dir = Path(args.vanilla_dir)
    biomes = {p.stem: json.loads(p.read_text(encoding="utf-8")) for p in sorted(vanilla_dir.glob("*.json"))}
    if tmp:
        shutil.rmtree(tmp, ignore_errors=True)
    if not biomes:
        sys.exit(f"No biome files in {vanilla_dir}")

    presets, parts = build(biomes)
    compose(presets, parts, biomes, args.match)
    derive(presets, args.match)
    inherited = inherit(parts, biomes, args.match)
    name_presets(presets, biomes)
    templates = {b: template_json(p) for b, p in parts.items()}

    # Check: every template resolves to its vanilla biome.
    files = defaultdict(dict)
    for p in presets:
        files[p.folder][p.id] = p.json()
    failed = [b for b, t in templates.items() if dump(resolve(t, files, templates)) != dump(biomes[b])]
    if failed:
        for b in failed:
            print(f"MISMATCH {b}:\n  resolved {dump(resolve(templates[b], files, templates))}\n  vanilla  {dump(biomes[b])}")
        sys.exit(f"{len(failed)} template(s) do not resolve to their vanilla biome")

    shutil.rmtree(OUT / "template", ignore_errors=True)
    shutil.rmtree(OUT / "preset", ignore_errors=True)
    for b, t in templates.items():
        write_json(OUT / "template" / f"{b}.json", t)
    for p in presets:
        write_json(OUT / "preset" / p.folder / f"{p.id}.json", p.json())
    DOC.write_text(report(presets, parts, version), encoding="utf-8", newline="\n")
    auto = sum(p.auto for p in presets)
    composed = sum(p.parts is not None for p in presets)
    print(f"{len(templates)} templates ({len(inherited)} built on another template), {len(presets)} presets "
          f"({composed} built on another preset, {auto} auto-named), all match vanilla {version}.")


if __name__ == "__main__":
    main()
