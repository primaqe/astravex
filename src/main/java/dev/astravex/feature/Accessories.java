package dev.astravex.feature;

import dev.astravex.game.Tables;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Finds the cheapest magical power that is still missing. */
public final class Accessories {
	/** By rarity, common to very special. */
	private static final int[] POWER = {3, 5, 8, 12, 16, 22, 0, 3, 5};
	private static final int LEGENDARY = 4;
	private static final int SPECIAL = 7;
	private static final String RECOMBOBULATOR = "RECOMBOBULATOR_3000";

	public enum Way { BUY, UPGRADE, RECOMBOBULATE, EARN }

	/** @param gain magical power @param cost NaN if it can't be bought @param from what it replaces, or null @param count how many times this can be done */
	public record Step(Way way, String id, int gain, double cost, String from, int tier, int count) {
		public double each() {
			return cost / gain;
		}
	}

	private final Tables tables;

	public Accessories(Tables tables) {
		this.tables = tables;
	}

	public static int power(int tier) {
		return tier < 0 || tier >= POWER.length ? 0 : POWER[tier];
	}

	/** The color of a name tells the rarity it has now, also after recombobulating. */
	public static int tier(int color) {
		return switch (color & 0xFFFFFF) {
			case 0x55FF55 -> 1;
			case 0x5555FF -> 2;
			case 0xAA00AA -> 3;
			case 0xFFAA00 -> 4;
			case 0xFF55FF -> 5;
			case 0x55FFFF -> 6;
			case 0xFF5555 -> SPECIAL;
			default -> 0;
		};
	}

	/** @param entries what lies in the accessory bag and the inventory @return each accessory with its rarity */
	public Map<String, Integer> owned(Collection<ItemIndex.Entry> entries) {
		Map<String, Integer> owned = new HashMap<>();
		for (ItemIndex.Entry entry : entries) {
			Tables.Accessory accessory = entry.id() == null ? null : tables.accessories.get(entry.id());
			if (accessory != null) owned.merge(entry.id(), Math.max(accessory.t(), tier(entry.color())), Math::max);
		}
		return owned;
	}

	private boolean outdated(String id, Map<String, Integer> owned) {
		return tables.accessories.get(id).better().stream().anyMatch(owned::containsKey);
	}

	/** Only the best version of an accessory counts. */
	public int power(Map<String, Integer> owned) {
		return owned.entrySet().stream().filter(entry -> !outdated(entry.getKey(), owned)).mapToInt(entry -> power(entry.getValue())).sum();
	}

	/** Every family of accessories only has its cheapest next step in here, the best deal first. */
	public List<Step> steps(Map<String, Integer> owned, Map<String, Long> items, CraftPlanner planner) {
		Map<String, String> lower = new HashMap<>();
		tables.accessories.forEach((id, accessory) -> {
			if (!owned.containsKey(id)) return;
			for (String better : accessory.better()) lower.merge(better, id, (a, b) -> power(owned.get(a)) >= power(owned.get(b)) ? a : b);
		});
		Map<String, Step> best = new HashMap<>();
		tables.accessories.forEach((id, accessory) -> {
			if (owned.containsKey(id) || outdated(id, owned)) return;
			String from = lower.get(id);
			int gain = power(accessory.t()) - (from == null ? 0 : power(owned.get(from)));
			if (gain <= 0) return;
			double cost = planner.price(id);
			if (planner.canCraft(id)) {
				// What is already there makes the upgrade cheaper.
				double made = planner.plan(id, 1, items, Map.of()).cost();
				if (!Double.isNaN(made) && !(cost <= made)) cost = made;
			}
			Step step = new Step(Double.isNaN(cost) ? Way.EARN : from == null ? Way.BUY : Way.UPGRADE, id, gain, cost, from, accessory.t(), 1);
			// The last version is the same for the whole family.
			String family = accessory.better().isEmpty() ? id : accessory.better().getLast();
			best.merge(family, step, (a, b) -> Double.isNaN(b.cost) || a.each() <= b.each() ? a : b);
		});
		List<Step> steps = new ArrayList<>(best.values());
		double recombobulator = planner.price(RECOMBOBULATOR);
		Map<Integer, Integer> plain = new HashMap<>();
		owned.forEach((id, tier) -> {
			boolean once = tier == tables.accessories.get(id).t();
			if (once && !outdated(id, owned) && (tier <= LEGENDARY || tier == SPECIAL)) plain.merge(tier, 1, Integer::sum);
		});
		plain.forEach((tier, count) -> steps.add(new Step(Way.RECOMBOBULATE, RECOMBOBULATOR, power(tier + 1) - power(tier), recombobulator, null, tier, count)));
		steps.sort(Comparator.comparing((Step step) -> Double.isNaN(step.cost)).thenComparingDouble(step -> Double.isNaN(step.cost) ? 0 : step.each()).thenComparing(Step::id).thenComparing(Step::tier));
		return steps;
	}
}
