package dev.astravex.feature;

import java.util.List;
import java.util.Locale;

/** Turns important messages into a few large words. */
public final class Callouts {
	private Callouts() {
	}

	/** @param rules each "part of the message = what to show" @return what to show, or null */
	public static String match(String message, List<String> rules) {
		String text = message.toLowerCase(Locale.ROOT);
		for (String rule : rules) {
			int split = rule.lastIndexOf('=');
			String part = (split < 0 ? rule : rule.substring(0, split)).strip().toLowerCase(Locale.ROOT);
			// A letter or two would match nearly everything.
			if (part.length() < 3 || !text.contains(part)) continue;
			String shown = split < 0 ? message : rule.substring(split + 1).strip();
			if (!shown.isEmpty()) return shown.replaceAll("&([0-9a-frA-FR])", "§$1");
		}
		return null;
	}
}
