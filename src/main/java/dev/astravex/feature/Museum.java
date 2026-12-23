package dev.astravex.feature;

import dev.astravex.game.Tables;
import dev.astravex.game.Text;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/** Knows what was donated from the museum's menus, and which donation gives the most XP for its price. */
public final class Museum {
	/** @param xp together with everything that counts as donated with it @param cost of the missing parts, NaN if one can't be bought @param have how many of its parts are owned */
	public record Donation(String id, String name, int xp, double cost, int have, int parts) {
		public boolean owned() {
			return have == parts;
		}
	}

	private final Tables tables;
	private final Set<String> donated;
	private final Map<String, String> sets = new HashMap<>();
	private final Map<String, String> higher = new HashMap<>();

	public Museum(Tables tables, Set<String> donated) {
		this.tables = tables;
		this.donated = donated;
		tables.museum.forEach((id, exhibit) -> {
			if (exhibit.i() != null) sets.put(plain(Text.title(id)), id);
			if (exhibit.b() != null) higher.put(exhibit.b(), id);
		});
	}

	private static String plain(String name) {
		return name.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9 ]", "").replaceAll("\\b(armor|set|outfit|equipment|suit|of|the)\\b", "").replaceAll("\\s+", " ").strip();
	}

	public static boolean menu(String title) {
		return title.matches("(?:\\(\\d+/\\d+\\) )?(?:Your )?Museum ➜ .+");
	}

	/** @param id of the item in the menu, or of the item with this name; null for sets @param missing whether the menu only shows a placeholder @return whether something changed */
	public boolean read(String id, String name, boolean missing) {
		String exhibit = id != null && tables.museum.containsKey(id) ? id : sets.get(plain(name));
		if (exhibit == null) return false;
		return missing ? donated.remove(exhibit) : donated.add(exhibit);
	}

	public boolean known() {
		return !donated.isEmpty();
	}

	/** Better versions also count for everything they are made from. */
	public boolean donated(String id) {
		Set<String> seen = new HashSet<>();
		for (String at = id; at != null && seen.add(at); at = higher.get(at)) {
			if (donated.contains(at)) return true;
		}
		return false;
	}

	private int xp(String id) {
		int sum = 0;
		Set<String> seen = new HashSet<>();
		for (String at = id; at != null && seen.add(at) && !donated(at); at = tables.museum.containsKey(at) ? tables.museum.get(at).b() : null) {
			if (tables.museum.containsKey(at)) sum += tables.museum.get(at).x();
		}
		return sum;
	}

	public int count() {
		return (int) tables.museum.keySet().stream().filter(this::donated).count();
	}

	public int size() {
		return tables.museum.size();
	}

	/** @param names from id to name @return the most XP for every coin first; what is owned costs nothing */
	public List<Donation> donations(Map<String, Long> owned, CraftPlanner planner, java.util.function.UnaryOperator<String> names) {
		List<Donation> donations = new ArrayList<>();
		tables.museum.forEach((id, exhibit) -> {
			if (donated(id)) return;
			List<String> parts = exhibit.i() == null ? List.of(id) : exhibit.i();
			double cost = 0;
			int have = 0;
			for (String part : parts) {
				if (owned.getOrDefault(part, 0L) > 0) have++;
				else cost += planner.cheapest(part);
			}
			donations.add(new Donation(id, exhibit.i() == null ? names.apply(id) : Text.title(id) + (id.matches(".*(ARMOR|OUTFIT|SET|SUIT|EQUIPMENT|TUXEDO).*") ? "" : " Set"), xp(id), cost, have, parts.size()));
		});
		donations.sort(Comparator.comparing((Donation donation) -> Double.isNaN(donation.cost)).thenComparingDouble(donation -> Double.isNaN(donation.cost) ? 0 : donation.cost / Math.max(1, donation.xp))
				.thenComparing(donation -> -donation.xp).thenComparing(Donation::name));
		return donations;
	}
}
