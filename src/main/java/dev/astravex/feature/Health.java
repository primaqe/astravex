package dev.astravex.feature;

import dev.astravex.game.Text;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** SkyBlock writes the real health above the hotbar; the hearts only follow it roughly. */
public final class Health {
	private static final Pattern HEALTH = Pattern.compile("([\\d,]+)/([\\d,]+)❤");
	private static final long FRESH_MS = 3000;

	private double part = 1;
	private long time;

	public void actionBar(String text, long now) {
		Matcher matcher = HEALTH.matcher(text);
		if (!matcher.find()) return;
		double most = Text.number(matcher.group(2));
		if (most <= 0) return;
		part = Math.clamp(Text.number(matcher.group(1)) / most, 0, 1);
		time = now;
	}

	/** @param hearts what the game's own bar shows, used when the text is old */
	public double part(double hearts, long now) {
		return now - time < FRESH_MS ? part : Math.clamp(hearts, 0, 1);
	}
}
