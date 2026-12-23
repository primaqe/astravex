package dev.astravex.feature;

import dev.astravex.game.Market;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Items that sell for more than their parts cost. */
public final class CraftFlips {
	public enum Place { BAZAAR, AUCTIONS, FORGE }

	private static final double BAZAAR_TAX = 0.0125;
	private static final double LEAST_PROFIT = 1000;
	private static final int LEAST_SOLD = 10;
	private static final int MOST = 200;
	/** NPCs sell no more of one item in a day. */
	private static final int SHOP_LIMIT = 640;
	/** The lowest auction is a single offer, the next ones cost more. */
	private static final int AUCTION_LIMIT = 2;

	/** @param sold how many are traded in a day, -1 if nobody counts it @param odd whether the profit is so high that the price is probably wrong */
	public record Flip(String id, double cost, double sale, long seconds, long sold, boolean bazaar, boolean odd) {
		public double profit() {
			return sale - cost;
		}

		public double part() {
			return profit() / Math.max(1, cost);
		}
	}

	private CraftFlips() {
	}

	/** @return whether somebody sells enough of every part at that price */
	private static boolean possible(CraftPlanner.Plan plan, CraftPlanner planner, Market market) {
		return plan.shopping().entrySet().stream().allMatch(part -> {
			Market.Price price = market.of(part.getKey());
			if (planner.fromShop(part.getKey())) return part.getValue() <= SHOP_LIMIT;
			if (price == null) return false;
			if (!price.bazaar()) return part.getValue() <= AUCTION_LIMIT;
			long traded = market.perDay(part.getKey(), true);
			return traded < 0 || part.getValue() <= traded;
		});
	}

	/** What is left of an auction after all fees. */
	static double auction(double price) {
		double listing = price < 10e6 ? 0.01 : price < 100e6 ? 0.02 : 0.025;
		double claiming = price > 1e6 ? 0.01 : 0;
		return price * (1 - listing - claiming);
	}

	/** @param offer whether to wait for a buyer in the bazaar instead of selling at once */
	public static List<Flip> find(CraftPlanner planner, Market market, Place place, boolean offer) {
		List<Flip> flips = new ArrayList<>();
		Map<String, CraftPlanner.Way> finished = new HashMap<>();
		planner.craftable().forEach(id -> finished.put(id, CraftPlanner.Way.BUY));
		for (String id : planner.craftable()) {
			Market.Price price = market.of(id);
			if (price == null || price.bazaar() != (place == Place.BAZAAR) && place != Place.FORGE) continue;
			long sold = -1;
			double sale;
			if (price.bazaar()) {
				sale = (offer ? price.buy() : price.sell()) * (1 - BAZAAR_TAX);
				sold = market.perDay(id, offer);
				if (sold < LEAST_SOLD) continue;
			} else {
				sale = auction(price.buy());
			}
			double least = planner.craftCost(id);
			if (!Double.isFinite(least) || least <= 0 || sale - least < LEAST_PROFIT) continue;
			CraftPlanner.Plan plan = planner.plan(id, 1, Map.of(), Map.of());
			// Making everything from scratch can need more than anyone sells; then the parts have to be bought finished.
			if (!possible(plan, planner, market)) plan = planner.plan(id, 1, Map.of(), finished);
			double cost = plan.cost();
			if (!(cost > 0) || sale - cost < LEAST_PROFIT || !possible(plan, planner, market)) continue;
			long seconds = plan.forgeSeconds();
			if (place == Place.FORGE != seconds > 0) continue;
			flips.add(new Flip(id, cost, sale, seconds, sold, price.bazaar(), sale > cost * 3 && !price.bazaar()));
		}
		// A single auction for a dreamed-up price would otherwise always be first.
		flips.sort(Comparator.comparing(Flip::odd).thenComparing(Comparator.comparingDouble(place == Place.FORGE ? CraftFlips::perHour : Flip::profit).reversed()));
		Set<String> seen = new HashSet<>();
		flips.removeIf(flip -> !seen.add(flip.id));
		return flips.size() > MOST ? List.copyOf(flips.subList(0, MOST)) : flips;
	}

	public static double perHour(Flip flip) {
		return flip.seconds == 0 ? 0 : flip.profit() / flip.seconds * 3600;
	}
}
