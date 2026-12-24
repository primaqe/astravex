package dev.astravex.feature;

import dev.astravex.game.Catalog;
import dev.astravex.game.Market;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** What a pile brings, depending on where it is sold. */
public final class SellPlan {
	public static final double TAX = 0.0125;

	public enum Way {
		INSTANT("Sell instantly"), OFFER("Sell offer"), NPC("NPC"), AUCTION("Auction");

		public final String text;

		Way(String text) {
			this.text = text;
		}
	}

	/** @param seconds until it is sold, 0 for at once, -1 if unknown @param all whether everything can be sold that way */
	public record Offer(Way way, double coins, long seconds, boolean all) {
	}

	private SellPlan() {
	}

	/** @return all ways to sell them, the one with the most coins first */
	public static List<Offer> ways(String id, long count, Market market, Catalog catalog) {
		List<Offer> ways = new ArrayList<>();
		Market.Price price = market.of(id);
		Catalog.Item item = catalog.byId(id);
		if (price != null && price.bazaar()) {
			Market.Book book = market.book(id);
			if (book == null || book.wanted().isEmpty()) {
				ways.add(new Offer(Way.INSTANT, price.sell() * count * (1 - TAX), 0, true));
			} else {
				long left = count;
				double coins = 0;
				double last = 0;
				for (Market.Order order : book.wanted()) {
					long sold = Math.min(left, order.amount());
					coins += sold * order.price();
					last = order.price();
					left -= sold;
					if (left == 0) break;
				}
				// The list ends after the best orders; what comes behind them pays less.
				ways.add(new Offer(Way.INSTANT, (coins + left * last * 0.9) * (1 - TAX), 0, left == 0));
			}
			double each = book == null || book.offered().isEmpty() ? price.buy() : book.offered().getFirst().price();
			long perDay = market.perDay(id, true);
			ways.add(new Offer(Way.OFFER, Math.max(0, each - 0.1) * count * (1 - TAX), perDay <= 0 ? -1 : Math.max(60, Math.round(count * 86_400.0 / perDay)), true));
		} else if (price != null) {
			ways.add(new Offer(Way.AUCTION, auction(price.buy()) * count, -1, true));
		}
		if (item != null && item.npc() > 0) ways.add(new Offer(Way.NPC, item.npc() * count, 0, true));
		ways.sort(Comparator.comparingDouble(Offer::coins).reversed());
		return ways;
	}

	/** What is left of a BIN auction's price after its fees. */
	static double auction(double price) {
		double fee = price < 10e6 ? 0.01 : price < 100e6 ? 0.02 : 0.025;
		return price * (1 - fee - (price > 1e6 ? 0.01 : 0));
	}
}
