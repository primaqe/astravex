package dev.astravex.ui;

import dev.astravex.Astravex;
import dev.astravex.feature.Alerts;
import dev.astravex.feature.Trades;
import dev.astravex.game.Catalog;
import dev.astravex.game.Market;
import dev.astravex.game.Text;
import dev.astravex.ui.Ui.Icon;
import dev.astravex.ui.Ui.Type;
import net.minecraft.client.gui.GuiGraphicsExtractor;

import java.util.List;

/** What was bought and what became of it, and prices to wait for. */
final class TradesPage extends Page {
	private static final int OWNED = 0;
	private static final int SOLD = 1;
	private static final int ALERTS = 2;

	private final Astravex mod;
	private final Input item;
	private final Input price;
	private int tab;
	private Catalog.Item chosen;
	private List<Catalog.Item> suggestions = List.of();
	private List<Trades.Lot> positions = List.of();

	TradesPage(Area area, Astravex mod) {
		super(area);
		this.mod = mod;
		int width = this.area.width();
		item = new Input(new Area(this.area.x(), toolbarY(), width - 134, LINE), "Item to watch", Icon.SEARCH, this::suggest);
		price = new Input(new Area(this.area.right() - 128, toolbarY(), 80, LINE), "Price, like 1.5m", null, () -> {
		});
	}

	private void suggest() {
		chosen = null;
		suggestions = mod.catalog.search(item.text, 200).stream().filter(found -> mod.market.of(found.id()) != null).limit(40).toList();
		toTop();
	}

	private void show(int tab) {
		this.tab = tab;
		inputs.clear();
		if (tab == ALERTS) {
			inputs.add(item);
			inputs.add(price);
			focus(item);
		}
		toTop();
	}

	private boolean suggesting() {
		return tab == ALERTS && chosen == null && !item.text.isBlank();
	}

	@Override
	int toolbar() {
		return tab == ALERTS ? LINE + 8 : 0;
	}

	private Area tabs() {
		return new Area(area.right() - 192, area.y() - 2, 192, 17);
	}

	private Area add() {
		return new Area(area.right() - 42, toolbarY(), 42, LINE);
	}

	@Override
	String title() {
		return "Trades";
	}

	@Override
	String subtitle() {
		if (tab == ALERTS) return chosen == null ? "You get told when an item reaches your price" : today(chosen);
		if (tab == SOLD) return "Profit from everything sold: " + Text.signed(mod.trades().realized()) + " coins, taxes included";
		double paid = 0;
		double worth = 0;
		for (Trades.Lot lot : positions) {
			double now = worth(lot);
			if (now <= 0) continue;
			paid += lot.coins;
			worth += now;
		}
		return paid == 0 ? "Everything you buy from now on" : "Paid " + Text.coins(paid) + "  ·  worth " + Text.coins(worth) + " now  ·  " + Text.signed(worth - paid);
	}

	private String today(Catalog.Item item) {
		Market.Price today = mod.market.of(item.id());
		return today == null ? "" : today.bazaar() ? "Today: buy for " + Text.coins(today.buy()) + ", sell for " + Text.coins(today.sell()) : "Today: " + Text.coins(today.buy()) + " (lowest BIN)";
	}

	private Catalog.Item catalogItem(String name) {
		return mod.catalog.byName(name);
	}

	private double worth(Trades.Lot lot) {
		Catalog.Item known = catalogItem(lot.item);
		return known == null ? 0 : mod.market.sell(known.id(), known.name()) * lot.count;
	}

	@Override
	int rowHeight() {
		return 26;
	}

	@Override
	int rowCount() {
		if (tab == OWNED) {
			positions = mod.trades().positions();
			return positions.size();
		}
		return tab == SOLD ? mod.trades().sales().size() : suggesting() ? suggestions.size() : mod.shared.alerts.size();
	}

	@Override
	String emptyText() {
		return switch (tab) {
			case OWNED -> "No purchases yet\nBuy something from the auction house or bazaar and its value is followed here";
			case SOLD -> "Nothing sold yet\nWhen you sell something you bought before, your profit shows up here";
			default -> suggesting() ? "Nothing with that name is for sale" : "No alerts\nPick an item, enter a price and press Enter";
		};
	}

	@Override
	void drawHeading(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
		tabs(graphics, tabs(), List.of("Bought", "Sold", "Alerts"), tab, mouseX, mouseY);
		if (tab == ALERTS) button(graphics, add(), "Add", chosen != null && Text.number(price.text) > 0, mouseX, mouseY);
	}

	@Override
	boolean clickHeading(double x, double y) {
		int clicked = tabAt(tabs(), 3, x, y);
		if (clicked >= 0) {
			show(clicked);
			return true;
		}
		if (tab != ALERTS || !add().contains(x, y)) return false;
		enter();
		return true;
	}

	private static Area remove(Area row) {
		return new Area(row.right() - 20, row.y() + 6, 14, 14);
	}

	private static void cross(GuiGraphicsExtractor graphics, Area row, int mouseX, int mouseY) {
		Area button = remove(row);
		Ui.icon(graphics, Icon.CLOSE, button.x() + 3, button.y() + 3, 8, button.contains(mouseX, mouseY) ? Ui.BAD : Ui.FAINT);
	}

	@Override
	void drawRow(GuiGraphicsExtractor graphics, int index, Area row, boolean hovered, int mouseX, int mouseY) {
		Ui.surface(graphics, row.x(), row.y(), row.width(), row.height(), hovered);
		int right = row.right() - 26;
		if (tab == ALERTS) {
			Alerts.Alert alert = suggesting() ? null : mod.shared.alerts.get(index);
			Catalog.Item shown = alert == null ? suggestions.get(index) : mod.catalog.byId(alert.id());
			item(graphics, shown == null ? null : shown.look(), shown == null ? Ui.MUTED : shown.color(), row.x() + 4, row.y() + 3);
			if (alert == null) {
				words(graphics, row, row.x() + 31, right, shown.name(), today(shown));
				return;
			}
			double now = alert.price(mod.market);
			words(graphics, row, row.x() + 31, right - 60, mod.catalog.name(alert.id()), (alert.below() ? "When it costs " : "When it sells for ") + Text.coins(alert.target()) + (alert.below() ? " or less" : " or more"));
			Ui.right(graphics, Type.BODY, Double.isNaN(now) ? "?" : "now " + Text.coins(now), right, row.y() + 9, Ui.GOLD);
			cross(graphics, row, mouseX, mouseY);
			return;
		}
		String name;
		long count;
		double paid;
		double got;
		String text;
		if (tab == OWNED) {
			Trades.Lot lot = positions.get(index);
			name = lot.item;
			count = lot.count;
			paid = lot.coins;
			got = worth(lot);
			text = "Paid " + Text.coins(paid) + "  ·  " + Text.ago(lot.time, System.currentTimeMillis()) + (got > 0 ? "  ·  worth " + Text.coins(got) : "  ·  no price known");
			cross(graphics, row, mouseX, mouseY);
		} else {
			Trades.Sale sale = mod.trades().sales().reversed().get(index);
			name = sale.item();
			count = sale.count();
			paid = sale.paid();
			got = sale.coins();
			text = "Bought for " + Text.coins(paid) + ", sold for " + Text.coins(got) + "  ·  " + Text.ago(sale.time(), System.currentTimeMillis());
			right = row.right() - 9;
		}
		Catalog.Item known = catalogItem(name);
		item(graphics, known == null ? null : known.look(), known == null ? Ui.MUTED : known.color(), row.x() + 4, row.y() + 3);
		words(graphics, row, row.x() + 31, right - 56, (count > 1 ? Text.count(count) + "x " : "") + name.replaceAll("[^\\p{ASCII}]", "").strip(), text);
		if (got > 0) {
			Ui.right(graphics, Type.BOLD, Text.signed(got - paid), right, row.y() + 5, got >= paid ? Ui.GOOD : Ui.BAD);
			if (paid > 0) Ui.right(graphics, Type.SMALL, String.format(java.util.Locale.ROOT, "%+.1f%%", (got / paid - 1) * 100), right, row.y() + 15, Ui.MUTED);
		}
	}

	@Override
	boolean clickRow(int index, Area row, double x, double y) {
		if (suggesting()) {
			chosen = suggestions.get(index);
			item.text = chosen.name();
			focus(price);
			return true;
		}
		if (tab == SOLD || !remove(row).contains(x, y)) return false;
		if (tab == OWNED) mod.trades().forget(positions.get(index).item);
		else mod.shared.alerts.remove(index);
		mod.changed();
		return true;
	}

	@Override
	void enter() {
		if (tab != ALERTS) return;
		if (suggesting()) {
			if (!suggestions.isEmpty()) {
				chosen = suggestions.getFirst();
				item.text = chosen.name();
				focus(price);
			}
			return;
		}
		if (chosen == null) return;
		Alerts.Alert alert = Alerts.create(chosen.id(), Text.number(price.text), mod.market);
		if (alert == null) {
			focus(price);
			return;
		}
		mod.shared.alerts.add(alert);
		mod.changed();
		item.set("");
		price.text = "";
		focus(item);
	}
}
