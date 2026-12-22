package dev.astravex.feature;

import dev.astravex.game.Text;

import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Remembers the bestiary menus the player has opened and counts kills on from there. */
public final class Bestiary {
	private static final Pattern TITLE = Pattern.compile("(?:\\(\\d+/\\d+\\) )?[^➜]+ ➜ (.+)");
	private static final Pattern NAME = Pattern.compile("(.+?)(?: ([IVXLC]+|\\d+))?");
	private static final Pattern TIER = Pattern.compile("Progress to Tier ([IVXLC]+|\\d+): .*");
	private static final Pattern PROGRESS = Pattern.compile("([\\d,.]+[kKmMbB]?)/([\\d,.]+[kKmMbB]?)");
	private static final Pattern MOB = Pattern.compile("\\[Lv\\d+]\\s*(.+?)\\s+[\\d.,]+[kKmMbB]?(?:/[\\d.,]+[kKmMbB]?)?❤.*");

	/** One kind of mob; {@code need} is 0 once there are no more tiers. */
	public static final class Family {
		public String name;
		public String place = "";
		/** The tier it is on its way to. */
		public int tier;
		public long have;
		public long need;

		public long left() {
			return Math.max(0, need - have);
		}

		public double part() {
			return need <= 0 ? 1 : Math.clamp(have / (double) need, 0, 1);
		}
	}

	private Bestiary() {
	}

	/** @return the area a menu is about, or null if it is no bestiary menu */
	public static String place(String title) {
		if (title.equals("Search Results")) return "";
		Matcher matcher = TITLE.matcher(title);
		return matcher.matches() ? matcher.group(1).strip() : null;
	}

	static int number(String text) {
		if (text.matches("\\d+")) return Integer.parseInt(text);
		int total = 0;
		int before = 0;
		for (int i = text.length() - 1; i >= 0; i--) {
			int value = switch (text.charAt(i)) {
				case 'I' -> 1;
				case 'V' -> 5;
				case 'X' -> 10;
				case 'L' -> 50;
				default -> 100;
			};
			total += value < before ? -value : value;
			before = Math.max(before, value);
		}
		return total;
	}

	/** Takes over one item of a menu. @return whether something changed */
	public static boolean read(Map<String, Family> families, String place, String item, List<String> lore) {
		for (int i = 0; i + 1 < lore.size(); i++) {
			Matcher tier = TIER.matcher(lore.get(i).strip());
			if (!tier.matches()) continue;
			String bar = lore.get(i + 1).strip();
			Matcher progress = PROGRESS.matcher(bar.substring(bar.lastIndexOf(' ') + 1));
			Matcher name = NAME.matcher(item.strip());
			if (!progress.matches() || !name.matches()) return false;
			Family family = families.computeIfAbsent(name.group(1), key -> new Family());
			long have = (long) Text.number(progress.group(1));
			long need = (long) Text.number(progress.group(2));
			int number = number(tier.group(1));
			// 1.2k in the menu says less than what was counted since.
			boolean rounded = progress.group(1).matches(".*[kKmMbB]") && family.tier == number && Math.abs(family.have - have) < Math.max(100, have * 0.05) && family.have >= have;
			if (rounded) have = family.have;
			boolean changed = family.name == null || family.have != have || family.need != need || family.tier != number || !place.isEmpty() && !place.equals(family.place);
			family.name = name.group(1);
			if (!place.isEmpty()) family.place = place;
			family.tier = number;
			family.have = have;
			family.need = need;
			return changed;
		}
		// Finished ones only show their total.
		if (lore.stream().noneMatch(line -> line.contains("(MAX!)"))) return false;
		Matcher name = NAME.matcher(item.strip());
		return name.matches() && families.remove(name.group(1)) != null;
	}

	/** @return the mob's name in "[Lv30] Crypt Ghoul 2,000/2,000❤", or null */
	public static String mob(String nameTag) {
		Matcher matcher = MOB.matcher(nameTag);
		return matcher.matches() ? matcher.group(1).replaceAll("[^\\p{ASCII}]", "").strip() : null;
	}

	/** Counts a kill. @return the family it belongs to, or null if that is not known */
	public static Family kill(Map<String, Family> families, String mob) {
		String wanted = " " + mob.toLowerCase(Locale.ROOT) + " ";
		Family family = families.values().stream().filter(one -> wanted.contains(" " + one.name.toLowerCase(Locale.ROOT) + " "))
				.max(Comparator.comparingInt(one -> one.name.length())).orElse(null);
		if (family != null && family.need > 0) family.have++;
		return family;
	}

	/** Those with the fewest kills left come first, finished tiers last. */
	public static List<Family> nearest(Map<String, Family> families, String place) {
		return families.values().stream().filter(family -> family.need > 0 && (place == null || place.equals(family.place)))
				.sorted(Comparator.comparing((Family family) -> family.left() == 0).thenComparingLong(Family::left).thenComparing(family -> family.name)).toList();
	}
}
