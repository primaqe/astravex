package dev.astravex.feature;

import dev.astravex.game.Catalog;
import dev.astravex.game.Market;
import dev.astravex.game.Tables;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.TreeSet;

import static org.junit.jupiter.api.Assertions.*;

class GoalsTest {
	private static Tables tables;

	@BeforeAll
	static void load() throws IOException {
		try (InputStreamReader reader = new InputStreamReader(GoalsTest.class.getResourceAsStream("/assets/astravex/progress.json"), StandardCharsets.UTF_8)) {
			tables = Tables.load(reader);
		}
	}

	private static CraftPlanner planner(Map<String, Market.Price> prices, Map<String, List<CraftPlanner.Recipe>> recipes) {
		return new CraftPlanner(recipes, new Market(new Catalog(), prices));
	}

	@Test
	void collectionsAreReadAndCounted() {
		Map<String, Long> have = new TreeMap<>();
		Collections collections = new Collections(tables, have);
		assertNull(collections.goal(collections.last(0), 0), "nothing gathered yet");
		assertTrue(Collections.menu("Farming Collections"));
		assertFalse(Collections.menu("Chest"));
		assertNull(collections.goal("WHEAT", 0));
		assertFalse(collections.gathered("WHEAT", 5, 0), "nobody knows how many there were before");
		assertTrue(collections.read("Farming Collections", "Wheat VIII", List.of("Progress to Wheat IX: 60%", "       15,100/25k")));
		assertEquals(15_100, have.get("WHEAT"));
		for (int i = 1; i <= 6; i++) assertTrue(collections.gathered("WHEAT", 100, 200_000 + i * 10_000));
		Collections.Goal goal = collections.goal("WHEAT", 260_000);
		assertEquals(9, goal.tier());
		assertEquals(9300, goal.left());
		assertTrue(goal.perHour() > 20_000 && goal.seconds() > 0, goal.toString());
		assertEquals("WHEAT", collections.last(261_000));
		assertTrue(collections.read("Wheat Collection", "Wheat", List.of("Total Collected: 1,917,287")));
		assertFalse(collections.read("Wheat Collection", "Wheat IX", List.of("Progress: 25,000/25,000")), "a single tier is no total");
		assertEquals(0, collections.goal("WHEAT", 0).tier());
	}

	@Test
	void skillsKnowTheTimeToAChosenLevel() {
		Skills skills = new Skills(tables, new TreeMap<>(), new TreeMap<>());
		assertTrue(skills.tab(List.of("Skills:", " Farming 35: 12.4%", " Mining 17: 22,922/75k", " Combat 60: MAX"), 0));
		assertEquals(35, skills.of("Farming", 0).level());
		assertEquals(1, skills.of("Combat", 0).part());
		assertFalse(skills.tab(List.of(" Farming 35: 12.4%"), 1000), "nothing new");
		double need = tables.skills.get("Mining")[17] - tables.skills.get("Mining")[16];
		for (int i = 0; i <= 6; i++) skills.actionBar("+100 Mining (" + (23_000 + i * 1000) + "/" + (long) need + ")", 10_000 + i * 10_000);
		Skills.Goal goal = skills.of("Mining", 70_000);
		assertEquals(17, goal.level());
		assertEquals(18, goal.goal());
		assertEquals(need - 29_000, goal.left(), 1);
		assertTrue(goal.seconds() > 0);
		assertEquals("Mining", skills.last(71_000));
		skills.move("Mining", 5);
		assertTrue(skills.chosen("Mining"));
		assertEquals(23, skills.of("Mining", 70_000).goal());
		assertTrue(skills.of("Mining", 70_000).seconds() > goal.seconds());
		skills.move("Mining", -50);
		assertFalse(skills.chosen("Mining"));
		skills.move("Mining", 500);
		assertEquals(60, skills.of("Mining", 70_000).goal());
		assertTrue(skills.menu("Taming XX", List.of("Progress to Level XXI: 10%", "      1,000/200,000"), 0));
		assertEquals(20, skills.of("Taming", 0).level());
	}

	@Test
	void accessoriesSortByPriceOfPower() {
		Map<String, Market.Price> prices = new HashMap<>();
		prices.put("TARANTULA_RING", new Market.Price(1_600_000, 1_600_000, false));
		prices.put("ANITA_RING", new Market.Price(20_000, 20_000, false));
		prices.put("RECOMBOBULATOR_3000", new Market.Price(8_000_000, 8_000_000, true));
		Accessories accessories = new Accessories(tables);
		Map<String, Integer> owned = new HashMap<>(Map.of("ANITA_TALISMAN", 0));
		assertEquals(3, accessories.power(owned));
		List<Accessories.Step> steps = accessories.steps(owned, Map.of(), planner(prices, Map.of()));
		assertEquals("ANITA_RING", steps.getFirst().id());
		assertEquals(Accessories.Way.UPGRADE, steps.getFirst().way());
		assertEquals(2, steps.getFirst().gain());
		assertEquals(Accessories.Way.RECOMBOBULATE, steps.stream().filter(step -> step.id().equals("RECOMBOBULATOR_3000")).findFirst().orElseThrow().way());
		assertEquals("TARANTULA_RING", steps.get(1).id());
		assertTrue(Double.isNaN(steps.getLast().cost()));
		owned.put("ANITA_ARTIFACT", 3);
		assertEquals(12, accessories.power(owned), "the lower version no longer counts, the recombobulated one counts as epic");
		assertTrue(accessories.steps(owned, Map.of(), planner(prices, Map.of())).stream().noneMatch(step -> step.id().equals("ANITA_RING")));
	}

	@Test
	void museumCountsLowerVersionsAndSets() {
		TreeSet<String> donated = new TreeSet<>();
		Museum museum = new Museum(tables, donated);
		assertTrue(Museum.menu("Museum ➜ Weapons"));
		Map<String, Market.Price> prices = new HashMap<>();
		for (String part : tables.museum.get("SQUIRE").i()) prices.put(part, new Market.Price(1000, 1000, false));
		CraftPlanner planner = planner(prices, Map.of());
		String helmet = "SQUIRE_HELMET";
		Museum.Donation squire = museum.donations(Map.of(helmet, 1L), planner, id -> id).getFirst();
		assertEquals("SQUIRE", squire.id());
		assertEquals(3000, squire.cost());
		assertEquals(1, squire.have());
		assertTrue(museum.read(null, "Squire Armor", false), donated.toString());
		assertTrue(museum.donated("SQUIRE"));
		assertTrue(museum.read("DOJO_GREEN_BELT", "Green Belt", false));
		assertTrue(museum.donated("DOJO_YELLOW_BELT"), "part of the green belt");
		assertFalse(museum.donated("DOJO_BLUE_BELT"));
		int blue = museum.donations(Map.of(), planner, id -> id).stream().filter(one -> one.id().equals("DOJO_BLUE_BELT")).findFirst().orElseThrow().xp();
		assertEquals(tables.museum.get("DOJO_BLUE_BELT").x(), blue);
		assertTrue(museum.read("DOJO_GREEN_BELT", "Green Belt", true));
		assertFalse(museum.donated("DOJO_YELLOW_BELT"));
	}

	@Test
	void flipsSubtractTaxAndHideOddPrices() {
		Map<String, List<CraftPlanner.Recipe>> recipes = new HashMap<>();
		recipes.put("GOOD", List.of(new CraftPlanner.Recipe(1, 0, 0, Map.of("PART", 10))));
		recipes.put("ODD", List.of(new CraftPlanner.Recipe(1, 0, 0, Map.of("PART", 1))));
		recipes.put("BAD", List.of(new CraftPlanner.Recipe(1, 0, 0, Map.of("PART", 100))));
		recipes.put("FORGED", List.of(new CraftPlanner.Recipe(1, 7200, 0, Map.of("PART", 10))));
		Map<String, Market.Price> prices = Map.of("PART", new Market.Price(1000, 900, true), "GOOD", new Market.Price(20_000, 20_000, false),
				"ODD", new Market.Price(9_000_000, 9_000_000, false), "BAD", new Market.Price(50_000, 50_000, false), "FORGED", new Market.Price(30_000, 30_000, false));
		CraftPlanner planner = planner(prices, recipes);
		Market market = new Market(new Catalog(), prices);
		List<CraftFlips.Flip> flips = CraftFlips.find(planner, market, CraftFlips.Place.AUCTIONS, false);
		assertEquals(List.of("GOOD", "ODD"), flips.stream().map(CraftFlips.Flip::id).toList());
		assertEquals(20_000 * 0.99 - 10_000, flips.getFirst().profit(), 0.01);
		assertTrue(flips.getLast().odd());
		// 5000 of something can't be bought from an NPC, so the finished part counts instead.
		recipes.put("PART", List.of(new CraftPlanner.Recipe(1, 0, 0, Map.of("DUST", 500))));
		recipes.put("DUST", List.of(new CraftPlanner.Recipe(1, 0, 0.1, Map.of())));
		assertEquals(10_000, CraftFlips.find(planner(prices, recipes), market, CraftFlips.Place.AUCTIONS, false).getFirst().cost(), 0.01);
		CraftFlips.Flip forged = CraftFlips.find(planner, market, CraftFlips.Place.FORGE, false).getFirst();
		assertEquals("FORGED", forged.id());
		assertEquals(forged.profit() / 2, CraftFlips.perHour(forged), 0.01);
	}

	@Test
	void manaTellsTheCastsThatAreLeft() {
		Mana mana = new Mana();
		List<String> lore = List.of("Damage: +260", "Ability: Wither Impact  RIGHT CLICK", "Teleport 10 blocks ahead", "Mana Cost: 300");
		assertNull(mana.forecast(lore, 0));
		mana.actionBar("2,000/2,000❤     900/1,500✎ Mana", 10_000);
		assertEquals(3, mana.forecast(lore, 10_000).casts());
		assertEquals(-1, mana.forecast(lore, 10_000).dry());
		assertNull(mana.forecast(List.of("Damage: +5"), 10_000));
		mana.actionBar("2,000/2,000❤     -150 Mana (Wither Impact)     750/1,500✎ Mana", 11_000);
		assertEquals(5, mana.forecast(lore, 11_000).casts(), "the real cost is lower than the text says");
		mana.actionBar("2,000/2,000❤     600/1,500✎ Mana", 12_000);
		assertEquals(4, mana.forecast(lore, 12_000).dry(), 0.01);
		assertNull(mana.forecast(lore, 30_000), "too old");
	}

	@Test
	void buffsRunOutAsRings() {
		Buffs buffs = new Buffs();
		buffs.effects(List.of(" Smoldering Polarization I: 58s", "Mushed Glowy Tonic I 43m", "God Potion: 4d", "Active Effects: (3)"), 0);
		assertEquals(List.of("Smoldering Polarization I", "Mushed Glowy Tonic I"), buffs.list(0, true, true, true, 60).stream().map(Buffs.Buff::name).toList());
		assertEquals(3, buffs.list(0, true, true, true, 1e6).size());
		assertEquals(0.5, buffs.list(29_000, true, true, true, 60).getFirst().part(), 0.01);
		assertTrue(buffs.placed("Plasmaflux 60s", 30_000));
		assertTrue(buffs.placed("Radiant 20s", 30_000));
		assertFalse(buffs.placed("Crypt Ghoul 60s", 30_000));
		buffs.totem("Remaining: 1m 30s", 30_000);
		buffs.flare(7, "SOS Flare", 30_000);
		List<Buffs.Buff> placed = buffs.list(30_000, false, true, true, 60);
		assertEquals(List.of("Plasmaflux", "Totem of Corruption", "SOS Flare"), placed.stream().map(Buffs.Buff::name).toList());
		assertEquals(1, buffs.list(30_000, false, false, true, 60).size());
		assertTrue(buffs.list(40_000, false, true, true, 60).isEmpty(), "too far away now");
		buffs.effects(List.of(), 41_000);
		assertTrue(buffs.list(41_000, true, true, true, 1e6).isEmpty());
		assertEquals("1:23", Buffs.label(83_000));
		assertEquals("43m", Buffs.label(43 * 60_000));
	}
}
