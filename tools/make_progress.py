"""Puts collections, skills, accessories and the museum into the mod's progress.json.
Usage: python -I make_progress.py <collections.json> <skills.json> <items.json, all three from api.hypixel.net/v2/resources/skyblock>
       <museum.json> <misc.json, both from the NotEnoughUpdates data repository> <output>"""
import json, re, sys

load = lambda path: json.load(open(path, encoding="utf8"))
collections, skills, items, museum, misc = map(load, sys.argv[1:6])
TIERS = ["COMMON", "UNCOMMON", "RARE", "EPIC", "LEGENDARY", "MYTHIC", "DIVINE", "SPECIAL", "VERY_SPECIAL"]
fix = lambda id: id.replace(":", "-")
out = {"collections": {}, "skills": {}, "accessories": {}, "museum": {}}

for category in collections["collections"].values():
    for id, item in category["items"].items():
        out["collections"][fix(id)] = {"n": item["name"], "c": category["name"], "t": [tier["amountRequired"] for tier in item["tiers"]]}

for skill in skills["skills"].values():
    out["skills"][skill["name"]] = [int(level["totalExpRequired"]) for level in skill["levels"]]

by_id = {item["id"]: item for item in items["items"]}
ignored = set(misc["ignored_talisman"])
for id, item in by_id.items():
    if item.get("category") != "ACCESSORY" or id in ignored: continue
    if item.get("origin") == "RIFT" and not item.get("rift_transferrable"): continue
    row = {"t": TIERS.index(item["tier"]) if item.get("tier") in TIERS else 0}
    better = [fix(other) for other in misc["talisman_upgrades"].get(id, []) if other in by_id and other not in ignored]
    if better: row["u"] = better
    if item.get("soulbound"): row["s"] = 1
    out["accessories"][fix(id)] = row

for category, ids in museum["items"].items():
    for id in ids:
        if id not in museum["itemToXp"]: continue
        row = {"x": museum["itemToXp"][id], "c": category}
        if id in museum["children"]: row["b"] = museum["children"][id]
        if id in museum["sets_to_items"]: row["i"] = museum["sets_to_items"][id]
        out["museum"][id] = row
json.dump(out, open(sys.argv[6], "w", encoding="utf8"), separators=(",", ":"), ensure_ascii=False)
print({key: len(value) for key, value in out.items()})
