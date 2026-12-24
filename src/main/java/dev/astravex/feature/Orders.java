package dev.astravex.feature;

import dev.astravex.game.Market;
import dev.astravex.game.Text;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** The player's bazaar orders, and whether somebody has a better one. */
public final class Orders {
	private static final Pattern AMOUNT = Pattern.compile("(?:Order|Offer) amount: ([\\d,.]+[kKmMbB]?)x?");
	private static final Pattern FILLED = Pattern.compile("Filled: ([\\d,.]+[kKmMbB]?)/([\\d,.]+[kKmMbB]?).*");
	private static final Pattern PRICE = Pattern.compile("Price per unit: ([\\d,.]+) coins");
	private static final Pattern SETUP = Pattern.compile("\\[Bazaar] (Buy Order|Sell Offer) Setup! ([\\d,]+)x (.+) for ([\\d,.]+) coins\\.?");
	private static final Pattern DONE = Pattern.compile("\\[Bazaar] Your (Buy Order|Sell Offer) for ([\\d,]+)x (.+) was filled!");
	private static final Pattern REFUND = Pattern.compile("\\[Bazaar] Cancelled! Refunded (?:([\\d,.]+) coins|([\\d,]+)x (.+)) from cancelling .+");
	/** What may be missing from the total of a sell offer: the tax with and without upgrades. */
	private static final double[] SHARES = {1, 0.9875, 0.98875, 0.99};
	private static final double STEP = 0.05;

	public static final class Order {
		public boolean buy;
		public String id;
		public String item;
		public long amount;
		public long filled;
		public double price;
		/** Only the menu shows the price of a single one. */
		public boolean exact;
		public long time;
		/** The better price the player was told about. */
		public double told;

		public boolean done() {
			return filled >= amount;
		}

		private boolean same(Order other) {
			return buy == other.buy && item.equals(other.item) && amount == other.amount && Math.abs(price - other.price) <= Math.max(STEP, price * 0.02);
		}
	}

	private final List<Order> orders;

	public Orders(List<Order> orders) {
		this.orders = orders;
	}

	public static boolean menu(String title) {
		return title.equals("Your Bazaar Orders") || title.equals("Co-op Bazaar Orders");
	}

	/** @return null if this is no order */
	public static Order parse(String name, List<String> lore, long now) {
		if (!name.startsWith("BUY ") && !name.startsWith("SELL ")) return null;
		Order order = new Order();
		order.buy = name.startsWith("BUY ");
		order.item = name.substring(name.indexOf(' ') + 1).strip();
		order.exact = true;
		order.time = now;
		for (String line : lore) {
			Matcher matcher = AMOUNT.matcher(line.strip());
			if (matcher.matches()) order.amount = (long) Text.number(matcher.group(1));
			matcher = FILLED.matcher(line.strip());
			if (matcher.matches()) {
				// Large numbers are rounded, so only the end is sure.
				order.filled = line.contains("100%") ? Long.MAX_VALUE : (long) Text.number(matcher.group(1));
			}
			matcher = PRICE.matcher(line.strip());
			if (matcher.matches()) order.price = Text.number(matcher.group(1));
		}
		order.filled = Math.min(order.filled, order.amount);
		return order.amount > 0 && order.price > 0 ? order : null;
	}

	/** Takes over everything the menu shows. @return whether something changed */
	public boolean read(List<Order> seen, Market market) {
		boolean changed = seen.size() != orders.size();
		for (Order order : seen) {
			order.id = market.find(order.item);
			Order old = orders.stream().filter(order::same).findFirst().orElse(null);
			if (old == null || old.filled != order.filled || old.exact != order.exact) changed = true;
			if (old != null) {
				order.time = old.time;
				order.told = old.told;
			}
		}
		orders.clear();
		orders.addAll(seen);
		return changed;
	}

	/** @return whether the message was about an order */
	public boolean chat(String message, Market market, long now) {
		Matcher matcher = SETUP.matcher(message);
		if (matcher.matches()) {
			Order order = new Order();
			order.buy = matcher.group(1).startsWith("Buy");
			order.amount = (long) Text.number(matcher.group(2));
			order.item = matcher.group(3);
			order.id = market.find(order.item);
			order.price = Text.number(matcher.group(4)) / Math.max(1, order.amount);
			order.time = now;
			orders.add(order);
			return true;
		}
		matcher = DONE.matcher(message);
		if (matcher.matches()) {
			boolean buy = matcher.group(1).startsWith("Buy");
			long amount = (long) Text.number(matcher.group(2));
			String item = matcher.group(3);
			orders.stream().filter(order -> order.buy == buy && order.amount == amount && order.item.equals(item) && !order.done()).findFirst().ifPresent(order -> order.filled = order.amount);
			return true;
		}
		matcher = REFUND.matcher(message);
		if (!matcher.matches()) return false;
		double coins = matcher.group(1) == null ? -1 : Text.number(matcher.group(1));
		long amount = matcher.group(2) == null ? -1 : (long) Text.number(matcher.group(2));
		String item = matcher.group(3);
		for (Order order : orders) {
			long left = order.amount - order.filled;
			boolean cancelled = order.buy ? coins > 0 && Math.abs(left * order.price - coins) <= Math.max(1, coins * 0.001) : order.item.equals(item) && left == amount;
			if (!cancelled) continue;
			orders.remove(order);
			break;
		}
		return true;
	}

	/** @return the best price of the others, NaN if nobody is better or it can't be known yet */
	public static double better(Order order, Market market) {
		Market.Book book = market.book(order.id);
		if (book == null || order.done()) return Double.NaN;
		List<Market.Order> others = order.buy ? book.wanted() : book.offered();
		if (others.isEmpty()) return Double.NaN;
		double best = others.getFirst().price();
		return order.buy ? best > order.price + STEP ? best : Double.NaN : best < order.price - STEP ? best : Double.NaN;
	}

	/** @return how many others are served first */
	public static long ahead(Order order, Market market) {
		Market.Book book = market.book(order.id);
		if (book == null) return 0;
		return (order.buy ? book.wanted() : book.offered()).stream().filter(other -> order.buy ? other.price() > order.price + STEP : other.price() < order.price - STEP).mapToLong(Market.Order::amount).sum();
	}

	/** Finds the exact price of an order that is only known from chat. */
	private static void sharpen(Order order, Market market) {
		Market.Book book = order.exact ? null : market.book(order.id);
		if (book == null) return;
		for (double share : order.buy ? new double[]{1} : SHARES) {
			for (Market.Order other : order.buy ? book.wanted() : book.offered()) {
				if (Math.abs(other.price() * share - order.price) > STEP + 1.0 / order.amount) continue;
				order.price = other.price();
				order.exact = true;
				return;
			}
		}
	}

	/** Call with fresh prices. @return orders that were outbid since the last time */
	public List<Order> outbid(Market market) {
		List<Order> news = new ArrayList<>();
		for (Order order : orders) {
			// Prices from before the order can't know about it.
			if (market.time() < order.time + 60_000) continue;
			sharpen(order, market);
			double better = order.exact ? better(order, market) : Double.NaN;
			if (Double.isNaN(better)) {
				order.told = 0;
			} else if (order.told == 0) {
				order.told = better;
				news.add(order);
			}
		}
		return news;
	}

	public List<Order> list() {
		return orders;
	}
}
