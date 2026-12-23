package dev.astravex.feature;

import dev.astravex.game.Tables;
import dev.astravex.game.Text;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Knows how much was collected from the collection menus, and counts on from there. */
public final class Collections {
	private static final Pattern NAME = Pattern.compile("(.+?)(?: ([IVXLC]+|\\d+))?");
	private static final Pattern PROGRESS = Pattern.compile("(?:.* )?([\\d,]+)/[\\d,.]+[kKmMbB]?");
	private static final Pattern TOTAL = Pattern.compile("Total [Cc]ollected: ([\\d,]+)");

	/** @param tier the next one, 0 if there is none @param seconds until then at this speed, or -1 */
	public record Goal(String id, String name, long have, int tier, long need, double perHour, long seconds) {
		public long left() {
			return Math.max(0, need - have);
		}

		public double part() {
			return tier == 0 ? 1 : Math.clamp(have / (double) need, 0, 1);
		}
	}

	private final Tables tables;
	private final Map<String, Long> have;
	private final Map<String, Rate> rates = new HashMap<>();
	private final Map<String, String> ids = new HashMap<>();
	private String last;
	private long lastTime;

	public Collections(Tables tables, Map<String, Long> have) {
		this.tables = tables;
		this.have = have;
		tables.collections.forEach((id, collection) -> ids.put(collection.n(), id));
	}

	public static boolean menu(String title) {
		return title.matches("(?:\\(\\d+/\\d+\\) )?.+ Collections?");
	}

	/** Takes over one item of a menu. @return whether something changed */
	public boolean read(String title, String item, List<String> lore) {
		Matcher name = NAME.matcher(item.strip());
		String id = !name.matches() ? null : ids.getOrDefault(item.strip(), ids.get(name.group(1)));
		if (id == null) return false;
		// In the menu of a single collection every tier shows its own progress; only the total is right there.
		boolean single = title.endsWith(" Collection");
		long found = -1;
		for (String line : lore) {
			Matcher matcher = TOTAL.matcher(line.strip());
			if (matcher.matches()) return set(id, (long) Text.number(matcher.group(1)));
			matcher = PROGRESS.matcher(line.strip());
			if (!single && found < 0 && matcher.matches()) found = (long) Text.number(matcher.group(1));
		}
		return found >= 0 && set(id, found);
	}

	private boolean set(String id, long amount) {
		return !Long.valueOf(amount).equals(have.put(id, amount));
	}

	/** The player gathered something. @return whether it belongs to a known collection */
	public boolean gathered(String id, long count, long now) {
		if (count <= 0 || !tables.collections.containsKey(id)) return false;
		rates.computeIfAbsent(id, key -> new Rate()).add(count, now);
		// Without the menu nobody knows what was there before.
		if (!have.containsKey(id)) return false;
		have.merge(id, count, Long::sum);
		last = id;
		lastTime = now;
		return true;
	}

	/** @return the one gathered in the last minutes, or null */
	public String last(long now) {
		return last != null && now - lastTime < 3 * 60_000 ? last : null;
	}

	public boolean known(String id) {
		return have.containsKey(id);
	}

	/** @return null if this collection was never seen */
	public Goal goal(String id, long now) {
		if (id == null) return null;
		Tables.Collection collection = tables.collections.get(id);
		Long amount = have.get(id);
		if (collection == null || amount == null) return null;
		double speed = rates.containsKey(id) ? rates.get(id).perHour(now) : -1;
		long[] tiers = collection.t();
		for (int i = 0; i < tiers.length; i++) {
			if (tiers[i] > amount) return new Goal(id, collection.n(), amount, i + 1, tiers[i], speed, speed > 0 ? (long) ((tiers[i] - amount) / speed * 3600) : -1);
		}
		return new Goal(id, collection.n(), amount, 0, 0, speed, -1);
	}
}
