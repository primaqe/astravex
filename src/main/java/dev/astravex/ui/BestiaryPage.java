package dev.astravex.ui;

import dev.astravex.Astravex;
import dev.astravex.feature.Bestiary;
import dev.astravex.game.Text;
import dev.astravex.ui.Ui.Type;
import net.minecraft.client.gui.GuiGraphicsExtractor;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** Which bestiary tiers are closest. */
final class BestiaryPage extends Page {
	private static final List<String> ORDERS = List.of("Fewest kills", "Nearly done", "By area");
	private static int order;

	private final Astravex mod;
	private List<Bestiary.Family> rows = List.of();

	BestiaryPage(Area area, Astravex mod) {
		super(area);
		this.mod = mod;
		refresh();
	}

	private void refresh() {
		List<Bestiary.Family> sorted = new ArrayList<>(Bestiary.nearest(mod.profile().bestiary, null));
		if (order == 1) sorted.sort(Comparator.comparing((Bestiary.Family family) -> family.left() == 0).thenComparing(family -> -family.part()));
		if (order == 2) sorted.sort(Comparator.comparing((Bestiary.Family family) -> family.place));
		rows = sorted;
	}

	@Override
	String title() {
		return "Bestiary";
	}

	@Override
	String subtitle() {
		return "The tiers you're closest to. Click one to keep its card on your screen";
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
		return "Nothing here yet\nOpen your bestiary in SkyBlock, every area you look at is added";
	}

	private Area orders() {
		return new Area(area.x(), toolbarY(), area.width() - 6, 20);
	}

	private Area open() {
		return new Area(area.right() - 96, area.y() - 2, 90, 17);
	}

	@Override
	void drawHeading(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
		refresh();
		tabs(graphics, orders(), ORDERS, order, mouseX, mouseY);
		button(graphics, open(), "Open bestiary", true, mouseX, mouseY);
	}

	@Override
	boolean clickHeading(double x, double y) {
		if (open().contains(x, y)) {
			MainScreen.run("bestiary");
			return true;
		}
		int chosen = tabAt(orders(), ORDERS.size(), x, y);
		if (chosen < 0) return false;
		order = chosen;
		toTop();
		return true;
	}

	@Override
	void drawRow(GuiGraphicsExtractor graphics, int index, Area row, boolean hovered, int mouseX, int mouseY) {
		Bestiary.Family family = rows.get(index);
		boolean followed = family.name.equals(mod.profile().followed);
		if (followed) Ui.tinted(graphics, row.x(), row.y(), row.width(), row.height(), Ui.ACCENT, hovered);
		else Ui.surface(graphics, row.x(), row.y(), row.width(), row.height(), hovered);
		int bar = Math.min(150, row.width() / 3);
		words(graphics, row, row.x() + 10, row.right() - bar - 20, family.name, "To tier " + family.tier + (family.place.isEmpty() ? "" : "  ·  " + family.place));
		int x = row.right() - bar - 10;
		Ui.text(graphics, Type.BOLD, family.left() == 0 ? "Done" : Text.count(family.left()) + " left", x, row.y() + 6, family.left() == 0 ? Ui.GOOD : Ui.TEXT);
		Ui.right(graphics, Type.SMALL, Text.coins(family.have) + " / " + Text.coins(family.need), row.right() - 10, row.y() + 7, Ui.MUTED);
		Ui.bar(graphics, x, row.y() + 19, bar, 3, family.part());
	}

	@Override
	boolean clickRow(int index, Area row, double x, double y) {
		String name = rows.get(index).name;
		mod.profile().followed = name.equals(mod.profile().followed) ? null : name;
		mod.changed();
		return true;
	}
}
