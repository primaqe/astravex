package dev.astravex.extra;

import com.google.gson.Gson;
import dev.astravex.Settings;
import dev.astravex.Style;

import java.util.List;

/** Saves everything about the player's looks and puts it on again. */
public final class Outfits {
	public static final int COUNT = 6;
	private static final Gson GSON = new Gson();

	private Outfits() {
	}

	private static <T> T copy(T value, Class<T> type) {
		return GSON.fromJson(GSON.toJson(value), type);
	}

	public static Style.Outfit get(Style style, int index) {
		List<Style.Outfit> saved = style.outfits.saved;
		while (saved.size() <= index) saved.add(new Style.Outfit());
		return saved.get(index);
	}

	public static boolean empty(Style style, int index) {
		return get(style, index).hand == null;
	}

	public static String name(Style style, int index) {
		String name = get(style, index).name;
		return name.isBlank() ? "Outfit " + (index + 1) : name;
	}

	public static void save(Settings settings, int index) {
		Style style = settings.style;
		Style.Outfit outfit = get(style, index);
		outfit.hand = copy(style.hand, Style.Hand.class);
		outfit.swing = copy(style.swing, Style.Swing.class);
		outfit.skins = copy(style.skins, Style.Skins.class);
		outfit.trail = copy(style.trail, Style.Trail.class);
		outfit.pet = copy(style.pet, Style.Pet.class);
		outfit.cape = copy(style.cape, Style.Cape.class);
		outfit.hat = copy(style.hat, Style.Hat.class);
		outfit.glint = copy(style.glint, Style.Glint.class);
		outfit.buddy = copy(style.buddy, Style.Buddy.class);
		outfit.sizeX = settings.sizeX;
		outfit.sizeY = settings.sizeY;
		outfit.sizeZ = settings.sizeZ;
	}

	/** @return false if there is nothing to put on */
	public static boolean wear(Settings settings, int index) {
		Style style = settings.style;
		if (!style.outfits.on || empty(style, index)) return false;
		Style.Outfit outfit = get(style, index);
		// Copies, or later changes would reach into the saved outfit.
		style.hand = copy(outfit.hand, Style.Hand.class);
		style.swing = copy(outfit.swing, Style.Swing.class);
		style.skins = copy(outfit.skins, Style.Skins.class);
		style.trail = copy(outfit.trail, Style.Trail.class);
		style.pet = copy(outfit.pet, Style.Pet.class);
		style.cape = copy(outfit.cape, Style.Cape.class);
		// Outfits from older versions don't have these.
		style.hat = outfit.hat == null ? new Style.Hat() : copy(outfit.hat, Style.Hat.class);
		style.glint = outfit.glint == null ? new Style.Glint() : copy(outfit.glint, Style.Glint.class);
		style.buddy = outfit.buddy == null ? new Style.Buddy() : copy(outfit.buddy, Style.Buddy.class);
		settings.sizeX = outfit.sizeX;
		settings.sizeY = outfit.sizeY;
		settings.sizeZ = outfit.sizeZ;
		return true;
	}
}
