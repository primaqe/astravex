"""Turns the NotEnoughUpdates item repository into the recipes.json of the mod.

Usage: python -I make_recipes.py <folder of the repository> <items.json of the mod> <recipes.json to write>
The repository is https://github.com/NotEnoughUpdates/NotEnoughUpdates-REPO (MIT License, see LICENSE-recipe-data.txt).
A recipe without ingredients is something an NPC sells for coins.
"""
import collections, glob, json, os, re, sys

repo, items, out = sys.argv[1:4]
known = {row["i"] for row in json.load(open(items, encoding="utf8"))}
TIERS = ["COMMON", "UNCOMMON", "RARE", "EPIC", "LEGENDARY", "MYTHIC"]
pets = set(json.load(open(repo + "/constants/pets.json", encoding="utf8"))["pet_rarity_offset"]) | set(json.load(open(repo + "/constants/petnums.json", encoding="utf8")))
SLOTS = [a + b for a in "ABC" for b in "123"]


def market_id(name):
    if ";" not in name: return name
    base, level = name.rsplit(";", 1)
    if base in pets: return f"PET-{base}-{TIERS[int(level)]}" if int(level) < len(TIERS) else None
    return f"ENCHANTMENT_{base}_{level}"


def stack(text):
    name, _, count = text.partition(":")
    return market_id(name), float(count or 1)


def number(value):
    return int(value) if value == int(value) else value


result = collections.defaultdict(list)
skipped = collections.Counter()
for path in sorted(glob.glob(repo + "/items/*.json")):
    item = json.load(open(path, encoding="utf8"))
    recipes = list(item.get("recipes", []))
    if "recipe" in item: recipes.append({**item["recipe"], "type": "crafting"})
    for recipe in recipes:
        kind = recipe.get("type")
        if kind == "crafting": parts = [recipe[s] for s in SLOTS if recipe.get(s)]
        elif kind == "forge": parts = recipe["inputs"]
        elif kind == "npc_shop" and all(c.startswith("SKYBLOCK_COIN") for c in recipe["cost"]): parts = recipe["cost"]
        else: continue
        if kind == "npc_shop":
            made, count = stack(recipe["result"])
        else:
            made, count = market_id(recipe.get("overrideOutputId") or item["internalname"]), float(recipe.get("count") or 1)
        inputs, coins = collections.Counter(), 0
        for part in parts:
            name, amount = stack(part)
            if name == "SKYBLOCK_COIN": coins += amount
            else: inputs[name] += amount
        if made is None or None in inputs or not (made in known or re.match("PET-|ENCHANTMENT_", made)) or not (inputs or coins) or any(v != int(v) for v in inputs.values()):
            skipped[made] += 1
            continue
        row = {"n": number(count)}
        if kind == "forge": row["s"] = int(recipe.get("duration") or 0)
        if coins: row["c"] = number(coins)
        row["in"] = {k: int(v) for k, v in inputs.items()}
        if row not in result[made]: result[made].append(row)
with open(out, "w", encoding="utf8", newline="\n") as f:
    f.write("{\n" + ",\n".join(json.dumps(k) + ":" + json.dumps(v, separators=(",", ":")) for k, v in sorted(result.items())) + "\n}\n")
print(len(result), "items,", sum(map(len, result.values())), "recipes, skipped", len(skipped), list(skipped)[:40])
