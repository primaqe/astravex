package dev.astravex.ui;

import dev.astravex.Astravex;
import dev.astravex.feature.Loans;
import dev.astravex.game.Catalog;
import dev.astravex.game.Text;
import net.minecraft.client.gui.GuiGraphicsExtractor;

import java.util.List;

/** Who has what of whom. */
final class LoansPage extends Page {
	private final Astravex mod;
	private final Input player;
	private final Input item;
	private final Input amount;

	LoansPage(Area area, Astravex mod) {
		super(area);
		this.mod = mod;
		int width = this.area.width();
		int first = width * 3 / 10;
		player = new Input(new Area(this.area.x(), toolbarY(), first, LINE), "Player", null, () -> {
		});
		item = new Input(new Area(this.area.x() + first + 6, toolbarY(), width - first - 60, LINE), "Item", null, () -> {
		});
		amount = new Input(new Area(this.area.right() - 48, toolbarY(), 48, LINE), "Amount", null, () -> {
		});
		inputs.addAll(List.of(player, item, amount));
		amount.text = "1";
		focus(player);
	}

	@Override
	int toolbar() {
		return LINE * 2 + 13;
	}

	@Override
	String title() {
		return "Loan book";
	}

	@Override
	String subtitle() {
		int open = mod.loans().loans().size();
		return open == 0 ? "Write down what you lend and borrow, or take it from your last trades" : open + (open == 1 ? " loan is open" : " loans are open") + ". You get reminded when the other player is online";
	}

	private Area button(int index) {
		int width = Math.min(120, (area.width() - 6) / 2);
		return new Area(area.x() + index * (width + 6), toolbarY() + LINE + 5, width, LINE);
	}

	private boolean ready() {
		return player.text.strip().matches("\\w{2,16}") && !item.text.isBlank() && Text.number(amount.text) >= 1;
	}

	@Override
	void drawHeading(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
		button(graphics, button(0), "I lent it", ready(), mouseX, mouseY);
		button(graphics, button(1), "I borrowed it", ready(), mouseX, mouseY);
	}

	@Override
	boolean clickHeading(double x, double y) {
		for (int i = 0; i < 2; i++) {
			if (!button(i).contains(x, y) || !ready()) continue;
			String name = item.text.strip();
			Catalog.Item known = mod.catalog.byName(name);
			if (known == null) known = mod.catalog.search(name, 1).stream().findFirst().orElse(null);
			mod.loans().add(player.text.strip(), known == null ? null : known.id(), known == null ? name : known.name(), (long) Text.number(amount.text), i == 0, System.currentTimeMillis());
			mod.changed();
			item.text = "";
			amount.text = "1";
			return true;
		}
		return false;
	}

	private int open() {
		return mod.loans().loans().size();
	}

	@Override
	String section(int index) {
		return index == 0 && open() > 0 ? "Open" : index == open() ? "Your last trades" : null;
	}

	@Override
	int rowHeight() {
		return 26;
	}

	@Override
	int rowCount() {
		return open() + mod.loans().trades().size();
	}

	@Override
	String emptyText() {
		return "Nobody owes anybody anything\nAfter a trade you can note it here with one click";
	}

	private static Area done(Area row) {
		return new Area(row.right() - 72, row.y() + 4, 64, 18);
	}

	private static Area lent(Area row, int index) {
		return new Area(row.right() - 128 + index * 63, row.y() + 4, 59, 18);
	}

	private static boolean goes(Loans.Trade trade, boolean lent) {
		return trade.parts.stream().anyMatch(part -> part.count() > 0 != lent);
	}

	@Override
	void drawRow(GuiGraphicsExtractor graphics, int index, Area row, boolean hovered, int mouseX, int mouseY) {
		Ui.surface(graphics, row.x(), row.y(), row.width(), row.height(), hovered);
		long now = System.currentTimeMillis();
		if (index < open()) {
			Loans.Loan loan = mod.loans().loans().get(index);
			picture(graphics, mod, loan.id, row.x() + 4, row.y() + 3);
			words(graphics, row, row.x() + 31, done(row).x() - 6, (loan.count > 1 ? Text.count(loan.count) + "x " : "") + loan.item,
					(loan.lent ? "You lent it to " : "You borrowed it from ") + loan.player + "  ·  " + Text.ago(loan.time, now));
			button(graphics, done(row), "Returned", false, mouseX, mouseY);
			return;
		}
		Loans.Trade trade = mod.loans().trades().get(index - open());
		String given = parts(trade, false);
		String got = parts(trade, true);
		picture(graphics, mod, trade.parts.getFirst().id(), row.x() + 4, row.y() + 3);
		words(graphics, row, row.x() + 31, lent(row, goes(trade, true) ? 0 : 1).x() - 6, trade.player + "  ·  " + Text.ago(trade.time, now),
				given.isEmpty() ? "You got " + got : "You gave " + given + (got.isEmpty() ? "" : ", got " + got));
		if (goes(trade, true)) button(graphics, lent(row, goes(trade, false) ? 0 : 1), "I lent", true, mouseX, mouseY);
		if (goes(trade, false)) button(graphics, lent(row, 1), "Borrowed", true, mouseX, mouseY);
	}

	private static String parts(Loans.Trade trade, boolean got) {
		return String.join(", ", trade.parts.stream().filter(part -> part.count() > 0 == got).map(part -> (Math.abs(part.count()) > 1 ? Math.abs(part.count()) + "x " : "") + part.name()).toList());
	}

	@Override
	boolean clickRow(int index, Area row, double x, double y) {
		if (index < open()) {
			if (!done(row).contains(x, y)) return false;
			mod.loans().loans().remove(index);
		} else {
			Loans.Trade trade = mod.loans().trades().get(index - open());
			boolean lent = goes(trade, true) && lent(row, goes(trade, false) ? 0 : 1).contains(x, y);
			if (!lent && !(goes(trade, false) && lent(row, 1).contains(x, y))) return false;
			mod.loans().note(trade, lent, System.currentTimeMillis());
		}
		mod.changed();
		return true;
	}
}
