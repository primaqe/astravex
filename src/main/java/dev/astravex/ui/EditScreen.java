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
	private static final List<Situation> SITUATIONS = List.of(Situation.values());
	private static final int COLUMNS = 3;
	private static final int SNAP = 4;
	private static final int MARGIN = 5;
	private static final int BOX_WIDTH = 236;
	private static final int BOX_HEIGHT = 68;
	private static Situation situation = Situation.EVERYWHERE;
	/** How far the box was pulled away from its place. */
	private static int boxX;
	private static int boxY;

	private final Astravex mod;
	private final Screen parent;
	private Part chosen;
	/** Whether the list of situations is open. */
	private boolean listed;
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
		// Else changes could be for one place only without the player noticing.
		situation = Situation.EVERYWHERE;
	}

	private static List<Part> parts() {
		return Stream.of(Part.values()).filter(part -> switch (situation) {
			case MENU -> part == Part.PANEL;
			case REWARD -> part == Part.CHEST;
			default -> !part.menu();
		}).toList();
	}

	static Situation situation() {
		return situation;
	}

	private void choose(Situation wanted) {
		situation = wanted;
		chosen = null;
	}

	// ---- the box with the buttons

	private Area box() {
		return new Area(Math.clamp((width - BOX_WIDTH) / 2 + boxX, 0, Math.max(0, width - BOX_WIDTH)), Math.clamp(Math.min(height - BOX_HEIGHT - 44, height * 64 / 100) + boxY, 0, Math.max(0, height - BOX_HEIGHT)), BOX_WIDTH, BOX_HEIGHT);
	}

	private Area name() {
		return new Area(box().x() + 28, box().y() + 6, BOX_WIDTH - 56, 18);
	}

	private Area before() {
		return new Area(box().x() + 6, box().y() + 6, 18, 18);
	}

	private Area after() {
		return new Area(box().right() - 24, box().y() + 6, 18, 18);
	}

	/** Above the box, or below it where there is no room. */
	private Area list() {
		int tall = (SITUATIONS.size() + COLUMNS - 1) / COLUMNS * 19 + 9;
		int y = box().y() - tall - 4 >= 2 ? box().y() - tall - 4 : Math.min(height - tall - 2, box().bottom() + 4);
		return new Area(box().x(), y, BOX_WIDTH, tall);
	}

	private Area entry(int index) {
		int wide = (BOX_WIDTH - 12 - (COLUMNS - 1) * 3) / COLUMNS;
		return new Area(list().x() + 6 + index % COLUMNS * (wide + 3), list().y() + 6 + index / COLUMNS * 19, wide, 16);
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
		if (situation.menu()) {
			Area menu = mockMenu();
			Ui.round(graphics, menu.x(), menu.y(), menu.width(), menu.height(), 6, 0x60202028);
			Ui.border(graphics, menu.x(), menu.y(), menu.width(), menu.height(), 6, 0x30FFFFFF);
			Ui.center(graphics, Type.BODY, situation == Situation.REWARD ? "Reward chest" : "Any menu", width / 2, menu.y() + 8, Ui.FAINT);
			if (situation == Situation.REWARD) {
				ChestValue.example(graphics, menu);
			} else {
				SidePanel.draw(graphics, menu, Helpers.example(), -1, -1);
			}
		} else {
			Hud.examples(graphics, mod);
		}
		Part over = dragging ? chosen : box().contains(mouseX, mouseY) || listed && list().contains(mouseX, mouseY) ? null : at(mouseX, mouseY);
		graphics.nextStratum();
		for (Part part : parts()) {
			Area area = Layout.area(part);
			if (area == null) continue;
			Area frame = area.inset(-2);
			if (!Layout.shown(part)) Ui.round(graphics, frame.x(), frame.y(), frame.width(), frame.height(), 5, 0xB0101014);
			boolean lit = part == over || part == chosen;
			Ui.border(graphics, frame.x(), frame.y(), frame.width(), frame.height(), 5, part == chosen ? Ui.ACCENT : lit ? 0xC0FFFFFF : 0x48FFFFFF);
			if (!Layout.shown(part)) Ui.center(graphics, Type.SMALL, "Off", area.x() + area.width() / 2, area.y() + area.height() / 2 - 3, Ui.MUTED);
			if (lit) label(graphics, part, frame);
		}
		if (dragging) {
			if (guideX >= 0) graphics.fill(guideX, 0, guideX + 1, height, Ui.alpha(Ui.ACCENT, 0xA0));
			if (guideY >= 0) graphics.fill(0, guideY, width, guideY + 1, Ui.alpha(Ui.ACCENT, 0xA0));
			return;
		}
		graphics.nextStratum();
		drawBox(graphics, mouseX, mouseY);
		if (!listed) return;
		Area list = list();
		Ui.shadow(graphics, list.x(), list.y(), list.width(), list.height(), 0xC0000000);
		Ui.round(graphics, list.x(), list.y(), list.width(), list.height(), 8, 0xF40C0C12);
		Ui.border(graphics, list.x(), list.y(), list.width(), list.height(), 8, 0x38FFFFFF);
		for (int i = 0; i < SITUATIONS.size(); i++) Page.button(graphics, entry(i), SITUATIONS.get(i).title, SITUATIONS.get(i) == situation, mouseX, mouseY);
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
		Page.button(graphics, before(), "<", false, mouseX, mouseY);
		Page.button(graphics, name(), situation.title, true, mouseX, mouseY);
		Page.button(graphics, after(), ">", false, mouseX, mouseY);
		if (chosen == null) {
			Ui.text(graphics, Type.BODY, "Drag a part, turn the wheel for its size", box.x() + 10, box.y() + 33, Ui.TEXT);
		} else {
			Ui.text(graphics, Type.BOLD, Ui.trim(Type.BOLD, chosen.title, smaller().x() - box.x() - 14), box.x() + 10, box.y() + 33, Ui.TEXT);
			Page.button(graphics, smaller(), "-", false, mouseX, mouseY);
			Ui.center(graphics, Type.BODY, percent(chosen), (smaller().right() + larger().x()) / 2, box.y() + 33, Ui.ACCENT_TEXT);
			Page.button(graphics, larger(), "+", false, mouseX, mouseY);
			if (Layout.changed(chosen)) Page.button(graphics, reset(), "Reset", false, mouseX, mouseY);
			Ui.toggle(graphics, toggle().x() + 2, toggle().y() + 1, Layout.shown(chosen) ? 1 : 0);
		}
		boolean deletable = chosen != null && Layout.shown(chosen);
		if (deletable) Page.button(graphics, delete(), "Delete", false, mouseX, mouseY);
		String hint = chosen == null ? situation.place() ? "Only changes how it looks there" : "Escape saves. This box can be dragged too"
				: !deletable ? !situation.place() ? "Switched off. The switch brings it back" : chosen.on() ? "Only off here" : "Off everywhere"
				: situation.place() && !Layout.changed(chosen) ? "Same as everywhere" : "The Delete key works too";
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
		if (listed && list().contains(x, y)) {
			for (int i = 0; i < SITUATIONS.size(); i++) {
				if (!entry(i).contains(x, y)) continue;
				choose(SITUATIONS.get(i));
				listed = false;
			}
			return true;
		}
		if (box().contains(x, y)) {
			draggingBox = true;
			grabX = x - boxX;
			grabY = y - boxY;
			boolean open = name().contains(x, y) && !listed;
			listed = open;
			int step = before().contains(x, y) ? -1 : after().contains(x, y) ? 1 : 0;
			if (open) {
				draggingBox = false;
			} else if (step != 0) {
				choose(SITUATIONS.get(Math.floorMod(situation.ordinal() + step, SITUATIONS.size())));
			} else if (resetAll().contains(x, y)) {
				parts().forEach(Layout::reset);
				if (situation == Situation.EVERYWHERE) resetCards();
			} else if (chosen != null) {
				if (smaller().contains(x, y)) Layout.resize(chosen, -1, width, height);
				if (larger().contains(x, y)) Layout.resize(chosen, 1, width, height);
				if (reset().contains(x, y)) {
					Layout.reset(chosen);
					if (chosen == Part.CARDS && situation == Situation.EVERYWHERE) resetCards();
				}
				if (toggle().contains(x, y)) Layout.show(chosen, !Layout.shown(chosen));
				else if (delete().contains(x, y)) Layout.show(chosen, false);
			}
			mod.changed();
			return true;
		}
		listed = false;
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
		if (listed && list().contains(x, y)) return true;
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
			Layout.show(chosen, false);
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
