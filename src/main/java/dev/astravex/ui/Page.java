package dev.astravex.ui;

import dev.astravex.game.Look;
import dev.astravex.ui.Ui.Type;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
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

	Page(Area area) {
		this.area = area.inset(10);
	}

	abstract String title();

	abstract String subtitle();

	abstract int rowHeight();

	abstract int rowCount();

	abstract String emptyText();

	abstract void drawRow(GuiGraphicsExtractor graphics, int index, Area row, boolean hovered, int mouseX, int mouseY);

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

	private Area rows() {
		int top = HEADING + toolbar();
		return new Area(area.x(), area.y() + top, area.width(), area.height() - top);
	}

	private Area row(int index) {
		return new Area(area.x(), rows().y() + index * (rowHeight() + 4) - (int) scroll, area.width() - 6, rowHeight());
	}

	private int maxScroll() {
		return Math.max(0, rowCount() * (rowHeight() + 4) - 4 - rows().height());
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
		for (int i = (int) scroll / (rowHeight() + 4); i < rowCount() && row(i).y() < rows.bottom(); i++) {
			drawRow(graphics, i, row(i), rows.contains(mouseX, mouseY) && row(i).contains(mouseX, mouseY), mouseX, mouseY);
		}
		graphics.disableScissor();
		if (maxScroll() > 0) {
			int thumb = Math.max(14, rows.height() * rows.height() / (rows.height() + maxScroll()));
			Ui.round(graphics, rows.right() - 3, rows.y() + (int) ((rows.height() - thumb) * scroll / maxScroll()), 3, thumb, 1, 0x38FFFFFF);
		}
	}

	final boolean click(double x, double y) {
		boolean typed = false;
		for (Input input : inputs) {
			input.focused = input.area.contains(x, y);
			typed |= input.focused;
		}
		if (typed || clickHeading(x, y)) return true;
		if (!rows().contains(x, y)) return false;
		for (int i = 0; i < rowCount(); i++) {
			if (row(i).contains(x, y)) return clickRow(i, row(i), x, y);
		}
		return false;
	}

	final boolean key(KeyEvent event) {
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
		return inputs.stream().anyMatch(input -> input.key(event));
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

	/** Name and explanation, one above the other. */
	static void words(GuiGraphicsExtractor graphics, Area row, int x, int right, String name, String text) {
		int middle = row.y() + row.height() / 2;
		Ui.text(graphics, Type.BODY, Ui.trim(Type.BODY, name, right - x), x, middle - 8, Ui.TEXT);
		Ui.text(graphics, Type.SMALL, Ui.trim(Type.SMALL, text, right - x), x, middle + 2, Ui.MUTED);
	}
}
