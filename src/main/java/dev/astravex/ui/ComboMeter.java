package dev.astravex.ui;

import dev.astravex.Style;
import dev.astravex.extra.Extras;
import dev.astravex.feature.Combo;
import dev.astravex.ui.Ui.Type;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/** The rank for fast kills, right of the crosshair, and the red edge at low health. */
final class ComboMeter {
	private static final int[] COLORS = {0xFF9AA4B8, 0xFF5AA9FF, 0xFF6FE39B, 0xFFFFB13D, 0xFFFF5C8A};

	private ComboMeter() {
	}

	static void draw(GuiGraphicsExtractor graphics, Combo combo) {
		Style.Combo style = Extras.style().combo;
		long now = System.currentTimeMillis();
		if (!style.on || Minecraft.getInstance().gui.screen() != null || !combo.active(now)) return;
		paint(graphics, combo, now);
	}

	/** For the editor. */
	static void example(GuiGraphicsExtractor graphics) {
		long now = System.currentTimeMillis();
		Combo combo = new Combo();
		for (int i = 0; i < 4; i++) combo.kill(now - 1200 + i * 200);
		paint(graphics, combo, now);
	}

	private static void paint(GuiGraphicsExtractor graphics, Combo combo, long now) {
		Style.Combo style = Extras.style().combo;
		int rank = combo.rank(now);
		int color = COLORS[rank];
		// Each kill lets it jump a little.
		double jump = 1 - Ui.easeOut((now - combo.lastKill()) / 260.0);
		int middleX = graphics.guiWidth() / 2 + (int) Math.min(130, graphics.guiWidth() * 0.22f);
		int middleY = (int) (graphics.guiHeight() * 0.42f);
		int half = Math.round(22 * style.size);
		Layout.begin(graphics, Layout.Part.COMBO, new Area(middleX - half, middleY - half, half * 2, half + Math.round(42 * style.size)));
		graphics.pose().translate(middleX, middleY);
		float size = (float) (style.size * (1 + jump * 0.25));
		graphics.pose().scale(size, size);
		Ui.glow(graphics, 0, 0, 34, Ui.alpha(color, 0x50 + (int) (jump * 0x70)));
		Ui.round(graphics, -17, -17, 34, 34, 17, 0xB00A0A10);
		Ui.arc(graphics, 0, 0, 17, 2.5, 0, 1, 0x30FFFFFF);
		Ui.arc(graphics, 0, 0, 17, 2.5, 0, combo.progress(now), color);
		graphics.pose().pushMatrix();
		graphics.pose().scale(1.5f, 1.5f);
		String letter = Combo.RANKS.get(rank);
		Ui.text(graphics, Type.TITLE, letter, -Ui.width(Type.TITLE, letter) / 2, -9, color);
		graphics.pose().popMatrix();
		Ui.center(graphics, Type.BOLD, combo.kills() + (combo.kills() == 1 ? " kill" : " kills"), 0, 23, Ui.TEXT);
		if (combo.kills() >= 5 && combo.kills() == combo.best()) Ui.center(graphics, Type.SMALL, "Your longest", 0, 33, color);
		Layout.end(graphics);
	}

	/** @param health 0 to 1 */
	static void edge(GuiGraphicsExtractor graphics, double health) {
		Style.Vignette style = Extras.style().vignette;
		double below = style.below / 100;
		if (!style.on || health <= 0 || health >= below) return;
		double danger = 1 - health / below;
		double strength = 0.35 + 0.65 * danger;
		if (style.pulse) {
			// Two quick beats and a pause, faster the closer it gets.
			double beat = System.currentTimeMillis() / 1000.0 * (0.9 + danger * 0.9) % 1;
			strength *= 0.7 + 0.3 * Math.max(bump(beat, 0.12), bump(beat, 0.36) * 0.7);
		}
		graphics.blit(net.minecraft.client.renderer.RenderPipelines.GUI_TEXTURED, Ui.EDGE, 0, 0, 0, 0, graphics.guiWidth(), graphics.guiHeight(), 256, 256, 256, 256, Ui.alpha(style.color, (int) (strength * 235)));
	}

	private static double bump(double at, double middle) {
		return Math.exp(-Math.pow((at - middle) / 0.07, 2));
	}
}
