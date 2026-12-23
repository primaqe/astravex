package dev.astravex.feature;

import dev.astravex.game.Text;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Reads the mana above the hotbar and tells how often the held item's ability can still be used. */
public final class Mana {
	private static final Pattern MANA = Pattern.compile("([\\d,]+)/([\\d,]+)✎(?: Mana)?(?: ([\\d,]+)ʬ)?");
	private static final Pattern USED = Pattern.compile("-([\\d,]+) Mana \\((.+?)\\)");
	private static final Pattern ABILITY = Pattern.compile("(?:.* )?Ability: (.+?)(?: {2,}.*| [A-Z]{4,}( [A-Z]+)*)?");
	private static final Pattern COST = Pattern.compile("Mana Cost: ([\\d,]+)");
	private static final long FRESH_MS = 5000;
	private static final long WINDOW_MS = 4000;

	private record Point(long time, double mana) {
	}

	/** @param casts how often it still works @param dry seconds until it doesn't at this speed, or -1 */
	public record Forecast(int casts, double dry, double part) {
	}

	private double mana;
	private double most;
	private long time;
	private final Deque<Point> points = new ArrayDeque<>();
	/** What abilities really cost, which can be less than their description says. */
	private final Map<String, Double> real = new HashMap<>();

	public void actionBar(String text, long now) {
		Matcher used = USED.matcher(text);
		if (used.find()) real.put(used.group(2), Text.number(used.group(1)));
		Matcher matcher = MANA.matcher(text);
		if (!matcher.find()) return;
		mana = Text.number(matcher.group(1)) + (matcher.group(3) == null ? 0 : Text.number(matcher.group(3)));
		most = Text.number(matcher.group(2));
		time = now;
		points.add(new Point(now, mana));
		while (now - points.getFirst().time > WINDOW_MS) points.removeFirst();
	}

	/** @return the cost of the first ability that needs mana, or 0 */
	double cost(List<String> lore) {
		String ability = null;
		for (String line : lore) {
			Matcher matcher = ABILITY.matcher(line.strip());
			if (matcher.matches()) ability = matcher.group(1).strip();
			matcher = COST.matcher(line.strip());
			if (matcher.matches()) return ability != null && real.containsKey(ability) ? real.get(ability) : Text.number(matcher.group(1));
		}
		return 0;
	}

	/** @return null if there is nothing to tell */
	public Forecast forecast(List<String> lore, long now) {
		if (now - time > FRESH_MS || most <= 0) return null;
		double cost = cost(lore);
		if (cost <= 0) return null;
		double dry = -1;
		Point first = points.getFirst();
		if (mana >= cost && time - first.time >= 900 && now - time < 2000) {
			double perSecond = (first.mana - mana) / (time - first.time) * 1000;
			// The own regeneration is already in there.
			if (perSecond > most * 0.01) dry = mana / perSecond;
		}
		return new Forecast((int) (mana / cost), dry, Math.clamp(mana / most, 0, 1));
	}
}
