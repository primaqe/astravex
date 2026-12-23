package dev.astravex.feature;

import dev.astravex.game.Text;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Everything that helps the player for a limited time. */
public final class Buffs {
	public enum Kind { POTION, GOD_POTION, ORB, LANTERN, FLARE, TOTEM }

	private static final Pattern TIME = Pattern.compile("(?:(\\d+) ?d(?:ays?)?)? ?(?:(\\d+) ?h(?:ours?)?)? ?(?:(\\d+) ?m(?:inutes?)?)? ?(?:(\\d+) ?s(?:econds?)?)?", Pattern.CASE_INSENSITIVE);
	private static final Pattern EFFECT = Pattern.compile("([A-Z][\\w\\-' ]*? [IVXLC]+):? +((?:\\d+[dhms] ?)+)");
	private static final Pattern GOD = Pattern.compile("(?:You have a )?God Potion(?: active!|:)? +(.+)");
	private static final Pattern PLACED = Pattern.compile("(Radiant|Mana Flux|Overflux|Plasmaflux|Golemheart Lantern|Mithril Lantern|Titanium Lantern|Glacite Lantern|Will-o'-wisp|Black Hole|Umberella) (\\d+)s");
	private static final Pattern TOTEM = Pattern.compile("Remaining: ((?:\\d+m )?\\d+s)");
	private static final List<String> ORBS = List.of("Radiant", "Mana Flux", "Overflux", "Plasmaflux");
	private static final long FLARE_MS = 180_000;
	/** Things in the world are looked for all the time; what is not seen for this long is gone. */
	private static final long FORGET_MS = 1500;

	private static final class Running {
		Kind kind;
		String name;
		long end;
		long length;
		long seen;
	}

	/** @param part what is left of the whole time, 0 to 1 */
	public record Buff(Kind kind, String name, long left, double part) {
	}

	private final Map<String, Running> running = new HashMap<>();
	private final Map<Integer, Long> flares = new HashMap<>();

	/** @return milliseconds, or -1 */
	static long time(String text) {
		Matcher matcher = TIME.matcher(text.strip());
		if (text.isBlank() || !matcher.matches()) return -1;
		long[] units = {86_400_000, 3_600_000, 60_000, 1000};
		long sum = 0;
		for (int i = 0; i < 4; i++) sum += matcher.group(i + 1) == null ? 0 : Long.parseLong(matcher.group(i + 1)) * units[i];
		return sum;
	}

	private void put(Kind kind, String key, String name, long left, long step, long now) {
		Running buff = running.get(key);
		if (buff == null) {
			buff = new Running();
			running.put(key, buff);
			buff.length = left;
			buff.end = now + left;
		}
		// "29m" stays the same for a whole minute; only take over what really is different.
		long difference = now + left - buff.end;
		if (difference > step || difference < -step) {
			buff.end = now + left;
			if (difference > 0) buff.length = left;
		}
		buff.length = Math.max(buff.length, left);
		buff.kind = kind;
		buff.name = name;
		buff.seen = now;
	}

	/** @param lines about effects, from the player list and below it */
	public void effects(List<String> lines, long now) {
		List<String> found = new ArrayList<>();
		for (String line : lines) {
			String text = line.strip();
			Matcher matcher = GOD.matcher(text);
			boolean god = matcher.matches();
			if (!god) matcher = EFFECT.matcher(text);
			if (!matcher.matches()) continue;
			String time = matcher.group(god ? 1 : 2).strip();
			long left = time(time);
			if (left <= 0) continue;
			String name = god ? "God Potion" : matcher.group(1);
			long step = time.matches("(?i).*\\ds.*") ? 2500 : time.matches("(?i).*\\d ?m.*") ? 61_000 : time.matches("(?i).*\\d ?h.*") ? 3_601_000 : 86_401_000;
			put(god ? Kind.GOD_POTION : Kind.POTION, "effect " + name, name, left, step, now);
			found.add("effect " + name);
		}
		running.keySet().removeIf(key -> key.startsWith("effect ") && !found.contains(key));
	}

	/** @param nameTag of something the player stands close to @return whether it was a buff */
	public boolean placed(String nameTag, long now) {
		Matcher matcher = PLACED.matcher(nameTag.strip());
		if (matcher.matches()) {
			String name = matcher.group(1);
			boolean orb = ORBS.contains(name);
			put(orb ? Kind.ORB : Kind.LANTERN, name, name, Long.parseLong(matcher.group(2)) * 1000, 1500, now);
			return true;
		}
		return false;
	}

	/** @param nameTag the line with the time of the player's own totem */
	public void totem(String nameTag, long now) {
		Matcher matcher = TOTEM.matcher(nameTag.strip());
		if (matcher.matches()) put(Kind.TOTEM, "totem", "Totem of Corruption", time(matcher.group(1)), 1500, now);
	}

	/** Flares don't show a time, so it runs from when they appeared. */
	public void flare(int entity, String name, long now) {
		long start = flares.computeIfAbsent(entity, id -> now);
		if (now - start < FLARE_MS) put(Kind.FLARE, "flare " + entity, name, start + FLARE_MS - now, 1500, now);
	}

	public void clear() {
		flares.clear();
		running.keySet().removeIf(key -> !key.startsWith("effect "));
	}

	/** Those that end first come first. Only the best orb helps, so only that one is listed. */
	public List<Buff> list(long now, boolean potions, boolean orbs, boolean flaresToo, double potionMinutes) {
		running.values().removeIf(buff -> buff.end <= now || buff.kind != Kind.POTION && buff.kind != Kind.GOD_POTION && now - buff.seen > FORGET_MS);
		List<Buff> list = new ArrayList<>();
		Running orb = running.values().stream().filter(buff -> buff.kind == Kind.ORB).max(Comparator.comparingInt(buff -> ORBS.indexOf(buff.name))).orElse(null);
		for (Running buff : running.values()) {
			boolean potion = buff.kind == Kind.POTION || buff.kind == Kind.GOD_POTION;
			if (potion && (!potions || buff.end - now > potionMinutes * 60_000)) continue;
			if (buff.kind == Kind.ORB && buff != orb) continue;
			if (!potion && !(buff.kind == Kind.FLARE ? flaresToo : orbs)) continue;
			list.add(new Buff(buff.kind, buff.name, buff.end - now, Math.clamp((buff.end - now) / (double) Math.max(1, buff.length), 0, 1)));
		}
		list.sort(Comparator.comparingLong(Buff::left));
		return list;
	}

	/** 83 seconds become 1:23, longer times 25m or 3h. */
	public static String label(long left) {
		long seconds = (left + 999) / 1000;
		if (seconds < 60) return seconds + "s";
		if (seconds < 600) return seconds / 60 + ":" + String.format("%02d", seconds % 60);
		return Text.duration(seconds).split(" ")[0];
	}
}
