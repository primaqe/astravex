package dev.astravex.ui;

import dev.astravex.Astravex;
import dev.astravex.feature.ItemHistory;
import dev.astravex.game.Text;
import dev.astravex.ui.Ui.Icon;
import dev.astravex.ui.Ui.Type;
import net.minecraft.client.gui.GuiGraphicsExtractor;

import java.util.List;

/** Where did my item go? */
final class HistoryPage extends Page {
	private static final List<String> TABS = List.of("All", "Came", "Went");
	private final Astravex mod;
	private final Input search;
	private int tab;
	private List<ItemHistory.Event> found = List.of();

	HistoryPage(Area area, Astravex mod) {
		super(area);
		this.mod = mod;
		search = new Input(new Area(this.area.x(), toolbarY(), this.area.width(), LINE), "Item or place", Icon.SEARCH, this::search);
		inputs.add(search);
		focus(search);
		search();
	}

	private void search() {
		found = mod.history().search(search.text, tab == 0 ? 0 : tab == 1 ? 1 : -1);
		toTop();
	}

	@Override
	int toolbar() {
		return LINE + 8;
	}

	@Override
	String title() {
		return "Where did it go?";
	}

	@Override
	String subtitle() {
		return "What came into your inventory and what left it. Click a line to find the item";
	}

	private Area tabs() {
		return new Area(area.right() - 144, area.y() - 2, 144, 17);
	}

	@Override
	void drawHeading(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
		tabs(graphics, tabs(), TABS, tab, mouseX, mouseY);
	}

	@Override
	boolean clickHeading(double x, double y) {
		int clicked = tabAt(tabs(), TABS.size(), x, y);
		if (clicked < 0) return false;
		tab = clicked;
		search();
		return true;
	}

	@Override
	int rowHeight() {
		return 26;
	}

	@Override
	int rowCount() {
		return found.size();
	}

	@Override
	String emptyText() {
		return search.text.isBlank() ? "Nothing has happened yet\nEverything that comes and goes from now on is written down here" : "Nothing with that name came or went";
	}

	@Override
	void drawRow(GuiGraphicsExtractor graphics, int index, Area row, boolean hovered, int mouseX, int mouseY) {
		ItemHistory.Event event = found.get(index);
		Ui.surface(graphics, row.x(), row.y(), row.width(), row.height(), hovered);
		item(graphics, event.look, event.color, row.x() + 4, row.y() + 3);
		String count = (event.count > 0 ? "+" : "") + Text.count(event.count);
		int right = row.right() - 9;
		Ui.right(graphics, Type.BOLD, count, right, row.y() + 9, event.count > 0 ? Ui.GOOD : Ui.BAD);
		words(graphics, row, row.x() + 31, right - Ui.width(Type.BOLD, count) - 8, event.name, ItemHistory.text(event) + "  ·  " + Text.ago(event.time, System.currentTimeMillis()));
	}

	@Override
	boolean clickRow(int index, Area row, double x, double y) {
		MainScreen.tab(MainScreen.Part.ITEMS, 0);
		SearchPage.go(MainScreen.Part.ITEMS, found.get(index).name);
		return true;
	}
}
