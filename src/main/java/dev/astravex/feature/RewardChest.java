package dev.astravex.feature;

import dev.astravex.game.Market;
import dev.astravex.game.Text;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** What is in a dungeon or Kuudra reward chest, and what opening it costs. */
public final class RewardChest {
	private static final Pattern AMOUNT = Pattern.compile("(.+?) x([\\d,]+)");
	private static final Pattern FRONT = Pattern.compile("([\\d,]+)x (.+)");
	private static final Pattern COINS = Pattern.compile("([\\d,.]+) Coins");

	/** A key costs coins and materials from either faction. */
	private record Key(double coins, int materials) {
	}

	private static final Map<String, Key> KEYS = Map.of("Kuudra Key", new Key(200_000, 2), "Hot Kuudra Key", new Key(400_000, 4), "Burning Kuudra Key", new Key(750_000, 16),
			"Fiery Kuudra Key", new Key(1_500_000, 40), "Infernal Kuudra Key", new Key(3_000_000, 80));

	/** @param worth 0 if nobody knows a price */
	public record Part(String name, long count, double worth) {
	}

	public record Value(List<Part> parts, double cost) {
		public double loot() {
			return parts.stream().mapToDouble(Part::worth).sum();
		}

		public double profit() {
			return loot() - cost;
		}

		public long unknown() {
			return parts.stream().filter(part -> part.worth <= 0).count();
		}
	}

	private RewardChest() {
	}

	/** @return null if this is no reward chest */
	public static Value read(List<String> lore, Market market) {
		int contents = lore.indexOf("Contents");
		int cost = lore.indexOf("Cost");
		if (contents < 0 || cost < contents) return null;
		List<Part> parts = new ArrayList<>();
		for (int i = contents + 1; i < cost && !lore.get(i).isBlank(); i++) parts.add(part(lore.get(i).strip(), market));
		parts.sort(Comparator.comparingDouble(Part::worth).reversed());
		double coins = 0;
		for (int i = cost + 1; i < lore.size() && !lore.get(i).isBlank(); i++) {
			String line = lore.get(i).strip();
			Matcher matcher = COINS.matcher(line);
			if (matcher.matches()) coins += Text.number(matcher.group(1));
			else if (KEYS.containsKey(line)) coins += key(KEYS.get(line), market);
			else if (line.equals("Dungeon Chest Key") && market.of("DUNGEON_CHEST_KEY") != null) coins += market.of("DUNGEON_CHEST_KEY").buy();
		}
		return parts.isEmpty() ? null : new Value(parts, coins);
	}

	private static double key(Key key, Market market) {
		double material = Double.POSITIVE_INFINITY;
		for (String id : List.of("ENCHANTED_RED_SAND", "ENCHANTED_MYCELIUM")) {
			Market.Price price = market.of(id);
			if (price != null) material = Math.min(material, price.buy());
		}
		Market.Price star = market.of("CORRUPTED_NETHER_STAR");
		return key.coins + (Double.isInfinite(material) ? 0 : material * key.materials) + (star == null ? 0 : star.buy() * 2);
	}

	private static Part part(String line, Market market) {
		String name = line;
		long count = 1;
		Matcher matcher = AMOUNT.matcher(line);
		if (matcher.matches()) {
			name = matcher.group(1);
			count = (long) Text.number(matcher.group(2));
		} else if ((matcher = FRONT.matcher(line)).matches()) {
			name = matcher.group(2);
			count = (long) Text.number(matcher.group(1));
		}
		String id = market.find(name.startsWith("Shiny ") ? name.substring(6) : name);
		return new Part(name, count, id == null ? 0 : market.sell(id, name) * count);
	}
}
