package dev.astravex.extra;

import dev.astravex.Style;
import org.junit.jupiter.api.Test;

import java.util.LinkedHashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class BoxesTest {
	@Test
	void onlyTheOwnWorldIsSeenThrough() {
		assertTrue(Boxes.through(true, true, false));
		assertFalse(Boxes.through(true, false, false), "a server");
		assertFalse(Boxes.through(true, true, true), "a world others can join");
		assertFalse(Boxes.through(false, true, false), "switched off");
	}

	@Test
	void ticksComeAndGo() {
		Map<String, Integer> ticked = new LinkedHashMap<>();
		assertTrue(Boxes.toggle(ticked, "minecraft:cow"));
		int first = ticked.get("minecraft:cow");
		Boxes.nextColor(ticked, "minecraft:cow");
		assertNotEquals(first, ticked.get("minecraft:cow"));
		for (int i = 1; i < Boxes.COLORS.size(); i++) Boxes.nextColor(ticked, "minecraft:cow");
		assertEquals(first, ticked.get("minecraft:cow"));
		assertFalse(Boxes.toggle(ticked, "minecraft:cow"));
		assertTrue(ticked.isEmpty());
	}

	@Test
	void ownTicksGoBeforeOres() {
		Style.Boxes style = new Style.Boxes();
		style.picked.put("minecraft:chest", 1);
		assertEquals(Map.of("minecraft:chest", 1), Boxes.colors(style), "the ores are off at first");
		style.blocks.on = true;
		Map<String, Integer> all = Boxes.colors(style);
		assertEquals(0x5EEAD4, all.get("minecraft:deepslate_diamond_ore"));
		assertTrue(all.keySet().containsAll(java.util.List.of("minecraft:ancient_debris", "minecraft:nether_gold_ore", "minecraft:lapis_ore", "minecraft:gold_block")));
		style.picked.put("minecraft:diamond_ore", 2);
		style.ores.get("Coal").on = false;
		style.ores.get("Iron").color = 3;
		all = Boxes.colors(style);
		assertEquals(2, all.get("minecraft:diamond_ore"));
		assertEquals(3, all.get("minecraft:deepslate_iron_ore"));
		assertFalse(all.containsKey("minecraft:coal_ore"));
		style.chosenBlocks = false;
		assertEquals(0x5EEAD4, Boxes.colors(style).get("minecraft:diamond_ore"));
	}

	@Test
	void opacityBecomesPartOfTheColor() {
		Style.Group group = new Style.Group();
		group.opacity = 0.5f;
		group.fill = 0;
		assertEquals(0x80123456, Boxes.line(group, 0x123456));
		assertEquals(0x00123456, Boxes.fill(group, 0x123456));
	}

	@Test
	void namesNeedOnlyAPart() {
		Map<String, Integer> names = Map.of("zealot", 7);
		assertEquals(7, Boxes.named(names, "[Lv55] Zealot 13,000/13,000❤"));
		assertNull(Boxes.named(names, "[Lv42] Enderman"));
	}
}
