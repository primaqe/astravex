package dev.astravex.ui;

import dev.astravex.Astravex;
import dev.astravex.feature.Orders;
import dev.astravex.game.Text;
import dev.astravex.ui.Ui.Type;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/** The bazaar orders, checked from anywhere. */
final class OrdersPage extends Page {
	private final Astravex mod;

	OrdersPage(Area area, Astravex mod) {
		super(area);
		this.mod = mod;
	}

	@Override
	String title() {
		return "Order watch";
	}

	@Override
	String subtitle() {
		long outbid = mod.orders().list().stream().filter(order -> !Double.isNaN(Orders.better(order, mod.market))).count();
		return mod.orders().list().isEmpty() ? "Tells you when somebody has a better price"
				: (outbid == 0 ? "Nobody has a better price" : outbid + " probably outbid") + ", as of " + Text.ago(mod.market.time(), System.currentTimeMillis());
	}

	private Area open() {
		return new Area(area.right() - 86, area.y() - 2, 80, 17);
	}

	@Override
	void drawHeading(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
		button(graphics, open(), "Open bazaar", true, mouseX, mouseY);
	}

	@Override
	boolean clickHeading(double x, double y) {
		if (!open().contains(x, y)) return false;
		MainScreen.run("bz");
		return true;
	}

	@Override
	int rowHeight() {
		return 26;
	}

	@Override
	int rowCount() {
		return mod.orders().list().size();
	}

	@Override
	String emptyText() {
		return "No orders known\nOpen \"Manage Orders\" in the bazaar once. New ones are added when you place them";
	}

	@Override
	void drawRow(GuiGraphicsExtractor graphics, int index, Area row, boolean hovered, int mouseX, int mouseY) {
		Orders.Order order = mod.orders().list().get(index);
		Ui.surface(graphics, row.x(), row.y(), row.width(), row.height(), hovered);
		picture(graphics, mod, order.id, row.x() + 4, row.y() + 3);
		double better = Orders.better(order, mod.market);
		String state = order.done() ? "Filled" : mod.market.book(order.id) == null ? "?" : Double.isNaN(better) ? "Best price" : "Outbid";
		int right = row.right() - 26;
		Ui.right(graphics, Type.BOLD, state, right, row.y() + 9, order.done() || state.equals("Best price") ? Ui.GOOD : state.equals("Outbid") ? Ui.BAD : Ui.FAINT);
		String text = (order.buy ? "Buying" : "Selling") + " for " + (order.exact ? "" : "about ") + Text.coins(order.price) + " each  ·  " + Text.count(order.filled) + " of " + Text.count(order.amount);
		if (!Double.isNaN(better)) text = "Yours " + Text.coins(order.price) + ", best " + Text.coins(better) + "  ·  " + Text.coins(Orders.ahead(order, mod.market)) + " items ahead of you";
		words(graphics, row, row.x() + 31, right - Ui.width(Type.BOLD, state) - 8, Text.count(order.amount) + "x " + order.item, text);
		cross(graphics, row, mouseX, mouseY);
	}

	@Override
	boolean clickRow(int index, Area row, double x, double y) {
		Orders.Order order = mod.orders().list().get(index);
		if (remove(row).contains(x, y)) {
			mod.orders().list().remove(index);
			mod.changed();
			return true;
		}
		return market(mod, order.id);
	}
}
