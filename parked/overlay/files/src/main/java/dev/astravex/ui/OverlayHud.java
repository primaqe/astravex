package dev.astravex.ui;

import dev.astravex.Astravex;
import dev.astravex.Style;
import dev.astravex.extra.Boxes;
import dev.astravex.ui.Ui.Type;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import java.util.List;
import java.util.Locale;

/** The flat part of the overlay: frames around entities, their names, health and distance. */
public final class OverlayHud {
	/** Closer to the eye than this a point has no place on the screen. */
	private static final double NEAR = 0.1;
	/** Only so many get words, the closest ones; more would only cover each other. */
	private static final int MOST_WORDS = 60;
	private static boolean broken;
	private static long nanos;

	/** Edges on the screen in the interface's units. */
	private record Frame(double left, double top, double right, double bottom) {
	}

	private OverlayHud() {
	}

	/** For the tests: the time it has taken so far. */
	public static long nanos() {
		return nanos;
	}

	public static void draw(GuiGraphicsExtractor graphics) {
		if (broken || Boxes.targets().isEmpty() || !MainScreen.showsWorld()) return;
		long start = System.nanoTime();
		try {
			Minecraft client = Minecraft.getInstance();
			Camera camera = client.gameRenderer.mainCamera();
			Matrix4f view = camera.getViewRotationProjectionMatrix(new Matrix4f());
			float part = client.getDeltaTracker().getGameTimeDeltaPartialTick(true);
			List<Boxes.Target> targets = Boxes.targets();
			// The closest last, so that it covers the others.
			for (int i = targets.size() - 1; i >= 0; i--) {
				Boxes.Target target = targets.get(i);
				if (target.seen() && !target.entity().isRemoved()) draw(graphics, view, camera, target, part, i < MOST_WORDS);
			}
		} catch (RuntimeException error) {
			broken = true;
			Astravex.LOGGER.error("The overlay's frames stop until the next start", error);
		}
		nanos += System.nanoTime() - start;
	}

	private static void draw(GuiGraphicsExtractor graphics, Matrix4f view, Camera camera, Boxes.Target target, float part, boolean close) {
		Style.Group group = target.group();
		boolean words = close && (group.names || group.health || group.distance);
		if (group.shape != 2 && !words) return;
		AABB box = Boxes.box(target.entity(), part);
		Frame frame = frame(view, camera, box, graphics.guiWidth(), graphics.guiHeight());
		if (frame == null || frame.right < 0 || frame.bottom < 0 || frame.left > graphics.guiWidth() || frame.top > graphics.guiHeight()) return;
		LivingEntity living = group.health && target.entity() instanceof LivingEntity one && one.getMaxHealth() > 0 ? one : null;
		double health = living == null ? 0 : Math.clamp(living.getHealth() / living.getMaxHealth(), 0, 1);
		if (group.shape == 2) {
			frame(graphics, frame, group, target.color());
			if (living != null) health(graphics, frame, health);
		}
		if (words) words(graphics, frame, target, camera.position().distanceTo(target.entity().position()), living, health);
	}

	// ---- from the world to the screen

	private static Frame frame(Matrix4f view, Camera camera, AABB box, int width, int height) {
		Vec3 eye = camera.position();
		Vec3 forward = new Vec3(camera.forwardVector());
		double left = Double.MAX_VALUE;
		double top = Double.MAX_VALUE;
		double right = -Double.MAX_VALUE;
		double bottom = -Double.MAX_VALUE;
		for (int i = 0; i < 8; i++) {
			Vec3 corner = new Vec3((i & 1) == 0 ? box.minX : box.maxX, (i & 2) == 0 ? box.minY : box.maxY, (i & 4) == 0 ? box.minZ : box.maxZ).subtract(eye);
			// What reaches behind the eye would fill the whole screen.
			if (corner.dot(forward) < NEAR) return null;
			Vector3f at = view.transformProject(corner.toVector3f());
			double x = (at.x + 1) / 2 * width;
			double y = (1 - at.y) / 2 * height;
			left = Math.min(left, x);
			right = Math.max(right, x);
			top = Math.min(top, y);
			bottom = Math.max(bottom, y);
		}
		return new Frame(left, top, right, bottom);
	}

	// ---- drawing, in whole pixels of the screen

	private static void frame(GuiGraphicsExtractor graphics, Frame frame, Style.Group group, int color) {
		int scale = Ui.pixelScale();
		int left = (int) Math.round(frame.left * scale);
		int top = (int) Math.round(frame.top * scale);
		int right = Math.max(left + 2, (int) Math.round(frame.right * scale));
		int bottom = Math.max(top + 2, (int) Math.round(frame.bottom * scale));
		int width = Math.max(1, Math.round(group.width));
		int shadow = Math.clamp(Math.round(group.opacity * 0x90), 0, 255) << 24;
		graphics.pose().pushMatrix();
		graphics.pose().scale(1f / scale, 1f / scale);
		if (group.fill > 0) graphics.fill(left, top, right, bottom, Boxes.fill(group, color));
		border(graphics, left - 1, top - 1, right + 1, bottom + 1, width + 2, shadow);
		border(graphics, left, top, right, bottom, width, Boxes.line(group, color));
		graphics.pose().popMatrix();
	}

	private static void border(GuiGraphicsExtractor graphics, int left, int top, int right, int bottom, int width, int color) {
		graphics.fill(left, top, right, top + width, color);
		graphics.fill(left, bottom - width, right, bottom, color);
		graphics.fill(left, top + width, left + width, bottom - width, color);
		graphics.fill(right - width, top + width, right, bottom - width, color);
	}

	/** A bar at the left of the frame. */
	private static void health(GuiGraphicsExtractor graphics, Frame frame, double health) {
		int scale = Ui.pixelScale();
		int right = (int) Math.round(frame.left * scale) - 2 * scale;
		int top = (int) Math.round(frame.top * scale);
		int bottom = Math.max(top + 2, (int) Math.round(frame.bottom * scale));
		graphics.pose().pushMatrix();
		graphics.pose().scale(1f / scale, 1f / scale);
		graphics.fill(right - 2 * scale, top - 1, right, bottom + 1, 0xB0000000);
		graphics.fill(right - 2 * scale + 1, bottom - (int) Math.round((bottom - top) * health), right - 1, bottom, healthColor(health));
		graphics.pose().popMatrix();
	}

	/** From red through yellow to green. */
	static int healthColor(double part) {
		return part < 0.5 ? Ui.mix(Ui.BAD, Ui.GOLD, part * 2) : Ui.mix(Ui.GOLD, Ui.GOOD, part * 2 - 1);
	}

	private static void words(GuiGraphicsExtractor graphics, Frame frame, Boxes.Target target, double distance, LivingEntity living, double health) {
		Style.Group group = target.group();
		String name = group.names ? Ui.trim(Type.BODY, target.name(), 150) : "";
		String life = living == null ? "" : amount(living.getHealth()) + "/" + amount(living.getMaxHealth());
		String far = group.distance ? Math.round(distance) + "m" : "";
		int width = part(Type.BODY, name) + part(Type.SMALL, life) + part(Type.SMALL, far) - 5;
		if (width <= 0) return;
		int x = (int) Math.round((frame.left + frame.right) / 2 - width / 2.0);
		int y = (int) Math.round(frame.top) - 15;
		Ui.round(graphics, x - 4, y, width + 8, 12, 4, Ui.alpha(0xFF0C0C12, 0xB0));
		if (!name.isEmpty()) {
			Ui.text(graphics, Type.BODY, name, x, y + 3, Ui.mix(0xFF000000 | target.color(), 0xFFFFFFFF, 0.35));
			x += part(Type.BODY, name);
		}
		if (!life.isEmpty()) {
			Ui.text(graphics, Type.SMALL, life, x, y + 3, healthColor(health));
			x += part(Type.SMALL, life);
		}
		if (!far.isEmpty()) Ui.text(graphics, Type.SMALL, far, x, y + 3, Ui.MUTED);
	}

	/** With the space behind it. */
	private static int part(Type type, String text) {
		return text.isEmpty() ? 0 : Ui.width(type, text) + 5;
	}

	private static String amount(float health) {
		return health >= 10_000 ? dev.astravex.game.Text.coins(health) : health == Math.round(health) ? String.valueOf(Math.round(health)) : String.format(Locale.ROOT, "%.1f", health);
	}
}
