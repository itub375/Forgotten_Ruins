"""Erzeugt Beute, Verzauberungen und die dazugehoerigen Tags im mitgebrachten Datapack (Phase 2).

Aufruf:  python tools/gen_loot.py      (aus dem Projektordner)

Ergebnis unter src/main/resources/datapack/data/:
  forgotten_ruins/loot_table/chests/*.json         Truhen der Kirche (Erdgeschoss, Gruft, Katakomben, gute Truhe) und des Altars
  forgotten_ruins/enchantment/*.json               Blutsauger, Daemonenschlaechter
  forgotten_ruins/tags/enchantment/exclusive_set/  beide schliessen sich gegenseitig aus
  forgotten_ruins/tags/entity_type/hostile.json    "feindliche Mobs" (fuer Daemonenschlaechter)

Was das Datapack nicht kann, legt das Plugin beim Oeffnen der Truhe dazu (LootGenerateEvent):
  Wurftrank des Zerfalls (mit Obergrenze pro Kirche), Heilige Glocke und die Karten zum naechsten Ort,
  Obergrenzen fuer goldene Aepfel und Diamanten je Ebene, Buecher mit Schutz Gabriels / Beelzebubs Fliegen.
"""
import json, os

NS = "forgotten_ruins"
ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
DP = os.path.join(ROOT, "src", "main", "resources", "datapack", "data")


def wj(rel, obj):
    path = os.path.join(DP, rel)
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, "w", encoding="utf-8") as f:
        json.dump(obj, f, indent=2, ensure_ascii=False)
        f.write("\n")


# ====================================================================== Verzauberungen
# Beide: nur gegen Mobs (nicht gegen Spieler), Stufe 1-3 in Truhen, 4 und 5 nur ueber den Amboss
# (zwei gleiche Buecher kombinieren). Nicht im Zaubertisch, nicht beim Haendler, nicht in Vanilla-Beute
# (deshalb in keinem der Vanilla-Tags in_enchanting_table, tradeable, on_random_loot).
EXCLUSIVE = f"#{NS}:exclusive_set/statue_slayer"

def enchantment(name, effects, anvil_cost):
    e = {
        "anvil_cost": anvil_cost,
        "description": {"translate": f"enchantment.{NS}.{name}"},
        "exclusive_set": EXCLUSIVE,
        "max_cost": {"base": 65, "per_level_above_first": 9},
        "max_level": 5,
        "min_cost": {"base": 15, "per_level_above_first": 9},
        "primary_items": f"#{NS}:melee_weapons",
        "slots": ["mainhand"],
        "supported_items": f"#{NS}:melee_weapons",
        "weight": 1,
    }
    if effects:
        e["effects"] = effects
    return e

# Blutsauger: die Heilung (2,5 / 5 / 10 / 15 / 20 % des Schadens) rechnet das Plugin, weil Verzauberungs-
# effekte den angerichteten Schaden nicht kennen. Die Verzauberung selbst ist nur der Traeger.
wj(f"{NS}/enchantment/bloodsucker.json", enchantment("bloodsucker", None, 4))

# Daemonenschlaechter: +5 / 10 / 15 / 20 / 25 % Schaden gegen feindliche Mobs (Faktor 1,05 + 0,05 je Stufe).
wj(f"{NS}/enchantment/demon_slayer.json", enchantment("demon_slayer", {
    "minecraft:damage": [{
        "effect": {"type": "minecraft:multiply",
                   "factor": {"type": "minecraft:linear", "base": 1.05, "per_level_above_first": 0.05}},
        "requirements": {"type": "minecraft:entity_properties", "entity": "this",
                         "predicate": {"minecraft:entity_type": f"#{NS}:hostile"}}}]}, 4))

# Nur Nahkampfwaffen (Schwerter, Aexte, Streitkolben, Speere) - kein Bogen, keine Armbrust.
wj(f"{NS}/tags/item/melee_weapons.json", {"values": ["#minecraft:swords", "#minecraft:axes", "minecraft:mace",
                                                     {"id": "#minecraft:spears", "required": False}]})

# Schutz Gabriels (Schild) und Beelzebubs Fliegen (Bogen): je nur Stufe I, nur aus Truhen (10 % pro Ort, hoechstens
# ein Buch pro Ort, das legt das Plugin). Die Wirkung rechnet das Plugin, die Verzauberung ist nur der Traeger.
def holy(name, item, slots):
    return {"anvil_cost": 8, "description": {"translate": f"enchantment.{NS}.{name}"},
            "max_cost": {"base": 50, "per_level_above_first": 0}, "max_level": 1,
            "min_cost": {"base": 25, "per_level_above_first": 0}, "slots": slots,
            "supported_items": item, "weight": 1}
wj(f"{NS}/enchantment/gabriels_protection.json", holy("gabriels_protection", "minecraft:shield", ["hand"]))
wj(f"{NS}/enchantment/beelzebubs_flies.json", holy("beelzebubs_flies", "minecraft:bow", ["mainhand"]))

wj(f"{NS}/tags/enchantment/exclusive_set/statue_slayer.json",
   {"values": [f"{NS}:bloodsucker", f"{NS}:demon_slayer"]})

# Feindliche Mobs (Bukkit: alles, was "Enemy" ist). Die Statuen sind Zombies und zaehlen mit.
HOSTILE = ["blaze", "bogged", "breeze", "cave_spider", "creaking", "creeper", "drowned", "elder_guardian", "ender_dragon",
           "enderman", "endermite", "evoker", "ghast", "giant", "guardian", "hoglin", "husk", "illusioner", "magma_cube",
           "parched", "phantom", "piglin", "piglin_brute", "pillager", "ravager", "shulker", "silverfish", "skeleton",
           "slime", "spider", "stray", "vex", "vindicator", "warden", "witch", "wither", "wither_skeleton", "zoglin",
           "zombie", "zombie_villager", "zombified_piglin"]
wj(f"{NS}/tags/entity_type/hostile.json", {"values": [f"minecraft:{n}" for n in HOSTILE]
                                           + [{"id": "minecraft:zombie_nautilus", "required": False}]})

# ====================================================================== Beute
# Format ab Minecraft 26.x: "modifier" (statt "functions") und "condition" (statt "conditions"),
# jeweils mit "type". Zahlen-Bereiche brauchen "type": "minecraft:uniform".
# Karten (Kirche <-> Altar) erzeugt das Plugin, weil 26.x Erkundungskarten nur noch fuer eigene Karten-Items kennt.
def uniform(lo, hi):
    return {"type": "minecraft:uniform", "min": lo, "max": hi}

def item(name, w, lo=1, hi=1, extra=None):
    e = {"type": "minecraft:item", "name": f"minecraft:{name}", "weight": w}
    mods = []
    if hi > 1:
        mods.append({"type": "minecraft:set_count", "count": uniform(lo, hi)})
    if extra:
        mods.append(extra)
    if mods:
        e["modifier"] = mods[0] if len(mods) == 1 else mods
    return e

# Ausruestung bekommt nur Vanilla-Verzauberungen, die auch sonst in Truhen vorkommen
# (sonst koennten Blutsauger/Daemonenschlaechter mit Stufe 4-5 auftauchen).
GEAR = {"type": "minecraft:enchant_randomly", "options": "#minecraft:on_random_loot"}

def book_pool(chance):
    """Hoechstens ein Buch pro Truhe: Blutsauger oder Daemonenschlaechter, Stufe 1 (haeufig) bis 3 (selten)."""
    entries = []
    for ench in ("bloodsucker", "demon_slayer"):
        for level, w in ((1, 6), (2, 3), (3, 1)):
            entries.append({"type": "minecraft:item", "name": "minecraft:book", "weight": w,
                            "modifier": {"type": "minecraft:set_enchantments", "enchantments": {f"{NS}:{ench}": level}}})
    return {"condition": {"type": "minecraft:random_chance", "chance": chance}, "entries": entries, "rolls": 1}

def share(entries, **percent):
    """0.99.6: Anteile in Prozent je Stapel festlegen (z. B. diamond=6), der Rest bleibt untereinander gleich verteilt."""
    rest = [e for e in entries if e["name"].split(":")[-1] not in percent]
    left, total = 1000 - 10 * sum(percent.values()), sum(e["weight"] for e in rest)
    for e in entries:
        n = e["name"].split(":")[-1]
        e["weight"] = round(10 * percent[n]) if n in percent else max(1, round(left * e["weight"] / total))
    return entries

# Netheritbarren und Upgrade-Vorlagen legt das Plugin dazu (balance.yml: loot.places.<ort>.netherite-*-chance)

def table(name, rolls, entries, *extra_pools):
    wj(f"{NS}/loot_table/chests/{name}.json", {"type": "minecraft:chest", "pools": [
        {"entries": entries, "rolls": rolls}, *extra_pools], "random_sequence": f"{NS}:chests/{name}"})

CHURCH = "ruined_chapel"
# Erdgeschoss (2 Truhen): bisherige Beute + goldene Aepfel, Diamanten. (+ Zerfallstrank 20 % vom Plugin)
table(CHURCH, uniform(3, 6), share([
    item("candle", 15, 1, 4), item("book", 12, 1, 3), item("gold_nugget", 12, 3, 12), item("bread", 10, 1, 3),
    item("glass_bottle", 8), item("gold_ingot", 5, 1, 3), item("golden_apple", 5), item("diamond", 3, 1, 2)], diamond=6, golden_apple=9),
    book_pool(0.20))
# 1. Keller, Gruft (3 Truhen): bisherige Beute + goldene Aepfel, Diamanten. (+ Zerfallstrank 20 % vom Plugin)
table(f"{CHURCH}_crypt", uniform(3, 6), share([
    item("bone", 20, 2, 8), item("candle", 12, 1, 4), item("gold_nugget", 12, 4, 16), item("gold_ingot", 8, 1, 4),
    item("emerald", 6, 1, 3), item("iron_sword", 4, extra=GEAR), item("golden_apple", 5), item("diamond", 4, 1, 2)], diamond=8, golden_apple=9),
    book_pool(0.20))
# 2. Keller, Katakomben (4 Truhen): bisherige Beute, mehr goldene Aepfel und Diamanten.
table(f"{CHURCH}_catacombs", uniform(3, 6), share([
    item("bone", 15, 3, 10), item("gold_ingot", 12, 2, 6), item("emerald", 10, 2, 5), item("diamond", 7, 1, 3),
    item("golden_apple", 7, 1, 2), item("iron_chestplate", 4, extra=GEAR)], diamond=15, golden_apple=15),
    book_pool(0.30))
# Gute Truhe bei den Statuen: + verzauberte goldene Aepfel. (0.99: ohne Witherskelett-Schaedel)
# (+ Karte zum Altar 50 %, Heilige Glocke 5 % vom Plugin)
table(f"{CHURCH}_treasure", uniform(5, 8), share([
    item("diamond", 12, 1, 4), item("gold_ingot", 10, 3, 8), item("emerald", 10, 3, 7), item("golden_apple", 8, 1, 2),
    item("enchanted_golden_apple", 4),
    item("diamond_sword", 3, extra=GEAR), item("diamond_chestplate", 2, extra=GEAR)], diamond=26, golden_apple=18),
    book_pool(0.70))
# Waldaltar: bescheiden wie bisher + goldene Aepfel, Diamanten. (+ Karte zur Kirche 40 %, Zerfallstrank 15 % vom Plugin)
table("forgotten_shrine", uniform(2, 5), share([
    item("candle", 14, 1, 3), item("gold_nugget", 14, 2, 9), item("bone", 12, 1, 5), item("amethyst_shard", 8, 1, 4),
    item("iron_ingot", 8, 1, 3), item("golden_carrot", 6, 1, 3), item("emerald", 5, 1, 2), item("golden_apple", 4),
    item("diamond", 3, 1, 2)], diamond=6, golden_apple=7),
    book_pool(0.25))

# Friedhof: 2-3 Truhen (Grab, Schuppen, Gruft). Obergrenzen ueber alle Truhen: 1 goldener Apfel, 1 Diamant (Plugin). Grabbeigaben: Knochen, Kerzen, Gold, etwas Eisen, selten Diamanten.
table("forgotten_graveyard", uniform(3, 6), share([
    item("bone", 16, 2, 6), item("candle", 12, 1, 3), item("gold_nugget", 12, 3, 10), item("rotten_flesh", 8, 1, 4),
    item("iron_ingot", 8, 1, 3), item("gold_ingot", 6, 1, 3), item("emerald", 5, 1, 3), item("golden_apple", 4),
    item("diamond", 2, 1, 2), item("music_disc_11", 1)], diamond=5, golden_apple=7),
    book_pool(0.25))

# Kloster (Phase 3, KO1-KO5). Oberirdisch 5 Truhen (Sakristei, Cellarium, Kueche, Scriptorium, Dormitorium):
# Vorraete, Schreibzeug, etwas Gold. (+ Zerfallstrank 20 %, Torkarte 10 % vom Plugin; Obergrenze 1 Apfel, 2 Diamanten)
MON = "forgotten_monastery"
table(MON, uniform(3, 6), share([
    item("bread", 14, 1, 4), item("candle", 12, 1, 4), item("book", 12, 1, 3), item("paper", 10, 2, 8),
    item("ink_sac", 8, 1, 3), item("feather", 8, 1, 4), item("gold_nugget", 10, 3, 12), item("honey_bottle", 6, 1, 2),
    item("gold_ingot", 5, 1, 3), item("experience_bottle", 5, 1, 3), item("golden_apple", 4), item("diamond", 3, 1, 2)], diamond=7, golden_apple=8),
    book_pool(0.30))
# Labyrinth: Truhen in Sackgassen (3 je Ebene, vom Plugin gesetzt). Lohn fuer den Umweg, wie die Katakomben der Kirche.
table(f"{MON}_maze", uniform(3, 6), share([
    item("bone", 14, 2, 8), item("gold_ingot", 12, 2, 6), item("emerald", 10, 2, 5), item("iron_ingot", 10, 2, 6),
    item("diamond", 6, 1, 3), item("golden_apple", 6, 1, 2), item("experience_bottle", 6, 2, 5),
    item("iron_chestplate", 3, extra=GEAR), item("diamond_pickaxe", 2, extra=GEAR)], diamond=16, golden_apple=14),
    book_pool(0.40))
# Bosshalle (hinter dem Sockel Michaels): die beste Truhe des Klosters. (+ Heilige Glocke 5 % vom Plugin)
table(f"{MON}_treasure", uniform(5, 9), share([
    item("diamond", 12, 2, 5), item("gold_ingot", 10, 4, 10), item("emerald", 10, 4, 8), item("golden_apple", 8, 1, 3),
    item("enchanted_golden_apple", 4), item("experience_bottle", 8, 3, 8), item("netherite_scrap", 2),
    item("diamond_sword", 3, extra=GEAR), item("diamond_helmet", 2, extra=GEAR), item("totem_of_undying", 1)], diamond=28, golden_apple=18),
    book_pool(0.80))

# 0.99: Faesser im Nether (Festung, Dorf, Kirche): meist wertloser Kram, oft fast leer. Keine Extras vom Plugin.
wj(f"{NS}/loot_table/chests/nether_barrel.json", {"type": "minecraft:chest", "pools": [
    {"rolls": uniform(1, 3), "entries": [
        {"type": "minecraft:empty", "weight": 22},
        item("bone", 18, 1, 4), item("rotten_flesh", 12, 1, 3), item("string", 8, 1, 3), item("stick", 8, 1, 4),
        item("coal", 6, 1, 3), item("charcoal", 4, 1, 2), item("bone_meal", 6, 1, 3), item("leather", 4, 1, 2),
        item("bowl", 3), item("glass_bottle", 3), item("gunpowder", 3, 1, 2), item("iron_nugget", 4, 1, 4),
        item("gold_nugget", 3, 1, 3), item("paper", 3, 1, 2), item("arrow", 3, 1, 5), item("bread", 2)]}],
    "random_sequence": f"{NS}:chests/nether_barrel"})

# 0.99.2: Faesser und einfache Truhen in den Zimmern des Klosters (Oberwelt): Alltagskram, nichts Besonderes, keine Extras
wj(f"{NS}/loot_table/chests/{MON}_barrel.json", {"type": "minecraft:chest", "pools": [
    {"rolls": uniform(1, 4), "entries": [
        {"type": "minecraft:empty", "weight": 10},
        item("candle", 16, 1, 4), item("white_candle", 8, 1, 3), item("wheat", 12, 2, 8), item("bread", 8, 1, 3),
        item("potato", 8, 1, 5), item("carrot", 6, 1, 4), item("beetroot_seeds", 5, 2, 6), item("wheat_seeds", 5, 2, 8),
        item("paper", 8, 1, 4), item("string", 6, 1, 4), item("stick", 6, 1, 4), item("bone_meal", 5, 1, 3),
        item("glass_bottle", 5, 1, 2), item("white_wool", 4, 1, 3), item("leather", 3, 1, 2), item("honey_bottle", 2),
        item("ink_sac", 3, 1, 2), item("feather", 4, 1, 3), item("bowl", 3, 1, 2)]}],
    "random_sequence": f"{NS}:chests/{MON}_barrel"})
wj(f"{NS}/loot_table/chests/{MON}_room.json", {"type": "minecraft:chest", "pools": [
    {"rolls": uniform(2, 5), "entries": [
        {"type": "minecraft:empty", "weight": 6},
        item("candle", 16, 1, 4), item("white_candle", 10, 1, 3), item("paper", 10, 1, 5), item("book", 8, 1, 2),
        item("feather", 6, 1, 3), item("ink_sac", 5, 1, 2), item("bread", 8, 1, 3), item("white_wool", 6, 1, 3),
        item("white_carpet", 4, 1, 2), item("string", 5, 1, 3), item("glass_bottle", 4, 1, 2), item("stick", 4, 1, 3),
        item("leather", 3, 1, 2), item("bowl", 3), item("apple", 4, 1, 2), item("flower_pot", 2), item("lantern", 1)]}],
    "random_sequence": f"{NS}:chests/{MON}_room"})

print("Beute, Verzauberungen und Tags geschrieben nach", DP)
