package dev.astravex.feature;

import dev.astravex.feature.CraftPlanner.Recipe;
import dev.astravex.feature.CraftPlanner.Way;
import dev.astravex.feature.ReadyCheck.Gear;
import dev.astravex.game.Catalog;
import dev.astravex.game.Look;
import dev.astravex.game.Market;
import dev.astravex.game.Text;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.io.Reader;
import java.util.Map;
import java.util.Random;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class FeatureTest {
	private static final Look LOOK = new Look("minecraft:paper", null, null, -1, false);

	private static Catalog catalog() throws IOException {
		try (InputStreamReader reader = new InputStreamReader(FeatureTest.class.getResourceAsStream("/assets/astravex/items.json"), StandardCharsets.UTF_8)) {
			return Catalog.load(reader);
		}
	}

	private static Market market(Object... prices) {
		Map<String, Market.Price> map = new HashMap<>();
		for (int i = 0; i < prices.length; i += 2) {
			double price = ((Number) prices[i + 1]).doubleValue();
			map.put((String) prices[i], new Market.Price(price, price * 0.9, true));
		}
		return new Market(new Catalog(), map);
	}

	@Test
	void numbers() {
		assertEquals(1234.5, Text.number("1,234.5"));
		assertEquals(4_800_000, Text.number("4.8M"), 0.001);
		assertEquals(60500, Text.number("60.5k"));
		assertEquals(-1, Text.number("abc"));
		assertEquals(-1, Text.number(""));
		assertEquals("1.23M", Text.coins(1_234_567));
		assertEquals("1M", Text.coins(999_999));
		assertEquals("100K", Text.coins(100_000));
		assertEquals("-2.5B", Text.coins(-2_500_000_000.0));
		assertEquals("4.2", Text.coins(4.2));
		assertEquals("20M", Text.coins(20_000_000));
		assertEquals("1:23.4", Text.clock(83_456));
	}

	@Test
	void catalogFindsNamesAsShownInGame() throws IOException {
		Catalog catalog = catalog();
		assertTrue(catalog.items().size() > 5000);
		assertEquals("HYPERION", catalog.byName("Hyperion").id());
		assertEquals("HYPERION", catalog.byName("§6Heroic Hyperion §6✪✪✪✪✪").id());
		assertEquals("ENCHANTED_DIAMOND", catalog.byName("Enchanted Diamond").id());
		assertNull(catalog.byName("[Lvl 100] Golden Dragon"));
		assertNull(catalog.byName("Shiny Diamond"));
		assertEquals("ENCHANTED_DIAMOND", catalog.search("ench diamond", 5).getFirst().id());
		assertTrue(catalog.search("", 5).isEmpty());
		assertEquals("Ultimate Wise 5", catalog.name("ENCHANTMENT_ULTIMATE_WISE_5"));
		assertEquals("Nessie Shard", catalog.name("SHARD_NESSIE"));
		assertEquals("Golden Dragon Pet (Legendary)", catalog.name("PET-GOLDEN_DRAGON-LEGENDARY"));
		assertEquals("Axe Fading Blue Rune 1", catalog.name("RUNE-AXE_FADING_BLUE-1"));
	}

	// ---- item finder

	@Test
	void storageTitles() {
		assertEquals("ender:3", ItemIndex.storage("Ender Chest (3/9)").key());
		assertEquals("enderchest 3", ItemIndex.storage("Ender Chest (3/9)").command());
		assertEquals("backpack 6", ItemIndex.storage("Jumbo Backpack (Slot #6)").command());
		assertEquals("backpack:9", ItemIndex.storage("Small Backpack ✦ (Slot #9)").key());
		assertTrue(ItemIndex.storage("Enchanted Agronomy Sack").sack());
		assertEquals("Accessory Bag · page 2", ItemIndex.storage("Accessory Bag (2/3)").label());
		assertNull(ItemIndex.storage("SkyBlock Menu"));
		assertNull(ItemIndex.storage("Sack of Sacks"));
		assertNull(ItemIndex.storage("Auctions Browser"));
	}

	@Test
	void sacks() throws IOException {
		Catalog catalog = catalog();
		List<ItemIndex.Entry> plain = ItemIndex.sackEntries(4, "Enchanted Diamond", List.of("", "Stored: 28,183/60.5k"), null, 0, LOOK, catalog);
		assertEquals(1, plain.size());
		assertEquals("ENCHANTED_DIAMOND", plain.getFirst().id());
		assertEquals(28183, plain.getFirst().count());
		List<ItemIndex.Entry> gems = ItemIndex.sackEntries(4, "❈ Rough Jade Gemstone", List.of(" Rough: 78,999 (78,999)", " Flawed: 604 (48,320)", " Fine: 35 (224,000)"), null, 0, LOOK, catalog);
		assertEquals(List.of("ROUGH_JADE_GEM", "FLAWED_JADE_GEM", "FINE_JADE_GEM"), gems.stream().map(ItemIndex.Entry::id).toList());
		assertEquals(604, gems.get(1).count());
		assertTrue(ItemIndex.sackEntries(4, "Coal", List.of("Stored: 0/60.5k"), null, 0, LOOK, catalog).isEmpty());
	}

	@Test
	void searchAcrossPlaces() {
		ItemIndex index = new ItemIndex(new HashMap<>());
		assertTrue(index.put("ender:1", "Ender Chest", "enderchest 1", null, List.of(entry(3, "HYPERION", "Heroic Hyperion", 1), entry(4, "WHEAT", "Wheat", 64), entry(5, "WHEAT", "Wheat", 10)), 1));
		assertFalse(index.put("ender:1", "Ender Chest", "enderchest 1", null, List.of(entry(3, "HYPERION", "Heroic Hyperion", 1), entry(4, "WHEAT", "Wheat", 64), entry(5, "WHEAT", "Wheat", 10)), 2));
		index.put("sack:Agronomy Sack", "Agronomy Sack", "sacks", null, List.of(entry(1, "WHEAT", "Wheat", 5000)), 1);
		List<ItemIndex.Hit> hits = index.search("wheat");
		assertEquals(List.of(5000L, 74L), hits.stream().map(hit -> hit.entry().count()).toList());
		assertEquals("ender:1", index.search("hyp her").getFirst().key());
		assertEquals(5074L, index.owned().get("WHEAT"));
		index.put("ender:1", "Ender Chest", "enderchest 1", null, List.of(), 3);
		assertTrue(index.search("hyperion").isEmpty());
	}

	private static ItemIndex.Entry entry(int slot, String id, String name, long count) {
		return new ItemIndex.Entry(slot, id, name, count, 0xFFFFFF, LOOK);
	}

	// ---- ready check

	private static final List<Gear> ARMOR = List.of(new Gear("H", "Necron's Helmet"), new Gear("C", "Necron's Chestplate"), new Gear("L", "Necron's Leggings"), new Gear("B", "Necron's Boots"));

	@Test
	void readyWhenEverythingFits() {
		ReadyCheck.Setup setup = new ReadyCheck.Setup(ARMOR, List.of(new Gear("TERMINATOR", "Terminator")), "Golden Dragon", true);
		assertEquals(List.of(), ReadyCheck.problems(setup, new ReadyCheck.State(ARMOR, Set.of("TERMINATOR"), "Golden Dragon", true, 1000, true, 10)));
		// What isn't known isn't complained about.
		assertEquals(List.of(), ReadyCheck.problems(setup, new ReadyCheck.State(ARMOR, Set.of("TERMINATOR"), null, null, -1, true, 10)));
	}

	@Test
	void namesEverythingThatIsWrong() {
		ReadyCheck.Setup setup = new ReadyCheck.Setup(ARMOR, List.of(new Gear("TERMINATOR", "Terminator"), new Gear("TERMINATOR", "Terminator")), "Golden Dragon", true);
		List<Gear> worn = Arrays.asList(new Gear("F", "Farmer Hat"), ARMOR.get(1), null, ARMOR.get(3));
		assertEquals(List.of("Wear Necron's Helmet, not Farmer Hat", "Put on Necron's Leggings", "Pet: Golden Dragon, not Rabbit", "Missing: Terminator",
				"No God Potion active", "Only 120 arrows left", "Only 1 free slot"), ReadyCheck.problems(setup, new ReadyCheck.State(worn, Set.of(), "Rabbit", false, 120, true, 1)));
	}

	@Test
	void checksBasicsWithoutASetup() {
		List<Gear> worn = Arrays.asList(null, ARMOR.get(1), ARMOR.get(2), ARMOR.get(3));
		assertEquals(List.of("No helmet", "No pet summoned"), ReadyCheck.problems(null, new ReadyCheck.State(worn, Set.of(), "", true, 0, false, 9)));
	}

	@Test
	void recognizesFights() {
		assertEquals("Dungeons", ReadyCheck.fight("Catacombs Gate", List.of()));
		assertEquals("Dungeons", ReadyCheck.fight(null, List.of("SKYBLOCK", " ⏣ The Catacombs (F7)")));
		assertEquals("Kuudra", ReadyCheck.fight(null, List.of(" ⏣ Kuudra's Hollow (T5)")));
		assertEquals("Voidgloom Seraph", ReadyCheck.fight(null, List.of("Slayer Quest", "Voidgloom Seraph IV", "Slay the boss!")));
		assertNull(ReadyCheck.fight("Chest", List.of(" ⏣ Village")));
	}

	// ---- money coach

	@Test
	void activities() {
		assertEquals("Dungeons F7", MoneyCoach.activity(List.of(" ⏣ The Catacombs (F7)"), "Catacombs", false));
		assertEquals("Kuudra T5", MoneyCoach.activity(List.of(" ⏣ Kuudra's Hollow (T5)"), "", false));
		assertEquals("Slayer: Voidgloom Seraph", MoneyCoach.activity(List.of("Slayer Quest", "Voidgloom Seraph IV"), "The End", false));
		assertEquals("Fishing: Crimson Isle", MoneyCoach.activity(List.of(), "Crimson Isle", true));
		assertEquals("Mining: Dwarven Mines", MoneyCoach.activity(List.of(), "Dwarven Mines", false));
		assertNull(MoneyCoach.activity(List.of(), "Hub", false));
	}

	@Test
	void ranksByOwnHourlyProfit() {
		List<MoneyCoach.Session> sessions = new ArrayList<>();
		MoneyCoach coach = new MoneyCoach(sessions);
		long now = 1_000_000;
		for (int i = 0; i < 1200; i++) coach.tick("Mining: Gold Mine", true, now += 1000);
		coach.earned("Mining: Gold Mine", "Gold", 2_000_000, now);
		for (int i = 0; i < 1800; i++) coach.tick("Slayer: Voidgloom Seraph", true, now += 1000);
		coach.earned("Slayer: Voidgloom Seraph", "Core", 20_000_000, now);
		coach.earned("Slayer: Voidgloom Seraph", "Quest", -5_000_000, now);
		for (int i = 0; i < 60; i++) coach.tick("Fishing: Hub", true, now += 1000);
		coach.earned("Fishing: Hub", "Shark", 90_000_000, now);
		List<MoneyCoach.Rank> ranks = coach.ranking(0);
		assertEquals(List.of("Slayer: Voidgloom Seraph", "Mining: Gold Mine", "Fishing: Hub"), ranks.stream().map(MoneyCoach.Rank::activity).toList());
		assertEquals(30_000_000, ranks.get(0).perHour(), 60_000);
		assertEquals(6_000_000, ranks.get(1).perHour(), 20_000);
		assertFalse(ranks.get(2).enough());
	}

	@Test
	void standingStillStopsTheClock() {
		MoneyCoach coach = new MoneyCoach(new ArrayList<>());
		long now = 1_000_000;
		coach.tick("Mining: Gold Mine", true, now);
		for (int i = 0; i < 600; i++) coach.tick("Mining: Gold Mine", false, now += 1000);
		assertTrue(coach.paused());
		assertEquals(90, coach.current().seconds, 3);
		coach.earned("Mining: Gold Mine", "Gold", 5, now);
		coach.tick("Mining: Gold Mine", false, now + 1000);
		assertFalse(coach.paused());
	}

	// ---- craft planner

	@Test
	void picksTheCheaperWayAndUsesWhatIsOwned() {
		Map<String, List<Recipe>> recipes = Map.of(
				"DRILL", List.of(new Recipe(1, 3600, 1000, Map.of("PLATE", 2, "GEM", 1))),
				"PLATE", List.of(new Recipe(1, 1800, 0, Map.of("INGOT", 10))),
				"INGOT", List.of(new Recipe(1, 0, 0, Map.of("ORE", 100))),
				"ORE", List.of(new Recipe(9, 0, 0, Map.of("INGOT", 1))));
		Market market = market("DRILL", 1_000_000, "PLATE", 30_000, "INGOT", 500, "ORE", 10, "GEM", 7000);
		CraftPlanner planner = new CraftPlanner(recipes, market);
		CraftPlanner.Plan plan = planner.plan("DRILL", 1, Map.of("INGOT", 5L, "DRILL", 3L), Map.of());
		// Plates are cheaper to forge (10 x 500), ingots cheaper to buy than 100 ore.
		assertEquals(Map.of("INGOT", 15L, "GEM", 1L), plan.shopping());
		assertEquals(1000 + 15 * 500 + 7000, plan.cost());
		assertEquals(1_000_000, plan.buyFinished());
		assertEquals(5400, plan.forgeSeconds());
		assertEquals(Way.FORGE, plan.root().way());

		CraftPlanner.Plan forced = planner.plan("DRILL", 1, Map.of(), Map.of("PLATE", Way.BUY));
		assertEquals(Map.of("PLATE", 2L, "GEM", 1L), forced.shopping());
		assertEquals(3600, forced.forgeSeconds());
	}

	@Test
	void takesTheBestOfSeveralRecipesAndShops() {
		Map<String, List<Recipe>> recipes = Map.of(
				"GEM", List.of(new Recipe(1, 0, 0, Map.of("ORE", 5)), new Recipe(9, 0, 0, Map.of("BLOCK", 5))),
				"BLOCK", List.of(new Recipe(1, 0, 0, Map.of("ORE", 9))),
				"ORE", List.of(new Recipe(9, 0, 0, Map.of("BLOCK", 1)), new Recipe(8, 0, 40, Map.of())));
		CraftPlanner planner = new CraftPlanner(recipes, market("BLOCK", 18, "ORE", 6));
		CraftPlanner.Plan plan = planner.plan("GEM", 9, Map.of(), Map.of());
		assertEquals(Map.of("BLOCK", 5L), plan.shopping());
		assertEquals(90, plan.cost());
		// The NPC takes 5 for an ore, the market 6.
		CraftPlanner.Plan ore = planner.plan("BLOCK", 1, Map.of(), Map.of());
		assertEquals(Way.SHOP, ore.root().parts().getFirst().way());
		assertEquals(45, ore.cost());
	}

	@Test
	void everyShippedRecipeCanBePlannedQuickly() throws Exception {
		try (Reader reader = new InputStreamReader(getClass().getResourceAsStream("/assets/astravex/recipes.json"), StandardCharsets.UTF_8)) {
			Map<String, List<Recipe>> recipes = CraftPlanner.load(reader);
			CraftPlanner planner = new CraftPlanner(recipes, market("NECRON_HANDLE", 450_000_000, "WITHER_CATALYST", 1_000_000, "GIANT_FRAGMENT_LASER", 300_000));
			assertEquals(8 * 300_000 + 450_000_000 + 24_000_000, planner.plan("HYPERION", 1, Map.of(), Map.of()).cost());
			assertTrue(planner.plan("DIVAN_DRILL", 1, Map.of(), Map.of()).root().parts().size() == 2);
			long slowest = 0;
			for (String id : recipes.keySet()) {
				long start = System.nanoTime();
				CraftPlanner.Plan plan = planner.plan(id, 1, Map.of(), Map.of());
				slowest = Math.max(slowest, System.nanoTime() - start);
				assertTrue(plan.root().way() != Way.OWNED);
			}
			assertTrue(slowest < 300_000_000, "slowest plan took " + slowest / 1_000_000 + " ms");
		}
	}

	@Test
	void leftoversAndMissingPrices() {
		Map<String, List<Recipe>> recipes = Map.of("ROD", List.of(new Recipe(1, 0, 0, Map.of("STICK", 5, "SOULBOUND", 1))), "STICK", List.of(new Recipe(4, 0, 0, Map.of("PLANK", 2))));
		CraftPlanner planner = new CraftPlanner(recipes, market("PLANK", 3));
		CraftPlanner.Plan plan = planner.plan("ROD", 1, Map.of(), Map.of());
		assertEquals(4L, plan.shopping().get("PLANK"));
		assertTrue(Double.isNaN(plan.cost()));
		assertEquals(0, planner.plan("ROD", 1, Map.of("STICK", 9L, "SOULBOUND", 1L), Map.of()).cost());
	}

	// ---- trades and alerts

	@Test
	void readsTrades() {
		assertEquals(new Trades.Trade(true, "Small Storage", 1, 3999.5), Trades.parse("[Bazaar] Bought 1x Small Storage for 3,999.5 coins!"));
		assertEquals(new Trades.Trade(false, "Coal", 1, 4.2), Trades.parse("[Bazaar] Sold 1x Coal for 4.2 coins!"));
		assertEquals(24 * 202_000, Trades.parse("[Bazaar] Claimed 24x Nessie Shard worth 4.8M coins bought for 202k each!").coins());
		assertEquals(new Trades.Trade(true, "Midas' Sword", 1, 5_000_000), Trades.parse("You purchased Midas' Sword for 5,000,000 coins!"));
		assertEquals(new Trades.Trade(false, "[Lvl 18] Griffin", 1, 1_732_500), Trades.parse("You collected 1,732,500 coins from selling [Lvl 18] Griffin to [VIP+] NottJeff in an auction!"));
		assertNull(Trades.parse("[Bazaar] Buy Order Setup! 1x Coal for 4.4 coins."));
		assertNull(Trades.parse("Someone: You purchased a Hyperion for 1 coins! lol"));
	}

	@Test
	void profitIsMeasuredAgainstTheOldestPurchase() {
		Trades trades = new Trades(new ArrayList<>(), new ArrayList<>());
		trades.record(new Trades.Trade(true, "Coal", 10, 100), 1);
		trades.record(new Trades.Trade(true, "Coal", 10, 200), 2);
		Trades.Sale sale = trades.record(new Trades.Trade(false, "Coal", 15, 450), 3);
		assertEquals(200, sale.paid(), 1e-9);
		assertEquals(250, trades.realized(), 1e-9);
		assertEquals(5, trades.positions().getFirst().count);
		// Of 10 sold only 5 were bought here, so only those count.
		assertEquals(5, trades.record(new Trades.Trade(false, "Coal", 10, 300), 4).count());
		assertEquals(300, trades.realized(), 1e-9);
		assertNull(trades.record(new Trades.Trade(false, "Coal", 1, 30), 5));
	}

	@Test
	void alerts() {
		List<Alerts.Alert> alerts = new ArrayList<>(List.of(Alerts.create("A", 90, market("A", 100)), Alerts.create("A", 120, market("A", 100))));
		assertTrue(alerts.get(0).below());
		assertFalse(alerts.get(1).below());
		assertEquals(List.of(), Alerts.reached(alerts, market("A", 100)));
		assertEquals(90, Alerts.reached(alerts, market("A", 89)).getFirst().target());
		assertEquals(1, alerts.size());
		assertEquals(1, Alerts.reached(alerts, market("A", 140)).size());
		assertNull(Alerts.create("NOPE", 5, market("A", 100)));
	}

	// ---- ghost runs

	@Test
	void timesARouteAndKeepsTheBest() {
		GhostRuns ghosts = new GhostRuns();
		GhostRuns.Course course = new GhostRuns.Course();
		course.area = "Hub";
		course.start = new double[]{0, 70, 0};
		course.finish = new double[]{50, 70, 0};
		GhostRuns.Result first = run(ghosts, course, 0.5, 1000);
		assertTrue(first.record());
		assertEquals(-1, first.previous());
		GhostRuns.Result slower = run(ghosts, course, 0.25, 100_000);
		assertFalse(slower.record());
		GhostRuns.Result faster = run(ghosts, course, 1, 200_000);
		assertTrue(faster.record());
		assertEquals(faster.time(), course.bestTime());
		assertEquals(3, course.runs);
	}

	private static GhostRuns.Result run(GhostRuns ghosts, GhostRuns.Course course, double speed, long now) {
		for (double x = 0; x < 100; x += speed) {
			GhostRuns.Result result = ghosts.tick(List.of(course), course.area, x, 70, 0, 0, now += 50);
			if (result != null) return result;
		}
		throw new AssertionError("never finished");
	}

	@Test
	void ghostRunsAlongAndTellsTheGap() {
		GhostRuns ghosts = new GhostRuns();
		GhostRuns.Course course = new GhostRuns.Course();
		course.area = "Hub";
		course.start = new double[]{0, 70, 0};
		course.finish = new double[]{50, 70, 0};
		run(ghosts, course, 0.5, 1000);
		long now = 100_000;
		for (double x = 0; x < 20; x += 0.25) ghosts.tick(List.of(course), "Hub", x, 70, 0, 0, now += 50);
		assertEquals(38, ghosts.ghost(now).x(), 2, "the ghost is twice as fast");
		assertEquals(1900, ghosts.gap(19.75, 70, 0, now), 250);
		assertNull(ghosts.tick(List.of(course), "The End", 31, 70, 0, 0, now + 50));
		assertNull(ghosts.running());
	}

	@Test
	void roundTrips() {
		GhostRuns ghosts = new GhostRuns();
		GhostRuns.Course course = new GhostRuns.Course();
		course.area = "Hub";
		course.start = new double[]{0, 70, 0};
		course.finish = new double[]{0, 70, 0};
		long now = 0;
		GhostRuns.Result result = null;
		for (int i = 0; i <= 200 && result == null; i++) {
			double angle = i / 200.0 * 2 * Math.PI;
			result = ghosts.tick(List.of(course), "Hub", 20 - 20 * Math.cos(angle), 70, 20 * Math.sin(angle), 0, now += 50);
		}
		assertNotNull(result);
		assertTrue(result.time() > 8000);
	}

	// ---- gear lab

	@Test
	void damageNumbers() {
		assertEquals(new GearLab.Hit(5, 3470472, true), GearLab.parse("✧3470472✧", 5));
		assertEquals(new GearLab.Hit(5, 1234, false), GearLab.parse("1,234", 5));
		assertNull(GearLab.parse("Zealot 13,000/13,000❤", 5));
		assertNull(GearLab.parse("Crypt Ghoul", 5));
	}

	private static List<GearLab.Hit> fight(Random random, double base, int hits) {
		List<GearLab.Hit> result = new ArrayList<>();
		for (int i = 0; i < hits; i++) {
			boolean crit = random.nextDouble() < 0.7;
			result.add(new GearLab.Hit(i * 250L, base * (crit ? 3 : 1) * (0.95 + random.nextDouble() * 0.1), crit));
		}
		return result;
	}

	@Test
	void tellsARealDifferenceFromLuck() {
		Random random = new Random(1);
		int falseAlarms = 0;
		int found = 0;
		for (int i = 0; i < 200; i++) {
			GearLab.Stats a = GearLab.stats(fight(random, 1000, 480));
			if (GearLab.compare(a, GearLab.stats(fight(random, 1000, 480))).clear()) falseAlarms++;
			GearLab.Verdict better = GearLab.compare(a, GearLab.stats(fight(random, 1200, 480)));
			if (better.clear() && better.change() > 0) found++;
		}
		assertTrue(falseAlarms < 30, "false alarms: " + falseAlarms);
		assertTrue(found > 190, "found: " + found);
	}

	@Test
	void needsEnoughHitsAndSkipsPauses() {
		Random random = new Random(1);
		assertFalse(GearLab.compare(GearLab.stats(fight(random, 1, 10)), GearLab.stats(fight(random, 1, 500))).enough());
		List<GearLab.Hit> hits = List.of(new GearLab.Hit(0, 100, false), new GearLab.Hit(1000, 100, false), new GearLab.Hit(60_000, 100, false), new GearLab.Hit(61_000, 100, false));
		assertEquals(2, GearLab.stats(hits).seconds());
		assertEquals(200, GearLab.stats(hits).perSecond());
	}
}
