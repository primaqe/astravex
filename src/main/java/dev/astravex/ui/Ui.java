package dev.astravex.ui;

import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FontDescription;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.network.chat.TextColor;
import net.minecraft.resources.Identifier;

import java.util.List;
import java.util.Optional;

/** The interface's own look: smooth font, rounded shapes, soft shadows, line icons and one accent the player can choose. */
final class Ui {
	static int PANEL = 0xC40A0A10;
	static final int ELEMENT = 0x0CFFFFFF;
	static final int ELEMENT_HOVER = 0x1CFFFFFF;
	static final int TRACK = 0xFF26262F;
	static final int DIVIDER = 0x1AFFFFFF;
	static final int TEXT = 0xFFF4F4F7;
	static final int MUTED = 0xFF9C9CA8;
	static final int FAINT = 0xFF6A6A78;
	static final int GOOD = 0xFF6FE39B;
	static final int BAD = 0xFFFF7A7A;
	static final int GOLD = 0xFFE0BE6C;
	static int ACCENT = 0xFF25BFAE;
	static int ACCENT_2 = 0xFF4C8DFF;
	/** The accent, light enough for text. */
	static int ACCENT_TEXT = 0xFF7FEBDC;

	static final List<String> THEMES = List.of("Mint", "Violet", "Sunset", "Rose", "Ice", "Gold", "Own");
	private static final int[][] THEME_COLORS = {{0xFF25BFAE, 0xFF4C8DFF}, {0xFF8B5CF6, 0xFFD946EF}, {0xFFF97316, 0xFFF43F5E}, {0xFFEC4899, 0xFFFB7185}, {0xFF38BDF8, 0xFFA5D8FF}, {0xFFD9A520, 0xFFFFD166}};

	static void theme(dev.astravex.Style.Theme theme) {
		int preset = theme.on ? Math.clamp(theme.preset, 0, THEMES.size() - 1) : 0;
		boolean own = preset == THEMES.size() - 1;
		ACCENT = own ? 0xFF000000 | theme.color : THEME_COLORS[preset][0];
		ACCENT_2 = own ? mix(ACCENT, 0xFFFFFFFF, 0.3) : THEME_COLORS[preset][1];
		ACCENT_TEXT = preset == 0 ? 0xFF7FEBDC : readable(mix(ACCENT, 0xFFFFFFFF, 0.4));
		PANEL = alpha(0x0A0A10, theme.on ? Math.clamp(Math.round(theme.panels * 255), 40, 255) : 0xC4);
	}

	/** Text styles, each backed by font definitions in assets/astravex/font. */
	enum Type {
		BODY("ui"), BOLD("bold"), SMALL("small"), TITLE("title"), BIG("big"), HUGE("huge");

		/**
		 * One per GUI scale. The game shrinks letters without smoothing them, so they are only clean if they are drawn in exactly the
		 * size they appear in.
		 */
		private static final int SCALES = 8;
		private final Style[] styles = new Style[SCALES];

		Type(String font) {
			for (int i = 0; i < SCALES; i++) {
				styles[i] = Style.EMPTY.withFont(new FontDescription.Resource(Identifier.fromNamespaceAndPath("astravex", font + "_" + (i + 1))));
			}
		}

		private Component of(String text) {
			return Component.literal(text).withStyle(style());
		}

		private Style style() {
			return styles[Math.min(pixelScale(), SCALES) - 1];
		}
	}

	/** Order of the cells in the icons.png file, each with its color. */
	enum Icon {
		ITEMS(0xFF5EEAD4), CRAFT(0xFFFFB13D), MONEY(0xFFFACC4B), TRADES(0xFF4ADE80), READY(0xFF5AA9FF),
		GHOST(0xFFC4B5FD), LAB(0xFFF472B6), SETTINGS(0xFFA1A1B5), SEARCH(MUTED), CHEVRON(MUTED),
		CHECK(MUTED), CLOSE(MUTED), LOGO(ACCENT), ALERT(BAD), CLOCK(MUTED),
		SIZE(0xFFFF9A6B), CUSTOMIZE(0xFF8BE36F), CALENDAR(0xFFFACC4B), PARTY(0xFF5AA9FF), SLAYER(0xFFFF7A7A),
		DOWNLOAD(0xFF5EEAD4), PET(0xFFFFC46B), BESTIARY(0xFFE58BFF), LOCK(MUTED), LINK(0xFF33EEDD),
		FLIPS(0xFF7CE38B), GOALS(0xFFFF8FA3), SKILL(0xFF8FB8FF), CART(0xFFFFC46B), OVERLAY(0xFF7FD4FF);

		final int color;

		Icon(int color) {
			this.color = color;
		}
	}

	private static final Identifier SHADOW = texture("shadow");
	private static final Identifier GLOW = texture("glow");
	static final Identifier EDGE = texture("edge");

	private Ui() {
	}

	/** How many screen pixels one interface pixel covers. */
	static int pixelScale() {
		return Math.max(1, Math.round((int) Minecraft.getInstance().getWindow().getGuiScale() * Layout.factor()));
	}

	private static Identifier texture(String name) {
		return Identifier.fromNamespaceAndPath("astravex", "textures/gui/" + name + ".png");
	}

	// ---- colors

	static int alpha(int color, int alpha) {
		return color & 0xFFFFFF | alpha << 24;
	}

	static int mix(int a, int b, double t) {
		int result = 0;
		for (int shift = 0; shift < 32; shift += 8) {
			int from = a >>> shift & 0xFF;
			int to = b >>> shift & 0xFF;
			result |= (int) Math.round(from + (to - from) * t) << shift;
		}
		return result;
	}

	/** Lightens dark colors until they are readable on the dark panels. */
	static int readable(int rgb) {
		return readable(rgb, 135);
	}

	private static int readable(int rgb, int light) {
		int color = 0xFF000000 | rgb;
		while ((color >> 16 & 0xFF) * 0.3 + (color >> 8 & 0xFF) * 0.59 + (color & 0xFF) * 0.11 < light) {
			color = mix(color, 0xFFFFFFFF, 0.12);
		}
		return color;
	}

	static double easeOut(double t) {
		double inverse = 1 - Math.clamp(t, 0, 1);
		return 1 - inverse * inverse * inverse;
	}

	/** Moves a value toward its target, independent of the frame rate. */
	static double approach(double value, double target, double seconds, double speed) {
		double next = value + (target - value) * (1 - Math.exp(-seconds * speed));
		return Math.abs(target - next) < 0.004 ? target : next;
	}

	// ---- text

	/** The game's text in this mod's font; colors stay, also those written the old way. */
	static Component rich(Type type, Component text, int plain) {
		MutableComponent result = Component.empty();
		text.visit((style, string) -> {
			int color = style.getColor() == null ? plain : style.getColor().getValue();
			String[] parts = string.split("§", -1);
			for (int i = 0; i < parts.length; i++) {
				String part = parts[i];
				if (i > 0 && !part.isEmpty()) {
					ChatFormatting code = ChatFormatting.getByCode(part.charAt(0));
					if (code == ChatFormatting.RESET) color = plain;
					else if (code != null && TextColor.fromLegacyFormat(code) != null) color = TextColor.fromLegacyFormat(code).getValue();
					part = part.substring(1);
				}
				if (part.isEmpty()) continue;
				int shown = readable(color, 85) & 0xFFFFFF;
				result.append(Component.literal(part).withStyle(type.style().withColor(shown)));
			}
			return Optional.empty();
		}, Style.EMPTY);
		return result;
	}

	static void text(GuiGraphicsExtractor graphics, Component text, int x, int y) {
		graphics.text(font(), text, x, y, 0xFFFFFFFF, false);
	}

	static int width(Component text) {
		return font().width(text);
	}

	private static Font font() {
		return Minecraft.getInstance().font;
	}

	static void text(GuiGraphicsExtractor graphics, Type type, String text, int x, int y, int color) {
		// All fonts share one baseline, so the larger title font needs room above it.
		graphics.text(font(), type.of(text), x, type == Type.TITLE ? y + 4 : y, color, false);
	}

	static void right(GuiGraphicsExtractor graphics, Type type, String text, int right, int y, int color) {
		text(graphics, type, text, right - width(type, text), y, color);
	}

	static void center(GuiGraphicsExtractor graphics, Type type, String text, int center, int y, int color) {
		text(graphics, type, text, center - width(type, text) / 2, y, color);
	}

	static int width(Type type, String text) {
		return font().width(type.of(text));
	}

	static String trim(Type type, String text, int width) {
		if (width(type, text) <= width) return text;
		int room = Math.max(0, width - width(type, "..."));
		int end = text.length();
		while (end > 0 && width(type, text.substring(0, end)) > room) end--;
		return text.substring(0, end).stripTrailing() + "...";
	}

	// ---- shapes

	static void round(GuiGraphicsExtractor graphics, int x, int y, int width, int height, int radius, int color) {
		round(graphics, x, y, width, height, radius, color, color);
	}

	/** A rounded rectangle, optionally fading from left to right. */
	static void round(GuiGraphicsExtractor graphics, int x, int y, int width, int height, int radius, int left, int right) {
		if (width <= 0 || height <= 0) return;
		int r = Math.min(radius, Math.min(width, height) / 2);
		corner(graphics, x, y, r, 0, 0, left);
		corner(graphics, x, y + height - r, r, 0, 1, left);
		corner(graphics, x + width - r, y, r, 1, 0, right);
		corner(graphics, x + width - r, y + height - r, r, 1, 1, right);
		graphics.fill(x, y + r, x + r, y + height - r, left);
		graphics.fill(x + width - r, y + r, x + width, y + height - r, right);
		gradient(graphics, x + r, y, width - r * 2, height, left, right);
	}

	private static void corner(GuiGraphicsExtractor graphics, int x, int y, int radius, int u, int v, int color) {
		if (radius == 0) return;
		int half = radius * pixelScale();
		graphics.blit(RenderPipelines.GUI_TEXTURED, Raster.circle(half * 2), x, y, u * half, v * half, radius, radius, half, half, half * 2, half * 2, color);
	}

	/** The outline of a rounded rectangle, one screen pixel thin at any GUI scale. */
	static void border(GuiGraphicsExtractor graphics, int x, int y, int width, int height, int radius, int color) {
		int scale = pixelScale();
		int r = Math.min(radius, Math.min(width, height) / 2) * scale;
		int w = width * scale;
		int h = height * scale;
		graphics.pose().pushMatrix();
		graphics.pose().translate(x, y);
		graphics.pose().scale(1f / scale, 1f / scale);
		Identifier ring = Raster.ring(r * 2);
		for (int corner = 0; corner < 4; corner++) {
			int right = corner % 2;
			int bottom = corner / 2;
			graphics.blit(RenderPipelines.GUI_TEXTURED, ring, right * (w - r), bottom * (h - r), right * r, bottom * r, r, r, r, r, r * 2, r * 2, color);
		}
		graphics.fill(r, 0, w - r, 1, color);
		graphics.fill(r, h - 1, w - r, h, color);
		graphics.fill(0, r, 1, h - r, color);
		graphics.fill(w - 1, r, w, h - r, color);
		graphics.pose().popMatrix();
	}

	/** A flat surface with a hairline border, the basis of everything that can be pointed at. */
	static void surface(GuiGraphicsExtractor graphics, int x, int y, int width, int height, boolean hovered) {
		round(graphics, x, y, width, height, 5, hovered ? ELEMENT_HOVER : ELEMENT);
		border(graphics, x, y, width, height, 5, hovered ? 0x38FFFFFF : DIVIDER);
	}

	/** Like {@link #surface}, but softly lit in a color. */
	static void tinted(GuiGraphicsExtractor graphics, int x, int y, int width, int height, int color, boolean hovered) {
		round(graphics, x, y, width, height, 5, alpha(color, hovered ? 0x4C : 0x32));
		border(graphics, x, y, width, height, 5, alpha(color, hovered ? 0xB0 : 0x78));
	}

	static void gradient(GuiGraphicsExtractor graphics, int x, int y, int width, int height, int left, int right) {
		if (width <= 0) return;
		if (left == right) {
			graphics.fill(x, y, x + width, y + height, left);
			return;
		}
		// The game only blends from top to bottom, so turn that by 90 degrees: a smooth gradient without visible steps.
		graphics.pose().pushMatrix();
		graphics.pose().translate(x, y + height);
		graphics.pose().rotate((float) (-Math.PI / 2));
		graphics.fillGradient(0, 0, height, width, left, right);
		graphics.pose().popMatrix();
	}

	static void shadow(GuiGraphicsExtractor graphics, int x, int y, int width, int height, int color) {
		int s = 16;
		int[] xs = {x - s, x + s, x + width - s, x + width + s};
		int[] ys = {y - s, y + s, y + height - s, y + height + s};
		for (int row = 0; row < 3; row++) {
			for (int column = 0; column < 3; column++) {
				int w = xs[column + 1] - xs[column];
				int h = ys[row + 1] - ys[row];
				if (w > 0 && h > 0) {
					graphics.blit(RenderPipelines.GUI_TEXTURED, SHADOW, xs[column], ys[row], column * 96, row * 96, w, h, 96, 96, 288, 288, color);
				}
			}
		}
	}

	static void panel(GuiGraphicsExtractor graphics, int x, int y, int width, int height) {
		shadow(graphics, x, y, width, height, 0xC0000000);
		round(graphics, x, y, width, height, 8, PANEL);
		border(graphics, x, y, width, height, 8, DIVIDER);
	}

	static void glow(GuiGraphicsExtractor graphics, int centerX, int centerY, int radius, int color) {
		graphics.blit(RenderPipelines.GUI_TEXTURED, GLOW, centerX - radius, centerY - radius, 0, 0, radius * 2, radius * 2, 256, 256, 256, 256, color);
	}

	static void icon(GuiGraphicsExtractor graphics, Icon icon, int x, int y, int size, int color) {
		int index = icon.ordinal();
		int cell = size * pixelScale();
		graphics.blit(RenderPipelines.GUI_TEXTURED, Raster.icons(cell), x, y, index % 5 * cell, index / 5 * cell, size, size, cell, cell, cell * 5, cell * 6, color);
	}

	/** A horizontal line, one screen pixel thin. */
	static void hairline(GuiGraphicsExtractor graphics, int x, int y, int width, int color) {
		if (width <= 0) return;
		int scale = pixelScale();
		graphics.pose().pushMatrix();
		graphics.pose().translate(x, y);
		graphics.pose().scale(1f / scale, 1f / scale);
		graphics.fill(0, 0, width * scale, 1, color);
		graphics.pose().popMatrix();
	}

	static void bar(GuiGraphicsExtractor graphics, int x, int y, int width, int height, double fraction) {
		round(graphics, x, y, width, height, height / 2, TRACK);
		if (fraction <= 0) return;
		int filled = Math.max(height, (int) (width * fraction));
		round(graphics, x, y, filled, height, height / 2, ACCENT, mix(ACCENT, ACCENT_2, Math.max(0.3, fraction)));
	}

	/** Part of a circle, starting at the top. */
	static void arc(GuiGraphicsExtractor graphics, int centerX, int centerY, double radius, double thickness, double from, double to, int color) {
		int scale = pixelScale();
		int parts = 72;
		int inner = (int) Math.round((radius - thickness / 2) * scale);
		int outer = Math.max(inner + 1, (int) Math.round((radius + thickness / 2) * scale));
		int half = Math.max(1, (int) Math.ceil(Math.PI * outer / parts));
		for (int i = (int) Math.round(from * parts); i < Math.round(to * parts); i++) {
			graphics.pose().pushMatrix();
			graphics.pose().translate(centerX, centerY);
			graphics.pose().scale(1f / scale, 1f / scale);
			graphics.pose().rotate((float) ((i + 0.5) * Math.PI * 2 / parts));
			graphics.fill(-half, -outer, half, -inner, color);
			graphics.pose().popMatrix();
		}
	}

	/** An on/off switch, 16 x 9; {@code on} runs from 0 to 1 while it moves. */
	static void toggle(GuiGraphicsExtractor graphics, int x, int y, double on) {
		round(graphics, x, y, 16, 9, 4, mix(TRACK, ACCENT, on), mix(TRACK, ACCENT_2, on));
		round(graphics, x + 1 + (int) Math.round(on * 7), y + 1, 7, 7, 3, mix(MUTED, 0xFFFFFFFF, on));
	}

	record Line(Type type, String text, int color, String value, int valueColor) {
		static Line of(Type type, String text, int color) {
			return new Line(type, text, color, "", 0);
		}
	}

	static void tooltip(GuiGraphicsExtractor graphics, List<Line> lines, int mouseX, int mouseY, int accent) {
		int width = 0;
		for (Line line : lines) width = Math.max(width, width(line.type, line.text) + (line.value.isEmpty() ? 0 : 14 + width(line.type, line.value)));
		width += 16;
		int height = lines.size() * 10 + 11;
		int x = mouseX + 10 + width > graphics.guiWidth() - 4 ? Math.max(4, mouseX - 10 - width) : mouseX + 10;
		int y = Math.clamp(mouseY - 8, 4, Math.max(4, graphics.guiHeight() - 4 - height));
		graphics.nextStratum();
		shadow(graphics, x, y, width, height, 0xE0000000);
		round(graphics, x, y, width, height, 6, 0xFA111117);
		border(graphics, x, y, width, height, 6, alpha(accent, 0x70));
		for (int i = 0; i < lines.size(); i++) {
			Line line = lines.get(i);
			text(graphics, line.type, line.text, x + 8, y + 7 + i * 10, line.color);
			if (!line.value.isEmpty()) right(graphics, line.type, line.value, x + width - 8, y + 7 + i * 10, line.valueColor);
		}
	}
}
