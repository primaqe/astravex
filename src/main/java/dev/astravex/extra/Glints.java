package dev.astravex.extra;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import dev.astravex.Astravex;
import dev.astravex.Style;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.feature.ItemFeatureRenderer;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.Identifier;

import java.awt.Color;
import java.io.IOException;
import java.io.InputStream;
import java.util.HashMap;
import java.util.Map;

/** Enchanted items shine in the player's color. */
public final class Glints {
	private static final int RAINBOW = 24;
	private static final long ROUND_MS = 6000;
	/** One texture for each color in use; null where the original could not be read. */
	private static final Map<String, Identifier> TEXTURES = new HashMap<>();
	private static int last = -1;

	/** The game's own shine is smooth, so this has to be as well. */
	private static final class Smooth extends DynamicTexture {
		Smooth(String name, NativeImage image) {
			super(() -> name, image);
			sampler = RenderSystem.getSamplerCache().getRepeat(FilterMode.LINEAR);
		}
	}

	private Glints() {
	}

	/** @return what to draw instead of the game's texture */
	public static Identifier texture(Identifier original) {
		boolean armor = original.equals(ItemFeatureRenderer.ENCHANTED_GLINT_ARMOR);
		if (!armor && !original.equals(ItemFeatureRenderer.ENCHANTED_GLINT_ITEM)) return original;
		Style style = Extras.style();
		if (style == null || !style.glint.on) return original;
		int color;
		if (style.glint.rainbow) {
			int step = (int) (System.currentTimeMillis() % ROUND_MS * RAINBOW / ROUND_MS);
			color = Color.HSBtoRGB(step / (float) RAINBOW, 0.85f, 1) & 0xFFFFFF;
		} else {
			color = style.glint.color;
			if (color != last) forget();
			last = color;
		}
		Identifier own = TEXTURES.computeIfAbsent(original.getPath() + Integer.toHexString(color), key -> paint(original, color));
		return own.getNamespace().equals("astravex") ? own : original;
	}

	/** While a color is being chosen, every step on the way would stay in memory. */
	private static void forget() {
		TEXTURES.values().stream().filter(id -> id.getNamespace().equals("astravex")).forEach(Minecraft.getInstance().getTextureManager()::release);
		TEXTURES.clear();
	}

	private static Identifier paint(Identifier original, int color) {
		try (InputStream in = Minecraft.getInstance().getResourceManager().open(original); NativeImage from = NativeImage.read(in)) {
			NativeImage image = new NativeImage(from.getWidth(), from.getHeight(), false);
			for (int y = 0; y < from.getHeight(); y++) {
				for (int x = 0; x < from.getWidth(); x++) {
					int pixel = from.getPixel(x, y);
					image.setPixel(x, y, pixel & 0xFF000000 | Capes.tint(color, light(pixel) * 0x010101) & 0xFFFFFF);
				}
			}
			Identifier id = Identifier.fromNamespaceAndPath("astravex", "glint/" + (original.equals(ItemFeatureRenderer.ENCHANTED_GLINT_ARMOR) ? "armor_" : "item_") + Integer.toHexString(color));
			Minecraft.getInstance().getTextureManager().register(id, new Smooth(id.toString(), image));
			return id;
		} catch (IOException | RuntimeException e) {
			Astravex.LOGGER.warn("Could not color the enchantment glint: {}", e.toString());
			return original;
		}
	}

	private static int light(int pixel) {
		return Math.max(pixel >> 16 & 0xFF, Math.max(pixel >> 8 & 0xFF, pixel & 0xFF));
	}

	public static long time(long millis) {
		Style style = Extras.style();
		return style == null || !style.glint.on ? millis : (long) (millis * (double) style.glint.speed);
	}
}
