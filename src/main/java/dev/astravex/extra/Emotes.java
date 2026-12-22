package dev.astravex.extra;

import dev.astravex.PlayerSize;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;

/** Dances and poses of the own model. Nothing is sent to the server, so nobody else sees them. */
public final class Emotes {
	public enum Kind {
		WAVE("Wave", 2.6), DANCE("Dance", 0), FLOSS("Floss", 0), DAB("Dab", 1.8), CHEER("Cheer", 0), SIT("Sit", 0), BOW("Bow", 2.4), SPIN("Spin", 0);

		public final String title;
		/** In seconds; 0 goes on until the player moves. */
		final double length;

		Kind(String title, double length) {
			this.title = title;
			this.length = length;
		}
	}

	private static final float PI = (float) Math.PI;
	private static final double FADE = 0.22;

	private static Kind kind;
	private static long start;
	private static long end;
	private static CameraType before;

	private Emotes() {
	}

	public static void play(Kind wanted) {
		if (!Extras.style().emotes.on) return;
		kind = wanted;
		start = System.currentTimeMillis();
		end = wanted.length == 0 ? Long.MAX_VALUE : start + (long) (wanted.length * 1000);
		Minecraft client = Minecraft.getInstance();
		if (Extras.style().emotes.camera && client.options.getCameraType().isFirstPerson()) {
			before = client.options.getCameraType();
			client.options.setCameraType(CameraType.THIRD_PERSON_FRONT);
		}
	}

	public static Kind playing() {
		return kind != null && System.currentTimeMillis() < end ? kind : null;
	}

	/** Lets it fade out instead of cutting it off. */
	public static void stop() {
		if (playing() != null) end = Math.min(end, System.currentTimeMillis() + (long) (FADE * 1000));
	}

	static void tick(Minecraft client, LocalPlayer player) {
		if (kind == null) return;
		if (System.currentTimeMillis() >= end) {
			kind = null;
			if (before != null && client.options.getCameraType() == CameraType.THIRD_PERSON_FRONT) client.options.setCameraType(before);
			before = null;
			return;
		}
		boolean moving = player.position().distanceToSqr(player.xo, player.yo, player.zo) > 0.0004;
		if (moving || player.isShiftKeyDown() || player.swinging || player.hurtTime > 0 || !Extras.style().emotes.on) stop();
	}

	/** Called after the game has posed a model. */
	public static void pose(HumanoidModel<?> model, AvatarRenderState state) {
		if (playing() == null || !PlayerSize.isSelf(state.id)) return;
		long now = System.currentTimeMillis();
		double t = (now - start) / 1000.0;
		double in = Math.clamp(t / FADE, 0, 1);
		double out = Math.clamp((end - now) / (FADE * 1000), 0, 1);
		float w = (float) (in * in * (3 - 2 * in) * out * out * (3 - 2 * out));
		ModelPart right = model.rightArm;
		ModelPart left = model.leftArm;
		switch (kind) {
			case WAVE -> {
				turn(right, w, 0, 0, 2.55f + wave(t, 1.6) * 0.32f);
				turn(model.head, w, 0, 0, 0.12f);
			}
			case DANCE -> {
				float beat = wave(t, 1.1);
				float half = wave(t, 0.55);
				turn(right, w, -2.2f + beat * 0.7f, 0, 0.35f + half * 0.3f);
				turn(left, w, -2.2f - beat * 0.7f, 0, -0.35f + half * 0.3f);
				turn(model.body, w, 0, half * 0.35f, 0);
				turn(model.rightLeg, w, Math.max(0, beat) * -0.8f, 0, 0.12f);
				turn(model.leftLeg, w, Math.max(0, -beat) * -0.8f, 0, -0.12f);
				turn(model.head, w, 0.1f + Math.abs(beat) * 0.18f, half * 0.3f, half * 0.12f);
				move(model, w, Math.abs(beat) * -0.8f, 0);
			}
			case FLOSS -> {
				float side = wave(t, 1.2);
				float depth = Math.sin(t * 1.2 * Math.PI) > 0 ? -0.45f : 0.45f;
				turn(right, w, depth, 0, side * 0.85f);
				turn(left, w, -depth, 0, side * 0.85f);
				turn(model.body, w, 0, 0, side * -0.12f);
				turn(model.rightLeg, w, 0, 0, side * 0.14f + 0.04f);
				turn(model.leftLeg, w, 0, 0, side * 0.14f - 0.04f);
				turn(model.head, w, 0, 0, side * 0.06f);
			}
			case DAB -> {
				turn(right, w, -1.75f, -0.85f, 0);
				turn(left, w, 0, 0, -1.95f);
				turn(model.head, w, 0.55f, 0.55f, 0);
				turn(model.body, w, 0, 0, 0.08f);
			}
			case CHEER -> {
				float shake = wave(t, 2.4) * 0.18f;
				turn(right, w, 0, 0, 2.75f + shake);
				turn(left, w, 0, 0, -2.75f + shake);
				turn(model.head, w, -0.25f, 0, 0);
				move(model, w, (float) Math.abs(Math.sin(t * 1.4 * Math.PI)) * -3.5f, 0);
			}
			case SIT -> {
				turn(model.rightLeg, w, -PI / 2, 0.22f, 0.04f);
				turn(model.leftLeg, w, -PI / 2, -0.22f, -0.04f);
				turn(right, w, -0.75f, 0.1f, 0);
				turn(left, w, -0.75f, -0.1f, 0);
				move(model, w, 10, 0);
			}
			case BOW -> {
				float angle = (float) (0.9 * Math.sin(Math.clamp(t / kind.length, 0, 1) * Math.PI)) * w;
				turn(model.body, w, angle, 0, 0);
				turn(model.head, w, angle * 0.9f, 0, 0);
				turn(right, w, angle * 0.9f, -0.35f, 0.1f);
				turn(left, w, angle - 1.1f * w, 0.55f, 0);
				// The body turns around the neck, so what is above the hips moves forward instead of the legs moving back.
				for (ModelPart part : new ModelPart[]{model.head, model.body, right, left}) {
					part.y += 12 * (1 - (float) Math.cos(angle));
					part.z -= 12 * (float) Math.sin(angle);
				}
			}
			case SPIN -> {
				turn(right, w, 0, 0, 1.45f);
				turn(left, w, 0, 0, -1.45f);
				model.root().yRot += (float) (t * 6 % (Math.PI * 2)) * w;
			}
		}
	}

	private static float wave(double seconds, double perSecond) {
		return (float) Math.sin(seconds * perSecond * Math.PI * 2);
	}

	private static void turn(ModelPart part, float weight, float x, float y, float z) {
		part.xRot += (x - part.xRot) * weight;
		part.yRot += (y - part.yRot) * weight;
		part.zRot += (z - part.zRot) * weight;
	}

	private static void move(HumanoidModel<?> model, float weight, float y, float z) {
		for (ModelPart part : new ModelPart[]{model.head, model.body, model.rightArm, model.leftArm, model.rightLeg, model.leftLeg}) {
			part.y += y * weight;
			part.z += z * weight;
		}
	}
}
