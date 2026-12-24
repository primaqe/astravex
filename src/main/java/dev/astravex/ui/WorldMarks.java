package dev.astravex.ui;

import dev.astravex.Astravex;
import dev.astravex.extra.Boxes;
import dev.astravex.feature.GhostRuns;
import dev.astravex.feature.ItemIndex;
import net.minecraft.client.Camera;
import net.minecraft.core.BlockPos;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.gizmos.TextGizmo;
import net.minecraft.world.phys.Vec3;

/** Things drawn into the world: the way to a chest, starts and finishes, and the ghost. */
public final class WorldMarks {
	private static final int GHOST = 0x7FEBDC;

	private WorldMarks() {
	}

	/** Call once per frame while the world is prepared for drawing. */
	public static void draw(Astravex mod, Camera camera) {
		Boxes.draw(camera);
		if (!mod.skyBlock.on()) return;
		Vec3 eye = camera.position();
		ItemIndex.Hit chest = Finder.chest();
		if (chest != null && mod.skyBlock.onOwnIsland()) {
			int[] at = chest.place().chest;
			BlockPos block = new BlockPos(at[0], at[1], at[2]);
			Gizmos.cuboid(block, 0.03f, GizmoStyle.strokeAndFill(Ui.ACCENT_TEXT, 3, Ui.alpha(Ui.ACCENT, 0x40))).setAlwaysOnTop();
			Vec3 center = Vec3.atCenterOf(block);
			Vec3 forward = new Vec3(camera.forwardVector());
			Gizmos.line(eye.add(forward.scale(1.5)).add(0, -0.4, 0), center, Ui.ACCENT_TEXT, 3).setAlwaysOnTop();
			label(chest.entry().name() + "  " + Math.round(eye.distanceTo(center)) + "m", center.add(0, 1.1, 0), eye);
		}
		if (!mod.settings().ghosts) return;
		for (GhostRuns.Course course : mod.shared.courses) {
			if (!course.area.equals(mod.skyBlock.area())) continue;
			circle(course.start, Ui.GOOD, course.name, eye);
			if (course.finish != null) circle(course.finish, Ui.BAD, "Finish", eye);
		}
		GhostRuns.Sample ghost = mod.ghosts.ghost(System.currentTimeMillis());
		// Inside the own body it would only block the view.
		if (ghost != null && eye.distanceToSqr(ghost.x(), ghost.y() + 1.6, ghost.z()) > 1.2) body(ghost);
	}

	private static void label(String text, Vec3 position, Vec3 eye) {
		float scale = (float) Math.clamp(eye.distanceTo(position) * 0.045, 0.4, 3);
		Gizmos.billboardText(text, position, TextGizmo.Style.forColorAndCentered(0xFFFFFFFF).withScale(scale)).setAlwaysOnTop();
	}

	private static void circle(double[] point, int color, String name, Vec3 eye) {
		Vec3 center = new Vec3(point[0], point[1] + 0.05, point[2]);
		if (eye.distanceToSqr(center) > 64 * 64) return;
		Gizmos.circle(center, (float) GhostRuns.RADIUS, GizmoStyle.strokeAndFill(color, 3, Ui.alpha(color, 0x30)));
		label(name, center.add(0, 2.2, 0), eye);
	}

	/** A see-through figure of the player's size, its limbs swinging with the way it has covered. */
	private static void body(GhostRuns.Sample ghost) {
		Vec3 feet = new Vec3(ghost.x(), ghost.y(), ghost.z());
		double swing = Math.sin((ghost.x() + ghost.z()) * 2.2) * 0.5;
		box(feet, ghost.yaw(), 0, 1.4, 0, 0.23, 0.46, 0.23, 0);
		box(feet, ghost.yaw(), 0, 0.7, 0, 0.23, 0.68, 0.12, 0);
		box(feet, ghost.yaw(), -0.35, 0.7, 0, 0.11, 0.68, 0.11, swing);
		box(feet, ghost.yaw(), 0.35, 0.7, 0, 0.11, 0.68, 0.11, -swing);
		box(feet, ghost.yaw(), -0.12, 0, 0, 0.11, 0.69, 0.11, -swing);
		box(feet, ghost.yaw(), 0.12, 0, 0, 0.11, 0.69, 0.11, swing);
	}

	/** @param swing angle around the upper end */
	private static void box(Vec3 feet, float yaw, double x, double y, double z, double halfWidth, double height, double halfDepth, double swing) {
		Vec3[] corners = new Vec3[8];
		for (int i = 0; i < 8; i++) {
			double cx = x + ((i & 1) == 0 ? -halfWidth : halfWidth);
			double down = (i & 2) == 0 ? -height : 0;
			double cz = (i & 4) == 0 ? -halfDepth : halfDepth;
			double sy = down * Math.cos(swing) - cz * Math.sin(swing);
			double sz = down * Math.sin(swing) + cz * Math.cos(swing) + z;
			double angle = Math.toRadians(yaw);
			corners[i] = feet.add(cx * Math.cos(angle) - sz * Math.sin(angle), y + height + sy, cx * Math.sin(angle) + sz * Math.cos(angle));
		}
		int[][] sides = {{0, 1, 3, 2}, {5, 4, 6, 7}, {4, 0, 2, 6}, {1, 5, 7, 3}, {2, 3, 7, 6}, {4, 5, 1, 0}};
		GizmoStyle style = GizmoStyle.strokeAndFill(Ui.alpha(GHOST, 0xB0), 1.5f, Ui.alpha(GHOST, 0x48));
		for (int[] side : sides) Gizmos.rect(corners[side[0]], corners[side[1]], corners[side[2]], corners[side[3]], style);
	}
}
