package dev.astravex.extra;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.astravex.Style;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import java.util.List;

/**
 * Looking at the held item like at a knife: it is thrown up and caught, spins around the finger, shows both of its sides
 * and flips back into the hand. A short press plays all of it, holding the key plays it again and again.
 */
public final class Inspect {
	public static final List<String> KINDS = List.of("Knife", "Slow turn");

	/** @param flip end over end, in the plane of the blade @param grip how far it turns around the handle instead of its middle, 0 to 1; all turns in degrees */
	record Pose(double x, double y, double z, double flip, double turn, double roll, double grip) {
		private Pose mix(Pose to, double t) {
			return new Pose(x + (to.x - x) * t, y + (to.y - y) * t, z + (to.z - z) * t, flip + (to.flip - flip) * t, turn + (to.turn - turn) * t, roll + (to.roll - roll) * t, grip + (to.grip - grip) * t);
		}
	}

	/** How a movement gets to its next pose. */
	private enum Ease {
		/** Starts and stops gently. */
		SOFT,
		/** Full speed at once, like something thrown. */
		EVEN,
		/** Fast, then it brakes. */
		OUT,
		/** Slowly gathers speed. */
		IN;

		double at(double t) {
			return switch (this) {
				case SOFT -> t * t * (3 - 2 * t);
				case EVEN -> t;
				case OUT -> 1 - (1 - t) * (1 - t) * (1 - t);
				case IN -> t * t;
			};
		}
	}

	private record Key(double time, Pose pose, Ease ease) {
	}

	private static final Pose REST = new Pose(0, 0, 0, 0, 0, 0, 0);
	private static final double THROWN = 0.24;
	private static final double CAUGHT = 0.86;
	private static final double THROW_HEIGHT = 0.42;
	private static final double SPIN = 1.02;
	private static final double SNAP = 2.62;
	private static final double BACK = 3.42;

	private static final List<Key> KEYS = List.of(
			new Key(0, REST, Ease.SOFT),
			// Swing back, then throw it: two turns in the air.
			new Key(THROWN, new Pose(-0.24, 0.02, -0.10, 28, 0, 0, 0.4), Ease.SOFT),
			new Key(CAUGHT, new Pose(-0.30, 0.20, -0.18, -720, 0, 0, 0), Ease.EVEN),
			new Key(0.93, new Pose(-0.31, 0.16, -0.22, -738, 0, 0, 1), Ease.OUT),
			// Around the finger.
			new Key(SPIN, new Pose(-0.33, 0.32, -0.32, -720, 0, -6, 1), Ease.SOFT),
			new Key(1.66, new Pose(-0.38, 0.42, -0.38, -1818, 0, -10, 1), Ease.SOFT),
			// It stops with a little too much swing and shows one side.
			new Key(1.80, new Pose(-0.38, 0.30, -0.28, -1784, 18, -8, 0.7), Ease.OUT),
			new Key(2.02, new Pose(-0.40, 0.19, -0.20, -1790, 74, 4, 0), Ease.OUT),
			new Key(SNAP, new Pose(-0.42, 0.21, -0.22, -1796, 88, 9, 0), Ease.SOFT),
			// The other side.
			new Key(2.84, new Pose(-0.40, 0.23, -0.21, -1806, -96, -5, 0), Ease.OUT),
			new Key(BACK, new Pose(-0.42, 0.21, -0.22, -1794, -84, -10, 0), Ease.SOFT),
			// One last flip into the hand.
			new Key(3.80, new Pose(-0.08, 0.14, -0.06, -2178, 0, 0, 0.8), Ease.SOFT),
			new Key(4.0, new Pose(0, 0, 0, -2160, 0, 0, 0), Ease.SOFT));
	static final double LENGTH = KEYS.getLast().time;

	private static boolean held;
	private static boolean running;
	/** Seconds into the animation. */
	private static double time;
	/** 1 while it plays, falls to 0 when something else interrupts it. */
	private static double strength;
	private static double slowAngle;
	private static long lastFrame;
	private static Item item;
	private static Pose now = REST;

	private Inspect() {
	}

	static Pose at(double time) {
		if (time <= 0 || time >= LENGTH) return REST;
		int next = 1;
		while (KEYS.get(next).time < time) next++;
		Key from = KEYS.get(next - 1);
		Key to = KEYS.get(next);
		Pose pose = from.pose.mix(to.pose, to.ease.at((time - from.time) / (to.time - from.time)));
		if (time <= THROWN || time >= CAUGHT) return pose;
		// What is in the air rises and falls by itself.
		double air = (time - THROWN) / (CAUGHT - THROWN);
		return new Pose(pose.x, pose.y + 4 * air * (1 - air) * THROW_HEIGHT, pose.z - air * (1 - air) * 0.3, pose.flip, pose.turn, pose.roll, pose.grip);
	}

	private static boolean knife() {
		return Extras.style().inspect.kind == 0;
	}

	/** @param wanted whether the key is down */
	public static void key(boolean wanted) {
		wanted &= Extras.style().inspect.on;
		if (wanted && !held) {
			if (!running && strength < 0.05) {
				time = 0;
				slowAngle = 0;
			}
			running = true;
		}
		held = wanted;
	}

	public static boolean playing() {
		return running;
	}

	/** Moves on once per frame. */
	static void frame(ItemStack stack) {
		long nanos = System.nanoTime();
		double seconds = Math.min(0.1, (nanos - lastFrame) / 1e9);
		lastFrame = nanos;
		Minecraft client = Minecraft.getInstance();
		Style.Inspect style = Extras.style().inspect;
		// Fighting comes first.
		boolean busy = stack.isEmpty() || stack.getItem() != item && running || client.player.swinging || client.player.isUsingItem();
		item = stack.getItem();
		if (running && busy) running = false;
		if (knife()) {
			if (running) {
				double before = time;
				time += seconds * style.speed;
				sounds(client, style, before, time);
				if (time >= LENGTH) {
					running = held;
					time = running ? time % LENGTH : 0;
					if (!running) strength = 0;
				}
			}
			strength = running ? 1 : fading(strength, seconds);
			now = at(time);
		} else {
			if (!held) running = false;
			strength += ((running ? 1 : 0) - strength) * (1 - Math.exp(-seconds * 11));
			if (running) slowAngle = (slowAngle + seconds * 70 * style.speed) % 360;
			now = new Pose(-0.42, 0.2, -0.25, 0, slowAngle > 180 && !running ? slowAngle - 360 : slowAngle, 0, 0);
		}
		if (strength < 0.01) strength = 0;
	}

	/** An interrupted item is back in the hand at once. */
	private static double fading(double strength, double seconds) {
		return strength * Math.exp(-seconds * 22);
	}

	private static void sounds(Minecraft client, Style.Inspect style, double from, double to) {
		if (!style.sounds) return;
		if (passed(THROWN, from, to)) play(client, SoundEvents.PLAYER_ATTACK_SWEEP, 1.9f, 0.10f);
		if (passed(CAUGHT, from, to)) play(client, SoundEvents.ARMOR_EQUIP_IRON.value(), 1.7f, 0.35f);
		for (double turn = SPIN + 0.12; turn < 1.6; turn += 0.17) {
			if (passed(turn, from, to)) play(client, SoundEvents.PLAYER_ATTACK_SWEEP, 2, 0.05f);
		}
		if (passed(SNAP + 0.04, from, to)) play(client, SoundEvents.ARMOR_EQUIP_CHAIN.value(), 1.8f, 0.25f);
		if (passed(3.76, from, to)) play(client, SoundEvents.ARMOR_EQUIP_IRON.value(), 1.4f, 0.4f);
	}

	private static boolean passed(double moment, double from, double to) {
		return from < moment && to >= moment;
	}

	private static void play(Minecraft client, SoundEvent sound, float pitch, float volume) {
		client.getSoundManager().play(SimpleSoundInstance.forUI(sound, pitch, volume));
	}

	/** The left hand does the same mirrored. */
	private static int side() {
		return Minecraft.getInstance().player.getMainArm() == HumanoidArm.RIGHT ? 1 : -1;
	}

	static void move(PoseStack pose) {
		if (strength > 0) pose.translate(now.x * strength * side(), now.y * strength, now.z * strength);
	}

	static void turn(PoseStack pose) {
		if (strength == 0) return;
		int side = side();
		// Whole turns don't have to be undone when it stops early.
		double flip = running ? now.flip : Math.IEEEremainder(now.flip, 360);
		// The middle of an item in the hand, and the lower end of its handle.
		float x = side * 0.07f;
		float y = (float) (0.2 - 0.28 * now.grip);
		float z = (float) (0.07 - 0.11 * now.grip);
		pose.translate(x, y, z);
		pose.mulPose(Axis.YP.rotationDegrees((float) (now.turn * strength * side)));
		pose.mulPose(Axis.ZP.rotationDegrees((float) (now.roll * strength * side)));
		pose.mulPose(Axis.XP.rotationDegrees((float) (flip * strength)));
		double shown = knife() ? Math.min(1, Math.min(time, LENGTH - time) / 0.3) : 1;
		float size = (float) (1 + (Extras.style().inspect.size - 1) * strength * Math.max(0, shown));
		pose.scale(size, size, size);
		pose.translate(-x, -y, -z);
	}
}
