package dev.astravex.extra;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import dev.astravex.Style;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.DoubleUnaryOperator;

/** Hats, horns and halos on the own player's head, built from round shapes. In here up is negative, as in the game's models. */
public final class Hats {
	public static final List<String> KINDS = List.of("Crown", "Horns", "Halo", "Cat ears", "Wizard hat", "Top hat");
	private static final int HALO = 2;
	private static final float TOP = -0.5f;
	private static final int BRIGHT = 0xF000F0;

	/** @param shade how bright the color is here @param second whether this belongs to the parts in the second color */
	private record Corner(Vector3f at, Vector3f normal, float shade, boolean second) {
	}

	private static final Map<Integer, List<Corner>> SHAPES = new HashMap<>();
	private static Identifier white;

	private Hats() {
	}

	// ---- shapes, always four corners for one face

	private static final class Builder {
		final List<Corner> corners = new ArrayList<>();
		boolean second;
		float shade = 1;

		private void face(Vector3f a, Vector3f b, Vector3f c, Vector3f d, Vector3f na, Vector3f nb, Vector3f nc, Vector3f nd, float from, float to) {
			corners.add(new Corner(a, na, from * shade, second));
			corners.add(new Corner(b, nb, from * shade, second));
			corners.add(new Corner(c, nc, to * shade, second));
			corners.add(new Corner(d, nd, to * shade, second));
		}

		/** A bent tube through all points, thick as its radius at each of them. */
		void tube(List<Vector3f> points, float[] radius, int sides, boolean closed, DoubleUnaryOperator shades) {
			int count = points.size();
			Vector3f[][] ring = new Vector3f[count][sides];
			Vector3f[][] normal = new Vector3f[count][sides];
			for (int i = 0; i < count; i++) {
				Vector3f before = points.get(closed ? Math.floorMod(i - 1, count) : Math.max(0, i - 1));
				Vector3f after = points.get(closed ? (i + 1) % count : Math.min(count - 1, i + 1));
				Vector3f along = new Vector3f(after).sub(before).normalize();
				Vector3f side = Math.abs(along.y) > 0.99f ? new Vector3f(1, 0, 0) : new Vector3f(0, 1, 0);
				side.cross(along).normalize();
				Vector3f up = new Vector3f(along).cross(side);
				for (int s = 0; s < sides; s++) {
					double angle = Math.PI * 2 * s / sides;
					normal[i][s] = new Vector3f(side).mul((float) Math.cos(angle)).add(new Vector3f(up).mul((float) Math.sin(angle)));
					ring[i][s] = new Vector3f(normal[i][s]).mul(radius[i]).add(points.get(i));
				}
			}
			for (int i = 0; i < (closed ? count : count - 1); i++) {
				int next = (i + 1) % count;
				for (int s = 0; s < sides; s++) {
					int t = (s + 1) % sides;
					face(ring[i][s], ring[i][t], ring[next][t], ring[next][s], normal[i][s], normal[i][t], normal[next][t], normal[next][s],
							(float) shades.applyAsDouble(i / (double) count), (float) shades.applyAsDouble((i + 1) / (double) count));
				}
			}
		}

		/** Turns a line of radius and height around the middle. */
		void turned(float[][] line, int sides, float middleX, float middleZ, float lean) {
			for (int i = 0; i + 1 < line.length; i++) {
				float r1 = line[i][0], y1 = line[i][1], r2 = line[i + 1][0], y2 = line[i + 1][1];
				double steep = Math.atan2(r1 - r2, y1 - y2);
				for (int s = 0; s < sides; s++) {
					double a = Math.PI * 2 * s / sides;
					double b = Math.PI * 2 * (s + 1) / sides;
					Vector3f na = outside(a, steep);
					Vector3f nb = outside(b, steep);
					face(around(a, r1, y1, middleX, middleZ, lean), around(b, r1, y1, middleX, middleZ, lean), around(b, r2, y2, middleX, middleZ, lean), around(a, r2, y2, middleX, middleZ, lean), na, nb, nb, na, 1, 1);
				}
			}
		}

		private static Vector3f outside(double angle, double steep) {
			return new Vector3f((float) (Math.cos(angle) * Math.cos(steep)), (float) -Math.sin(steep), (float) (Math.sin(angle) * Math.cos(steep)));
		}

		private static Vector3f around(double angle, float radius, float y, float x, float z, float lean) {
			float high = Math.max(0, TOP - y);
			return new Vector3f((float) (x + Math.cos(angle) * radius), y, (float) (z + Math.sin(angle) * radius + lean * high * high));
		}

		void ball(float x, float y, float z, float radius) {
			float[][] line = new float[7][];
			for (int i = 0; i < 7; i++) line[i] = new float[]{(float) (Math.sin(Math.PI * i / 6) * radius), (float) (y + Math.cos(Math.PI * i / 6) * radius)};
			turned(line, 10, x, z, 0);
		}
	}

	private static List<Corner> shape(int kind) {
		return SHAPES.computeIfAbsent(kind, k -> {
			Builder build = new Builder();
			switch (k) {
				case 0 -> crown(build);
				case 1 -> {
					horn(build, 1);
					horn(build, -1);
				}
				case HALO -> {
					List<Vector3f> points = new ArrayList<>();
					float[] radius = new float[48];
					for (int i = 0; i < 48; i++) {
						points.add(new Vector3f((float) Math.cos(Math.PI * i / 24) * 0.27f, TOP - 0.24f, (float) Math.sin(Math.PI * i / 24) * 0.27f));
						radius[i] = 0.024f;
					}
					build.tube(points, radius, 10, true, t -> 1);
				}
				case 3 -> {
					for (int side = -1; side <= 1; side += 2) {
						ear(build, side, 0.115f, 0.2f, 0, false);
						ear(build, side, 0.075f, 0.145f, -0.034f, true);
					}
				}
				case 4 -> {
					build.turned(new float[][]{{0, TOP}, {0.46f, TOP + 0.03f}, {0.46f, TOP + 0.01f}, {0.26f, TOP - 0.03f}}, 32, 0, 0, 0);
					build.turned(new float[][]{{0.25f, TOP - 0.11f}, {0.2f, TOP - 0.2f}, {0.15f, TOP - 0.32f}, {0.1f, TOP - 0.44f}, {0.05f, TOP - 0.55f}, {0, TOP - 0.62f}}, 32, 0, 0, 0.45f);
					build.second = true;
					build.turned(new float[][]{{0.265f, TOP - 0.02f}, {0.262f, TOP - 0.11f}, {0.245f, TOP - 0.112f}}, 32, 0, 0, 0);
				}
				default -> {
					build.turned(new float[][]{{0, TOP}, {0.41f, TOP}, {0.41f, TOP - 0.025f}, {0.26f, TOP - 0.03f}}, 32, 0, 0, 0);
					build.turned(new float[][]{{0.26f, TOP - 0.11f}, {0.275f, TOP - 0.42f}, {0.27f, TOP - 0.44f}, {0, TOP - 0.44f}}, 32, 0, 0, 0);
					build.second = true;
					build.turned(new float[][]{{0.268f, TOP - 0.028f}, {0.27f, TOP - 0.11f}, {0.255f, TOP - 0.112f}}, 32, 0, 0, 0);
				}
			}
			return List.copyOf(build.corners);
		});
	}

	private static void crown(Builder build) {
		int points = 8;
		int parts = points * 6;
		for (int i = 0; i < parts; i++) {
			double a = Math.PI * 2 * i / parts;
			double b = Math.PI * 2 * (i + 1) / parts;
			for (int side = 0; side < 2; side++) {
				float low = side == 0 ? 0.29f : 0.272f;
				float high = low + 0.03f;
				Vector3f na = Builder.outside(a, 0);
				Vector3f nb = Builder.outside(b, 0);
				if (side == 1) {
					na.negate();
					nb.negate();
					build.shade = 0.75f;
				}
				build.face(Builder.around(a, low, TOP + 0.02f, 0, 0, 0), Builder.around(b, low, TOP + 0.02f, 0, 0, 0), Builder.around(b, high, point(i + 1), 0, 0, 0), Builder.around(a, high, point(i), 0, 0, 0), na, nb, nb, na, 0.88f, 1);
				build.shade = 1;
			}
		}
		build.turned(new float[][]{{0.292f, TOP + 0.03f}, {0.304f, TOP + 0.015f}, {0.304f, TOP - 0.015f}, {0.294f, TOP - 0.03f}}, 32, 0, 0, 0);
		for (int i = 0; i < points; i++) {
			double angle = Math.PI * 2 * (i + 0.5) / points;
			build.ball((float) Math.cos(angle) * 0.32f, TOP - 0.215f, (float) Math.sin(angle) * 0.32f, 0.021f);
			build.second = true;
			build.ball((float) Math.cos(angle) * 0.3f, TOP - 0.07f, (float) Math.sin(angle) * 0.3f, 0.026f);
			build.second = false;
		}
	}

	private static float point(int part) {
		double inside = Math.abs(part % 6 - 3) / 3.0;
		return (float) (TOP - 0.2 + inside * 0.1);
	}

	private static void horn(Builder build, int side) {
		int parts = 18;
		List<Vector3f> points = new ArrayList<>();
		float[] radius = new float[parts + 1];
		for (int i = 0; i <= parts; i++) {
			double t = i / (double) parts;
			points.add(new Vector3f((float) (side * (0.15 + 0.2 * Math.sin(t * 2.3))), (float) (-0.43 - 0.36 * t), (float) (-0.08 + 0.1 * Math.sin(t * Math.PI) - 0.1 * t)));
			radius[i] = (float) (0.068 * Math.pow(1 - t, 0.75) + (i % 3 == 0 && i < parts - 2 ? 0.005 : 0));
		}
		build.tube(points, radius, 14, false, t -> 0.62 + 0.38 * t);
	}

	private static void ear(Builder build, int side, float wide, float high, float forward, boolean inner) {
		build.second = inner;
		float x = side * 0.155f;
		Vector3f tip = new Vector3f(x + side * 0.05f, TOP - high, forward);
		Vector3f[] base = {new Vector3f(x - wide, TOP + 0.01f, forward), new Vector3f(x, TOP + 0.01f, forward - 0.05f), new Vector3f(x + wide, TOP + 0.01f, forward), new Vector3f(x, TOP + 0.01f, forward + 0.06f)};
		for (int i = 0; i < 4; i++) {
			Vector3f a = base[i];
			Vector3f b = base[(i + 1) % 4];
			Vector3f normal = new Vector3f(b).sub(a).cross(new Vector3f(tip).sub(a)).normalize();
			if (normal.dot(new Vector3f(a).add(b).mul(0.5f).sub(x, a.y, forward)) < 0) normal.negate();
			build.face(a, b, tip, tip, normal, normal, normal, normal, 0.85f, 1);
		}
		build.second = false;
	}

	// ---- drawing

	private static Identifier white() {
		if (white == null) {
			NativeImage image = new NativeImage(2, 2, false);
			for (int i = 0; i < 4; i++) image.setPixel(i % 2, i / 2, 0xFFFFFFFF);
			Identifier id = Identifier.fromNamespaceAndPath("astravex", "white");
			Minecraft.getInstance().getTextureManager().register(id, new DynamicTexture(id::toString, image));
			white = id;
		}
		return white;
	}

	private static int shaded(int color, float shade) {
		int result = 0xFF000000;
		for (int shift = 0; shift < 24; shift += 8) result |= Math.min(255, Math.round((color >> shift & 0xFF) * shade)) << shift;
		return result;
	}

	public static void draw(PoseStack pose, SubmitNodeCollector collector, int light, AvatarRenderState state, ModelPart head) {
		Style.Hat hat = Extras.style().hat;
		if (!hat.on || state.isInvisible) return;
		int kind = Math.clamp(hat.kind, 0, KINDS.size() - 1);
		double time = System.currentTimeMillis() % 1_000_000 / 1000.0;
		int first = hat.rainbow ? Extras.rainbow(0) : hat.color;
		int second = hat.second;
		// A halo gives light itself.
		int brightness = kind == HALO ? BRIGHT : light;
		boolean helmet = !state.headEquipment.isEmpty() || !state.headItem.isEmpty() || state.wornHeadType != null;
		pose.pushPose();
		head.translateAndRotate(pose);
		pose.translate(0, -hat.height - (helmet ? 0.07f : 0.03f) + (kind == HALO ? (float) Math.sin(time * 1.8) * 0.02f : 0), 0);
		if (kind == HALO) {
			pose.mulPose(Axis.XP.rotationDegrees(-8));
			pose.mulPose(Axis.YP.rotationDegrees((float) (time * 40 % 360)));
		}
		// The size grows from the top of the head, not from the neck.
		pose.translate(0, TOP, 0);
		pose.scale(hat.size, hat.size, hat.size);
		pose.translate(0, -TOP, 0);
		List<Corner> corners = shape(kind);
		collector.submitCustomGeometry(pose, RenderTypes.entityCutout(white()), (place, buffer) -> {
			for (Corner corner : corners) add(buffer, place, corner, shaded(corner.second ? second : first, corner.shade), brightness);
		});
		pose.popPose();
	}

	private static void add(VertexConsumer buffer, PoseStack.Pose place, Corner corner, int color, int light) {
		buffer.addVertex(place, corner.at.x, corner.at.y, corner.at.z).setColor(color).setUv(0.5f, 0.5f).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light)
				.setNormal(place, corner.normal.x, corner.normal.y, corner.normal.z);
	}
}
