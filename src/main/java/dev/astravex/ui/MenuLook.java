package dev.astravex.ui;

import dev.astravex.Astravex;
import dev.astravex.Style;
import dev.astravex.extra.Capes;
import dev.astravex.extra.Extras;
import dev.astravex.mixin.ContainerScreenAccessor;
import dev.astravex.ui.Ui.Icon;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.ContainerScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;
import net.minecraft.world.inventory.Slot;

import java.io.IOException;
import java.util.HashMap;
import java.util.Map;

/** Draws chests and the inventory in the player's colors, with a picture behind the slots. */
public final class MenuLook {
	private static final int RADIUS = 7;
	private static final int LABEL = 0xFFE6E6EE;
	private static final int MOST = 8;
	/** By picture and size; null where the picture could not be read. */
	private static final Map<String, Identifier> PICTURES = new HashMap<>();
	private static int count;

	private MenuLook() {
	}

	public static boolean on(AbstractContainerScreen<?> screen) {
		Astravex mod = Extras.mod();
		if (mod == null || !Extras.style().menu.on || !mod.skyBlock.on()) return false;
		return screen instanceof ContainerScreen || screen instanceof InventoryScreen && Extras.style().menu.inventory;
	}

	public static int label(AbstractContainerScreen<?> screen, int color) {
		return on(screen) ? LABEL : color;
	}

	public static void forget() {
		PICTURES.values().stream().filter(java.util.Objects::nonNull).forEach(Minecraft.getInstance().getTextureManager()::release);
		PICTURES.clear();
	}

	private static Identifier picture(String name, int width, int height) {
		if (name.equals(Capes.NONE)) return null;
		String key = name + "|" + width + "|" + height;
		if (!PICTURES.containsKey(key)) {
			if (PICTURES.size() >= MOST) forget();
			Identifier id = null;
			try {
				id = Capes.register("menu/" + count++, Capes.menu(name, width, height, RADIUS * Ui.pixelScale()));
			} catch (IOException | RuntimeException e) {
				Astravex.LOGGER.warn("Could not load the menu's picture: {}", e.toString());
			}
			PICTURES.put(key, id);
		}
		return PICTURES.get(key);
	}

	/** Instead of the game's own gray picture. */
	public static void draw(GuiGraphicsExtractor graphics, AbstractContainerScreen<?> screen) {
		Style.Menu style = Extras.style().menu;
		ContainerScreenAccessor place = (ContainerScreenAccessor) screen;
		int x = place.astravex$left();
		int y = place.astravex$top();
		int width = place.astravex$width();
		int height = place.astravex$height();
		int scale = Ui.pixelScale();
		Ui.shadow(graphics, x, y, width, height, 0xA0000000);
		Identifier picture = picture(style.picture, width * scale, height * scale);
		if (picture == null) {
			Ui.round(graphics, x, y, width, height, RADIUS, 0xF0000000 | style.color);
		} else {
			graphics.blit(RenderPipelines.GUI_TEXTURED, picture, x, y, 0, 0, width, height, width * scale, height * scale, width * scale, height * scale, 0xFFFFFFFF);
		}
		Ui.round(graphics, x, y, width, height, RADIUS, Ui.alpha(0x06060A, (int) (style.dark * 255)));
		Ui.border(graphics, x, y, width, height, RADIUS, Ui.alpha(Ui.ACCENT, 0x70));
		int cell = Ui.alpha(0xFFFFFF, (int) (style.cells * 255));
		if (style.cells > 0.005) {
			for (Slot slot : screen.getMenu().slots) {
				if (slot.isActive()) Ui.round(graphics, x + slot.x, y + slot.y, 16, 16, 3, cell);
			}
		}
		if (screen instanceof InventoryScreen) {
			Ui.round(graphics, x + 26, y + 8, 49, 70, 4, 0x80000000);
			graphics.pose().pushMatrix();
			graphics.pose().translate(x + 143, y + 36);
			graphics.pose().rotate((float) (-Math.PI / 2));
			Ui.icon(graphics, Icon.CHEVRON, -5, -5, 10, LABEL);
			graphics.pose().popMatrix();
		}
	}
}
