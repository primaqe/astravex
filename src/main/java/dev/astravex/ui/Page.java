package dev.astravex.ui;

import com.mojang.blaze3d.platform.InputConstants;
import dev.astravex.Astravex;
import dev.astravex.game.Catalog;
import dev.astravex.game.Look;
import dev.astravex.game.Market;
import dev.astravex.ui.Ui.Type;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.util.Util;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;

/** One part of the mod in the main panel: a heading, perhaps some inputs, and rows that scroll. */
abstract class Page {
	private static final int HEADING = 32;
	static final int LINE = 18;

	final Area area;
	final List<Input> inputs = new ArrayList<>();
	/** Set while drawing a row to explain what the mouse points at. */
	List<Ui.Line> tooltip = List.of();
	private double scroll;
	/** Where on the scroll bar's thumb the mouse holds it, or -1. */
	private double grip = -1;
	/** The row a search led to lights up for a moment. */
	private int marked = -1;
	private long markedAt;
	/** Gets the next key that is pressed. */
	private KeyMapping listening;

	Page(Area area) {
		this.area = area.inset(10);
	}

	abstract String title();

	abstract String subtitle();

	abstract int rowHeight();

	abstract int rowCount();

	abstract String emptyText();

	abstract void drawRow(GuiGraphicsExtractor graphics, int index, Area row, boolean hovered, int mouseX, int mouseY);

	/** @return the title of the group that begins with this row, or null */
	String section(int index) {
		return null;
	}

	/** Up or down with the arrow keys. @return whether something reacted */
	boolean step(int by) {
		return false;
	}

	/** A hotkey has changed. */
	void rebound() {
	}

	/** @return whether something reacted */
	boolean clickRow(int index, Area row, double x, double y) {
		return false;
	}

	void drawHeading(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
	}

	boolean clickHeading(double x, double y) {
		return false;
	}

	/** Space for inputs between heading and rows. */
	int toolbar() {
		return 0;
	}

	void enter() {
	}

	/** The mouse moves with its button held. @return whether something follows it */
	boolean drag(double x) {
		return false;
	}

	void release() {
	}

	final int toolbarY() {
		return area.y() + HEADING;
	}

	final void toTop() {
		scroll = 0;
	}

	/** Scrolls only as far as needed. */
	final void reveal(int index) {
		int top = 0;
		for (int i = 0; i < index; i++) top += above(i) + rowHeight() + 4;
		int bottom = top + above(index) + rowHeight();
		scroll = Math.clamp(scroll, Math.min(top, Math.max(0, bottom - rows().height())), top);
	}

	final void mark(int index) {
		if (index < 0) return;
		int top = 0;
		for (int i = 0; i < index; i++) top += above(i) + rowHeight() + 4;
		// A little of what stands before it stays visible.
		scroll = Math.max(0, top - rowHeight());
		marked = index;
		markedAt = Util.getMillis();
	}

	private Area rows() {
		int top = HEADING + toolbar();
		return new Area(area.x(), area.y() + top, area.width(), area.height() - top);
	}

	/** Space above a row for the title of its group. */
	private int above(int index) {
		return section(index) == null ? 0 : index == 0 ? 12 : 18;
	}

	private Area row(int y) {
		return new Area(area.x(), y, area.width() - 8, rowHeight());
	}

	private int maxScroll() {
		int height = rowCount() * (rowHeight() + 4) - 4;
		for (int i = 0; i < rowCount(); i++) height += above(i);
		return Math.max(0, height - rows().height());
	}

	private Area thumb() {
		Area rows = rows();
		int most = Math.max(1, maxScroll());
		int height = Math.max(16, rows.height() * rows.height() / (rows.height() + most));
		return new Area(rows.right() - 4, rows.y() + (int) Math.round((rows.height() - height) * scroll / most), 4, height);
	}

	/** Easier to hit than what is drawn. */
	private Area track() {
		Area rows = rows();
		return new Area(rows.right() - 7, rows.y(), 15, rows.height());
	}

	final void draw(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
		tooltip = List.of();
		scroll = Math.clamp(scroll, 0, maxScroll());
		Ui.text(graphics, Type.TITLE, title(), area.x(), area.y() - 1, Ui.TEXT);
		Ui.text(graphics, Type.SMALL, Ui.trim(Type.SMALL, subtitle(), area.width()), area.x(), area.y() + 18, Ui.MUTED);
		drawHeading(graphics, mouseX, mouseY);
		for (Input input : inputs) {
			if (!input.inRow) input.draw(graphics, mouseX, mouseY);
		}
		Area rows = rows();
		if (rowCount() == 0) {
			String[] lines = emptyText().split("\n");
			for (int i = 0; i < lines.length; i++) {
				Ui.center(graphics, i == 0 ? Type.BODY : Type.SMALL, Ui.trim(i == 0 ? Type.BODY : Type.SMALL, lines[i], area.width()), area.x() + area.width() / 2,
						rows.y() + rows.height() / 2 - 14 + i * 12, i == 0 ? Ui.TEXT : Ui.MUTED);
			}
			return;
		}
		graphics.enableScissor(rows.x(), rows.y(), rows.right(), rows.bottom());
		int y = rows.y() - (int) scroll;
		for (int i = 0; i < rowCount() && y < rows.bottom(); i++) {
			int above = above(i);
			if (above > 0 && y + above > rows.y()) title(graphics, section(i), row(y).x(), y + above - 11, row(y).right());
			y += above;
			Area row = row(y);
			if (row.bottom() > rows.y()) drawRow(graphics, i, row, grip < 0 && rows.contains(mouseX, mouseY) && row.contains(mouseX, mouseY), mouseX, mouseY);
			double glow = i == marked ? 1 - (Util.getMillis() - markedAt) / 2500.0 : 0;
			if (glow > 0) Ui.border(graphics, row.x(), row.y(), row.width(), row.height(), 5, Ui.alpha(Ui.ACCENT_TEXT, (int) (0xFF * Math.min(1, glow * 1.6))));
			y += rowHeight() + 4;
		}
		graphics.disableScissor();
		if (maxScroll() > 0) {
			Area thumb = thumb();
			boolean lit = grip >= 0 || track().contains(mouseX, mouseY);
			Ui.round(graphics, thumb.x(), rows.y(), 4, rows.height(), 2, 0x12FFFFFF);
			Ui.round(graphics, thumb.x(), thumb.y(), 4, thumb.height(), 2, grip >= 0 ? Ui.ACCENT : lit ? 0x90FFFFFF : 0x48FFFFFF);
		}
	}

	private static void title(GuiGraphicsExtractor graphics, String title, int x, int y, int right) {
		Ui.text(graphics, Type.BOLD, title, x + 1, y, Ui.ACCENT_TEXT);
		int line = x + Ui.width(Type.BOLD, title) + 8;
		Ui.hairline(graphics, line, y + 4, right - line, Ui.DIVIDER);
	}

	final boolean click(double x, double y) {
		listening = null;
		marked = -1;
		boolean typed = false;
		for (Input input : inputs) {
			input.focused = input.area.contains(x, y);
			typed |= input.focused;
		}
		if (typed || clickHeading(x, y)) return true;
		if (maxScroll() > 0 && track().contains(x, y)) {
			Area thumb = thumb();
			// Next to the thumb it jumps to the mouse.
			grip = y >= thumb.y() && y < thumb.bottom() ? y - thumb.y() : thumb.height() / 2.0;
			move(x, y);
			return true;
		}
		if (!rows().contains(x, y)) return false;
		int top = rows().y() - (int) scroll;
		for (int i = 0; i < rowCount(); i++) {
			top += above(i);
			Area row = row(top);
			if (row.contains(x, y)) return clickRow(i, row, x, y);
			top += rowHeight() + 4;
		}
		return false;
	}

	/** The mouse moves with its button held. */
	final boolean move(double x, double y) {
		if (grip < 0) return drag(x);
		Area rows = rows();
		scroll = Math.clamp((y - grip - rows.y()) / Math.max(1, rows.height() - thumb().height()), 0, 1) * maxScroll();
		return true;
	}

	final void letGo() {
		grip = -1;
		release();
	}

	/** @return whether a hotkey was waiting for this mouse button */
	final boolean otherButton(MouseButtonEvent event) {
		if (listening == null) return false;
		// The right button is needed for everything else.
		if (event.button() > 1) Hotkeys.set(listening, InputConstants.Type.MOUSE.getOrCreate(event.button()));
		listening = null;
		rebound();
		return true;
	}

	final boolean key(KeyEvent event) {
		if (listening != null) {
			Hotkeys.set(listening, event.key() == GLFW.GLFW_KEY_ESCAPE ? InputConstants.UNKNOWN : InputConstants.getKey(event));
			listening = null;
			rebound();
			return true;
		}
		if (event.key() == GLFW.GLFW_KEY_ENTER || event.key() == GLFW.GLFW_KEY_KP_ENTER) {
			enter();
			return true;
		}
		if (event.key() == GLFW.GLFW_KEY_TAB && !inputs.isEmpty()) {
			int now = 0;
			for (int i = 0; i < inputs.size(); i++) {
				if (inputs.get(i).focused) now = i + 1;
			}
			focus(inputs.get(now % inputs.size()));
			return true;
		}
		if (event.key() == GLFW.GLFW_KEY_UP || event.key() == GLFW.GLFW_KEY_DOWN) return step(event.key() == GLFW.GLFW_KEY_UP ? -1 : 1);
		return inputs.stream().anyMatch(input -> input.key(event));
	}

	/** Whether the next key becomes a hotkey. */
	final boolean waiting() {
		return listening != null;
	}

	final boolean type(CharacterEvent event) {
		return inputs.stream().anyMatch(input -> input.type(event));
	}

	final void focus(Input wanted) {
		for (Input input : inputs) input.focused = input == wanted;
	}

	final void scroll(double ticks) {
		scroll = Math.clamp(scroll - ticks * (rowHeight() + 4), 0, maxScroll());
	}

	// ---- shared pieces

	static void button(GuiGraphicsExtractor graphics, Area button, String label, boolean accent, int mouseX, int mouseY) {
		boolean over = button.contains(mouseX, mouseY);
		if (accent) {
			Ui.tinted(graphics, button.x(), button.y(), button.width(), button.height(), Ui.ACCENT, over);
		} else {
			Ui.surface(graphics, button.x(), button.y(), button.width(), button.height(), over);
		}
		Ui.center(graphics, Type.BODY, label, button.x() + button.width() / 2, button.y() + (button.height() - 7) / 2, accent ? Ui.ACCENT_TEXT : Ui.TEXT);
	}

	/** A choice of a few words, the chosen one lit. */
	static void tabs(GuiGraphicsExtractor graphics, Area area, List<String> names, int chosen, int mouseX, int mouseY) {
		Ui.surface(graphics, area.x(), area.y(), area.width(), area.height(), false);
		int width = area.width() / names.size();
		for (int i = 0; i < names.size(); i++) {
			int x = area.x() + i * width;
			if (i == chosen) Ui.round(graphics, x + 2, area.y() + 2, width - 4, area.height() - 4, 4, 0x28FFFFFF);
			boolean over = mouseX >= x && mouseX < x + width && mouseY >= area.y() && mouseY < area.bottom();
			Ui.center(graphics, Type.BODY, names.get(i), x + width / 2, area.y() + (area.height() - 7) / 2, i == chosen || over ? Ui.TEXT : Ui.MUTED);
		}
	}

	static int tabAt(Area area, int count, double x, double y) {
		return area.contains(x, y) ? Math.min(count - 1, (int) ((x - area.x()) / (area.width() / count))) : -1;
	}

	static void item(GuiGraphicsExtractor graphics, Look look, int color, int x, int y) {
		Ui.round(graphics, x, y, 20, 20, 4, Ui.alpha(color, 0x2C));
		if (look != null) graphics.fakeItem(look.stack(), x + 2, y + 2);
	}

	/** An item that may be unknown. */
	static void picture(GuiGraphicsExtractor graphics, Astravex mod, String id, int x, int y) {
		Catalog.Item item = mod.catalog.byId(id);
		item(graphics, item == null ? null : item.look(), item == null ? Ui.MUTED : item.color(), x, y);
	}

	/** Where to get something. */
	static String source(Astravex mod, String id) {
		Market.Price price = mod.market.of(id);
		return mod.planner.fromShop(id) ? "Sold by an NPC" : price == null ? "Not for sale" : price.bazaar() ? "Bazaar" : "Auction house";
	}

	/** Searches for it in the bazaar or auction house. @return false if nobody sells it there */
	static boolean market(Astravex mod, String id) {
		Market.Price price = mod.market.of(id);
		if (price == null) return false;
		MainScreen.run((price.bazaar() ? "bz " : "ahs ") + mod.catalog.name(id));
		return true;
	}

	static Area remove(Area row) {
		return new Area(row.right() - 20, row.y() + 6, 14, 14);
	}

	static void cross(GuiGraphicsExtractor graphics, Area row, int mouseX, int mouseY) {
		Area button = remove(row);
		Ui.icon(graphics, Ui.Icon.CLOSE, button.x() + 3, button.y() + 3, 8, button.contains(mouseX, mouseY) ? Ui.BAD : Ui.FAINT);
	}

	private static Area keyButton(Area row) {
		return new Area(row.right() - 84, row.y() + 5, 74, 18);
	}

	private static Area keyReset(Area row) {
		return new Area(row.right() - 132, row.y() + 5, 44, 18);
	}

	/** The key of something: a click on it waits for another one. */
	final void hotkey(GuiGraphicsExtractor graphics, Area row, String name, KeyMapping key, int mouseX, int mouseY) {
		boolean waiting = listening == key;
		String clash = Hotkeys.clash(key);
		String text = waiting ? "Escape for no key" : clash != null ? "Also used for: " + clash : Hotkeys.when(key);
		int right = keyReset(row).x() - 6;
		words(graphics, row, row.x() + (name.equals("Hotkey") ? 0 : 10), key.isDefault() ? keyButton(row).x() - 6 : right, name, text);
		if (!key.isDefault()) button(graphics, keyReset(row), "Reset", false, mouseX, mouseY);
		Area button = keyButton(row);
		button(graphics, button, waiting ? "Press a key" : Ui.trim(Type.BODY, Hotkeys.name(key), button.width() - 6), waiting, mouseX, mouseY);
		if (clash != null && !waiting) Ui.border(graphics, button.x(), button.y(), button.width(), button.height(), 5, Ui.alpha(Ui.GOLD, 0xB0));
	}

	final boolean clickHotkey(Area row, KeyMapping key, double x, double y) {
		if (!key.isDefault() && keyReset(row).contains(x, y)) {
			Hotkeys.set(key, key.getDefaultKey());
			rebound();
			return true;
		}
		if (!keyButton(row).contains(x, y)) return false;
		listening = key;
		return true;
	}

	/** Name and explanation, one above the other. */
	static void words(GuiGraphicsExtractor graphics, Area row, int x, int right, String name, String text) {
		int middle = row.y() + row.height() / 2;
		Ui.text(graphics, Type.BODY, Ui.trim(Type.BODY, name, right - x), x, middle - 8, Ui.TEXT);
		Ui.text(graphics, Type.SMALL, Ui.trim(Type.SMALL, text, right - x), x, middle + 2, Ui.MUTED);
	}
}
