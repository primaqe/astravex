package dev.astravex.extra;

import dev.astravex.Style;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

import java.awt.Color;
import java.util.List;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Writes the player's own name in their colors, wherever this client shows it. */
public final class NameTags {
	public static final List<String> ICONS = List.of("None", "★", "♥", "✦", "☠", "⚡", "♛", "❄", "☀");
	private static String name = "";
	private static Pattern pattern;

	private NameTags() {
	}

	private static Style.NameTag style() {
		return Extras.style().nameTag;
	}

	static Component chat(Component text) {
		// Old lines are never drawn anew, so there the colors stand still.
		return style().on && style().chat ? apply(text, own(), style(), 0) : text;
	}

	public static Component list(Component text) {
		return style().on && style().list ? apply(text, own(), style(), time()) : text;
	}

	/** Above the own head. */
	static Component head(Component text) {
		return apply(text, own(), style(), time());
	}

	public static boolean aboveHead() {
		return style().on && style().head;
	}

	public static Component example() {
		return apply(Component.literal(own()), own(), style(), time());
	}

	private static String own() {
		return Minecraft.getInstance().getUser().getName();
	}

	private static double time() {
		return style().moving ? System.currentTimeMillis() % 3000 / 3000.0 : 0;
	}

	/** @param time from 0 to 1, moves the colors along the name */
	static Component apply(Component text, String own, Style.NameTag style, double time) {
		if (own.isEmpty() || !text.getString().contains(own)) return text;
		if (!own.equals(name)) {
			name = own;
			pattern = Pattern.compile("(?<!\\w)" + Pattern.quote(own) + "(?!\\w)");
		}
		MutableComponent result = Component.empty();
		text.visit((look, part) -> {
			Matcher matcher = pattern.matcher(part);
			int end = 0;
			while (matcher.find()) {
				// A color code in front of the name also counts for what follows.
				result.append(Component.literal(codes(part.substring(0, end)) + part.substring(end, matcher.start())).withStyle(look));
				if (style.icon > 0 && style.icon < ICONS.size()) result.append(Component.literal(ICONS.get(style.icon) + " ").withStyle(look.withColor(color(style, 0, time))));
				for (int i = 0; i < own.length(); i++) {
					int color = color(style, i / (double) own.length(), time);
					net.minecraft.network.chat.Style letter = look.withColor(color);
					if (style.bold) letter = letter.withBold(true);
					if (style.glow) letter = letter.withShadowColor(0xB0000000 | color);
					result.append(Component.literal(own.substring(i, i + 1)).withStyle(letter));
				}
				end = matcher.end();
			}
			String rest = part.substring(end);
			if (!rest.isEmpty()) result.append(Component.literal(codes(part.substring(0, end)) + rest).withStyle(look));
			return Optional.empty();
		}, net.minecraft.network.chat.Style.EMPTY);
		return result;
	}

	private static String codes(String before) {
		StringBuilder codes = new StringBuilder();
		Matcher matcher = Pattern.compile("§.").matcher(before);
		while (matcher.find()) codes.append(matcher.group());
		return codes.toString();
	}

	static int color(Style.NameTag style, double place, double time) {
		double at = (place + time) % 1;
		return switch (style.kind) {
			case 0 -> style.first;
			case 1 -> {
				// There and back again, so that nothing jumps while it moves.
				double t = style.moving ? 1 - Math.abs(at * 2 - 1) : place;
				yield mix(style.first, style.second, t);
			}
			default -> Color.HSBtoRGB((float) at, 0.65f, 1) & 0xFFFFFF;
		};
	}

	private static int mix(int a, int b, double t) {
		int result = 0;
		for (int shift = 0; shift < 24; shift += 8) {
			int from = a >> shift & 0xFF;
			result |= (int) Math.round(from + ((b >> shift & 0xFF) - from) * t) << shift;
		}
		return result;
	}
}
