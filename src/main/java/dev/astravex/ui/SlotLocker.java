package dev.astravex.ui;

import dev.astravex.Astravex;
import dev.astravex.Style;
import dev.astravex.extra.Extras;
import dev.astravex.feature.SlotLocks;
import dev.astravex.game.Text;
import dev.astravex.mixin.ContainerScreenAccessor;
import dev.astravex.ui.Ui.Icon;
import dev.astravex.ui.Ui.Type;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.Slot;

import java.util.List;

/** Locks slots and ties them to the hotbar: the key over a slot locks it, holding the key and moving to the hotbar ties them together. */
public final class SlotLocker {
	private static final int LINE = 0xFF33EEDD;
	private static final int NONE = -1;

	private static KeyMapping key;
	private static boolean held;
	/** The slot where the key was pressed. */
	private static int pairing = NONE;

	private static int selected = NONE;
	private static int before = NONE;
	private static long switched;

	private SlotLocker() {
	}

	public static void use(KeyMapping key) {
		SlotLocker.key = key;
	}

	public static KeyMapping key() {
		return key;
	}

	private static Style.Locks style() {
		return Extras.style().locks;
	}

	/** @return null while locking is off */
	private static SlotLocks locks() {
		Astravex mod = Extras.mod();
		return mod == null || !style().on || !mod.skyBlock.on() ? null : mod.locks();
	}

	private static boolean own(Slot slot) {
		LocalPlayer player = Minecraft.getInstance().player;
		return slot != null && player != null && slot.container == player.getInventory() && SlotLocks.valid(slot.getContainerSlot());
	}

	/** Some menus can be left out: there the player means to move things. */
	private static boolean ignored(AbstractContainerScreen<?> screen) {
		String title = Text.plain(screen.getTitle());
		if (title.startsWith("You  ")) return !style().trade;
		return !style().storage && title.matches("Storage|.*Backpack.* \\(Slot #\\d+\\)|Ender Chest \\(\\d+/\\d+\\)");
	}

	// ---- the key; only the player's own inventory listens to it

	/** @return whether the key was meant for a slot */
	public static boolean press(AbstractContainerScreen<?> screen) {
		SlotLocks locks = screen instanceof InventoryScreen ? locks() : null;
		if (locks == null) return false;
		// Held keys repeat themselves.
		if (held) return true;
		Slot slot = ((ContainerScreenAccessor) screen).astravex$hovered();
		if (!own(slot)) return false;
		held = true;
		int index = slot.getContainerSlot();
		boolean locked = locks.toggle(index);
		pairing = style().binding && index >= 9 ? index : NONE;
		Extras.mod().changed();
		if (style().sound > 0) {
			Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.EXPERIENCE_ORB_PICKUP, locked ? 1.0f : 0.5f, style().sound));
		}
		return true;
	}

	public static void release() {
		held = false;
		pairing = NONE;
	}

	private static void pair(SlotLocks locks, Slot hovered) {
		boolean changed = own(hovered) ? locks.bind(pairing, hovered.getContainerSlot()) : locks.release(pairing);
		if (changed) Extras.mod().changed();
	}

	// ---- what the locks prevent

	/** @return whether the click must not happen; a tied slot is exchanged instead */
	public static boolean click(AbstractContainerScreen<?> screen, Slot slot, int button, ContainerInput input) {
		SlotLocks locks = locks();
		if (locks == null || ignored(screen)) return false;
		int number = input == ContainerInput.SWAP ? button : NONE;
		int index = own(slot) ? slot.getContainerSlot() : NONE;
		if (index == NONE && number == NONE) return false;
		// Look for the other half first: an open chest shows no armor.
		Slot other = input == ContainerInput.QUICK_MOVE && locks.bound(index) != NONE ? find(screen, locks.bound(index)) : null;
		boolean shift = input == ContainerInput.QUICK_MOVE;
		if (shift && other == null && index != NONE && locks.bound(index) != NONE && !locks.locked(index)) return false;
		SlotLocks.Answer answer = locks.click(index, number, shift, style().binding, style().boundToo);
		if (shift && index != NONE) Extras.mod().changed();
		if (answer.way() != SlotLocks.Way.SWAP) return answer.way() == SlotLocks.Way.BLOCK;
		Minecraft client = Minecraft.getInstance();
		Slot from = answer.slot() == index ? slot : other;
		client.gameMode.handleContainerInput(screen.getMenu().containerId, from.index, answer.hotbar(), ContainerInput.SWAP, client.player);
		return true;
	}

	private static Slot find(AbstractContainerScreen<?> screen, int index) {
		for (Slot slot : screen.getMenu().slots) {
			if (own(slot) && slot.getContainerSlot() == index) return slot;
		}
		return null;
	}

	/** Remembers the last change of the held item, for {@link #keepsHeld}. */
	public static void tick(LocalPlayer player) {
		int now = player == null ? NONE : player.getInventory().getSelectedSlot();
		if (now != selected) {
			before = selected;
			selected = now;
			switched = System.currentTimeMillis();
		}
	}

	/** @return whether the held item must not be dropped */
	public static boolean keepsHeld(LocalPlayer player) {
		SlotLocks locks = locks();
		if (locks == null) return false;
		// In a dungeon this key uses the class ability and drops nothing.
		if (Extras.mod().skyBlock.sidebar().stream().anyMatch(line -> line.contains("Time Elapsed:"))) return false;
		tick(player);
		boolean boundToo = style().binding && style().boundToo;
		boolean keeps = locks.kept(selected, boundToo) || locks.kept(before, boundToo) && System.currentTimeMillis() - switched < style().swapDelay;
		if (keeps && style().sound > 0) Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.NOTE_BLOCK_BASS.value(), 0.5f, style().sound));
		return keeps;
	}

	// ---- drawing, with the menu's corner as the origin

	public static void draw(GuiGraphicsExtractor graphics, AbstractContainerScreen<?> screen, int mouseX, int mouseY) {
		SlotLocks locks = locks();
		if (locks == null || ignored(screen)) return;
		ContainerScreenAccessor place = (ContainerScreenAccessor) screen;
		Slot hovered = place.astravex$hovered();
		if (!(screen instanceof InventoryScreen)) release();
		Slot start = held && pairing != NONE ? find(screen, pairing) : null;
		if (start != null) pair(locks, hovered);
		graphics.nextStratum();
		for (Slot slot : screen.getMenu().slots) {
			if (!slot.isActive() || !own(slot)) continue;
			int index = slot.getContainerSlot();
			if (locks.locked(index)) {
				// The shadow keeps it readable on bright items.
				Ui.icon(graphics, Icon.LOCK, slot.x, slot.y, 7, 0xC0000000);
				Ui.icon(graphics, Icon.LOCK, slot.x, slot.y, 6, 0xFFFFFFFF);
			} else if (style().binding && locks.bound(index) != NONE && index >= 9) {
				mark(graphics, slot);
			} else if (start != null && index < 9) {
				graphics.fill(slot.x, slot.y, slot.x + 16, slot.y + 16, 0x80FFFFFF);
			}
		}
		if (start != null) {
			boolean done = own(hovered) && hovered.getContainerSlot() == locks.bound(pairing);
			line(graphics, start.x + 8, start.y + 8, done ? hovered.x + 8 : mouseX - place.astravex$left(), done ? hovered.y + 8 : mouseY - place.astravex$top());
			if (own(hovered) && hovered != start && hovered.getContainerSlot() >= 9) wrong(graphics, hovered);
		} else if (style().binding && own(hovered) && locks.bound(hovered.getContainerSlot()) != NONE && !locks.locked(hovered.getContainerSlot())) {
			Slot other = find(screen, locks.bound(hovered.getContainerSlot()));
			if (other == null) return;
			mark(graphics, hovered);
			mark(graphics, other);
			line(graphics, hovered.x + 8, hovered.y + 8, other.x + 8, other.y + 8);
		}
	}

	/** @return whether the description of the item under the mouse would be in the way */
	public static boolean busy() {
		return held && pairing != NONE;
	}

	private static void mark(GuiGraphicsExtractor graphics, Slot slot) {
		Ui.border(graphics, slot.x, slot.y, 16, 16, 3, Ui.alpha(LINE, 0xB0));
		Ui.round(graphics, slot.x + 9, slot.y, 7, 7, 2, 0xA0000000);
		Ui.icon(graphics, Icon.LINK, slot.x + 10, slot.y + 1, 5, Ui.alpha(LINE, 0xE0));
	}

	private static void wrong(GuiGraphicsExtractor graphics, Slot slot) {
		Ui.round(graphics, slot.x, slot.y, 16, 16, 3, 0xA0200000);
		Ui.icon(graphics, Icon.CLOSE, slot.x + 3, slot.y + 3, 10, Ui.BAD);
		List<String> lines = List.of("Slots can only be bound to the hotbar", "Move the mouse there and let go of the key");
		int width = Math.max(Ui.width(Type.BODY, lines.getFirst()), Ui.width(Type.SMALL, lines.getLast())) + 14;
		int x = 88 - width / 2;
		Ui.round(graphics, x, -32, width, 27, 6, 0xF00C0C12);
		Ui.border(graphics, x, -32, width, 27, 6, Ui.alpha(Ui.BAD, 0x90));
		Ui.text(graphics, Type.BODY, lines.getFirst(), x + 7, -26, Ui.TEXT);
		Ui.text(graphics, Type.SMALL, lines.getLast(), x + 7, -16, Ui.MUTED);
	}

	private static void line(GuiGraphicsExtractor graphics, double x1, double y1, double x2, double y2) {
		graphics.nextStratum();
		graphics.pose().pushMatrix();
		graphics.pose().translate((float) x1, (float) y1);
		graphics.pose().rotate((float) Math.atan2(y2 - y1, x2 - x1));
		graphics.pose().scale(0.5f, 0.5f);
		int length = (int) Math.round(Math.hypot(x2 - x1, y2 - y1) * 2);
		graphics.fill(0, -2, length, 2, 0x60000000);
		graphics.fill(0, -1, length, 1, LINE);
		graphics.pose().popMatrix();
	}
}
