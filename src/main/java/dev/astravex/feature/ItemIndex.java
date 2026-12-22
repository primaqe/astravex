package dev.astravex.feature;

import dev.astravex.game.Catalog;
import dev.astravex.game.Look;
import dev.astravex.game.Text;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Remembers what lay in every storage the player has opened. */
public final class ItemIndex {
	private static final Pattern PAGE = Pattern.compile("(.+?) \\((\\d+)/\\d+\\)");
	private static final Pattern BACKPACK = Pattern.compile(".*Backpack.* \\(Slot #(\\d+)\\)");
	private static final Pattern STORED = Pattern.compile("(?:Stored|Amount): ([0-9.,]+[kKmMbB]?)(?:/.*)?");
	private static final Pattern GEMS = Pattern.compile("(Rough|Flawed|Fine): ([0-9.,]+[kKmMbB]?)(?: \\(.*\\))?");
	private static final Pattern GEMSTONE = Pattern.compile("(?:Rough |Flawed |Fine )?(\\w+) Gemstones?");

	/** @param slot place in the menu, or -1 if the number of items is all that is known */
	public record Entry(int slot, String id, String name, long count, int color, Look look) {
	}

	/** @param command opens this storage; null for chests and the inventory */
	public static final class Place {
		public String label;
		public String command;
		public int[] chest;
		public long seen;
		public List<Entry> entries = new ArrayList<>();
	}

	public record Hit(String key, Place place, Entry entry) {
	}

	/** Which storage a menu shows. */
	public record Storage(String key, String label, String command, boolean sack) {
	}

	private final Map<String, Place> places;

	public ItemIndex(Map<String, Place> places) {
		this.places = places;
	}

	/** @return null if this menu is no storage */
	public static Storage storage(String title) {
		Matcher backpack = BACKPACK.matcher(title);
		if (backpack.matches()) return new Storage("backpack:" + backpack.group(1), "Backpack " + backpack.group(1), "backpack " + backpack.group(1), false);
		String name = title;
		int page = 1;
		Matcher paged = PAGE.matcher(title);
		if (paged.matches()) {
			name = paged.group(1);
			page = Integer.parseInt(paged.group(2));
		}
		if (name.endsWith(" Sack") || name.equals("Gemstones Sack")) return new Storage("sack:" + name, name, "sacks", true);
		String suffix = page > 1 || paged.matches() ? " · page " + page : "";
		return switch (name) {
			case "Ender Chest" -> new Storage("ender:" + page, "Ender Chest" + suffix, "enderchest " + page, false);
			case "Accessory Bag" -> new Storage("accessories:" + page, "Accessory Bag" + suffix, "accessories", false);
			case "Wardrobe" -> new Storage("wardrobe:" + page, "Wardrobe" + suffix, "wardrobe", false);
			case "Pets" -> new Storage("pets:" + page, "Pets" + suffix, "pets", false);
			case "Fishing Bag" -> new Storage("fishing", "Fishing Bag", "fishingbag", false);
			case "Potion Bag" -> new Storage("potions", "Potion Bag", "potionbag", false);
			case "Quiver" -> new Storage("quiver", "Quiver", "quiver", false);
			case "Personal Vault" -> new Storage("vault", "Personal Vault", null, false);
			case "Your Equipment and Stats" -> new Storage("equipment", "Equipment", "equipment", false);
			default -> null;
		};
	}

	/** One stack in a sack menu can stand for several items: gemstones share it between their qualities. */
	public static List<Entry> sackEntries(int slot, String name, List<String> lore, String id, int color, Look look, Catalog catalog) {
		List<Entry> entries = new ArrayList<>();
		Matcher gem = GEMSTONE.matcher(name.replaceAll("[^\\p{ASCII}]", "").strip());
		for (String line : lore) {
			Matcher gems = GEMS.matcher(line.strip());
			if (gem.matches() && gems.matches()) {
				String gemId = gems.group(1).toUpperCase(Locale.ROOT) + "_" + gem.group(1).toUpperCase(Locale.ROOT) + "_GEM";
				add(entries, slot, gemId, gems.group(1) + " " + gem.group(1) + " Gemstone", gems.group(2), color, look);
				continue;
			}
			Matcher stored = STORED.matcher(line.strip());
			if (!stored.matches()) continue;
			Catalog.Item item = id == null ? catalog.byName(name) : null;
			add(entries, slot, item == null ? id : item.id(), name, stored.group(1), color, look);
			break;
		}
		return entries;
	}

	private static void add(List<Entry> entries, int slot, String id, String name, String amount, int color, Look look) {
		long count = (long) Text.number(amount);
		if (count > 0) entries.add(new Entry(slot, id, name, count, color, look));
	}

	/** @return whether anything changed besides the time */
	public boolean put(String key, String label, String command, int[] chest, List<Entry> entries, long now) {
		Place place = places.computeIfAbsent(key, k -> new Place());
		boolean changed = !entries.equals(place.entries);
		place.label = label;
		place.command = command;
		place.chest = chest;
		place.seen = now;
		place.entries = List.copyOf(entries);
		return changed;
	}

	public void remove(String key) {
		places.remove(key);
	}

	public Place place(String key) {
		return places.get(key);
	}

	public int placeCount() {
		return places.size();
	}

	/** Every stack whose name or id holds all words, biggest piles first; equal stacks in one place become one. */
	public List<Hit> search(String query) {
		if (query.isBlank()) return List.of();
		String[] words = query.toLowerCase(Locale.ROOT).strip().split("\\s+");
		Map<String, Hit> hits = new LinkedHashMap<>();
		places.forEach((key, place) -> {
			for (Entry entry : place.entries) {
				if (!Catalog.matches(entry.name + " " + (entry.id == null ? "" : entry.id.replace('_', ' ')), words)) continue;
				hits.merge(key + "|" + entry.name, new Hit(key, place, entry), (a, b) -> new Hit(key, place,
						new Entry(a.entry.slot, a.entry.id, a.entry.name, a.entry.count + b.entry.count, a.entry.color, a.entry.look)));
			}
		});
		List<Hit> result = new ArrayList<>(hits.values());
		result.sort(Comparator.comparing((Hit hit) -> !hit.entry.name.toLowerCase(Locale.ROOT).startsWith(words[0]))
				.thenComparing(hit -> hit.entry.name).thenComparing(hit -> -hit.entry.count));
		return result;
	}

	/** How many of each item the player owns altogether. */
	public Map<String, Long> owned() {
		Map<String, Long> owned = new HashMap<>();
		for (Place place : places.values()) {
			for (Entry entry : place.entries) {
				if (entry.id != null) owned.merge(entry.id, entry.count, Long::sum);
			}
		}
		return owned;
	}
}
