package dev.astravex.feature;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Remembers when abilities can be used again. */
public final class Cooldowns {
	private static final Pattern ABILITY = Pattern.compile("(?:.* )?Ability: (.+?)(?: {2,}.*| [A-Z]{4,}( [A-Z]+)*)?");
	private static final Pattern COOLDOWN = Pattern.compile("Cooldown: (\\d+)s");
	private static final Pattern USED = Pattern.compile("-[\\d,]+ Mana \\((.+?)\\)");
	private static final Pattern WAIT = Pattern.compile("This ability is on cooldown for ([\\d.]+)s\\.");

	/** @param length how long the whole wait is */
	public record Running(String ability, long start, long length) {
		public double done(long now) {
			return Math.clamp((now - start) / (double) length, 0, 1);
		}

		public long left(long now) {
			return Math.max(0, start + length - now);
		}
	}

	private final Map<String, Running> running = new HashMap<>();
	private String shownLast = "";

	/** @return cooldown in seconds by ability */
	public static Map<String, Integer> read(List<String> lore) {
		Map<String, Integer> found = new HashMap<>();
		String ability = null;
		for (String line : lore) {
			Matcher matcher = ABILITY.matcher(line.strip());
			if (matcher.matches()) ability = matcher.group(1).strip();
			matcher = COOLDOWN.matcher(line.strip());
			if (ability != null && matcher.matches()) found.put(ability, Integer.parseInt(matcher.group(1)));
		}
		return found;
	}

	/** The text above the hotbar names the ability for a while after each use. */
	public void actionBar(String text, List<String> lore, long now) {
		Matcher matcher = USED.matcher(text);
		String shown = matcher.find() ? matcher.group(1) : "";
		boolean fresh = !shown.isEmpty() && !shown.equals(shownLast);
		shownLast = shown;
		if (shown.isEmpty()) return;
		Integer seconds = read(lore).get(shown);
		if (seconds == null) return;
		Running before = running.get(shown);
		if (fresh || before != null && before.left(now) == 0 && now - before.start > before.length + 3000) running.put(shown, new Running(shown, now, seconds * 1000L));
	}

	/** The server knows better when the player has cooldown reduction. */
	public void chat(String text, List<String> lore, long now) {
		Matcher matcher = WAIT.matcher(text);
		if (!matcher.matches()) return;
		long left = (long) (Double.parseDouble(matcher.group(1)) * 1000);
		read(lore).forEach((ability, seconds) -> {
			long length = Math.max(left, seconds * 1000L);
			Running before = running.get(ability);
			if (before == null || Math.abs(before.left(now) - left) > 1000) running.put(ability, new Running(ability, now + left - length, length));
		});
	}

	/** @return the longest wait on this item, or null */
	public Running of(List<String> lore, long now, long keepAfter) {
		Running longest = null;
		for (String ability : read(lore).keySet()) {
			Running candidate = running.get(ability);
			if (candidate == null || now > candidate.start + candidate.length + keepAfter) continue;
			if (longest == null || candidate.left(now) > longest.left(now)) longest = candidate;
		}
		return longest;
	}
}
