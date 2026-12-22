package dev.astravex.feature;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Remembers when the items in the forge are done, also while the player is somewhere else. */
public final class Forge {
	private static final Pattern LINE = Pattern.compile("(\\d)\\) (.+?): (.+)");
	private static final Pattern PART = Pattern.compile("(\\d+)([dhms])");

	public static final class Slot {
		public String item;
		public long end;
		public boolean told;
	}

	private Forge() {
	}

	/** @return time left, 0 when done, -1 if this is no time */
	static long left(String text) {
		if (text.startsWith("Ready")) return 0;
		Matcher matcher = PART.matcher(text);
		long seconds = -1;
		while (matcher.find()) {
			seconds = Math.max(0, seconds) + Long.parseLong(matcher.group(1)) * switch (matcher.group(2)) {
				case "d" -> 86400;
				case "h" -> 3600;
				case "m" -> 60;
				default -> 1;
			};
		}
		return seconds < 0 ? -1 : seconds * 1000;
	}

	/** Takes over what the player list shows. @return whether something is different */
	public static boolean read(Map<Integer, Slot> slots, List<String> lines, long now) {
		boolean changed = false;
		for (String line : lines) {
			Matcher matcher = LINE.matcher(line);
			long left = matcher.matches() ? left(matcher.group(3)) : -1;
			if (left < 0) {
				if (line.matches("\\d\\) .+")) changed |= slots.remove(line.charAt(0) - '0') != null;
				continue;
			}
			int number = Integer.parseInt(matcher.group(1));
			Slot slot = slots.get(number);
			// The list rounds to minutes, so small differences mean nothing.
			boolean same = slot != null && slot.item.equals(matcher.group(2)) && (left == 0 ? slot.end <= now : Math.abs(slot.end - now - left) < 120_000);
			if (same) continue;
			Slot fresh = new Slot();
			fresh.item = matcher.group(2);
			fresh.end = now + left;
			fresh.told = left == 0 && slot != null && slot.told && slot.item.equals(fresh.item);
			slots.put(number, fresh);
			changed = true;
		}
		return changed;
	}

	/** @return items that have become ready and were not mentioned yet */
	public static List<String> finished(Map<Integer, Slot> slots, long now) {
		List<String> done = new ArrayList<>();
		for (Slot slot : slots.values()) {
			if (slot.told || slot.end > now) continue;
			slot.told = true;
			done.add(slot.item);
		}
		return done;
	}
}
