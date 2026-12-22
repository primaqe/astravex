package dev.astravex.feature;

import dev.astravex.game.Market;

import java.util.ArrayList;
import java.util.List;

/** Prices the player waits for. */
public final class Alerts {
	/** @param below wait for the price to buy at to fall to the target; otherwise for the price to sell at to rise to it */
	public record Alert(String id, double target, boolean below) {
		public double price(Market market) {
			Market.Price price = market.of(id);
			return price == null ? Double.NaN : below ? price.buy() : price.sell();
		}

		boolean reached(Market market) {
			double price = price(market);
			return price > 0 && (below ? price <= target : price >= target);
		}
	}

	private Alerts() {
	}

	/** A target below today's price waits for it to fall, one above for it to rise. @return null if nobody sells the item */
	public static Alert create(String id, double target, Market market) {
		Market.Price price = market.of(id);
		return price == null || target <= 0 ? null : new Alert(id, target, target < price.buy());
	}

	/** Removes and returns the alerts whose price has come. */
	public static List<Alert> reached(List<Alert> alerts, Market market) {
		List<Alert> reached = new ArrayList<>(alerts.stream().filter(alert -> alert.reached(market)).toList());
		alerts.removeAll(reached);
		return reached;
	}
}
