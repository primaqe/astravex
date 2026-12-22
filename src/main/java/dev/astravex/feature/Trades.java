package dev.astravex.feature;

import dev.astravex.game.Text;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** What the player bought, for how much, and what they made of it. */
public final class Trades {
	private static final Pattern AUCTION_BUY = Pattern.compile("You purchased (.+) for ([\\d,.]+) coins!");
	private static final Pattern AUCTION_SELL = Pattern.compile("You collected ([\\d,.]+) coins from selling (.+) to .+ in an auction!");
	private static final Pattern BAZAAR = Pattern.compile("\\[Bazaar] (Bought|Sold) ([\\d,]+)x (.+) for ([\\d,.]+) coins!");
	private static final Pattern BUY_ORDER = Pattern.compile("\\[Bazaar] Claimed ([\\d,]+)x (.+) worth ([\\d,.]+[kKmMbB]?) coins bought for ([\\d,.]+[kKmMbB]?) each!");
	private static final Pattern SELL_OFFER = Pattern.compile("\\[Bazaar] Claimed ([\\d,.]+[kKmMbB]?) coins from selling ([\\d,]+)x (.+) at ([\\d,.]+[kKmMbB]?) each!");
	private static final int MAX_LOTS = 500;

	/** @param coins for all of them together */
	public record Trade(boolean buy, String item, long count, double coins) {
	}

	/** Bought and not sold yet. */
	public static final class Lot {
		public String item;
		public long count;
		public double coins;
		public long time;

		Lot(String item, long count, double coins, long time) {
			this.item = item;
			this.count = count;
			this.coins = coins;
			this.time = time;
		}
	}

	/** A sale of something with a known price. */
	public record Sale(String item, long count, double coins, double paid, long time) {
		public double profit() {
			return coins - paid;
		}
	}

	private final List<Lot> lots;
	private final List<Sale> sales;

	public Trades(List<Lot> lots, List<Sale> sales) {
		this.lots = lots;
		this.sales = sales;
	}

	/** @return null if the message is about something else */
	public static Trade parse(String message) {
		Matcher m = BAZAAR.matcher(message);
		if (m.matches()) return new Trade(m.group(1).equals("Bought"), m.group(3), whole(m.group(2)), Text.number(m.group(4)));
		m = BUY_ORDER.matcher(message);
		// The price per item is less rounded than the total.
		if (m.matches()) return new Trade(true, m.group(2), whole(m.group(1)), whole(m.group(1)) * Text.number(m.group(4)));
		m = SELL_OFFER.matcher(message);
		if (m.matches()) return new Trade(false, m.group(3), whole(m.group(2)), Text.number(m.group(1)));
		m = AUCTION_BUY.matcher(message);
		if (m.matches()) return new Trade(true, m.group(1), 1, Text.number(m.group(2)));
		m = AUCTION_SELL.matcher(message);
		if (m.matches()) return new Trade(false, m.group(2), 1, Text.number(m.group(1)));
		return null;
	}

	private static long whole(String number) {
		return (long) Text.number(number);
	}

	/** Sells the oldest first. @return the sale if the price it was bought for is known, else null */
	public Sale record(Trade trade, long now) {
		if (trade.buy) {
			lots.add(new Lot(trade.item, trade.count, trade.coins, now));
			if (lots.size() > MAX_LOTS) lots.removeFirst();
			return null;
		}
		long left = trade.count;
		double paid = 0;
		for (Iterator<Lot> i = lots.iterator(); i.hasNext() && left > 0; ) {
			Lot lot = i.next();
			if (!lot.item.equals(trade.item)) continue;
			long sold = Math.min(left, lot.count);
			double share = lot.coins * sold / lot.count;
			paid += share;
			lot.coins -= share;
			lot.count -= sold;
			left -= sold;
			if (lot.count == 0) i.remove();
		}
		long known = trade.count - left;
		if (known == 0) return null;
		Sale sale = new Sale(trade.item, known, trade.coins * known / trade.count, paid, now);
		sales.add(sale);
		if (sales.size() > MAX_LOTS) sales.removeFirst();
		return sale;
	}

	public List<Lot> lots() {
		return lots;
	}

	public List<Sale> sales() {
		return sales;
	}

	/** All open purchases of one item as one, newest item first. */
	public List<Lot> positions() {
		List<Lot> result = new ArrayList<>();
		for (Lot lot : lots.reversed()) {
			Lot same = result.stream().filter(other -> other.item.equals(lot.item)).findFirst().orElse(null);
			if (same == null) {
				result.add(new Lot(lot.item, lot.count, lot.coins, lot.time));
			} else {
				same.count += lot.count;
				same.coins += lot.coins;
			}
		}
		return result;
	}

	public void forget(String item) {
		lots.removeIf(lot -> lot.item.equals(item));
	}

	public double realized() {
		return sales.stream().mapToDouble(Sale::profit).sum();
	}
}
