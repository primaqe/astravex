package dev.astravex.ui;

import dev.astravex.Astravex;
import dev.astravex.Style;
import dev.astravex.feature.RewardChest;
import dev.astravex.game.Items;
import dev.astravex.game.Text;
import dev.astravex.mixin.ContainerScreenAccessor;
import dev.astravex.ui.Ui.Type;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.ContainerScreen;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** Writes next to reward chests what they are worth, both for an open one and for the list of a run's chests. */
public final class ChestValue {
	private static final int WIDTH = SidePanel.WIDTH;

	private record Chest(int slot, String name, RewardChest.Value value) {
	}

	private static AbstractContainerScreen<?> screen;
	private static long time;
	private static List<Chest> chests = List.of();

	private ChestValue() {
	}

	private static List<Chest> read(AbstractContainerScreen<?> menu, Astravex mod) {
		List<Chest> found = new ArrayList<>();
		for (Slot slot : menu.getMenu().slots) {
			if (slot.container instanceof Inventory || slot.getItem().isEmpty()) continue;
			RewardChest.Value value = RewardChest.read(Items.lore(slot.getItem()), mod.market);
			if (value != null) found.add(new Chest(slot.index, Items.name(slot.getItem()), value));
		}
		found.sort(Comparator.comparingDouble((Chest chest) -> chest.value.profit()).reversed());
		return found;
	}

	public static void draw(GuiGraphicsExtractor graphics, AbstractContainerScreen<?> menu, Astravex mod) {
		Style.Chests style = mod.settings().style.chests;
		if (!style.on || !mod.skyBlock.on() || !(menu instanceof ContainerScreen)) return;
		long now = System.currentTimeMillis();
		if (menu != screen || now - time > 400) {
			screen = menu;
			time = now;
			chests = read(menu, mod);
		}
		if (chests.isEmpty()) return;
		ContainerScreenAccessor place = (ContainerScreenAccessor) menu;
		List<Ui.Line> lines = new ArrayList<>();
		if (chests.size() == 1) {
			RewardChest.Value value = chests.getFirst().value;
			lines.add(new Ui.Line(Type.BOLD, "Profit", Ui.TEXT, Text.signed(value.profit()), color(value)));
			for (RewardChest.Part part : value.parts().subList(0, Math.min(8, value.parts().size()))) {
				lines.add(new Ui.Line(Type.BODY, (part.count() > 1 ? Text.count(part.count()) + "x " : "") + part.name(), Ui.MUTED, part.worth() > 0 ? Text.coins(part.worth()) : "?", part.worth() > 0 ? Ui.GOLD : Ui.FAINT));
			}
			if (value.cost() > 0) lines.add(new Ui.Line(Type.BODY, "Cost", Ui.MUTED, "-" + Text.coins(value.cost()), Ui.BAD));
			if (value.unknown() > 0) lines.add(Ui.Line.of(Type.SMALL, "? = no price known", Ui.FAINT));
		} else {
			lines.add(Ui.Line.of(Type.BOLD, "Chest profit", Ui.TEXT));
			for (Chest chest : chests) lines.add(new Ui.Line(Type.BODY, chest.name, Ui.MUTED, Text.signed(chest.value.profit()), color(chest.value)));
			Slot slot = menu.getMenu().getSlot(chests.getFirst().slot);
			if (style.best && chests.getFirst().value.profit() > 0) {
				int x = place.astravex$left() + slot.x;
				int y = place.astravex$top() + slot.y;
				for (int i = 0; i < 2; i++) Ui.border(graphics, x - 1 - i, y - 1 - i, 18 + i * 2, 18 + i * 2, 3, Ui.GOOD);
			}
		}
		paint(graphics, SidePanel.of(menu), lines);
	}

	/** For the editor. */
	static void example(GuiGraphicsExtractor graphics, Area menu) {
		List<Ui.Line> lines = List.of(new Ui.Line(Type.BOLD, "Profit", Ui.TEXT, "+5.9M", Ui.GOOD), new Ui.Line(Type.BODY, "Recombobulator 3000", Ui.MUTED, "6.8M", Ui.GOLD),
				new Ui.Line(Type.BODY, "80x Wither Essence", Ui.MUTED, "240k", Ui.GOLD), new Ui.Line(Type.BODY, "Cost", Ui.MUTED, "-1M", Ui.BAD));
		paint(graphics, menu, lines);
	}

	private static void paint(GuiGraphicsExtractor graphics, Area menu, List<Ui.Line> lines) {
		int height = lines.size() * 11 + 11;
		Area area = SidePanel.begin(graphics, Layout.Part.CHEST, menu, height);
		int x = area.x();
		int y = area.y();
		Ui.shadow(graphics, x, y, WIDTH, height, 0xA0000000);
		Ui.round(graphics, x, y, WIDTH, height, 7, 0xF0111117);
		Ui.border(graphics, x, y, WIDTH, height, 7, Ui.DIVIDER);
		for (int i = 0; i < lines.size(); i++) {
			Ui.Line line = lines.get(i);
			int at = y + 7 + i * 11;
			Ui.text(graphics, line.type(), Ui.trim(line.type(), line.text(), WIDTH - 22 - Ui.width(line.type(), line.value())), x + 8, at, line.color());
			if (!line.value().isEmpty()) Ui.right(graphics, line.type(), line.value(), x + WIDTH - 8, at, line.valueColor());
		}
		Layout.end(graphics);
	}

	private static int color(RewardChest.Value value) {
		return value.profit() >= 0 ? Ui.GOOD : Ui.BAD;
	}
}
