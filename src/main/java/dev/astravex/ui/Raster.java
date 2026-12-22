package dev.astravex.ui;

import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.Identifier;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;

/**
 * Draws shapes and icons into textures of exactly the size they have on the screen. The game scales interface textures without
 * smoothing them, which is what makes round corners and small icons look jagged; here one texture pixel is one screen pixel.
 */
final class Raster {
	private static final Map<String, Identifier> CACHE = new HashMap<>();
	private static NativeImage icons;

	private interface Alpha {
		/** @return coverage of a pixel, 0 to 1 */
		double at(int x, int y);
	}

	private Raster() {
	}

	private static Identifier texture(String name, int width, int height, Alpha alpha) {
		return CACHE.computeIfAbsent(name, key -> {
			NativeImage image = new NativeImage(width, height, false);
			for (int y = 0; y < height; y++) {
				for (int x = 0; x < width; x++) {
					image.setPixel(x, y, Ui.alpha(0xFFFFFF, (int) Math.round(Math.clamp(alpha.at(x, y), 0, 1) * 255)));
				}
			}
			Identifier id = Identifier.fromNamespaceAndPath("astravex", "raster/" + key);
			Minecraft.getInstance().getTextureManager().register(id, new DynamicTexture(id::toString, image));
			return id;
		});
	}

	private static double distance(int x, int y, int diameter) {
		return Math.hypot(x + 0.5 - diameter / 2.0, y + 0.5 - diameter / 2.0);
	}

	/** A filled circle; its quarters are the corners of rounded rectangles. */
	static Identifier circle(int diameter) {
		return texture("circle_" + diameter, diameter, diameter, (x, y) -> diameter / 2.0 - distance(x, y, diameter) + 0.5);
	}

	/** The outline of that circle, one pixel wide. */
	static Identifier ring(int diameter) {
		return texture("ring_" + diameter, diameter, diameter, (x, y) -> {
			double inside = diameter / 2.0 - distance(x, y, diameter) + 0.5;
			return Math.clamp(inside, 0, 1) - Math.clamp(inside - 1, 0, 1);
		});
	}

	/** All icons in 5 x 5 cells of the given size, each pixel being the average of the part of the original it covers. */
	static Identifier icons(int cell) {
		if (icons == null) {
			try (InputStream in = Objects.requireNonNull(Raster.class.getResourceAsStream("/assets/astravex/textures/gui/icons.png"))) {
				icons = NativeImage.read(in);
			} catch (IOException e) {
				throw new UncheckedIOException(e);
			}
		}
		double step = icons.getWidth() / 5.0 / cell;
		return texture("icons_" + cell, cell * 5, cell * 5, (x, y) -> average(x * step, y * step, step));
	}

	private static double average(double left, double top, double size) {
		double sum = 0;
		for (int y = (int) top; y < Math.min(icons.getHeight(), top + size); y++) {
			double height = Math.min(y + 1, top + size) - Math.max(y, top);
			for (int x = (int) left; x < Math.min(icons.getWidth(), left + size); x++) {
				sum += (icons.getPixel(x, y) >>> 24) * height * (Math.min(x + 1, left + size) - Math.max(x, left));
			}
		}
		return sum / (size * size * 255);
	}
}
