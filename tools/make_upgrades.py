"""Puts what can be added to items, dye colors and helmet skins into the mod's upgrades.json.
Usage: python -I make_upgrades.py <items.json from api.hypixel.net/v2/resources/skyblock/items>
       <NotEnoughUpdates data repository> <output>"""
import base64, glob, json, re, sys

load = lambda path: json.load(open(path, encoding="utf8"))
plain = lambda text: re.sub("§.", "", text)
fix = lambda id: id.replace(":", "-")
items, repo = load(sys.argv[1])["items"], sys.argv[2]
enchants, dyes = load(repo + "/constants/enchants.json"), load(repo + "/constants/dyes.json")
KINDS = {"FISHING_ROD": ["FISHING ROD"], "FARMING_TOOL": ["FARMING_TOOL", "FARMING TOOL"], "SPADE": ["SHOVEL"]}
# Another name for the same one, and one that no longer exists.
SKIP = {"ultimate_duplex"}
WEARABLE = {"HELMET", "CHESTPLATE", "LEGGINGS", "BOOTS"}

def cost(part):
    if part["type"] == "ESSENCE": return ["ESSENCE_" + part["essence_type"], part["amount"]]
    if part["type"] == "COINS": return ["COINS", part["coins"]]
    return [fix(part["item_id"]), part.get("amount", 1)]

out = {"enchants": {}, "pools": [[one.lower() for one in pool] for pool in enchants["enchant_pools"]], "levels": {}, "items": {}, "dyes": {}, "skins": {}}
helmets = set()
for item in items:
    kind = item.get("category")
    if kind == "HELMET": helmets.add(plain(item["name"]))
    known = [name.lower() for key in KINDS.get(kind, [kind]) for name in enchants["enchants"].get(key, []) if name not in SKIP]
    if not known and kind not in WEARABLE: continue
    out["enchants"][kind] = list(dict.fromkeys(known))
    row = {"c": kind}
    if item.get("dungeon_item") or item.get("dungeon_item_conversion_cost"): row["d"] = 1
    if item.get("upgrade_costs"): row["s"] = [[cost(part) for part in (star if isinstance(star, list) else [star])] for star in item["upgrade_costs"]]
    if item.get("gemstone_slots"): row["g"] = [[slot["slot_type"], *[cost(part) for part in slot.get("costs", [])]] for slot in item["gemstone_slots"]]
    out["items"][fix(item["id"])] = row
used = {name for names in out["enchants"].values() for name in names}
out["levels"] = {name.lower(): len(steps) for name, steps in enchants["enchants_xp_cost"].items() if name.lower() in used}

for id, color in dyes["static"].items(): out["dyes"][id] = [int(color.lstrip("#"), 16)]
# Eight steps are enough to show how a moving one changes.
for id, colors in dyes["animated"].items(): out["dyes"][id] = [int(colors[i * len(colors) // 8].lstrip("#"), 16) for i in range(8)]

for path in sorted(glob.glob(repo + "/items/*.json")):
    item = load(path)
    lore = " ".join(map(plain, item.get("lore", [])))
    target = re.search(r"can be applied to (.+?)\.", lore)
    if "Item skins give" not in lore or "skull" not in item["itemid"] or not target: continue
    if not any(name in target[1] for name in helmets): continue
    value = re.search(r'Value:"([^"]+)"', item["nbttag"])
    if not value: continue
    picture = re.search(r"/texture/(\w+)", base64.b64decode(value[1] + "==").decode("utf8", "replace"))
    if picture: out["skins"][fix(item["internalname"])] = [plain(item["displayname"]), picture[1], re.sub(r"[^\x20-\x7e]", "", target[1]).split(" and ")[0].strip()]
json.dump(out, open(sys.argv[3], "w", encoding="utf8", newline="\n"), separators=(",", ":"), ensure_ascii=False)
print({key: len(value) for key, value in out.items()})
