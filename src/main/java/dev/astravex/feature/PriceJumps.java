package dev.astravex.feature;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.ToDoubleFunction;

/** Notices when something the player owns suddenly gets more or less worth. */
public final class PriceJumps {
	private static final long DAY = 24 * 3_600_000L;

	/** The price to compare with. */
	public static final class Base {
		public double price;
		public long time;
	}

	public record Jump(String id, long count, double from, double to) {
		public double change() {
			return (to / from - 1) * 100;
		}

		double worth() {
			return Math.abs(to - from) * count;
		}
	}

	private final Map<String, Base> bases;
	/** One strange offer in the auction house is no new price: the next download has to say the same. */
	private final Map<String, Boolean> maybe = new HashMap<>();

	public PriceJumps(Map<String, Base> bases) {
		this.bases = bases;
	}

	/**
	 * Call with fresh prices.
	 *
	 * @param percent how much has to change
	 * @param worth   how much all of an item have to be worth together, before or after
	 * @return the largest changes first
	 */
	public List<Jump> update(Map<String, Long> owned, ToDoubleFunction<String> price, double percent, double worth, long now) {
		bases.keySet().retainAll(owned.keySet());
		List<Jump> jumps = new ArrayList<>();
		owned.forEach((id, count) -> {
			double today = price.applyAsDouble(id);
			if (!(today > 0)) return;
			Base base = bases.get(id);
			if (base == null || now - base.time > DAY) {
				set(id, today, now);
				return;
			}
			Jump jump = new Jump(id, count, base.price, today);
			// As much up as down: a price that halves and one that doubles are equally loud.
			boolean loud = Math.max(today / base.price, base.price / today) >= 1 + percent / 100 && Math.max(today, base.price) * count >= worth;
			if (!loud) {
				maybe.remove(id);
				return;
			}
			Boolean before = maybe.put(id, today > base.price);
			if (before == null || before != today > base.price) return;
			maybe.remove(id);
			set(id, today, now);
			jumps.add(jump);
		});
		jumps.sort(Comparator.comparingDouble(Jump::worth).reversed());
		return jumps;
	}

	private void set(String id, double price, long now) {
		Base base = new Base();
		base.price = price;
		base.time = now;
		bases.put(id, base);
	}
}
