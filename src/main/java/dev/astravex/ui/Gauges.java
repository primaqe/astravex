package dev.astravex.ui;

import dev.astravex.Style;
import dev.astravex.Watcher;
import dev.astravex.feature.Buffs;
import dev.astravex.feature.Mana;
import dev.astravex.ui.Ui.Type;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/** Rings for running buffs next to the hotbar, and the casts that are left below the crosshair. */
final class Gauges {
	private static final int MOST = 7;
	private static final int STEP = 25;
	private static final int BLUE = 0xFF6FB7FF;
	private static final Map<Buffs.Kind, ItemStack> PICTURES = new EnumMap<>(Buffs.Kind.class);

	private Gauges() {
	}

	private static ItemStack picture(Buffs.Kind kind) {
		return PICTURES.computeIfAbsent(kind, k -> new ItemStack(switch (k) {
			case POTION -> Items.POTION;
			case GOD_POTION -> Items.DRAGON_BREATH;
			case ORB -> Items.BEACON;
			case LANTERN -> Items.LANTERN;
			case FLARE -> Items.FIREWORK_ROCKET;
			case TOTEM -> Items.TOTEM_OF_UNDYING;
		}));
	}

	private static int color(Buffs.Kind kind) {
		return switch (kind) {
			case POTION -> 0xFFFF7AD9;
			case GOD_POTION -> 0xFFC58BFF;
			case ORB -> 0xFF63E6E2;
			case LANTERN -> 0xFFFFD36B;
			case FLARE -> 0xFFFF9A5C;
			case TOTEM -> 0xFF8BE36F;
		};
	}

	static void draw(GuiGraphicsExtractor graphics, Style style, Watcher watcher) {
		if (Layout.shown(Layout.Part.BUFFS)) rings(graphics, style.buffs, watcher.buffs());
		Minecraft client = Minecraft.getInstance();
		if (Layout.shown(Layout.Part.MANA) && client.gui.screen() == null && client.options.getCameraType().isFirstPerson()) mana(graphics, style, watcher.mana());
	}

	/** For the editor. */
	static void examples(GuiGraphicsExtractor graphics, Style style) {
		rings(graphics, style.buffs, List.of(new Buffs.Buff(Buffs.Kind.GOD_POTION, "", 5_400_000, 0.7), new Buffs.Buff(Buffs.Kind.ORB, "", 42_000, 0.5), new Buffs.Buff(Buffs.Kind.FLARE, "", 130_000, 0.8)));
		mana(graphics, style, new Mana.Forecast(1, 12, 0.4));
	}

	private static void rings(GuiGraphicsExtractor graphics, Style.Buffs style, List<Buffs.Buff> buffs) {
		int direction = style.side == 0 ? -1 : 1;
		int x = graphics.guiWidth() / 2 + direction * (91 + 17);
		int y = graphics.guiHeight() - 17;
		int count = Math.min(MOST, buffs.size());
		if (count == 0) return;
		int wide = (count - 1) * STEP + 24;
		Layout.begin(graphics, Layout.Part.BUFFS, new Area(direction < 0 ? x + 12 - wide : x - 12, y - 22, wide, 35));
		for (Buffs.Buff buff : buffs.subList(0, count)) {
			boolean soon = buff.left() < 10_000;
			// The last seconds blink.
			int color = soon && buff.left() % 1000 < 400 ? Ui.BAD : color(buff.kind());
			Ui.arc(graphics, x, y, 9, 4.5, 0, 1, 0x50000000);
			Ui.arc(graphics, x, y, 9, 2, 0, 1, 0x38FFFFFF);
			Ui.arc(graphics, x, y, 9, 2, 0, Math.max(0.02, buff.part()), color);
			graphics.pose().pushMatrix();
			graphics.pose().translate(x - 5, y - 5);
			graphics.pose().scale(0.625f, 0.625f);
			graphics.fakeItem(picture(buff.kind()), 0, 0);
			graphics.pose().popMatrix();
			outlined(graphics, Type.SMALL, Buffs.label(buff.left()), x, y - 20, soon ? Ui.BAD : Ui.TEXT);
			x += direction * STEP;
		}
		Layout.end(graphics);
	}

	private static void mana(GuiGraphicsExtractor graphics, Style style, Mana.Forecast forecast) {
		if (forecast == null || forecast.casts() > style.mana.below) return;
		int x = graphics.guiWidth() / 2;
		// Below the cooldown ring, which can be large.
		int y = graphics.guiHeight() / 2 + (style.ring.on ? (int) style.ring.size + 5 : 12);
		int color = forecast.casts() == 0 ? Ui.BAD : forecast.casts() <= 3 ? Ui.GOLD : BLUE;
		String casts = forecast.casts() == 0 ? "No mana" : forecast.casts() == 1 ? "1 cast" : forecast.casts() + " casts";
		String dry = style.mana.dry && forecast.dry() >= 0 && forecast.dry() < 60 ? "  dry in " + Math.max(1, Math.round(forecast.dry())) + "s" : "";
		int wide = Math.max(38, Ui.width(Type.BOLD, casts + dry) + 4);
		Layout.begin(graphics, Layout.Part.MANA, new Area(x - wide / 2, y + 6, wide, 17));
		outlined(graphics, Type.BOLD, casts + dry, x, y + 8, color);
		Ui.round(graphics, x - 17, y + 18, 34, 3, 1, 0x80000000);
		if (forecast.part() > 0.02) Ui.round(graphics, x - 17, y + 18, Math.max(2, (int) Math.round(34 * forecast.part())), 3, 1, color);
		Layout.end(graphics);
	}

	/** Readable on any background. */
	private static void outlined(GuiGraphicsExtractor graphics, Type type, String text, int x, int y, int color) {
		Ui.center(graphics, type, text, x + 1, y + 1, 0xB0000000);
		Ui.center(graphics, type, text, x, y, color);
	}
}
