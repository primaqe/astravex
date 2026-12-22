package dev.astravex.ui;

import dev.astravex.Astravex;
import dev.astravex.feature.ItemIndex;
import dev.astravex.game.Text;
import dev.astravex.ui.Ui.Icon;
import dev.astravex.ui.Ui.Type;
import net.minecraft.client.gui.GuiGraphicsExtractor;

import java.util.List;

/** Where's my item? */
final class ItemsPage extends Page {
	private final Astravex mod;
	private final Input search;
	private List<ItemIndex.Hit> hits = List.of();

	ItemsPage(Area area, Astravex mod, String query) {
		super(area);
		this.mod = mod;
		search = new Input(new Area(this.area.x(), toolbarY(), this.area.width(), LINE), "Search everything you own", Icon.SEARCH, this::search);
		inputs.add(search);
		focus(search);
		search.set(query);
	}

	private void search() {
		hits = mod.index().search(search.text);
		toTop();
	}

	@Override
	int toolbar() {
		return LINE + 8;
	}

	@Override
	String title() {
		return "Where's my item?";
	}

	@Override
	String subtitle() {
		return hits.isEmpty() ? mod.index().placeCount() + (mod.index().placeCount() == 1 ? " storage remembered" : " storages remembered") : hits.size() + " found  ·  click one and its slot lights up";
	}

	@Override
	int rowHeight() {
		return 26;
	}

	@Override
	int rowCount() {
		return hits.size();
	}

	@Override
	String emptyText() {
		return search.text.isBlank() ? "Type the name of an item\nStorages are remembered once you have opened them: ender chest, backpacks, sacks,\nwardrobe, bags, vault, and the chests on your island"
				: "Nothing found\nMaybe it's in a storage you haven't opened since installing Astravex";
	}

	@Override
	void drawRow(GuiGraphicsExtractor graphics, int index, Area row, boolean hovered, int mouseX, int mouseY) {
		ItemIndex.Hit hit = hits.get(index);
		ItemIndex.Entry entry = hit.entry();
		Ui.surface(graphics, row.x(), row.y(), row.width(), row.height(), hovered);
		item(graphics, entry.look(), entry.color(), row.x() + 4, row.y() + 3);
		double value = mod.market.sell(entry.id(), entry.name()) * entry.count();
		String count = "x" + Text.count(entry.count());
		int right = row.right() - 9;
		Ui.right(graphics, Type.BOLD, count, right, row.y() + (value > 0 ? 5 : 9), Ui.TEXT);
		if (value > 0) Ui.right(graphics, Type.SMALL, Text.coins(value), right, row.y() + 15, Ui.GOLD);
		words(graphics, row, row.x() + 31, right - Math.max(40, Ui.width(Type.BOLD, count) + 8), entry.name(),
				hit.place().label + (hit.key().equals("inventory") ? "" : "  ·  seen " + Text.ago(hit.place().seen, System.currentTimeMillis())));
	}

	@Override
	boolean clickRow(int index, Area row, double x, double y) {
		Finder.go(mod, hits.get(index));
		return true;
	}

	@Override
	void enter() {
		if (!hits.isEmpty()) Finder.go(mod, hits.getFirst());
	}
}
