package dev.astravex.extra;

import dev.astravex.Astravex;
import dev.astravex.extra.Capes.Picture;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;
import org.w3c.dom.Node;

import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import java.awt.AlphaComposite;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Queue;
import java.util.concurrent.ConcurrentLinkedQueue;

/** A cape of many pictures: the mod's moving designs and the player's GIFs. The pictures are made in the background. */
final class MovingCape {
	static final List<String> DESIGNS = List.of("Living aurora", "Living galaxy", "Lava", "Starfall", "Rainbow flow");
	static final int DETAIL = 8;
	private static final int MOST = 64;
	private static final int DESIGN_MS = 60;
	private static final int UPLOADS = 3;
	private static final long LARGEST = 4_000_000;

	/** @param millis how long it stays */
	record Frame(Picture picture, int millis) {
	}

	interface Source {
		void read(java.util.function.Consumer<Frame> frames) throws IOException;
	}

	private final Queue<Frame> waiting = new ConcurrentLinkedQueue<>();
	private final List<Identifier> textures = new ArrayList<>();
	private final List<Integer> ends = new ArrayList<>();
	private volatile boolean closed;
	private double clock;
	private long last = System.nanoTime();

	MovingCape(String name, Source source) {
		Thread.ofVirtual().name("astravex-cape").start(() -> {
			try {
				source.read(frame -> {
					if (closed) throw new IllegalStateException("not needed anymore");
					waiting.add(new Frame(Capes.layout(frame.picture, 0xFFFFFF, DETAIL), frame.millis));
				});
			} catch (IOException | RuntimeException e) {
				if (!closed) Astravex.LOGGER.warn("Could not load the cape {}: {}", name, e.toString());
			}
		});
	}

	/** Call on the render thread. @return the picture for right now, null while there is none */
	Identifier now(double speed) {
		for (int i = 0; i < UPLOADS && !waiting.isEmpty(); i++) {
			Frame frame = waiting.poll();
			textures.add(Capes.register("cape/moving_" + textures.size(), frame.picture));
			ends.add((ends.isEmpty() ? 0 : ends.getLast()) + frame.millis);
		}
		long time = System.nanoTime();
		clock += Math.min(0.2e9, time - last) / 1e6 * speed;
		last = time;
		if (textures.isEmpty()) return null;
		clock %= ends.getLast();
		int index = 0;
		while (index < ends.size() - 1 && ends.get(index) <= clock) index++;
		return textures.get(index);
	}

	int frames() {
		return textures.size();
	}

	void close() {
		closed = true;
		waiting.clear();
		textures.forEach(Minecraft.getInstance().getTextureManager()::release);
		textures.clear();
		ends.clear();
	}

	// ---- GIFs

	/** GIFs only store what changes from one picture to the next. */
	static void gif(InputStream in, java.util.function.Consumer<Frame> frames) throws IOException {
		try (var stream = ImageIO.createImageInputStream(in)) {
			ImageReader reader = ImageIO.getImageReadersByFormatName("gif").next();
			try {
				reader.setInput(stream);
				int count = reader.getNumImages(true);
				int width = 0;
				int height = 0;
				Node screen = child(reader.getStreamMetadata().getAsTree("javax_imageio_gif_stream_1.0"), "LogicalScreenDescriptor");
				if (screen != null) {
					width = number(screen, "logicalScreenWidth");
					height = number(screen, "logicalScreenHeight");
				}
				if (width <= 0 || height <= 0) {
					width = reader.getWidth(0);
					height = reader.getHeight(0);
				}
				if ((long) width * height > LARGEST) throw new IOException("the GIF is too large");
				BufferedImage canvas = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
				// Long ones leave pictures out; the others stay longer.
				int step = Math.ceilDiv(count, MOST);
				int millis = 0;
				BufferedImage shown = null;
				for (int i = 0; i < count; i++) {
					Node data = reader.getImageMetadata(i).getAsTree("javax_imageio_gif_image_1.0");
					Node place = child(data, "ImageDescriptor");
					Node control = child(data, "GraphicControlExtension");
					String after = control == null ? "none" : control.getAttributes().getNamedItem("disposalMethod").getNodeValue();
					int delay = control == null ? 0 : number(control, "delayTime") * 10;
					BufferedImage before = after.equals("restoreToPrevious") ? copy(canvas) : null;
					BufferedImage part = reader.read(i);
					int x = place == null ? 0 : number(place, "imageLeftPosition");
					int y = place == null ? 0 : number(place, "imageTopPosition");
					Graphics2D graphics = canvas.createGraphics();
					graphics.drawImage(part, x, y, null);
					graphics.dispose();
					if (i % step == 0) shown = copy(canvas);
					// Browsers slow down GIFs without a time as well.
					millis += delay < 20 ? 100 : delay;
					if (i % step == step - 1 || i == count - 1) {
						frames.accept(new Frame(Capes.picture(shown), millis));
						millis = 0;
					}
					if (before != null) canvas = before;
					if (after.equals("restoreToBackgroundColor")) {
						Graphics2D clear = canvas.createGraphics();
						clear.setComposite(AlphaComposite.Clear);
						clear.fillRect(x, y, part.getWidth(), part.getHeight());
						clear.dispose();
					}
				}
			} finally {
				reader.dispose();
			}
		}
	}

	private static BufferedImage copy(BufferedImage image) {
		BufferedImage copy = new BufferedImage(image.getWidth(), image.getHeight(), BufferedImage.TYPE_INT_ARGB);
		Graphics2D graphics = copy.createGraphics();
		graphics.drawImage(image, 0, 0, null);
		graphics.dispose();
		return copy;
	}

	private static Node child(Node node, String name) {
		for (Node child = node == null ? null : node.getFirstChild(); child != null; child = child.getNextSibling()) {
			if (child.getNodeName().equals(name)) return child;
		}
		return null;
	}

	private static int number(Node node, String name) {
		Node value = node.getAttributes().getNamedItem(name);
		return value == null ? 0 : Integer.parseInt(value.getNodeValue());
	}

	// ---- designs; everything repeats after one round of t

	static void design(String name, java.util.function.Consumer<Frame> frames) {
		int width = 10 * DETAIL;
		int height = 16 * DETAIL;
		for (int i = 0; i < MOST; i++) {
			double t = i / (double) MOST;
			int[] pixels = new int[width * height];
			for (int y = 0; y < height; y++) {
				for (int x = 0; x < width; x++) pixels[y * width + x] = 0xFF000000 | color(name, x / (double) width, y / (double) height, t);
			}
			frames.accept(new Frame(new Picture(width, height, pixels), DESIGN_MS));
		}
	}

	private static double wave(double value) {
		return Math.sin(value * Math.PI * 2);
	}

	static int color(String name, double x, double y, double t) {
		return switch (name) {
			case "Living aurora" -> {
				double light = 0;
				double tone = 0;
				for (int i = 0; i < 3; i++) {
					double line = 0.32 + i * 0.16 + 0.09 * wave(x * (0.7 + i * 0.4) + t + i * 0.3) + 0.05 * wave(x * 2.1 - t * (i + 1) + i * 0.6);
					double below = y - line;
					double part = below > 0 ? Math.exp(-below * (5 + i)) * Math.min(1, below * 22) : 0;
					part *= 0.7 + 0.3 * wave(x * 5 + i + t * 2);
					light += part;
					tone += part * i;
				}
				double star = star(x, y, 40, t);
				yield mix(mix(0x060A22, 0x14104A, y), Color.HSBtoRGB((float) (0.42 + 0.13 * tone / Math.max(0.01, light)), 0.8f, 1), Math.min(1, light), star * (1 - Math.min(1, light * 1.5)));
			}
			case "Living galaxy" -> {
				double dx = (x - 0.5) * 0.72;
				double dy = y - 0.46;
				double far = Math.hypot(dx, dy) + 1e-6;
				double angle = Math.atan2(dy, dx) / (Math.PI * 2);
				double arms = Math.pow(0.5 + 0.5 * wave(angle * 2 + far * 3.4 - t), 1.6);
				double fine = 0.5 + 0.5 * wave(angle * 5 - far * 6 + t * 2);
				double cloud = Math.exp(-far * 3.6) * (0.35 + 0.9 * arms + 0.2 * fine * arms);
				double core = Math.exp(-far * far * 90);
				int dust = Color.HSBtoRGB((float) (0.86 - far * 0.55), 0.72f, 1);
				yield mix(mix(0x07051A, 0x120A33, y), dust, Math.min(1, cloud), Math.min(1, core * 1.1 + star(x, y, 46, t) * (1 - Math.min(1, cloud))));
			}
			case "Lava" -> {
				double heat = 0;
				for (int i = 0; i < 6; i++) {
					double cx = 0.5 + 0.38 * wave(i * 0.37 + t * (i % 2 == 0 ? 1 : -1));
					double cy = ((i * 0.171 - t + 2) % 1) * 1.5 - 0.25;
					double size = 0.018 + 0.006 * wave(i * 0.6 + t);
					heat += size / (Math.pow((x - cx) * 0.75, 2) + Math.pow(y - cy, 2) + 0.004);
				}
				heat += y * y * 1.1 + 0.12 * wave(x * 2 + t);
				double hot = Math.clamp((heat - 0.7) / 1.3, 0, 1);
				double glow = Math.clamp(heat / 0.8, 0, 1);
				yield mix(mix(0x1A0503, 0x8A1602, glow * glow), 0xFF7A12, hot, Math.pow(hot, 4) * 0.55);
			}
			case "Starfall" -> {
				double light = 0;
				for (int i = 0; i < 9; i++) {
					double lane = (i * 0.618 + 0.07) % 1;
					double fall = ((i * 0.377 + t * (1 + i % 2)) % 1) * 1.7 - 0.2;
					double px = x - lane + (y - 0.5) * 0.25;
					double tail = fall - y;
					if (tail > -0.01) light += Math.exp(-px * px * 9000 / (1 + i % 3)) * Math.exp(-Math.max(0, tail) * 7);
				}
				yield mix(mix(0x050818, 0x1B2A66, y * y), 0x8FC7FF, Math.min(1, light), Math.min(1, light * light * 0.8 + star(x, y, 40, t) * 0.8));
			}
			default -> {
				double hue = y * 0.75 - t + 0.07 * wave(x * 1.2 + t) + 0.03 * wave(x * 3 - t * 2);
				double shine = Math.pow(0.5 + 0.5 * wave(y * 2 + x * 0.6 - t * 2), 6);
				yield mix(Color.HSBtoRGB((float) hue, 0.78f, 0.96f), 0xFFFFFF, shine * 0.25, 0);
			}
		};
	}

	/** Small stars in random places that twinkle. */
	private static double star(double x, double y, int grid, double t) {
		int column = (int) (x * grid * 0.625);
		int row = (int) (y * grid);
		int seed = (column * 73_856_093 ^ row * 19_349_663) * 0x9E3779B9 >>> 8;
		if (seed % 23 != 0) return 0;
		double dx = x * grid * 0.625 - column - 0.5;
		double dy = y * grid - row - 0.5;
		return Math.max(0, 1 - Math.hypot(dx, dy) * 2.2) * (0.55 + 0.45 * wave(t * (1 + seed / 23 % 3) + seed / 97 % 10 / 10.0));
	}

	private static int mix(int a, int b, double part) {
		int result = 0;
		for (int shift = 0; shift < 24; shift += 8) result |= (int) Math.round((a >> shift & 0xFF) * (1 - part) + (b >> shift & 0xFF) * part) << shift;
		return result;
	}

	private static int mix(int base, int color, double part, double white) {
		return mix(mix(base, color, part), 0xFFFFFF, Math.clamp(white, 0, 1));
	}
}
