package dev.astravex.feature;

import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;
import dev.astravex.game.Market;

import java.io.Reader;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Breaks an item down to what has to be bought, using what the player owns and the cheaper of buying and crafting. */
public final class CraftPlanner {
	/** @param s forge time in seconds, 0 for the crafting table
	 * @param n how many come out
	 * @param c coins the recipe itself costs
	 * @param in ingredients and their amounts; without any, an NPC sells it for the coins */
	public record Recipe(int n, long s, double c, Map<String, Integer> in) {
	}

	public enum Way { OWNED, BUY, SHOP, CRAFT, FORGE, UNKNOWN }

	/** @param cost of everything below, NaN if a price is missing somewhere */
	public record Step(String id, long amount, long owned, Way way, boolean canCraft, double cost, long forgeSeconds, List<Step> parts) {
	}

	/** @param shopping what to buy, and how much of it */
	public record Plan(Step root, Map<String, Long> shopping, double cost, double buyFinished, long forgeSeconds) {
	}

	private final Map<String, List<Recipe>> recipes = new HashMap<>();
	private final Map<String, Double> shops = new HashMap<>();
	private final Market market;
	private Map<String, Double> costs;
	/** Time of the prices that the costs were worked out with. */
	private long costsTime;

	public CraftPlanner(Map<String, List<Recipe>> all, Market market) {
		this.market = market;
		all.forEach((id, ways) -> {
			for (Recipe way : ways) {
				if (way.in.isEmpty()) shops.merge(id, way.c / way.n, Math::min);
				else recipes.computeIfAbsent(id, key -> new ArrayList<>()).add(way);
			}
		});
	}

	public static Map<String, List<Recipe>> load(Reader reader) {
		return new Gson().fromJson(reader, new TypeToken<Map<String, List<Recipe>>>() {
		}.getType());
	}

	public boolean canCraft(String id) {
		return recipes.containsKey(id);
	}

	public int recipeCount() {
		return recipes.values().stream().mapToInt(List::size).sum();
	}

	/** @return price of one from the market or an NPC, whichever is lower, NaN if nobody sells it */
	public double price(String id) {
		Market.Price price = market.of(id);
		double shop = shops.getOrDefault(id, Double.NaN);
		if (price == null || price.buy() <= 0) return shop;
		return price.buy() <= shop || Double.isNaN(shop) ? price.buy() : shop;
	}

	/** @return everything that has a recipe */
	public Set<String> craftable() {
		return recipes.keySet();
	}

	/** @return what the parts of one cost at best, infinite if one of them can't be had */
	public double craftCost(String id) {
		Map<String, Double> costs = costs();
		return recipes.getOrDefault(id, List.of()).stream().filter(way -> !way.in.containsKey(id)).mapToDouble(way -> made(way, costs)).min().orElse(Double.POSITIVE_INFINITY);
	}

	/** @return the lower one of buying and crafting, NaN if neither is possible */
	public double cheapest(String id) {
		double made = craftCost(id);
		double price = price(id);
		return !Double.isFinite(made) ? price : Double.isNaN(price) ? made : Math.min(made, price);
	}

	/** @return whether an NPC is the cheapest seller */
	public boolean fromShop(String id) {
		return shops.containsKey(id) && price(id) == shops.get(id);
	}

	private static double made(Recipe recipe, Map<String, Double> costs) {
		double sum = recipe.c;
		for (Map.Entry<String, Integer> part : recipe.in.entrySet()) sum += costs.getOrDefault(part.getKey(), Double.POSITIVE_INFINITY) * part.getValue();
		return sum / recipe.n;
	}

	/** What one of each item costs at best, ignoring what the player owns. Prices sink until no recipe makes anything cheaper. */
	private Map<String, Double> costs() {
		if (costs != null && costsTime == market.time()) return costs;
		costsTime = market.time();
		costs = new HashMap<>();
		recipes.forEach((id, ways) -> {
			costs.computeIfAbsent(id, this::sellable);
			for (Recipe way : ways) way.in.keySet().forEach(part -> costs.computeIfAbsent(part, this::sellable));
		});
		boolean changed = true;
		for (int round = 0; changed && round < 40; round++) {
			changed = false;
			for (Map.Entry<String, List<Recipe>> entry : recipes.entrySet()) {
				for (Recipe way : entry.getValue()) {
					double made = made(way, costs);
					if (made >= costs.get(entry.getKey()) * (1 - 1e-9)) continue;
					costs.put(entry.getKey(), made);
					changed = true;
				}
			}
		}
		return costs;
	}

	private double sellable(String id) {
		double price = price(id);
		return Double.isNaN(price) ? Double.POSITIVE_INFINITY : price;
	}

	/** @param forced the player's own choice between buying and crafting, by item */
	public Plan plan(String id, long amount, Map<String, Long> owned, Map<String, Way> forced) {
		Map<String, Long> left = new HashMap<>(owned);
		left.remove(id);
		Map<String, Long> shopping = new LinkedHashMap<>();
		Map<String, Way> choice = new HashMap<>(forced);
		if (canCraft(id)) choice.put(id, Way.CRAFT);
		Step root = step(id, amount, left, shopping, choice, new HashSet<>(), costs());
		return new Plan(root, shopping, root.cost, price(id) * amount, root.forgeSeconds);
	}

	private Step step(String id, long amount, Map<String, Long> left, Map<String, Long> shopping, Map<String, Way> choice, Set<String> path, Map<String, Double> costs) {
		long use = Math.min(amount, left.getOrDefault(id, 0L));
		if (use > 0) left.merge(id, -use, Long::sum);
		long missing = amount - use;
		// Blocks and their items are made from each other; never go in circles.
		Recipe recipe = path.contains(id) ? null : recipes.getOrDefault(id, List.of()).stream()
				.filter(way -> way.in.keySet().stream().noneMatch(part -> part.equals(id) || path.contains(part)))
				.min(Comparator.comparingDouble(way -> made(way, costs))).orElse(null);
		if (missing == 0) return new Step(id, amount, use, Way.OWNED, recipe != null, 0, 0, List.of());

		double buy = price(id);
		boolean craft = recipe != null && (choice.containsKey(id) ? choice.get(id) != Way.BUY : Double.isNaN(buy) || made(recipe, costs) < buy);
		if (!craft) {
			shopping.merge(id, missing, Long::sum);
			return new Step(id, amount, use, Double.isNaN(buy) ? Way.UNKNOWN : fromShop(id) ? Way.SHOP : Way.BUY, recipe != null, buy * missing, 0, List.of());
		}
		long runs = Math.ceilDiv(missing, (long) recipe.n);
		// What a recipe makes too much of can be used elsewhere in the plan.
		left.merge(id, runs * recipe.n - missing, Long::sum);
		path.add(id);
		List<Step> parts = new ArrayList<>();
		double cost = recipe.c * runs;
		long longest = 0;
		for (Map.Entry<String, Integer> part : recipe.in.entrySet()) {
			Step below = step(part.getKey(), part.getValue() * runs, left, shopping, choice, path, costs);
			parts.add(below);
			cost += below.cost;
			longest = Math.max(longest, below.forgeSeconds);
		}
		path.remove(id);
		// Different parts can lie in the forge at the same time; what builds on them has to wait.
		return new Step(id, amount, use, recipe.s > 0 ? Way.FORGE : Way.CRAFT, true, cost, longest + recipe.s, parts);
	}
}
