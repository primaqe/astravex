package dev.astravex.extra;

import com.google.gson.Gson;
import dev.astravex.Style;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.DyedItemColor;

import java.awt.Color;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** Gives cape, wings, hat, trail, glint and menus the colors of the worn armor, and the old ones back later. */
public final class ArmorMatch {
	private static final Gson GSON = new Gson();
	private static final Map<String, Integer> MATERIALS = Map.of("diamond", 0x4AEDD9, "golden", 0xFAD64A, "iron", 0xD8D8E0, "chainmail", 0x9AA0A6, "netherite", 0x6B5B73, "turtle", 0x47BF4A, "copper", 0xE77C56, "leather", 0xA06540);
	private static final String PLAIN = "Plain";

	/** @param weight how much of the player it covers */
	record Piece(int color, double weight) {
	}

	private static final class Before {
		String cape;
		int capeColor;
		int wingColor;
		int hatColor;
		int hatSecond;
		boolean hatRainbow;
		int trailColor;
		boolean trailRainbow;
		int glintColor;
		boolean glintRainbow;
		String menuPicture;
		int menuColor;
		int themePreset;
		int themeColor;
	}

	private static int[] worn;
	private static int[] seen;
	private static int same;

	private ArmorMatch() {
	}

	/** @param ownTheme the number of the theme with a color of the player's choice @return whether something was changed */
	public static boolean tick(LocalPlayer player, Style style, int ownTheme) {
		if (!style.match.on) {
			worn = null;
			return restore(style);
		}
		int[] colors = pick(pieces(player));
		if (colors == null) return false;
		// Some dyes change all the time; wait until a color stays.
		same = seen != null && near(seen, colors) ? same + 1 : 0;
		seen = colors;
		if (same < 2 || worn != null && near(worn, colors)) return false;
		worn = colors;
		apply(style, colors, ownTheme);
		return true;
	}

	/** Paints everything anew, also what the player changed since. */
	public static void again() {
		worn = null;
		same = 2;
	}

	private static boolean near(int[] a, int[] b) {
		int distance = 0;
		for (int shift = 0; shift < 24; shift += 8) distance += Math.abs((a[0] >> shift & 0xFF) - (b[0] >> shift & 0xFF)) + Math.abs((a[1] >> shift & 0xFF) - (b[1] >> shift & 0xFF));
		return distance < 40;
	}

	private static List<Piece> pieces(LocalPlayer player) {
		List<Piece> pieces = new ArrayList<>();
		EquipmentSlot[] slots = {EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET, EquipmentSlot.HEAD};
		double[] weights = {1, 0.75, 0.4, 0.5};
		for (int i = 0; i < slots.length; i++) {
			ItemStack stack = Skins.look(player.getItemBySlot(slots[i]));
			int color = color(stack);
			if (color >= 0) pieces.add(new Piece(color, weights[i]));
		}
		return pieces;
	}

	/** @return -1 for things like heads, whose color nobody knows */
	private static int color(ItemStack stack) {
		if (stack.isEmpty()) return -1;
		DyedItemColor dye = stack.get(DataComponents.DYED_COLOR);
		if (dye != null) return dye.rgb() & 0xFFFFFF;
		String item = BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath();
		return MATERIALS.getOrDefault(item.split("_")[0], -1);
	}

	/** Averages are always brown, so this takes the most striking color, and another one next to it. @return null without armor */
	static int[] pick(List<Piece> pieces) {
		Piece first = null;
		for (Piece piece : pieces) {
			if (first == null || strength(piece) > strength(first)) first = piece;
		}
		if (first == null) return null;
		Piece second = null;
		for (Piece piece : pieces) {
			if (distance(piece.color, first.color) > 90 && (second == null || strength(piece) > strength(second))) second = piece;
		}
		float[] hsb = hsb(first.color);
		// Black would be invisible as a glow and in menus.
		int main = Color.HSBtoRGB(hsb[0], hsb[1], Math.max(hsb[2], 0.55f)) & 0xFFFFFF;
		int other = second != null ? second.color : Color.HSBtoRGB(hsb[0], hsb[1] * 0.5f, 1) & 0xFFFFFF;
		return new int[]{main, other};
	}

	private static double strength(Piece piece) {
		float[] hsb = hsb(piece.color);
		return piece.weight * (0.25 + hsb[1] * hsb[2]);
	}

	private static float[] hsb(int color) {
		return Color.RGBtoHSB(color >> 16 & 0xFF, color >> 8 & 0xFF, color & 0xFF, null);
	}

	private static int distance(int a, int b) {
		return Math.abs((a >> 16 & 0xFF) - (b >> 16 & 0xFF)) + Math.abs((a >> 8 & 0xFF) - (b >> 8 & 0xFF)) + Math.abs((a & 0xFF) - (b & 0xFF));
	}

	static void apply(Style style, int[] colors, int ownTheme) {
		Style.Match match = style.match;
		if (match.before == null) {
			Before before = new Before();
			before.cape = style.cape.cape;
			before.capeColor = style.cape.capeColor;
			before.wingColor = style.cape.wingColor;
			before.hatColor = style.hat.color;
			before.hatSecond = style.hat.second;
			before.hatRainbow = style.hat.rainbow;
			before.trailColor = style.trail.color;
			before.trailRainbow = style.trail.rainbow;
			before.glintColor = style.glint.color;
			before.glintRainbow = style.glint.rainbow;
			before.menuPicture = style.menu.picture;
			before.menuColor = style.menu.color;
			before.themePreset = style.theme.preset;
			before.themeColor = style.theme.color;
			match.before = GSON.toJson(before);
		}
		if (match.cape) {
			style.cape.capeColor = colors[0];
			// Pictures have colors of their own.
			if (!style.cape.cape.equals(Capes.NONE)) style.cape.cape = PLAIN;
		}
		if (match.wings) style.cape.wingColor = colors[0];
		if (match.hat) {
			style.hat.color = colors[0];
			style.hat.second = colors[1];
			style.hat.rainbow = false;
		}
		if (match.trail) {
			style.trail.color = colors[0];
			style.trail.rainbow = false;
		}
		if (match.glint) {
			style.glint.color = colors[0];
			style.glint.rainbow = false;
		}
		if (match.menu) {
			style.menu.picture = Capes.NONE;
			float[] hsb = hsb(colors[0]);
			style.menu.color = Color.HSBtoRGB(hsb[0], Math.min(hsb[1], 0.7f), 0.22f) & 0xFFFFFF;
		}
		if (match.theme) {
			style.theme.preset = ownTheme;
			style.theme.color = colors[0];
		}
	}

	static boolean restore(Style style) {
		if (style.match.before == null) return false;
		Before before = GSON.fromJson(style.match.before, Before.class);
		style.match.before = null;
		style.cape.cape = before.cape;
		style.cape.capeColor = before.capeColor;
		style.cape.wingColor = before.wingColor;
		style.hat.color = before.hatColor;
		style.hat.second = before.hatSecond;
		style.hat.rainbow = before.hatRainbow;
		style.trail.color = before.trailColor;
		style.trail.rainbow = before.trailRainbow;
		style.glint.color = before.glintColor;
		style.glint.rainbow = before.glintRainbow;
		style.menu.picture = before.menuPicture;
		style.menu.color = before.menuColor;
		style.theme.preset = before.themePreset;
		style.theme.color = before.themeColor;
		return true;
	}
}
