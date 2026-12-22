package dev.astravex.feature;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Finds out what has been put into an item. */
public final class ItemValue {
	private static final List<String> MASTER_STARS = List.of("FIRST", "SECOND", "THIRD", "FOURTH", "FIFTH");

	private ItemValue() {
	}

	/** @return market ids of everything added to the item, and how many */
	public static Map<String, Integer> upgrades(CompoundTag tag) {
		Map<String, Integer> found = new LinkedHashMap<>();
		// On a book the enchantment is the item itself.
		if (tag.getStringOr("id", "").equals("ENCHANTED_BOOK")) return found;
		add(found, "RECOMBOBULATOR_3000", tag.getIntOr("rarity_upgrades", 0));
		int books = tag.getIntOr("hot_potato_count", 0);
		add(found, "HOT_POTATO_BOOK", Math.min(books, 10));
		add(found, "FUMING_POTATO_BOOK", books - 10);
		add(found, "THE_ART_OF_WAR", tag.getIntOr("art_of_war_count", 0));
		add(found, "THE_ART_OF_PEACE", tag.getIntOr("artOfPeaceApplied", 0));
		add(found, "FARMING_FOR_DUMMIES", tag.getIntOr("farming_for_dummies_count", 0));
		add(found, "WOOD_SINGULARITY", tag.getIntOr("wood_singularity_count", 0));
		for (int star = 6; star <= Math.min(10, tag.getIntOr("upgrade_level", 0)); star++) add(found, MASTER_STARS.get(star - 6) + "_MASTER_STAR", 1);
		ListTag scrolls = tag.getListOrEmpty("ability_scroll");
		for (int i = 0; i < scrolls.size(); i++) add(found, scrolls.getStringOr(i, ""), 1);
		CompoundTag enchantments = tag.getCompoundOrEmpty("enchantments");
		for (String name : enchantments.keySet()) add(found, "ENCHANTMENT_" + name.toUpperCase(Locale.ROOT) + "_" + enchantments.getIntOr(name, 1), 1);
		CompoundTag gems = tag.getCompoundOrEmpty("gems");
		for (String slot : gems.keySet()) {
			if (!slot.matches("[A-Z]+_\\d+")) continue;
			String quality = gems.getStringOr(slot, gems.getCompoundOrEmpty(slot).getStringOr("quality", ""));
			// Slots like COMBAT_0 take several kinds and name theirs next to them.
			String kind = gems.getStringOr(slot + "_gem", slot.substring(0, slot.lastIndexOf('_')));
			if (!quality.isEmpty()) add(found, quality + "_" + kind + "_GEM", 1);
		}
		return found;
	}

	private static void add(Map<String, Integer> found, String id, int count) {
		if (count > 0 && !id.isEmpty()) found.merge(id, count, Integer::sum);
	}
}
