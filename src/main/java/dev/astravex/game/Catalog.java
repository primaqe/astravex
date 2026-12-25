package dev.astravex.game;

import com.google.gson.Gson;

import java.io.Reader;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Every SkyBlock item by id and name, from Hypixel's public item list. */
public final class Catalog {
	private static final int[] TIER_COLORS = {0xFFFFFFFF, 0xFF55FF55, 0xFF5B7BFF, 0xFFB85CFF, 0xFFFFAA00, 0xFFFF7AE8, 0xFF55FFFF, 0xFFFF5555, 0xFFFF5555};

	private static final String FRAGGED = "STARRED_";

	/** @param tier 0 common to 8 very special */
	public record Item(String id, String name, int tier, double npc, Look look) {
		public int color() {
			return TIER_COLORS[Math.clamp(tier, 0, TIER_COLORS.length - 1)];
		}
	}

	private static final class Row {
		String i;
		String n;
		int t;
		double p;
		String m = "paper";
		String o;
		String s;
		Integer c;
		boolean g;
	}

	private final Map<String, Item> byId = new LinkedHashMap<>();
	private final Map<String, Item> byName = new HashMap<>();

	public static Catalog load(Reader reader) {
		Catalog catalog = new Catalog();
		for (Row row : new Gson().fromJson(reader, Row[].class)) {
			catalog.add(new Item(row.i, row.n, row.t, row.p, new Look("minecraft:" + row.m, row.o, row.s, row.c == null ? -1 : row.c, row.g)));
		}
		return catalog;
	}

	public void add(Item item) {
		if (byId.putIfAbsent(item.id, item) != null) return;
		// Items upgraded with boss fragments have the same name as the plain ones, but cost far more.
		byName.merge(key(item.name), item, (first, other) -> first.id.equals(FRAGGED + other.id) ? other : first);
	}

	public Collection<Item> items() {
		return byId.values();
	}

	public Item byId(String id) {
		return id == null ? null : byId.get(id);
	}

	public String name(String id) {
		Item item = byId.get(id);
		return item != null ? item.name : title(id);
	}

	static String title(String id) {
		if (id.startsWith("PET-") && id.lastIndexOf('-') > 4) {
			int tier = id.lastIndexOf('-');
			return Text.title(id.substring(4, tier)) + " Pet (" + Text.title(id.substring(tier + 1)) + ")";
		}
		return Text.title(id.replaceFirst("^ENCHANTMENT_", "").replaceFirst("^SHARD_(.*)$", "$1_SHARD").replaceFirst("^RUNE-(.*)-(\\d+)$", "$1_RUNE_$2").replace(':', ' '));
	}

	/** Finds an item by the name shown in game, which may carry a reforge, stars or a level. */
	public Item byName(String shown) {
		Item item = plain(shown);
		// Only this sign tells them apart.
		return item != null && shown.contains("⚚") ? byId.getOrDefault(FRAGGED + item.id, item) : item;
	}

	/** Without signs like ™ and stars, which menus and messages do not always write. */
	private static String key(String name) {
		return Text.plain(name).replaceAll("[^\\p{ASCII}]", "").replaceAll("\\s+", " ").strip().toLowerCase(Locale.ROOT);
	}

	private Item plain(String shown) {
		String name = key(shown);
		Item exact = byName.get(name);
		if (exact != null || name.startsWith("[lvl")) return exact;
		// A reforge only ever stands in front, and it is one or two words long.
		for (int words = 0; words < 2; words++) {
			int space = name.indexOf(' ');
			if (space < 0) return null;
			name = name.substring(space + 1);
			// Never cut a name down to a different, plain material: "Enchanted Diamond" is not a reforged diamond.
			Item item = byName.get(name);
			if (item != null && shownWithReforge(item)) return item;
		}
		return null;
	}

	private static boolean shownWithReforge(Item item) {
		String type = item.look.item();
		return item.name.contains(" ") || type.matches(".*(sword|helmet|chestplate|leggings|boots|bow|axe|hoe|shovel|rod|shears)$");
	}

	/** Items whose name holds every word of the search, best match first. */
	public List<Item> search(String query, int limit) {
		String[] words = query.toLowerCase(Locale.ROOT).strip().split("\\s+");
		if (query.isBlank()) return List.of();
		String whole = String.join(" ", words);
		List<Item> found = new ArrayList<>();
		for (Item item : byId.values()) {
			if (matches(item.name, words)) found.add(item);
		}
		found.sort(Comparator.comparingInt((Item item) -> {
			String name = item.name.toLowerCase(Locale.ROOT);
			return name.equals(whole) ? 0 : name.startsWith(whole) ? 1 : 2;
		}).thenComparingInt(item -> item.name.length()).thenComparing(Item::id));
		return found.subList(0, Math.min(limit, found.size()));
	}

	public static boolean matches(String name, String[] words) {
		String lower = name.toLowerCase(Locale.ROOT);
		for (String word : words) {
			if (!lower.contains(word)) return false;
		}
		return true;
	}
}
