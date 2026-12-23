package dev.astravex.ui;

import dev.astravex.Astravex;
import dev.astravex.feature.CraftFlips;
import dev.astravex.feature.CraftFlips.Flip;
import dev.astravex.feature.CraftFlips.Place;
import dev.astravex.game.Catalog;
import dev.astravex.game.Text;
import dev.astravex.ui.Ui.Type;
import net.minecraft.client.gui.GuiGraphicsExtractor;

import java.util.List;

/** What sells for more than its parts cost. */
final class FlipsPage extends Page {
	private static final List<String> PLACES = List.of("Bazaar", "Auctions", "Forge");
	private static int place;
	private static boolean offer;

	private final Astravex mod;
	private List<Flip> rows = List.of();
	private long time = -1;

	FlipsPage(Area area, Astravex mod) {
		super(area);
		this.mod = mod;
	}

	/** Prices only change when new ones arrive. */
	private void refresh() {
		if (time == mod.market.time()) return;
		time = mod.market.time();
		rows = CraftFlips.find(mod.planner, mod.market, Place.values()[place], offer);
	}

	@Override
	String title() {
		return "Craft flips";
	}

	@Override
	String subtitle() {
		return place == 1 ? "Cheapest auctions after fees. Look up what it really sells for first" : "Profit after tax for one. Click it for the recipe";
	}

	@Override
	int rowHeight() {
		return 28;
	}

	@Override
	int rowCount() {
		return rows.size();
	}

	@Override
	int toolbar() {
		return 26;
	}

	@Override
	String emptyText() {
		return mod.market.time() == 0 ? "No prices yet\nThey arrive a moment after you join SkyBlock" : "Nothing is worth crafting right now\nNew prices come every three minutes";
	}

	private Area places() {
		return new Area(area.x(), toolbarY(), area.width() - 6, 20);
	}

	private Area sale() {
		return new Area(area.right() - 106, area.y() - 2, 100, 17);
	}

	@Override
	void drawHeading(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
		refresh();
		tabs(graphics, places(), PLACES, place, mouseX, mouseY);
		if (place != 1) button(graphics, sale(), offer ? "With a sell offer" : "Sold at once", offer, mouseX, mouseY);
	}

	@Override
	boolean clickHeading(double x, double y) {
		if (place != 1 && sale().contains(x, y)) {
			offer = !offer;
		} else {
			int chosen = tabAt(places(), PLACES.size(), x, y);
			if (chosen < 0) return false;
			place = chosen;
			toTop();
		}
		time = -1;
		return true;
	}

	@Override
	void drawRow(GuiGraphicsExtractor graphics, int index, Area row, boolean hovered, int mouseX, int mouseY) {
		Flip flip = rows.get(index);
		Catalog.Item item = mod.catalog.byId(flip.id());
		Ui.surface(graphics, row.x(), row.y(), row.width(), row.height(), hovered);
		item(graphics, item == null ? null : item.look(), item == null ? Ui.TEXT : item.color(), row.x() + 5, row.y() + 4);
		String more = flip.odd() ? "  ·  price looks odd" : flip.sold() < 0 ? "" : "  ·  " + Text.coins(flip.sold()) + " a day";
		String time = flip.seconds() == 0 ? "" : "  ·  " + Text.duration(flip.seconds());
		words(graphics, row, row.x() + 31, row.right() - 88, mod.catalog.name(flip.id()), Text.coins(flip.cost()) + " to " + Text.coins(flip.sale()) + time + more);
		Ui.right(graphics, Type.BOLD, "+" + Text.coins(flip.profit()), row.right() - 10, row.y() + 6, flip.odd() ? Ui.MUTED : Ui.GOOD);
		Ui.right(graphics, Type.SMALL, flip.seconds() > 0 ? Text.coins(CraftFlips.perHour(flip)) + "/h" : Text.count(Math.round(flip.part() * 100)) + "%", row.right() - 10, row.y() + 17, Ui.MUTED);
	}

	@Override
	boolean clickRow(int index, Area row, double x, double y) {
		CraftPage.show(rows.get(index).id());
		return true;
	}
}
