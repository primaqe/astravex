package dev.astravex.feature;

import dev.astravex.game.Catalog;
import dev.astravex.game.Market;
import dev.astravex.game.Tables;
import dev.astravex.game.Text;
import dev.astravex.game.Upgrades;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/** What can still be added to an item, the cheapest first. */
public final class FinishItem {
	private static final Set<String> ARMOR = Set.of("HELMET", "CHESTPLATE", "LEGGINGS", "BOOTS");
	private static final Set<String> WEAPONS = Set.of("SWORD", "LONGSWORD", "BOW");
	private static final List<String> MASTER_STARS = List.of("FIRST", "SECOND", "THIRD", "FOURTH", "FIFTH");
	/** Slots that take several kinds, with one that fits. */
	private static final Map<String, String> MIXED = Map.of("COMBAT", "JASPER", "DEFENSIVE", "RUBY", "MINING", "JADE", "UNIVERSAL", "JASPER");
	private static final List<String> QUALITIES = List.of("ROUGH", "FLAWED", "FINE", "FLAWLESS", "PERFECT");
	private static final String COINS = "COINS";
	private static final Set<String> NECRON_BLADES = Set.of("NECRON_BLADE", "HYPERION", "VALKYRIE", "SCYLLA", "ASTRAEA");
	private static final List<String> SCROLLS = List.of("IMPLOSION_SCROLL", "WITHER_SHIELD_SCROLL", "SHADOW_WARP_SCROLL");
	private static final List<String> OMELETTES = List.of("GOBLIN_OMELETTE", "GOBLIN_OMELETTE_SPICY", "GOBLIN_OMELETTE_PESTO", "GOBLIN_OMELETTE_SUNNY_SIDE", "GOBLIN_OMELETTE_BLUE_CHEESE");
	private static final String ENRICHMENT = "TALISMAN_ENRICHMENT_";
	private static final int LEGENDARY = 4;
	private static final int MYTHIC = 5;

	/** One more level than any book has. */
	private record Beyond(String enchantment, int level, String item) {
	}

	private static final List<Beyond> BEYOND = List.of(new Beyond("ender_slayer", 7, "ENDSTONE_IDOL"), new Beyond("scavenger", 6, "GOLDEN_BOUNTY"), new Beyond("frail", 7, "SEVERED_PINCER"));

	/** @param parts what has to be bought @param cost NaN if something of it is not for sale */
	public record Step(String name, String text, Map<String, Long> parts, double cost) {
		/** @return the item to show */
		public String id() {
			return parts.keySet().stream().filter(part -> !part.equals(COINS)).findFirst().orElse(null);
		}

		/** @return what belongs on the shopping list */
		public Map<String, Long> shopping() {
			Map<String, Long> items = new java.util.LinkedHashMap<>(parts);
			items.remove(COINS);
			return items;
		}
	}

	private final Upgrades upgrades;
	private final Tables tables;
	private final Market market;
	private final CraftPlanner planner;
	private final Catalog catalog;

	public FinishItem(Upgrades upgrades, Tables tables, Market market, CraftPlanner planner, Catalog catalog) {
		this.upgrades = upgrades;
		this.tables = tables;
		this.market = market;
		this.planner = planner;
		this.catalog = catalog;
	}

	public boolean knows(CompoundTag tag) {
		return upgrades.items.containsKey(id(tag)) || tables.accessories.containsKey(id(tag));
	}

	private static String id(CompoundTag tag) {
		return tag.getStringOr("id", "").replace(':', '-');
	}

	private double cost(Map<String, Long> parts) {
		double sum = 0;
		for (Map.Entry<String, Long> part : parts.entrySet()) sum += part.getKey().equals(COINS) ? part.getValue() : planner.price(part.getKey()) * part.getValue();
		return sum;
	}

	private void add(List<Step> steps, String name, String text, Map<String, Long> parts) {
		steps.add(new Step(name, text, parts, cost(parts)));
	}

	public List<Step> steps(CompoundTag tag) {
		Upgrades.Item item = upgrades.items.get(id(tag));
		List<Step> steps = new ArrayList<>();
		if (item == null) {
			accessory(steps, tag);
			sort(steps);
			return steps;
		}
		boolean armor = ARMOR.contains(item.c());
		if (tag.getIntOr("rarity_upgrades", 0) == 0) add(steps, "Recombobulator 3000", "One rarity higher", Map.of("RECOMBOBULATOR_3000", 1L));
		if (armor || WEAPONS.contains(item.c())) {
			int books = tag.getIntOr("hot_potato_count", 0);
			if (books < 10) add(steps, 10 - books + "x Hot Potato Book", books + " of 10 used", Map.of("HOT_POTATO_BOOK", 10L - books));
			int fuming = Math.max(0, books - 10);
			if (fuming < 5) add(steps, 5 - fuming + "x Fuming Potato Book", fuming + " of 5 used, after the hot ones", Map.of("FUMING_POTATO_BOOK", 5L - fuming));
		}
		if (armor && tag.getIntOr("artOfPeaceApplied", 0) == 0) add(steps, "The Art of Peace", "More health", Map.of("THE_ART_OF_PEACE", 1L));
		if ((item.c().equals("SWORD") || item.c().equals("LONGSWORD")) && tag.getIntOr("art_of_war_count", 0) == 0) add(steps, "The Art of War", "More strength", Map.of("THE_ART_OF_WAR", 1L));
		enchantments(steps, item, tag.getCompoundOrEmpty("enchantments"));
		stars(steps, item, tag);
		gems(steps, item, tag.getCompoundOrEmpty("gems"));
		special(steps, item, tag);
		sort(steps);
		return steps;
	}

	private static void sort(List<Step> steps) {
		steps.sort(Comparator.comparing((Step step) -> Double.isNaN(step.cost)).thenComparingDouble(Step::cost));
	}

	private void accessory(List<Step> steps, CompoundTag tag) {
		Tables.Accessory accessory = tables.accessories.get(id(tag));
		if (accessory == null) return;
		boolean better = tag.getIntOr("rarity_upgrades", 0) > 0;
		if (!better) add(steps, "Recombobulator 3000", "One rarity higher", Map.of("RECOMBOBULATOR_3000", 1L));
		int tier = accessory.t() + (better ? 1 : 0);
		if (tier < LEGENDARY || tier > MYTHIC || !tag.getStringOr("talisman_enrichment", "").isEmpty()) return;
		cheapest(catalog.items().stream().map(Catalog.Item::id).filter(id -> id.startsWith(ENRICHMENT) && !id.endsWith("_SWAPPER")).toList())
				.ifPresent(id -> add(steps, catalog.name(id), "The cheapest enrichment, only one fits", Map.of(id, 1L)));
	}

	private Optional<String> cheapest(List<String> ids) {
		return ids.stream().filter(id -> market.of(id) != null).min(Comparator.comparingDouble(planner::price));
	}

	/** Some books and parts can be used several times. */
	private void several(List<Step> steps, String id, int used, int most) {
		if (used < most) add(steps, (most - used > 1 ? most - used + "x " : "") + catalog.name(id), used + " of " + most + " used", Map.of(id, (long) most - used));
	}

	/** What only fits on a few items. */
	private void special(List<Step> steps, Upgrades.Item item, CompoundTag tag) {
		String id = id(tag);
		String kind = item.c();
		CompoundTag enchantments = tag.getCompoundOrEmpty("enchantments");
		if (NECRON_BLADES.contains(id)) {
			ListTag list = tag.getListOrEmpty("ability_scroll");
			Set<String> scrolls = new HashSet<>();
			for (int i = 0; i < list.size(); i++) scrolls.add(list.getStringOr(i, ""));
			for (String scroll : SCROLLS) {
				if (!scrolls.contains(scroll)) add(steps, catalog.name(scroll), "All three together make Wither Impact", Map.of(scroll, 1L));
			}
		}
		if (id.equals("ASPECT_OF_THE_END") || id.equals("ASPECT_OF_THE_VOID")) several(steps, "TRANSMISSION_TUNER", tag.getIntOr("tuned_transmission", 0), 4);
		if (id.equals("ASPECT_OF_THE_VOID") && tag.getIntOr("ethermerge", 0) == 0) add(steps, "Etherwarp", "A merger and a conduit", Map.of("ETHERWARP_MERGER", 1L, "ETHERWARP_CONDUIT", 1L));
		if (kind.equals("AXE")) several(steps, "WOOD_SINGULARITY", tag.getIntOr("wood_singularity_count", 0), 1);
		if (kind.equals("FARMING_TOOL")) {
			several(steps, "FARMING_FOR_DUMMIES", tag.getIntOr("farming_for_dummies_count", 0), 5);
			several(steps, "OVERCLOCKER_3000", tag.getIntOr("levelable_overclocks", 0), 10);
		}
		if (kind.equals("DRILL") || kind.equals("PICKAXE")) {
			int efficiency = Math.max(5, enchantments.getIntOr("efficiency", 0));
			if (efficiency < 10) add(steps, (efficiency < 9 ? 10 - efficiency + "x " : "") + catalog.name("SIL_EX"), "Efficiency " + efficiency + " to 10", Map.of("SIL_EX", 10L - efficiency));
		}
		if (kind.equals("DRILL") || id.matches("DIVAN_(HELMET|CHESTPLATE|LEGGINGS|BOOTS)")) several(steps, "DIVAN_POWDER_COATING", tag.getIntOr("divan_powder_coating", 0), 1);
		if (kind.equals("DRILL")) {
			several(steps, "POLARVOID_BOOK", tag.getIntOr("polarvoid", 0), 5);
			part(steps, "AMBER_POLISHED_DRILL_ENGINE", tag.getStringOr("drill_part_engine", ""));
			part(steps, "PERFECTLY_CUT_FUEL_TANK", tag.getStringOr("drill_part_fuel_tank", ""));
			if (tag.getStringOr("drill_part_upgrade_module", "").isEmpty()) {
				cheapest(OMELETTES).ifPresent(module -> add(steps, catalog.name(module), "The cheapest module, only one fits", Map.of(module, 1L)));
			}
		}
		if (WEAPONS.contains(kind) && !tag.contains("stats_book")) add(steps, catalog.name("BOOK_OF_STATS"), "Counts your kills", Map.of("BOOK_OF_STATS", 1L));
		List<String> fitting = upgrades.enchants.getOrDefault(kind, List.of());
		for (Beyond beyond : BEYOND) {
			if (!fitting.contains(beyond.enchantment) || enchantments.getIntOr(beyond.enchantment, 0) >= beyond.level || best(beyond.enchantment) >= beyond.level) continue;
			if (enchantments.keySet().stream().anyMatch(other -> !other.equalsIgnoreCase(beyond.enchantment) && clash(beyond.enchantment, other.toLowerCase(Locale.ROOT)))) continue;
			add(steps, catalog.name(beyond.item), Text.title(beyond.enchantment) + " " + beyond.level + ", needs " + (beyond.level - 1) + " first", Map.of(beyond.item, 1L));
		}
	}

	/** @param now the part in the drill, in small letters */
	private void part(List<Step> steps, String best, String now) {
		if (!now.equalsIgnoreCase(best)) add(steps, catalog.name(best), now.isEmpty() ? "Nothing in this slot yet" : "Now " + catalog.name(now.toUpperCase(Locale.ROOT)), Map.of(best, 1L));
	}

	/** @return the best level somebody sells, 0 for none */
	private int best(String enchantment) {
		int most = upgrades.levels.getOrDefault(enchantment, 10);
		for (int level = most; level > 0; level--) {
			if (market.of(book(enchantment, level)) != null) return level;
		}
		return 0;
	}

	private static String book(String enchantment, int level) {
		return "ENCHANTMENT_" + enchantment.toUpperCase(Locale.ROOT) + "_" + level;
	}

	/** @return whether an item can't have both */
	private boolean clash(String a, String b) {
		return upgrades.pools.stream().anyMatch(pool -> pool.contains(a) && pool.contains(b));
	}

	private void enchantments(List<Step> steps, Upgrades.Item item, CompoundTag there) {
		Set<String> have = new HashSet<>();
		for (String name : there.keySet()) have.add(name.toLowerCase(Locale.ROOT));
		Set<String> chosen = new HashSet<>();
		String ultimate = null;
		double cheapest = Double.POSITIVE_INFINITY;
		for (String name : upgrades.enchants.getOrDefault(item.c(), List.of())) {
			int best = best(name);
			if (best == 0) continue;
			int now = there.keySet().stream().filter(name::equalsIgnoreCase).mapToInt(key -> there.getIntOr(key, 0)).findFirst().orElse(0);
			if (now > 0) {
				if (now < best) enchantment(steps, name, best, "You have level " + now);
				continue;
			}
			if (have.stream().anyMatch(other -> clash(name, other))) continue;
			if (name.startsWith("ultimate_")) {
				// This one would throw out most of the others.
				double price = market.of(book(name, best)).buy();
				if (name.equals("ultimate_one_for_all") || price >= cheapest) continue;
				cheapest = price;
				ultimate = name;
				continue;
			}
			if (chosen.stream().anyMatch(other -> clash(name, other))) continue;
			chosen.add(name);
			List<String> others = upgrades.pools.stream().filter(pool -> pool.contains(name) && !pool.contains("ultimate_one_for_all")).flatMap(List::stream)
					.filter(other -> !other.equals(name)).map(Text::title).distinct().limit(3).toList();
			enchantment(steps, name, best, others.isEmpty() ? "Missing" : "Or " + String.join(", ", others));
		}
		if (ultimate != null) enchantment(steps, ultimate, best(ultimate), "The cheapest ultimate, only one fits");
	}

	private void enchantment(List<Step> steps, String name, int level, String text) {
		String id = book(name, level);
		add(steps, catalog.byId(id) == null ? Text.title(name) + " " + level : catalog.name(id), text, Map.of(id, 1L));
	}

	private void stars(List<Step> steps, Upgrades.Item item, CompoundTag tag) {
		int stars = Math.max(tag.getIntOr("upgrade_level", 0), tag.getIntOr("dungeon_item_level", 0));
		// Other items first have to be made fit for dungeons, which not everybody wants.
		boolean dungeon = tag.getIntOr("dungeon_item", 0) == 1;
		List<Map<String, Long>> costs = item.stars();
		if (item.d() == 1 && !dungeon && stars == 0) return;
		for (int star = stars; star < costs.size(); star++) add(steps, "Star " + (star + 1), "Upgrade it with essence", costs.get(star));
		if (!dungeon || costs.size() != 5) return;
		for (int star = Math.max(5, stars); star < 10; star++) {
			add(steps, Text.title(MASTER_STARS.get(star - 5)) + " Master Star", "Star " + (star + 1) + ", works in Master Mode", Map.of(MASTER_STARS.get(star - 5) + "_MASTER_STAR", 1L));
		}
	}

	private void gems(List<Step> steps, Upgrades.Item item, CompoundTag gems) {
		Set<String> unlocked = new HashSet<>();
		ListTag list = gems.getListOrEmpty("unlocked_slots");
		for (int i = 0; i < list.size(); i++) unlocked.add(list.getStringOr(i, ""));
		for (Upgrades.Slot slot : item.slots()) {
			String quality = gems.getStringOr(slot.key(), gems.getCompoundOrEmpty(slot.key()).getStringOr("quality", ""));
			String kind = gems.getStringOr(slot.key() + "_gem", MIXED.getOrDefault(slot.kind(), slot.kind()));
			if (quality.isEmpty() && !slot.costs().isEmpty() && !unlocked.contains(slot.key())) {
				add(steps, "Unlock the " + Text.title(slot.kind()) + " slot", "Before a gemstone fits in", slot.costs());
			}
			String id = "FLAWLESS_" + kind + "_GEM";
			if (QUALITIES.indexOf(quality) >= QUALITIES.indexOf("FLAWLESS") || market.of(id) == null) continue;
			add(steps, "Flawless " + Text.title(kind) + " Gemstone", quality.isEmpty() ? "The " + Text.title(slot.kind()) + " slot is empty" : "Now " + Text.title(quality) + " in the " + Text.title(slot.kind()) + " slot", Map.of(id, 1L));
		}
	}
}
