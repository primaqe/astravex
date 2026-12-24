package dev.astravex.extra;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.astravex.PlayerSize;
import dev.astravex.Style;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/** Lights around the player. They are no particles of the game, so its particle setting doesn't switch them off. */
public final class Auras {
	public static final List<String> KINDS = List.of("Trail", "Halo", "Orbit", "Ring");
	private static final Identifier GLOW = Identifier.fromNamespaceAndPath("astravex", "textures/gui/glow.png");
	private static final int BRIGHT = 0xF000F0;
	private static final int MOST = 260;
	private static final Random RANDOM = new Random();

	/** One light that was left behind. */
	private record Spark(Vec3 at, Vec3 speed, long born, float life, double hue, float size) {
	}

	/** @param at seen from the camera */
	private record Light(Vector3f at, float size, int color, float strength) {
	}

	private static final List<Spark> SPARKS = new ArrayList<>();

	private Auras() {
	}

	/** Leaves lights behind while the player moves. */
	static void tick(LocalPlayer player, Style.Trail style) {
		long now = System.currentTimeMillis();
		SPARKS.removeIf(spark -> now - spark.born > spark.life * 1000);
		if (!style.on || player.isSpectator() || SPARKS.size() > MOST) return;
		double height = player.getBbHeight() * PlayerSize.y();
		double wide = wide();
		Vec3 before = new Vec3(player.xo, player.yo, player.zo);
		if (style.kind == 0) {
			double way = player.position().distanceTo(before);
			// Standing still ends the trail, being warped away starts no line across the island.
			if (way < 0.03 || way > 8) return;
			int count = (int) Math.clamp(way * 14, 3, 12);
			for (int i = 0; i < count; i++) {
				Vec3 at = before.lerp(player.position(), (i + RANDOM.nextDouble()) / count);
				SPARKS.add(new Spark(at.add(spread(wide), 0.08 + RANDOM.nextDouble() * height * 0.55, spread(wide)), new Vec3(spread(0.12), 0.1 + RANDOM.nextDouble() * 0.25, spread(0.12)), now,
						0.7f + RANDOM.nextFloat() * 0.7f, i / (double) count * 0.2, 0.6f + RANDOM.nextFloat() * 0.8f));
			}
		} else if (style.kind == 3 && RANDOM.nextInt(2) == 0) {
			double angle = RANDOM.nextDouble() * Math.PI * 2;
			double radius = wide + 0.35;
			SPARKS.add(new Spark(player.position().add(Math.cos(angle) * radius, 0.08, Math.sin(angle) * radius), new Vec3(0, 0.5 + RANDOM.nextDouble() * 0.5, 0), now, 0.9f, angle / (Math.PI * 2), 0.6f));
		}
	}

	private static double wide() {
		return Math.max(0.35, Math.max(PlayerSize.x(), PlayerSize.z()) * 0.5);
	}

	private static double spread(double width) {
		return (RANDOM.nextDouble() - 0.5) * width;
	}

	private static int color(Style.Trail style, double hue) {
		return style.rainbow ? Extras.rainbow(hue) : style.color;
	}

	public static void draw(PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
		Minecraft client = Minecraft.getInstance();
		Style.Trail style = Extras.style().trail;
		LocalPlayer player = client.player;
		if (!style.on || player == null || player.isSpectator()) return;
		List<Light> lights = new ArrayList<>();
		long now = System.currentTimeMillis();
		for (Spark spark : SPARKS) {
			double age = (now - spark.born) / 1000.0;
			if (age >= spark.life) continue;
			float left = (float) (1 - age / spark.life);
			add(lights, camera.pos, spark.at.add(spark.speed.scale(age)), style.size * spark.size * (0.4f + 0.6f * left), color(style, spark.hue), Math.min(1, left * 1.6f));
		}
		Vec3 feet = player.getPosition(client.getDeltaTracker().getGameTimeDeltaPartialTick(true));
		double height = player.getBbHeight() * PlayerSize.y();
		double wide = wide();
		double time = now % 1_000_000 / 1000.0;
		switch (style.kind) {
			case 0 -> {
			}
			case 1 -> {
				int count = 40;
				for (int i = 0; i < count; i++) {
					double angle = Math.PI * 2 * i / count + time * 0.8;
					float shine = (float) (0.65 + 0.35 * Math.sin(angle * 3 + time * 4));
					add(lights, camera.pos, feet.add(Math.cos(angle) * wide * 0.75, height + 0.28 + Math.sin(time * 1.8) * 0.03, Math.sin(angle) * wide * 0.75), style.size * (0.7f + 0.4f * shine), color(style, i / (double) count), shine);
				}
			}
			case 2 -> {
				int comets = 3;
				int tail = 16;
				for (int comet = 0; comet < comets; comet++) {
					for (int i = 0; i < tail; i++) {
						double at = time - i * 0.028;
						double angle = at * 3.6 + comet * Math.PI * 2 / comets;
						float left = 1 - i / (float) tail;
						add(lights, camera.pos, feet.add(Math.cos(angle) * (wide + 0.3), height * (0.5 + 0.38 * Math.sin(at * 1.7 + comet * 2.1)), Math.sin(angle) * (wide + 0.3)), style.size * (0.35f + 0.95f * left), color(style, comet / (double) comets), left);
					}
				}
			}
			default -> {
				int count = 64;
				for (int i = 0; i < count; i++) {
					double angle = Math.PI * 2 * i / count + time * 0.5;
					float shine = (float) (0.55 + 0.45 * Math.sin(angle * 2 - time * 3));
					add(lights, camera.pos, feet.add(Math.cos(angle) * (wide + 0.35), 0.06, Math.sin(angle) * (wide + 0.35)), style.size * (0.7f + 0.35f * shine), color(style, i / (double) count), shine);
				}
			}
		}
		if (lights.isEmpty()) return;
		Vector3f right = new Vector3f(1, 0, 0).rotate(camera.orientation);
		Vector3f up = new Vector3f(0, 1, 0).rotate(camera.orientation);
		collector.submitCustomGeometry(pose, RenderTypes.entityTranslucentEmissive(GLOW), (place, buffer) -> {
			for (Light light : lights) {
				quad(buffer, place, light, right, up, light.size * 0.17f, light.color, light.strength * 0.75f);
				// A light middle makes it shine.
				quad(buffer, place, light, right, up, light.size * 0.07f, white(light.color), light.strength);
			}
		});
	}

	private static void add(List<Light> lights, Vec3 eye, Vec3 at, float size, int color, float strength) {
		Vector3f seen = at.subtract(eye).toVector3f();
		// Right before the eyes it would only be in the way.
		float near = Math.clamp((seen.length() - 0.35f) / 0.5f, 0, 1);
		if (near * strength > 0.02f) lights.add(new Light(seen, size, color, strength * near));
	}

	private static int white(int color) {
		int result = 0;
		for (int shift = 0; shift < 24; shift += 8) result |= ((color >> shift & 0xFF) + 255 * 2) / 3 << shift;
		return result;
	}

	private static void quad(VertexConsumer buffer, PoseStack.Pose place, Light light, Vector3f right, Vector3f up, float half, int color, float strength) {
		int shown = Math.clamp(Math.round(strength * 255), 0, 255) << 24 | color & 0xFFFFFF;
		corner(buffer, place, light, right, up, -half, -half, 0, 1, shown);
		corner(buffer, place, light, right, up, half, -half, 1, 1, shown);
		corner(buffer, place, light, right, up, half, half, 1, 0, shown);
		corner(buffer, place, light, right, up, -half, half, 0, 0, shown);
	}

	private static void corner(VertexConsumer buffer, PoseStack.Pose place, Light light, Vector3f right, Vector3f up, float x, float y, float u, float v, int color) {
		buffer.addVertex(place, light.at.x + right.x * x + up.x * y, light.at.y + right.y * x + up.y * y, light.at.z + right.z * x + up.z * y).setColor(color).setUv(u, v)
				.setOverlay(OverlayTexture.NO_OVERLAY).setLight(BRIGHT).setNormal(place, 0, 1, 0);
	}
}
