package dev.astravex.ui;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;
import org.joml.Matrix3x2fStack;

import java.util.Random;

/** The animated backdrop: a nebula, a tilted spinning galaxy, twinkling star layers and shooting stars. */
public final class Galaxy {
	private static final Identifier NEBULA = Identifier.fromNamespaceAndPath("astravex", "textures/gui/nebula.png");
	private static final Identifier SPIRAL = Identifier.fromNamespaceAndPath("astravex", "textures/gui/galaxy.png");
	private static final int NEBULA_WIDTH = 2560;
	private static final int NEBULA_HEIGHT = 1440;
	private static final int SPIRAL_SIZE = 2048;
	private static final int METEOR_PERIOD_MS = 5200;

	/** Position in 0..1, depth 0 (far) to 1 (near), and the star's own twinkle. */
	private record Star(float x, float y, float depth, float phase, int color) {
	}

	private static final Star[] STARS = new Star[420];

	static {
		Random random = new Random(42);
		int[] colors = {0xFFFFFF, 0xFFFFFF, 0xBFD9FF, 0x9FE8FF, 0xFFD9B0, 0xE3B8FF};
		for (int i = 0; i < STARS.length; i++) {
			float depth = random.nextFloat();
			STARS[i] = new Star(random.nextFloat(), random.nextFloat(), depth * depth, random.nextFloat() * 6.28f,
					colors[random.nextInt(colors.length)]);
		}
	}

	private Galaxy() {
	}

	/** Loads the large textures while the game starts, so that opening the screen for the first time doesn't stutter. */
	public static void preload(Minecraft client) {
		client.getTextureManager().getTexture(NEBULA);
		client.getTextureManager().getTexture(SPIRAL);
	}

	/** Mouse offsets are -1..1 from the center; nearer layers follow the mouse more. */
	static void draw(GuiGraphicsExtractor graphics, int guiWidth, int guiHeight, float mouseX, float mouseY, long time) {
		// Work in real screen pixels rather than interface pixels, so that stars stay fine points at any GUI scale.
		int scale = Ui.pixelScale();
		int width = guiWidth * scale;
		int height = guiHeight * scale;
		// Movement and star sizes are given for a 1080p screen.
		float unit = height / 1080f;
		Matrix3x2fStack pose = graphics.pose();
		pose.pushMatrix();
		pose.scale(1f / scale, 1f / scale);
		graphics.fill(0, 0, width, height, 0xFF04050F);

		float cover = Math.max((float) width / NEBULA_WIDTH, (float) height / NEBULA_HEIGHT) * 1.12f;
		float drift = (float) Math.sin(time / 21000.0) * 18 * unit;
		pose.pushMatrix();
		pose.translate(width / 2f + (drift - mouseX * 15 * unit), height / 2f - mouseY * 12 * unit);
		pose.scale(cover, cover);
		image(graphics, NEBULA, NEBULA_WIDTH, NEBULA_HEIGHT, 0xFFFFFFFF);
		pose.popMatrix();

		drawStars(graphics, width, height, unit, mouseX, mouseY, time, false);

		float size = Math.max(width, height) * 1.15f / SPIRAL_SIZE;
		float breathe = 0.90f + 0.10f * (float) Math.sin(time / 2600.0);
		drawSpiral(graphics, width * 0.54f - mouseX * 30 * unit, height * 0.5f - mouseY * 24 * unit, size * SPIRAL_SIZE,
				(float) (time % 240000 / 240000.0 * Math.PI * 2), breathe);

		drawStars(graphics, width, height, unit, mouseX, mouseY, time, true);
		drawMeteor(graphics, width, height, unit, time);
		graphics.fillGradient(0, 0, width, height / 4, 0x90020208, 0x00020208);
		graphics.fillGradient(0, height - height / 4, width, height, 0x00020208, 0x90020208);
		pose.popMatrix();
	}

	/** Draws only the galaxy, {@code size} wide around a center. */
	static void drawSpiral(GuiGraphicsExtractor graphics, float centerX, float centerY, float size, float angle, float opacity) {
		// Spin first, then squash and tilt: that turns the flat spiral into a disk seen from an angle.
		Matrix3x2fStack pose = graphics.pose();
		pose.pushMatrix();
		pose.translate(centerX, centerY);
		pose.rotate(-0.36f);
		pose.scale(size / SPIRAL_SIZE, size / SPIRAL_SIZE * 0.52f);
		pose.rotate(angle);
		image(graphics, SPIRAL, SPIRAL_SIZE, SPIRAL_SIZE, Ui.alpha(0xFFFFFF, (int) (255 * opacity)));
		pose.popMatrix();
	}

	private static void image(GuiGraphicsExtractor graphics, Identifier texture, int width, int height, int color) {
		graphics.blit(RenderPipelines.GUI_TEXTURED, texture, -width / 2, -height / 2, 0, 0, width, height, width, height, width, height, color);
	}

	private static void drawStars(GuiGraphicsExtractor graphics, int width, int height, float unit, float mouseX, float mouseY, long time,
			boolean near) {
		int fine = Math.max(1, Math.round(unit));
		for (Star star : STARS) {
			if (star.depth > 0.35f != near) continue;
			float travel = time / 1000f * (1.2f + star.depth * 6.6f);
			int x = Math.floorMod((int) (star.x * width + (travel - mouseX * (12 + star.depth * 66)) * unit), width);
			int y = Math.floorMod((int) (star.y * height - mouseY * (9 + star.depth * 48) * unit), height);
			double twinkle = 0.55 + 0.45 * Math.sin(time / (500.0 + star.phase * 130) + star.phase);
			int alpha = (int) ((90 + 165 * star.depth) * twinkle);
			int size = star.depth > 0.5f ? fine * 2 : fine;
			graphics.fill(x, y, x + size, y + size, Ui.alpha(star.color, alpha));
			if (star.depth > 0.3f) {
				Ui.glow(graphics, x + size / 2, y + size / 2, (int) ((5 + star.depth * 12) * unit), Ui.alpha(star.color, (int) (alpha * 0.5)));
			}
			if (star.depth > 0.8f) {
				// Fine rays that fade out, like through a telescope.
				int reach = (int) (13 * unit * (0.6 + 0.4 * twinkle));
				int ray = Ui.alpha(star.color, alpha * 2 / 3);
				int none = Ui.alpha(star.color, 0);
				Ui.gradient(graphics, x - reach, y, reach, fine, none, ray);
				Ui.gradient(graphics, x + size, y, reach, fine, ray, none);
				graphics.fillGradient(x, y - reach, x + fine, y, none, ray);
				graphics.fillGradient(x, y + size, x + fine, y + size + reach, ray, none);
			}
		}
	}

	private static void drawMeteor(GuiGraphicsExtractor graphics, int width, int height, float unit, long time) {
		float progress = time % METEOR_PERIOD_MS / 850f;
		if (progress > 1) return;
		Random random = new Random(time / METEOR_PERIOD_MS * 7919);
		float startX = width * (0.1f + random.nextFloat() * 0.7f);
		float startY = height * random.nextFloat() * 0.45f;
		float distance = width * 0.45f * progress;
		int alpha = (int) (Math.sin(progress * Math.PI) * 230);
		Matrix3x2fStack pose = graphics.pose();
		pose.pushMatrix();
		pose.translate(startX, startY);
		pose.rotate(0.35f + random.nextFloat() * 0.4f);
		int thickness = Math.max(1, Math.round(2 * unit));
		int head = (int) distance;
		int tail = Math.min(head, (int) (240 * unit));
		Ui.gradient(graphics, head - tail, 0, tail, thickness, 0x009FE8FF, Ui.alpha(0xFFFFFF, alpha));
		Ui.glow(graphics, head, thickness / 2, (int) (14 * unit), Ui.alpha(0xCFF4FF, alpha));
		pose.popMatrix();
	}
}
