package dev.astravex.extra;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.astravex.Astravex;
import dev.astravex.Style;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.ClientAsset;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.PlayerSkin;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Stream;

/** Capes and wings for the own player, from the mod's designs or the player's pictures. */
public final class Capes {
	public static final String NONE = "None";
	private static final List<String> CAPES = List.of("Aurora", "Galaxy", "Flame", "Plain");
	private static final List<String> WINGS = List.of("Angel", "Dragon", "Butterfly");
	/** Texture pixels for each pixel of the model. */
	private static final int DETAIL = 16;
	private static final int WING = 256;
	private static final String PICTURES = "png|jpe?g";
	private static final long LARGEST = 40_000_000;

	private static final Map<String, Identifier> TEXTURES = new HashMap<>();
	private static Identifier cape;
	private static String capeKey = "";
	private static MovingCape moving;

	/** Colors as 0xAARRGGBB. */
	public record Picture(int width, int height, int[] pixels) {
		/** The average of a part of the picture; transparent pixels don't add their color. */
		int average(double left, double top, double right, double bottom) {
			double[] sum = new double[4];
			double area = 0;
			for (int y = Math.max(0, (int) top); y < Math.min(height, Math.ceil(bottom)); y++) {
				double h = Math.min(y + 1, bottom) - Math.max(y, top);
				for (int x = Math.max(0, (int) left); x < Math.min(width, Math.ceil(right)); x++) {
					double part = h * (Math.min(x + 1, right) - Math.max(x, left));
					int pixel = pixels[y * width + x];
					double alpha = (pixel >>> 24) * part;
					sum[0] += alpha;
					for (int i = 1; i < 4; i++) sum[i] += (pixel >> 24 - i * 8 & 0xFF) * alpha;
					area += part;
				}
			}
			if (sum[0] <= 0) return 0;
			int result = (int) Math.round(sum[0] / area) << 24;
			for (int i = 1; i < 4; i++) result |= (int) Math.round(sum[i] / sum[0]) << 24 - i * 8;
			return result;
		}

		/** @param cover fill everything and cut what is too much, or show it all and leave edges empty */
		Picture resize(int newWidth, int newHeight, boolean cover) {
			double scale = cover ? Math.min(width / (double) newWidth, height / (double) newHeight) : Math.max(width / (double) newWidth, height / (double) newHeight);
			double left = (width - newWidth * scale) / 2;
			double top = (height - newHeight * scale) / 2;
			int[] result = new int[newWidth * newHeight];
			for (int y = 0; y < newHeight; y++) {
				for (int x = 0; x < newWidth; x++) result[y * newWidth + x] = average(left + x * scale, top + y * scale, left + (x + 1) * scale, top + (y + 1) * scale);
			}
			return new Picture(newWidth, newHeight, result);
		}
	}

	private Capes() {
	}

	// ---- pictures

	/** Every picture in here can become a cape or wings. */
	public static Path folder() {
		return FabricLoader.getInstance().getConfigDir().resolve("astravex").resolve("pictures");
	}

	private static List<String> own(String endings) {
		if (!Files.isDirectory(folder())) return List.of();
		try (Stream<Path> files = Files.list(folder())) {
			return files.map(file -> file.getFileName().toString()).filter(name -> name.toLowerCase(Locale.ROOT).matches(".+\\.(" + endings + ")")).sorted().limit(100).toList();
		} catch (IOException e) {
			Astravex.LOGGER.warn("Could not look for pictures", e);
			return List.of();
		}
	}

	private static List<String> names(List<String> designs, String endings) {
		List<String> names = new ArrayList<>(List.of(NONE));
		names.addAll(designs);
		names.addAll(own(endings));
		return names;
	}

	public static List<String> capes() {
		List<String> names = names(CAPES, PICTURES + "|gif");
		names.addAll(1 + CAPES.size(), MovingCape.DESIGNS);
		return names;
	}

	public static List<String> wings() {
		return names(WINGS, PICTURES);
	}

	/** What can lie behind a menu. */
	public static List<String> menus() {
		return names(CAPES.subList(0, 3), PICTURES);
	}

	/** @return a menu's background in exactly this size, with round corners */
	public static Picture menu(String name, int width, int height, int radius) throws IOException {
		Picture picture = load(name, CAPES, "cape").resize(width, height, true);
		for (int y = 0; y < height; y++) {
			for (int x = 0; x < width; x++) {
				double dx = Math.max(0, radius - Math.min(x + 0.5, width - x - 0.5));
				double dy = Math.max(0, radius - Math.min(y + 0.5, height - y - 0.5));
				double inside = Math.clamp(radius - Math.hypot(dx, dy) + 0.5, 0, 1);
				if (inside < 1) picture.pixels[y * width + x] = picture.pixels[y * width + x] & 0xFFFFFF | (int) ((picture.pixels[y * width + x] >>> 24) * inside) << 24;
			}
		}
		return picture;
	}

	/** Reads all pictures again, for files that were exchanged. */
	public static void reload() {
		TEXTURES.values().stream().filter(java.util.Objects::nonNull).forEach(Minecraft.getInstance().getTextureManager()::release);
		TEXTURES.clear();
		capeKey = "";
		dev.astravex.ui.MenuLook.forget();
	}

	private static Picture load(String name, List<String> designs, String kind) throws IOException {
		if (designs.contains(name)) {
			try (InputStream in = Capes.class.getResourceAsStream("/assets/astravex/textures/" + kind + "/" + name.toLowerCase(Locale.ROOT) + ".png")) {
				return picture(ImageIO.read(in));
			}
		}
		// Only files of the folder itself, whatever the settings say.
		if (!own(PICTURES + "|gif").contains(name)) throw new IOException("There is no picture " + name);
		try (InputStream in = Files.newInputStream(folder().resolve(name)); var stream = ImageIO.createImageInputStream(in)) {
			var readers = ImageIO.getImageReaders(stream);
			if (!readers.hasNext()) throw new IOException(name + " is no picture");
			var reader = readers.next();
			try {
				reader.setInput(stream);
				if ((long) reader.getWidth(0) * reader.getHeight(0) > LARGEST) throw new IOException(name + " is too large");
				return picture(reader.read(0));
			} finally {
				reader.dispose();
			}
		}
	}

	static Picture picture(BufferedImage image) {
		return new Picture(image.getWidth(), image.getHeight(), image.getRGB(0, 0, image.getWidth(), image.getHeight(), null, 0, image.getWidth()));
	}

	static int tint(int color, int tint) {
		int result = color & 0xFF000000;
		for (int shift = 0; shift < 24; shift += 8) result |= (color >> shift & 0xFF) * (tint >> shift & 0xFF) / 255 << shift;
		return result;
	}

	/** Puts a picture where the game expects the outside of a cape; everything else gets its average color. */
	static Picture layout(Picture picture, int tint) {
		return layout(picture, tint, DETAIL);
	}

	/** @param detail texture pixels for each pixel of the model */
	static Picture layout(Picture picture, int tint, int detail) {
		Picture outside = picture.resize(10 * detail, 16 * detail, true);
		int lining = 0xFF000000 | tint(picture.average(0, 0, picture.width, picture.height), 0xB0B0B0);
		int[] pixels = new int[64 * detail * 32 * detail];
		Arrays.fill(pixels, tint(lining, tint));
		for (int y = 0; y < outside.height; y++) {
			for (int x = 0; x < outside.width; x++) {
				int pixel = outside.pixels[y * outside.width + x];
				int alpha = pixel >>> 24;
				int solid = 0xFF000000;
				for (int shift = 0; shift < 24; shift += 8) solid |= ((pixel >> shift & 0xFF) * alpha + (lining >> shift & 0xFF) * (255 - alpha)) / 255 << shift;
				pixels[(y + detail) * 64 * detail + x + detail] = tint(solid, tint);
			}
		}
		return new Picture(64 * detail, 32 * detail, pixels);
	}

	public static Identifier register(String path, Picture picture) {
		NativeImage image = new NativeImage(picture.width, picture.height, false);
		for (int y = 0; y < picture.height; y++) {
			for (int x = 0; x < picture.width; x++) image.setPixel(x, y, picture.pixels[y * picture.width + x]);
		}
		Identifier id = Identifier.fromNamespaceAndPath("astravex", path);
		Minecraft.getInstance().getTextureManager().register(id, new DynamicTexture(id::toString, image));
		return id;
	}

	private static Identifier cape(Style.Cape style) {
		if (style.cape.equals(NONE)) return null;
		int tint = style.cape.equals("Plain") ? style.capeColor : 0xFFFFFF;
		String key = style.cape + "|" + tint;
		if (key.equals(capeKey)) return moving != null ? moving.now(style.speed) : cape;
		capeKey = key;
		if (moving != null) moving.close();
		moving = null;
		if (MovingCape.DESIGNS.contains(style.cape)) {
			moving = new MovingCape(style.cape, frames -> MovingCape.design(key.substring(0, key.lastIndexOf('|')), frames));
			return null;
		}
		if (style.cape.toLowerCase(Locale.ROOT).endsWith(".gif") && own("gif").contains(style.cape)) {
			Path file = folder().resolve(style.cape);
			moving = new MovingCape(style.cape, frames -> {
				try (InputStream in = Files.newInputStream(file)) {
					MovingCape.gif(in, frames);
				}
			});
			return null;
		}
		try {
			cape = register("cape", layout(load(style.cape, CAPES, "cape"), tint));
		} catch (IOException | RuntimeException e) {
			Astravex.LOGGER.warn("Could not load the cape: {}", e.toString());
			cape = null;
		}
		return cape;
	}

	private static Identifier wings(String name) {
		if (name.equals(NONE)) return null;
		// Failures are remembered as well, or they would repeat in every frame.
		if (!TEXTURES.containsKey(name)) {
			Identifier id = null;
			try {
				id = register("wings/" + Integer.toHexString(name.hashCode()), load(name, WINGS, "wings").resize(WING, WING, false));
			} catch (IOException | RuntimeException e) {
				Astravex.LOGGER.warn("Could not load the wings: {}", e.toString());
			}
			TEXTURES.put(name, id);
		}
		return TEXTURES.get(name);
	}

	/** @return how many pictures of the moving cape are there already */
	public static int frames() {
		return moving == null ? 0 : moving.frames();
	}

	// ---- the player

	public static void dress(AvatarRenderState state) {
		Style.Cape style = Extras.style().cape;
		Identifier texture = style.on ? cape(style) : null;
		if (texture == null) return;
		PlayerSkin skin = state.skin;
		state.skin = new PlayerSkin(skin.body(), new ClientAsset.ResourceTexture(texture, texture), skin.elytra(), skin.model(), skin.secure());
		state.showCape = true;
	}

	/** Two flat wings that hang on the back and move with the body. */
	public static void drawWings(PoseStack pose, SubmitNodeCollector collector, int light, AvatarRenderState state, ModelPart body) {
		Style.Cape style = Extras.style().cape;
		if (!style.on || state.isInvisible) return;
		Identifier texture = wings(style.wings);
		if (texture == null) return;
		double time = System.currentTimeMillis() % 1_000_000 / 1000.0;
		double speed = 1 + Math.min(1.5, state.walkAnimationSpeed);
		float angle = (float) (28 + Math.sin(time * 2.4) * 11 * style.flap * speed);
		float size = 1.35f * style.wingSize;
		int color = 0xFF000000 | style.wingColor;
		pose.pushPose();
		body.translateAndRotate(pose);
		pose.translate(0, 0.22f, state.chestEquipment.isEmpty() ? 0.14f : 0.2f);
		for (int side = -1; side <= 1; side += 2) {
			pose.pushPose();
			pose.translate(side * 0.06f, 0, 0);
			pose.mulPose(Axis.YP.rotationDegrees(-side * angle));
			float x = side * size;
			collector.submitCustomGeometry(pose, RenderTypes.entityTranslucent(texture), (place, buffer) -> {
				// The shoulder is at 55 % of the picture's height.
				float top = -0.55f * size;
				float bottom = 0.45f * size;
				corner(buffer, place, 0, top, 0, 0, color, light);
				corner(buffer, place, 0, bottom, 0, 1, color, light);
				corner(buffer, place, x, bottom, 1, 1, color, light);
				corner(buffer, place, x, top, 1, 0, color, light);
			});
			pose.popPose();
		}
		pose.popPose();
	}

	private static void corner(com.mojang.blaze3d.vertex.VertexConsumer buffer, PoseStack.Pose place, float x, float y, float u, float v, int color, int light) {
		// The game shades front and back by this; straight back is the direction that is equally bright on both.
		buffer.addVertex(place, x, y, 0).setColor(color).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(place, 0, 0, 1);
	}
}
