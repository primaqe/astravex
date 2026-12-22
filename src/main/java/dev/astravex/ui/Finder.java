package dev.astravex.ui;

import dev.astravex.Astravex;
import dev.astravex.feature.ItemIndex;
import dev.astravex.game.Items;
import dev.astravex.game.Text;
import dev.astravex.mixin.ContainerScreenAccessor;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;

import java.util.List;

/** Leads the player to an item they picked: opens its storage or marks its chest, then marks its slot. */
public final class Finder {
	private static final long KEEP_MS = 120_000;
	private static ItemIndex.Hit target;
	private static long since;
	private static boolean seen;

	private Finder() {
	}

	/** Runs only on the player's own click. */
	static void go(Astravex mod, ItemIndex.Hit hit) {
		Minecraft client = Minecraft.getInstance();
		target = hit;
		since = System.currentTimeMillis();
		seen = false;
		client.gui.setScreen(null);
		if (hit.key().equals("inventory")) {
			client.gui.setScreen(new InventoryScreen(client.player));
		} else if (hit.place().command != null) {
			client.player.connection.sendCommand(hit.place().command);
		} else if (hit.place().chest != null) {
			Hud.notice(hit.entry().name(), List.of(mod.skyBlock.onOwnIsland() ? "Follow the line to its chest" : "It lies in a chest on your island"), true, false);
		} else {
			Hud.notice(hit.entry().name(), List.of("Open your " + hit.place().label + ", its slot will light up"), true, false);
		}
	}

	/** @return the chest to walk to, or null */
	static ItemIndex.Hit chest() {
		if (target != null && System.currentTimeMillis() - since > KEEP_MS) target = null;
		return target == null || target.place().chest == null || seen ? null : target;
	}

	/** Called after a menu was drawn. */
	public static void mark(GuiGraphicsExtractor graphics, AbstractContainerScreen<?> screen) {
		if (target == null) return;
		long now = System.currentTimeMillis();
		if (now - since > KEEP_MS) {
			target = null;
			return;
		}
		boolean inventory = target.key().equals("inventory");
		String title = Text.plain(screen.getTitle());
		ItemIndex.Storage storage = ItemIndex.storage(title);
		boolean here = inventory || (target.place().chest != null ? title.matches("(Large )?Chest") : storage != null && storage.key().equals(target.key()));
		if (!here) {
			// Sacks open as a list of all of them first.
			if (target.key().startsWith("sack:")) markNamed(graphics, screen, target.place().label, now);
			return;
		}
		if (!seen) {
			seen = true;
			since = now - KEEP_MS + 20_000;
		}
		for (Slot slot : screen.getMenu().slots) {
			if (slot.container instanceof Inventory != inventory || slot.getItem().isEmpty()) continue;
			String name = Items.name(slot.getItem());
			boolean gems = target.entry().slot() == slot.index && target.key().startsWith("sack:");
			if (name.equals(target.entry().name()) || gems) outline(graphics, screen, slot, now);
		}
	}

	private static void markNamed(GuiGraphicsExtractor graphics, AbstractContainerScreen<?> screen, String name, long now) {
		for (Slot slot : screen.getMenu().slots) {
			if (!slot.getItem().isEmpty() && Items.name(slot.getItem()).equals(name)) outline(graphics, screen, slot, now);
		}
	}

	private static void outline(GuiGraphicsExtractor graphics, AbstractContainerScreen<?> screen, Slot slot, long now) {
		ContainerScreenAccessor place = (ContainerScreenAccessor) screen;
		int x = place.astravex$left() + slot.x;
		int y = place.astravex$top() + slot.y;
		int pulse = (int) (150 + 105 * Math.sin(now / 160.0));
		graphics.nextStratum();
		Ui.glow(graphics, x + 8, y + 8, 18, Ui.alpha(Ui.ACCENT, pulse / 2));
		for (int i = 0; i < 2; i++) Ui.border(graphics, x - 1 - i, y - 1 - i, 18 + i * 2, 18 + i * 2, 3, Ui.alpha(Ui.ACCENT_TEXT, pulse));
	}
}
