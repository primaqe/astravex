package dev.astravex.ui;

import dev.astravex.Astravex;
import dev.astravex.ui.Layout.Part;
import dev.astravex.ui.Ui.Type;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;

import java.util.Comparator;
import java.util.List;
import java.util.stream.Stream;

/** Lets the player place, scale and switch off everything the mod draws on the screen. */
public final class EditScreen extends Screen {
	private static final List<String> TABS = List.of("On your screen", "Beside menus");
	private static final int SNAP = 4;
	private static final int MARGIN = 5;
	private static final int BOX_WIDTH = 236;
	private static final int BOX_HEIGHT = 68;
	private static int tab;
	/** How far the box was pulled away from its place. */
	private static int boxX;
	private static int boxY;

	private final Astravex mod;
	private final Screen parent;
	private Part chosen;
	private boolean dragging;
	private boolean draggingBox;
	private double grabX;
	private double grabY;
	/** Where a line shows that something lies on the middle or the margin, or -1. */
	private int guideX = -1;
	private int guideY = -1;

	/** @param parent opened again afterwards, may be null */
	public EditScreen(Astravex mod, Screen parent) {
		super(Component.literal("Edit your screen"));
		this.mod = mod;
		this.parent = parent;
	}

	private static List<Part> parts() {
		return Stream.of(Part.values()).filter(part -> part == Part.PANEL == (tab == 1)).toList();
	}

	// ---- the box with the buttons

	private Area box() {
		return new Area(Math.clamp((width - BOX_WIDTH) / 2 + boxX, 0, Math.max(0, width - BOX_WIDTH)), Math.clamp(Math.min(height - BOX_HEIGHT - 44, height * 64 / 100) + boxY, 0, Math.max(0, height - BOX_HEIGHT)), BOX_WIDTH, BOX_HEIGHT);
	}

	private Area tabs() {
		return new Area(box().x() + 6, box().y() + 6, BOX_WIDTH - 12, 18);
	}

	private Area smaller() {
		return new Area(box().right() - 152, box().y() + 29, 18, 16);
	}

	private Area larger() {
		return new Area(box().right() - 100, box().y() + 29, 18, 16);
	}

	private Area reset() {
		return new Area(box().right() - 78, box().y() + 29, 40, 16);
	}

	private Area toggle() {
		return new Area(box().right() - 30, box().y() + 32, 20, 11);
	}

	private Area resetAll() {
		return new Area(box().right() - 60, box().y() + 49, 54, 14);
	}

	private Area delete() {
		return new Area(box().right() - 106, box().y() + 49, 42, 14);
	}

	private Area mockMenu() {
		return new Area((width - 176) / 2, Math.max(2, (height - 222) / 2), 176, 222);
	}

	// ---- drawing

	@Override
	public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
		graphics.fill(0, 0, width, height, 0x70000000);
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
		super.extractRenderState(graphics, mouseX, mouseY, delta);
		Ui.theme(mod.settings().style.theme);
		if (tab == 1) {
			Area menu = mockMenu();
			Ui.round(graphics, menu.x(), menu.y(), menu.width(), menu.height(), 6, 0x60202028);
			Ui.border(graphics, menu.x(), menu.y(), menu.width(), menu.height(), 6, 0x30FFFFFF);
			Ui.center(graphics, Type.BODY, "Any menu", width / 2, menu.y() + 8, Ui.FAINT);
			SidePanel.Content example = Helpers.example();
			SidePanel.draw(graphics, SidePanel.beside(menu, example.height(), width, height), example, -1, -1);
		} else {
			Hud.examples(graphics, mod);
		}
		Part over = dragging ? chosen : box().contains(mouseX, mouseY) ? null : at(mouseX, mouseY);
		graphics.nextStratum();
		for (Part part : parts()) {
			Area area = Layout.area(part);
			if (area == null) continue;
			Area frame = area.inset(-2);
			if (!part.on()) Ui.round(graphics, frame.x(), frame.y(), frame.width(), frame.height(), 5, 0xB0101014);
			boolean lit = part == over || part == chosen;
			Ui.border(graphics, frame.x(), frame.y(), frame.width(), frame.height(), 5, part == chosen ? Ui.ACCENT : lit ? 0xC0FFFFFF : 0x48FFFFFF);
			if (!part.on()) Ui.center(graphics, Type.SMALL, "Off", area.x() + area.width() / 2, area.y() + area.height() / 2 - 3, Ui.MUTED);
			if (lit) label(graphics, part, frame);
		}
		if (dragging) {
			if (guideX >= 0) graphics.fill(guideX, 0, guideX + 1, height, Ui.alpha(Ui.ACCENT, 0xA0));
			if (guideY >= 0) graphics.fill(0, guideY, width, guideY + 1, Ui.alpha(Ui.ACCENT, 0xA0));
			return;
		}
		graphics.nextStratum();
		drawBox(graphics, mouseX, mouseY);
	}

	private void label(GuiGraphicsExtractor graphics, Part part, Area frame) {
		String text = part.title + "  " + percent(part);
		int wide = Ui.width(Type.SMALL, text) + 10;
		int x = Math.clamp(frame.x(), 2, Math.max(2, width - wide - 2));
		int y = frame.y() >= 14 ? frame.y() - 13 : Math.min(height - 13, frame.bottom() + 2);
		Ui.round(graphics, x, y, wide, 11, 4, 0xF0111117);
		Ui.text(graphics, Type.SMALL, text, x + 5, y + 2, part == chosen ? Ui.ACCENT_TEXT : Ui.TEXT);
	}

	private static String percent(Part part) {
		return Math.round(Layout.size(part) * 100) + "%";
	}

	private void drawBox(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
		Area box = box();
		Ui.shadow(graphics, box.x(), box.y(), box.width(), box.height(), 0xC0000000);
		Ui.round(graphics, box.x(), box.y(), box.width(), box.height(), 8, 0xF40C0C12);
		Ui.border(graphics, box.x(), box.y(), box.width(), box.height(), 8, 0x38FFFFFF);
		Page.tabs(graphics, tabs(), TABS, tab, mouseX, mouseY);
		if (chosen == null) {
			Ui.text(graphics, Type.BODY, "Drag a part, turn the wheel for its size", box.x() + 10, box.y() + 33, Ui.TEXT);
		} else {
			Ui.text(graphics, Type.BOLD, Ui.trim(Type.BOLD, chosen.title, smaller().x() - box.x() - 14), box.x() + 10, box.y() + 33, Ui.TEXT);
			Page.button(graphics, smaller(), "-", false, mouseX, mouseY);
			Ui.center(graphics, Type.BODY, percent(chosen), (smaller().right() + larger().x()) / 2, box.y() + 33, Ui.ACCENT_TEXT);
			Page.button(graphics, larger(), "+", false, mouseX, mouseY);
			if (Layout.changed(chosen)) Page.button(graphics, reset(), "Reset", false, mouseX, mouseY);
			Ui.toggle(graphics, toggle().x() + 2, toggle().y() + 1, chosen.on() ? 1 : 0);
		}
		boolean deletable = chosen != null && chosen.on();
		if (deletable) Page.button(graphics, delete(), "Delete", false, mouseX, mouseY);
		String hint = chosen == null ? "Escape saves. This box can be dragged too" : deletable ? "The Delete key works too" : "Switched off. The switch brings it back";
		Ui.text(graphics, Type.SMALL, hint, box.x() + 10, box.y() + 53, Ui.FAINT);
		Page.button(graphics, resetAll(), "Reset all", false, mouseX, mouseY);
	}

	// ---- input

	/** The smallest one is meant, or it could never be reached above a larger one. */
	private Part at(double x, double y) {
		return parts().stream().filter(part -> Layout.area(part) != null && Layout.area(part).inset(-2).contains(x, y))
				.min(Comparator.comparingInt(part -> Layout.area(part).width() * Layout.area(part).height())).orElse(null);
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		double x = event.x();
		double y = event.y();
		if (box().contains(x, y)) {
			draggingBox = true;
			grabX = x - boxX;
			grabY = y - boxY;
			int wanted = Page.tabAt(tabs(), TABS.size(), x, y);
			if (wanted >= 0) {
				tab = wanted;
				chosen = null;
			} else if (resetAll().contains(x, y)) {
				parts().forEach(Layout::reset);
				if (tab == 0) resetCards();
			} else if (chosen != null) {
				if (smaller().contains(x, y)) Layout.resize(chosen, -1, width, height);
				if (larger().contains(x, y)) Layout.resize(chosen, 1, width, height);
				if (reset().contains(x, y)) {
					Layout.reset(chosen);
					if (chosen == Part.CARDS) resetCards();
				}
				if (toggle().contains(x, y)) chosen.turn(!chosen.on());
				else if (delete().contains(x, y)) chosen.turn(false);
			}
			mod.changed();
			return true;
		}
		chosen = at(x, y);
		if (chosen == null) return false;
		dragging = true;
		grabX = x - Layout.area(chosen).x();
		grabY = y - Layout.area(chosen).y();
		return true;
	}

	/** Earlier versions remembered their place on their own. */
	private void resetCards() {
		mod.settings().hudX = 0.01;
		mod.settings().hudY = 0.3;
	}

	@Override
	public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
		if (draggingBox) {
			boxX = (int) Math.round(event.x() - grabX);
			boxY = (int) Math.round(event.y() - grabY);
			return true;
		}
		if (!dragging || chosen == null) return false;
		Area area = Layout.area(chosen);
		int x = (int) Math.round(event.x() - grabX);
		int y = (int) Math.round(event.y() - grabY);
		guideX = -1;
		guideY = -1;
		// Shift places it freely.
		if (!minecraft.hasShiftDown()) {
			int[] xs = {(width - area.width()) / 2, MARGIN, width - MARGIN - area.width()};
			int[] ys = {(height - area.height()) / 2, MARGIN, height - MARGIN - area.height()};
			int[] linesX = {width / 2, MARGIN, width - MARGIN};
			int[] linesY = {height / 2, MARGIN, height - MARGIN};
			for (int i = 0; i < 3; i++) {
				if (guideX < 0 && Math.abs(x - xs[i]) <= SNAP) {
					x = xs[i];
					guideX = linesX[i];
				}
				if (guideY < 0 && Math.abs(y - ys[i]) <= SNAP) {
					y = ys[i];
					guideY = linesY[i];
				}
			}
		}
		Layout.move(chosen, x, y, width, height);
		mod.changed();
		return true;
	}

	@Override
	public boolean mouseReleased(MouseButtonEvent event) {
		dragging = false;
		draggingBox = false;
		return true;
	}

	@Override
	public boolean mouseScrolled(double x, double y, double scrollX, double scrollY) {
		Part part = box().contains(x, y) ? chosen : at(x, y);
		if (part == null || scrollY == 0) return false;
		chosen = part;
		Layout.resize(part, scrollY > 0 ? 1 : -1, width, height);
		mod.changed();
		return true;
	}

	@Override
	public boolean keyPressed(KeyEvent event) {
		if (chosen != null && event.key() == GLFW.GLFW_KEY_DELETE) {
			// It stays chosen, so that the switch can bring it back.
			chosen.turn(false);
			mod.changed();
			return true;
		}
		int x = event.key() == GLFW.GLFW_KEY_LEFT ? -1 : event.key() == GLFW.GLFW_KEY_RIGHT ? 1 : 0;
		int y = event.key() == GLFW.GLFW_KEY_UP ? -1 : event.key() == GLFW.GLFW_KEY_DOWN ? 1 : 0;
		if (chosen == null || x == 0 && y == 0) return super.keyPressed(event);
		Area area = Layout.area(chosen);
		int by = minecraft.hasShiftDown() ? 10 : 1;
		Layout.move(chosen, area.x() + x * by, area.y() + y * by, width, height);
		mod.changed();
		return true;
	}

	@Override
	public void onClose() {
		mod.save();
		minecraft.gui.setScreen(parent);
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}
}
