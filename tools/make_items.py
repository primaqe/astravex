"""Turns Hypixel's public item list into the mod's items.json.
Usage: python -I make_items.py <items.json from api.hypixel.net/v2/resources/skyblock/items> <Minecraft client jar> <output>"""
import base64, json, re, sys, zipfile

source, jar, out = sys.argv[1:4]
known = {n[len("assets/minecraft/items/"):-5] for n in zipfile.ZipFile(jar).namelist() if n.startswith("assets/minecraft/items/")}
COLORS = ["white", "orange", "magenta", "light_blue", "yellow", "lime", "pink", "gray", "light_gray", "cyan", "purple", "blue", "brown", "green", "red", "black"]
DYES = ["ink_sac", "red_dye", "green_dye", "cocoa_beans", "lapis_lazuli", "purple_dye", "cyan_dye", "light_gray_dye", "gray_dye", "pink_dye", "lime_dye", "yellow_dye", "light_blue_dye", "magenta_dye", "orange_dye", "bone_meal"]
WOODS = ["oak", "spruce", "birch", "jungle", "acacia", "dark_oak"]
FIXED = {"skull_item": "player_head", "sulphur": "gunpowder", "seeds": "wheat_seeds", "raw_beef": "beef", "raw_chicken": "chicken", "raw_fish": "cod",
         "cooked_fish": "cooked_cod", "pork": "porkchop", "grilled_pork": "cooked_porkchop", "carrot_item": "carrot", "potato_item": "potato", "melon": "melon_slice",
         "speckled_melon": "glistering_melon_slice", "melon_block": "melon", "nether_stalk": "nether_wart", "sugar_cane": "sugar_cane", "slime_ball": "slime_ball",
         "snow_ball": "snowball", "eye_of_ender": "ender_eye", "exp_bottle": "experience_bottle", "book_and_quill": "writable_book", "empty_map": "map", "map": "filled_map",
         "fireball": "fire_charge", "firework": "firework_rocket", "firework_charge": "firework_star", "watch": "clock", "leash": "lead", "carrot_stick": "carrot_on_a_stick",
         "workbench": "crafting_table", "enchantment_table": "enchanting_table", "ender_stone": "end_stone", "ender_portal_frame": "end_portal_frame", "nether_brick": "nether_bricks",
         "nether_brick_item": "nether_brick", "clay_brick": "brick", "brick": "bricks", "hard_clay": "terracotta", "red_rose": "poppy", "yellow_flower": "dandelion", "web": "cobweb",
         "water_lily": "lily_pad", "redstone_comparator": "comparator", "diode": "repeater", "piston_base": "piston", "piston_sticky_base": "sticky_piston", "iron_fence": "iron_bars",
         "thin_glass": "glass_pane", "mycel": "mycelium", "wood_plate": "oak_pressure_plate", "stone_plate": "stone_pressure_plate", "redstone_torch_on": "redstone_torch",
         "redstone_lamp_off": "redstone_lamp", "quartz_ore": "nether_quartz_ore", "mob_spawner": "spawner", "monster_egg": "ghast_spawn_egg", "long_grass": "short_grass",
         "deadbush": "dead_bush", "sapling": "oak_sapling", "boat": "oak_boat", "fence": "oak_fence", "fence_gate": "oak_fence_gate", "wood_door": "oak_door", "sign": "oak_sign",
         "trap_door": "oak_trapdoor", "wood_button": "oak_button", "wood_stairs": "oak_stairs", "cobble_wall": "cobblestone_wall", "smooth_brick": "stone_bricks", "step": "smooth_stone_slab",
         "wood_step": "oak_slab", "snow_block": "snow_block", "snow": "snow", "storage_minecart": "chest_minecart", "powered_rail": "powered_rail", "rails": "rail", "bed": "red_bed",
         "banner": "white_banner", "mushroom_soup": "mushroom_stew", "note_block": "note_block", "huge_mushroom_1": "brown_mushroom_block", "huge_mushroom_2": "red_mushroom_block",
         "flower_pot_item": "flower_pot", "brewing_stand_item": "brewing_stand", "cauldron_item": "cauldron", "lever": "lever", "trapped_chest": "trapped_chest", "double_plant": "sunflower",
         "redstone_block": "redstone_block", "iron_plate": "heavy_weighted_pressure_plate", "gold_plate": "light_weighted_pressure_plate", "command": "command_block", "explosive_minecart": "tnt_minecart"}


def modern(material, data):
    m = material.lower().split(":")[-1]
    data = int(data or 0)
    if m == "ink_sack": return DYES[data % 16]
    if m == "skull_item" and data != 3: return ["skeleton_skull", "wither_skeleton_skull", "zombie_head", "player_head", "creeper_head"][data % 5]
    if m in ("log", "wood", "leaves", "sapling"): return WOODS[data % 4] + {"log": "_log", "wood": "_planks", "leaves": "_leaves", "sapling": "_sapling"}[m]
    if m in ("log_2", "leaves_2"): return WOODS[4 + data % 2] + ("_log" if m == "log_2" else "_leaves")
    for old, new in (("stained_glass_pane", "stained_glass_pane"), ("stained_glass", "stained_glass"), ("stained_clay", "terracotta"), ("wool", "wool"), ("carpet", "carpet"), ("banner", "banner"), ("bed", "bed")):
        if m == old: return (COLORS[15 - data % 16] if m == "banner" else COLORS[data % 16]) + "_" + new
    if m == "raw_fish": return ["cod", "salmon", "tropical_fish", "pufferfish"][data % 4]
    if m in FIXED: return FIXED[m]
    if m.startswith("record_") or m in ("gold_record", "green_record"): return {"gold_record": "music_disc_13", "green_record": "music_disc_cat"}.get(m, "music_disc_mall")
    m = re.sub("^gold_(?=sword|axe|pickaxe|spade|hoe|helmet|chestplate|leggings|boots|barding)", "golden_", m)
    m = re.sub("^wood_(?=sword|axe|pickaxe|spade|hoe)", "wooden_", m)
    return m.replace("_spade", "_shovel").replace("_barding", "_horse_armor")


TIERS = ["COMMON", "UNCOMMON", "RARE", "EPIC", "LEGENDARY", "MYTHIC", "DIVINE", "SPECIAL", "VERY_SPECIAL"]
rows, unknown = [], {}
for item in json.load(open(source, encoding="utf8"))["items"]:
    material = modern(item["material"], item.get("durability"))
    if material not in known:
        unknown[material] = unknown.get(material, 0) + 1
        material = "paper"
    name = re.sub("§.|%%[a-z_]+%%", "", item["name"]).strip()
    row = {"i": item["id"].replace(":", "-"), "n": name, "m": material}
    if item.get("tier") in TIERS[1:]: row["t"] = TIERS.index(item["tier"])
    if item.get("npc_sell_price"): row["p"] = item["npc_sell_price"]
    if item.get("item_model"): row["o"] = item["item_model"]
    skin = item.get("skin")
    if material == "player_head" and skin:
        value = skin["value"] if isinstance(skin, dict) else skin
        found = re.search(r"/texture/([0-9a-f]+)", base64.b64decode(value + "==").decode("utf8", "ignore"))
        if found: row["s"] = found.group(1)
    if item.get("color"):
        r, g, b = map(int, item["color"].split(","))
        row["c"] = r << 16 | g << 8 | b
    if item.get("glowing"): row["g"] = True
    rows.append(row)
# Used in recipes, but missing in the official list.
rows += [{"i": "INK_SACK-15", "n": "Bone Meal", "m": "bone_meal"}, {"i": "COAL-1", "n": "Charcoal", "m": "charcoal"}]
with open(out, "w", encoding="utf8", newline="\n") as f:
    f.write("[\n" + ",\n".join(json.dumps(r, ensure_ascii=False, separators=(",", ":")) for r in rows) + "\n]\n")
print(len(rows), "items,", sum(unknown.values()), "without a known picture:", dict(sorted(unknown.items(), key=lambda e: -e[1])[:25]))
