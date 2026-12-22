package dev.astravex.ui;

import dev.astravex.Style;
import dev.astravex.extra.Extras;
import dev.astravex.feature.Cooldowns;
import dev.astravex.ui.Ui.Type;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;

import java.util.List;

/** Cooldowns and hits, right where the player looks. */
public final class Crosshair {
	static final List<String> SOUNDS = List.of("Off", "Ding", "Pop", "Bell", "Crit");
	public static final long READY_MS = 700;
	private static final long STREAK_MS = 12_000;

	private static long hitTime;
	private static long killTime;
	private static int streak;

	private Crosshair() {
	}

	public static void hit() {
		Style.Hits hits = Extras.style().hits;
		if (!hits.on) return;
		hitTime = System.currentTimeMillis();
		play(1);
	}

	public static void kill() {
		if (!Extras.style().hits.on) return;
		long now = System.currentTimeMillis();
		streak = now - killTime > STREAK_MS ? 1 : streak + 1;
		killTime = now;
		play(1.5f);
	}

	static void play(float pitch) {
		Style.Hits hits = Extras.style().hits;
		SoundEvent sound = switch (hits.sound) {
			case 1 -> SoundEvents.EXPERIENCE_ORB_PICKUP;
			case 2 -> SoundEvents.ITEM_PICKUP;
			case 3 -> SoundEvents.NOTE_BLOCK_BELL.value();
			case 4 -> SoundEvents.PLAYER_ATTACK_CRIT;
			default -> null;
		};
		if (sound != null) Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(sound, pitch, hits.volume));
	}

	static void draw(GuiGraphicsExtractor graphics, Cooldowns.Running cooldown) {
		Minecraft client = Minecraft.getInstance();
		if (!client.options.getCameraType().isFirstPerson() || client.gui.screen() != null) return;
		int x = graphics.guiWidth() / 2;
		int y = graphics.guiHeight() / 2;
		long now = System.currentTimeMillis();
		Style.Ring ring = Extras.style().ring;
		if (ring.on && cooldown != null) {
			long left = cooldown.left(now);
			if (left > 0) {
				Ui.arc(graphics, x, y, ring.size, 1.5, 0, 1, 0x50000000);
				Ui.arc(graphics, x, y, ring.size, 1.5, 0, cooldown.done(now), Ui.ACCENT_TEXT);
				Ui.center(graphics, Type.SMALL, left >= 10_000 ? Long.toString(left / 1000) : String.format(java.util.Locale.ROOT, "%.1f", left / 1000.0), x, y + (int) ring.size + 5, Ui.TEXT);
			} else if (ring.ready) {
				double fade = Math.clamp(1 - (now - cooldown.start() - cooldown.length()) / (double) READY_MS, 0, 1);
				Ui.arc(graphics, x, y, ring.size + (1 - fade) * 5, 1.5, 0, 1, Ui.alpha(Ui.GOOD, (int) (fade * 255)));
			}
		}
		Style.Hits hits = Extras.style().hits;
		if (!hits.on) return;
		if (hits.marker) {
			marker(graphics, x, y, now - killTime, 450, Ui.BAD, 6);
			if (now - killTime > 450) marker(graphics, x, y, now - hitTime, 220, 0xFFFFFFFF, 4);
		}
		if (hits.streak && streak > 1 && now - killTime < STREAK_MS) {
			double fade = Math.clamp((STREAK_MS - (now - killTime)) / 1500.0, 0, 1);
			int alpha = Math.max(8, (int) (fade * 255));
			Ui.text(graphics, Type.BOLD, streak + " kills", x + 16, y + 9, Ui.alpha(now - killTime < 300 ? 0xFFFFFF : Ui.ACCENT_TEXT, alpha));
		}
	}

	private static void marker(GuiGraphicsExtractor graphics, int x, int y, long age, long length, int color, int size) {
		if (age < 0 || age >= length) return;
		double fade = 1 - age / (double) length;
		for (int i = 0; i < 4; i++) {
			graphics.pose().pushMatrix();
			graphics.pose().translate(x, y);
			graphics.pose().rotate((float) (Math.PI / 4 + i * Math.PI / 2));
			graphics.pose().scale(0.5f, 0.5f);
			int inner = (int) ((4 + (1 - fade) * 3) * 2);
			graphics.fill(-1, -inner - size * 2, 1, -inner, Ui.alpha(color, (int) (fade * 255)));
			graphics.pose().popMatrix();
		}
	}
}
