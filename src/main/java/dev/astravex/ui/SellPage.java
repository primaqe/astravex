package dev.astravex.ui;

import dev.astravex.Astravex;
import dev.astravex.feature.SellPlan;
import dev.astravex.feature.SellPlan.Offer;
import dev.astravex.feature.SellPlan.Way;
import dev.astravex.game.Catalog;
import dev.astravex.game.Text;
import dev.astravex.ui.Ui.Icon;
import dev.astravex.ui.Ui.Type;
import net.minecraft.client.gui.GuiGraphicsExtractor;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

/** Where to sell what lies around. */
final class SellPage extends Page {
	private static final double LEAST = 5000;

	private record Pile(String id, String name, long count, List<Offer> ways) {
		Offer best() {
			return ways.getFirst();
		}

		Offer way(Way way) {
			return ways.stream().filter(offer -> offer.way() == way).findFirst().orElse(null);
		}
	}

	private final Astravex mod;
	private final Input search;
	private final List<Pile> piles = new ArrayList<>();
	private List<Pile> shown = List.of();

	SellPage(Area area, Astravex mod) {
		super(area);
		this.mod = mod;
		mod.index().owned().forEach((id, count) -> {
			List<Offer> ways = SellPlan.ways(id, count, mod.market, mod.catalog);
			// Gear is worth more than its plain price, and nobody sells it by the pile.
			if (ways.isEmpty() || ways.getFirst().coins() < LEAST || ways.getFirst().way() == Way.AUCTION && count < 2) return;
			piles.add(new Pile(id, mod.catalog.name(id), count, ways));
		});
		piles.sort(Comparator.comparingDouble((Pile pile) -> pile.best().coins()).reversed());
		search = new Input(new Area(this.area.x(), toolbarY(), this.area.width(), LINE), "Search your piles", Icon.SEARCH, this::search);
		inputs.add(search);
		focus(search);
		search();
	}

	private void search() {
		String[] words = search.text.toLowerCase(Locale.ROOT).strip().split("\\s+");
		shown = piles.stream().filter(pile -> Catalog.matches(pile.name, words)).toList();
		toTop();
	}

	@Override
	int toolbar() {
		return LINE + 8;
	}

	@Override
	String title() {
		return "Sell planner";
	}

	@Override
	String subtitle() {
		double worth = shown.stream().mapToDouble(pile -> pile.best().coins()).sum();
		return shown.isEmpty() ? "Compares all ways to sell what you have" : "Worth " + Text.coins(worth) + " sold the best way, after taxes. Click one to open its market";
	}

	@Override
	int rowHeight() {
		return 26;
	}

	@Override
	int rowCount() {
		return shown.size();
	}

	@Override
	String emptyText() {
		return piles.isEmpty() ? "Nothing to sell yet\nOpen your storages and sacks once, then everything worth selling is here" : "No pile with that name";
	}

	private static String time(Offer offer) {
		return offer.seconds() < 0 ? "" : offer.seconds() == 0 ? "" : ", about " + duration(offer.seconds());
	}

	private static String duration(long seconds) {
		return seconds >= 7 * 86_400 ? seconds / 86_400 + " days" : Text.duration(seconds >= 3600 ? seconds : seconds / 60 * 60).replace(" 0s", "").replace(" 0m", "").replace(" 0h", "");
	}

	private static String name(Way way) {
		return switch (way) {
			case INSTANT -> "instantly";
			case OFFER -> "sell offer";
			case NPC -> "NPC";
			case AUCTION -> "auction";
		};
	}

	@Override
	void drawRow(GuiGraphicsExtractor graphics, int index, Area row, boolean hovered, int mouseX, int mouseY) {
		Pile pile = shown.get(index);
		Ui.surface(graphics, row.x(), row.y(), row.width(), row.height(), hovered);
		picture(graphics, mod, pile.id, row.x() + 4, row.y() + 3);
		Offer best = pile.best();
		int right = row.right() - 9;
		Ui.right(graphics, Type.BOLD, Text.coins(best.coins()), right, row.y() + 5, Ui.GOLD);
		Ui.right(graphics, Type.SMALL, name(best.way()) + time(best), right, row.y() + 15, Ui.GOOD);
		List<String> others = new ArrayList<>();
		for (Offer offer : pile.ways.subList(1, pile.ways.size())) others.add(name(offer.way()) + " " + Text.coins(offer.coins()));
		String text = others.isEmpty() ? best.way() == Way.AUCTION ? "Lowest BIN less fees, no sales numbers" : "The only way" : "Or " + String.join(", ", others);
		words(graphics, row, row.x() + 31, right - Math.max(70, Ui.width(Type.SMALL, name(best.way()) + time(best)) + 8), Text.count(pile.count) + "x " + pile.name, text);
		if (!hovered) return;
		List<Ui.Line> lines = new ArrayList<>();
		lines.add(Ui.Line.of(Type.BOLD, Text.count(pile.count) + "x " + pile.name, Ui.TEXT));
		for (Offer offer : pile.ways) lines.add(new Ui.Line(Type.BODY, offer.way().text, offer == best ? Ui.GOOD : Ui.MUTED, Text.coins(offer.coins()), Ui.GOLD));
		Offer sell = pile.way(Way.OFFER);
		Offer instant = pile.way(Way.INSTANT);
		if (sell != null) lines.add(Ui.Line.of(Type.SMALL, sell.seconds() < 0 ? "Nobody bought any this week" : "A sell offer takes about " + duration(sell.seconds()) + " if nobody undercuts you", Ui.MUTED));
		if (instant != null && !instant.all()) lines.add(Ui.Line.of(Type.SMALL, "There are not enough buy orders for all of them", Ui.MUTED));
		if (pile.way(Way.AUCTION) != null) lines.add(Ui.Line.of(Type.SMALL, "Auctions have no sales numbers, so check how often it sells", Ui.MUTED));
		tooltip = lines;
	}

	@Override
	boolean clickRow(int index, Area row, double x, double y) {
		return market(mod, shown.get(index).id);
	}
}
