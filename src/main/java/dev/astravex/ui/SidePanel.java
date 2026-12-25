package dev.astravex.ui;

import dev.astravex.mixin.ContainerScreenAccessor;
import dev.astravex.ui.Ui.Type;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;

import java.util.List;

/** A list next to a menu. */
final class SidePanel {
	static final int WIDTH = 160;
	private static final int ROW = 11;
	private static final int TOP = 22;

	/** @param gain a word before the value, may be empty @param id the item a click looks for, or null */
	record Row(String name, String gain, String value, int color, String id) {
	}

	/** @param hint a small line at the end, may be empty */
	record Content(Ui.Icon icon, String title, String value, List<Row> rows, String hint) {
		int height() {
			return TOP + rows.size() * ROW + (hint.isEmpty() ? 0 : ROW) + 4;
		}
	}

	private SidePanel() {
	}

	/** Where a menu is on the screen. */
	static Area of(AbstractContainerScreen<?> menu) {
		ContainerScreenAccessor place = (ContainerScreenAccessor) menu;
		return new Area(place.astravex$left(), place.astravex$top(), place.astravex$width(), place.astravex$height());
	}

	/** Until {@link Layout#end}. @return where to draw it */
	static Area begin(GuiGraphicsExtractor graphics, Layout.Part part, Area menu, int height) {
		Area natural = beside(menu, height, graphics.guiWidth(), graphics.guiHeight());
		Layout.beginBeside(graphics, part, natural, menu);
		return natural;
	}

	/** Right of the menu; on narrow screens on the other side or in the corner. */
	private static Area beside(Area menu, int height, int screenWidth, int screenHeight) {
		int x = menu.right() + 6 + WIDTH <= screenWidth - 2 ? menu.right() + 6 : Math.max(2, menu.x() - WIDTH - 6);
		return new Area(x, Math.clamp(menu.y(), 2, Math.max(2, screenHeight - height - 2)), WIDTH, height);
	}

	/** @return the row the mouse points at, or -1 */
	static int at(Content content, double mouseX, double mouseY) {
		Area area = Layout.area(Layout.Part.PANEL);
		if (area == null || !area.contains(mouseX, mouseY)) return -1;
		double y = (mouseY - area.y()) * content.height() / area.height() - TOP;
		return y >= 0 && y < content.rows.size() * ROW ? (int) (y / ROW) : -1;
	}

	static void draw(GuiGraphicsExtractor graphics, Area menu, Content content, int mouseX, int mouseY) {
		Area place = begin(graphics, Layout.Part.PANEL, menu, content.height());
		int over = at(content, mouseX, mouseY);
		int x = place.x();
		int right = place.right() - 8;
		int y = place.y();
		Ui.shadow(graphics, x, y, WIDTH, place.height(), 0xA0000000);
		Ui.round(graphics, x, y, WIDTH, place.height(), 7, 0xF0111117);
		Ui.border(graphics, x, y, WIDTH, place.height(), 7, Ui.DIVIDER);
		Ui.icon(graphics, content.icon, x + 8, y + 6, 8, content.icon.color);
		Ui.right(graphics, Type.SMALL, content.value, right, y + 7, Ui.MUTED);
		Ui.text(graphics, Type.BOLD, Ui.trim(Type.BOLD, content.title, right - x - 26 - Ui.width(Type.SMALL, content.value)), x + 21, y + 7, Ui.TEXT);
		Ui.hairline(graphics, x + 8, y + 18, WIDTH - 16, Ui.DIVIDER);
		int at = y + TOP;
		for (int i = 0; i < content.rows.size(); i++) {
			Row row = content.rows.get(i);
			boolean lit = i == over && row.id != null;
			if (lit) Ui.round(graphics, x + 4, at - 2, WIDTH - 8, ROW, 3, Ui.ELEMENT_HOVER);
			int end = right;
			Ui.right(graphics, Type.BODY, row.value, end, at, row.color);
			// Values stand below each other when there is something before them.
			end -= row.gain.isEmpty() ? Ui.width(Type.BODY, row.value) + 6 : Math.max(34, Ui.width(Type.BODY, row.value) + 6);
			if (!row.gain.isEmpty()) {
				Ui.right(graphics, Type.SMALL, row.gain, end, at, Ui.ACCENT_TEXT);
				end -= Ui.width(Type.SMALL, row.gain) + 5;
			}
			Ui.text(graphics, Type.BODY, Ui.trim(Type.BODY, row.name, end - x - 8), x + 8, at, lit ? Ui.TEXT : 0xFFD6D6DE);
			at += ROW;
		}
		if (!content.hint.isEmpty()) Ui.text(graphics, Type.SMALL, Ui.trim(Type.SMALL, content.hint, WIDTH - 16), x + 8, at, Ui.FAINT);
		Layout.end(graphics);
	}
}
