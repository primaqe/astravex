package dev.astravex.game;

import net.minecraft.network.chat.Component;

import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Reads and writes text the way SkyBlock does. */
public final class Text {
	private static final Pattern NUMBER = Pattern.compile("([0-9][0-9,]*(?:\\.[0-9]+)?)\\s*([kmb]?)", Pattern.CASE_INSENSITIVE);

	private Text() {
	}

	public static String plain(Component text) {
		return plain(text.getString());
	}

	public static String plain(String text) {
		return text.replaceAll("§.", "").strip();
	}

	/** Understands 1,234.5 as well as 1.5m. @return -1 if this is no number */
	public static double number(String text) {
		Matcher matcher = NUMBER.matcher(text.strip());
		if (!matcher.matches()) return -1;
		double factor = switch (matcher.group(2).toLowerCase(Locale.ROOT)) {
			case "k" -> 1e3;
			case "m" -> 1e6;
			case "b" -> 1e9;
			default -> 1;
		};
		return Double.parseDouble(matcher.group(1).replace(",", "")) * factor;
	}

	/** 1234567 becomes 1.23M. */
	public static String coins(double value) {
		double size = Math.abs(value);
		if (size >= 999.5e6) return scaled(value, 1e9, "B");
		if (size >= 999.5e3) return scaled(value, 1e6, "M");
		if (size >= 1e3) return scaled(value, 1e3, "K");
		return String.format(Locale.ROOT, size < 10 && size != Math.rint(size) ? "%.1f" : "%.0f", value);
	}

	private static String scaled(double value, double unit, String suffix) {
		double scaled = value / unit;
		int digits = Math.abs(scaled) >= 99.95 ? 0 : Math.abs(scaled) >= 9.995 ? 1 : 2;
		String text = String.format(Locale.ROOT, "%." + digits + "f", scaled);
		if (digits > 0) text = text.replaceAll("0+$", "").replaceAll("\\.$", "");
		return text + suffix;
	}

	public static String signed(double value) {
		return (value > 0 ? "+" : "") + coins(value);
	}

	public static String count(long value) {
		return String.format(Locale.ROOT, "%,d", value);
	}

	/** 3725 seconds become 1h 2m. */
	public static String duration(long seconds) {
		if (seconds >= 86400) return seconds / 86400 + "d " + seconds % 86400 / 3600 + "h";
		if (seconds >= 3600) return seconds / 3600 + "h " + seconds % 3600 / 60 + "m";
		if (seconds >= 60) return seconds / 60 + "m " + seconds % 60 + "s";
		return seconds + "s";
	}

	public static String ago(long time, long now) {
		long seconds = Math.max(0, now - time) / 1000;
		if (seconds < 60) return "just now";
		if (seconds < 3600) return seconds / 60 + "m ago";
		if (seconds < 86400) return seconds / 3600 + "h ago";
		return seconds / 86400 + "d ago";
	}

	/** 83456 ms become 1:23.4. */
	public static String clock(long millis) {
		return String.format(Locale.ROOT, "%d:%02d.%d", millis / 60000, millis / 1000 % 60, millis / 100 % 10);
	}

	/** SOME_ITEM_ID becomes Some Item Id. */
	public static String title(String id) {
		StringBuilder result = new StringBuilder();
		for (String word : id.toLowerCase(Locale.ROOT).split("[_ ]+")) {
			if (word.isEmpty()) continue;
			if (!result.isEmpty()) result.append(' ');
			result.append(Character.toUpperCase(word.charAt(0))).append(word.substring(1));
		}
		return result.toString();
	}
}
