package dev.astravex.feature;

import dev.astravex.Style;
import dev.astravex.game.Catalog;
import dev.astravex.game.Look;
import dev.astravex.game.Market;
import dev.astravex.game.Upgrades;
import net.minecraft.nbt.CompoundTag;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/** The features about what the player owns, buys and sells, and the chat. */
class BelongingsTest {
	private static final ItemHistory.Where CHEST = new ItemHistory.Where(ItemHistory.Way.STORAGE, "Ender Chest 2");
	private static final ItemHistory.Where HUB = new ItemHistory.Where(ItemHistory.Way.WORLD, "Hub");
	private static Upgrades upgrades;
	private static dev.astravex.game.Tables tables;

	@BeforeAll
	static void load() throws IOException {
		try (InputStreamReader reader = new InputStreamReader(BelongingsTest.class.getResourceAsStream("/assets/astravex/upgrades.json"), StandardCharsets.UTF_8)) {
			upgrades = Upgrades.load(reader);
		}
		try (InputStreamReader reader = new InputStreamReader(BelongingsTest.class.getResourceAsStream("/assets/astravex/progress.json"), StandardCharsets.UTF_8)) {
			tables = dev.astravex.game.Tables.load(reader);
		}
	}

	private static Catalog catalog(String... idsAndNames) {
		Catalog catalog = new Catalog();
		for (int i = 0; i < idsAndNames.length; i += 2) catalog.add(new Catalog.Item(idsAndNames[i], idsAndNames[i + 1], 0, 2, new Look("minecraft:paper", null, null, -1, false)));
		return catalog;
	}

	private static Market.Price bazaar(double buy, double sell) {
		return new Market.Price(buy, sell, true);
	}

	private static Market.Price auction(double price) {
		return new Market.Price(price, price, false);
	}

	// ---- items

	@Test
	void historyJoinsWhatBelongsTogether() {
		ItemHistory history = new ItemHistory(new ArrayList<>());
		history.add("COAL", "Coal", 0, null, 5, HUB, 0);
		history.add("COAL", "Coal", 0, null, 7, HUB, 60_000);
		assertEquals(1, history.size());
		assertEquals(12, history.search("coal", 0).getFirst().count);
		history.add("COAL", "Coal", 0, null, -12, HUB, 120_000);
		assertEquals(2, history.size(), "dropping them a minute later is news");
		history.add("HYPERION", "Hyperion", 0, null, 1, CHEST, 200_000);
		history.add("HYPERION", "Hyperion", 0, null, -1, CHEST, 202_000);
		assertEquals(2, history.size(), "taken and put back is nothing");
		history.add("HYPERION", "Hyperion", 0, null, -1, CHEST, 300_000);
		assertEquals("Put into Ender Chest 2", ItemHistory.text(history.search("ender hyp", -1).getFirst()));
		assertTrue(history.search("ender hyp", 1).isEmpty());
		assertEquals("Hyperion", history.search("", 0).getFirst().name, "the newest first");
		for (int i = 0; i < 700; i++) history.add("ITEM" + i, "Item", 0, null, 1, HUB, 400_000);
		assertEquals(ItemHistory.MOST, history.size());
	}

	@Test
	void loansComeFromTradesAndGoWithThem() {
		assertEquals("Technoblade", Loans.partner("You                  Technoblade"));
		assertNull(Loans.partner("Your Bags"));
		assertNull(Loans.partner("Ender Chest (1/9)"));
		Loans loans = new Loans(new ArrayList<>(), new ArrayList<>());
		loans.moved("Alex", "HYPERION", "Hyperion", -1);
		loans.tick("Alex", 1000);
		loans.moved("Alex", "COAL", "Coal", -5);
		loans.moved("Alex", "COAL", "Coal", 5);
		assertTrue(loans.tick(null, 2000).isEmpty());
		assertTrue(loans.trades().isEmpty(), "items may still come back");
		loans.tick(null, 5000);
		assertEquals(1, loans.trades().size());
		assertEquals(1, loans.trades().getFirst().parts.size(), "coal went back");
		loans.note(loans.trades().getFirst(), true, 6000);
		assertTrue(loans.trades().isEmpty());
		assertEquals(1, loans.loans().size());
		assertTrue(loans.loans().getFirst().lent);

		assertEquals("Alex", Loans.joined("Friend > [MVP+] Alex joined."));
		assertEquals("Alex", Loans.joined("Guild > Alex joined."));
		assertNull(Loans.joined("Alex: I joined."));
		assertTrue(Loans.nearby(List.of("[210] [VIP] Alex ♲", "Area: Hub")).contains("Alex"));
		assertEquals(1, loans.remind("alex", 10_000).size());
		assertTrue(loans.remind("Alex", 20_000).isEmpty(), "once an hour is enough");
		assertEquals(1, loans.remind("Alex", 10_000 + 3_600_000).size());

		loans.moved("Alex", "HYPERION", "Hyperion", 1);
		assertEquals(List.of("Hyperion is back from Alex"), loans.tick(null, 9_000_000));
		assertTrue(loans.loans().isEmpty());
	}

	@Test
	void aCancelledTradeIsNoTrade() {
		Loans loans = new Loans(new ArrayList<>(), new ArrayList<>());
		loans.moved("Alex", "HYPERION", "Hyperion", -1);
		loans.tick("Alex", 1000);
		loans.moved("Alex", "HYPERION", "Hyperion", 1);
		loans.tick(null, 9000);
		assertTrue(loans.trades().isEmpty());
	}

	@Test
	void storiesKnowSinceWhen() {
		ItemStories stories = new ItemStories(new HashMap<>());
		CompoundTag tag = new CompoundTag();
		tag.putString("uuid", "a");
		assertTrue(stories.lines(tag, true, ZoneOffset.UTC).isEmpty());
		assertTrue(stories.seen("a", "Hyperion", new ItemHistory.Where(ItemHistory.Way.MENU, "Auction House"), List.of(), 1_700_000_000_000L));
		assertFalse(stories.seen("a", "Hyperion", null, List.of(), 1_800_000_000_000L));
		stories.kill("a");
		assertFalse(stories.kill("b"));
		assertFalse(stories.kill(null));
		List<String[]> lines = stories.lines(tag, true, ZoneOffset.UTC);
		assertEquals("14 Nov 2023, Auction House", lines.get(0)[1]);
		assertEquals("1", lines.get(1)[1]);
		assertEquals(1, stories.lines(tag, false, ZoneOffset.UTC).size());
		stories.seen("c", "Old Sword", null, List.of(), 5);
		tag.putString("uuid", "c");
		assertTrue(stories.lines(tag, true, ZoneOffset.UTC).isEmpty(), "nobody knows since when");
	}

	@Test
	void shoppingTicksItselfOff() {
		ShoppingList list = new ShoppingList(new ArrayList<>());
		list.addAll(new LinkedHashMap<>(Map.of("COAL", 10L)));
		list.add("COAL", 5);
		list.add("IRON", 1);
		assertEquals(2, list.needs().size());
		assertNull(list.got("COAL", 14));
		assertNull(list.got("GOLD", 14));
		assertEquals("COAL", list.got("COAL", 14).id);
		assertEquals(15, list.needs().getFirst().got);
		assertEquals("IRON", list.sorted().getFirst().id);
		assertEquals(1, list.left());
		list.add("COAL", 3);
		assertEquals(3, list.sorted().stream().filter(need -> need.id.equals("COAL")).findFirst().orElseThrow().need, "a new round starts at zero");
		list.tick(list.needs().getFirst());
		list.clearDone();
		assertEquals(1, list.needs().size());
	}

	private static ItemIndex.Place place(String label, Object... idsAndCounts) {
		ItemIndex.Place place = new ItemIndex.Place();
		place.label = label;
		for (int i = 0; i < idsAndCounts.length; i += 2) place.entries.add(new ItemIndex.Entry(i, (String) idsAndCounts[i], (String) idsAndCounts[i], (int) idsAndCounts[i + 1], 0, null));
		return place;
	}

	@Test
	void tidyingFindsSplitStacks() {
		Map<String, ItemIndex.Place> places = new LinkedHashMap<>();
		places.put("ender:1", place("Ender Chest 1", "COAL", 64, "COAL", 10, "SWORD", 1, "FULL", 64));
		places.put("backpack:1", place("Backpack 1", "COAL", 20, "SWORD", 1, "FULL", 64));
		places.put("sack:Mining Sack", place("Mining Sack", "COAL", 9000));
		List<TidyUp.Pile> piles = TidyUp.find(places, entry -> 64);
		assertEquals(1, piles.size(), piles.toString());
		assertEquals(1, piles.getFirst().frees());
		assertEquals(94, piles.getFirst().count());
		assertEquals(10, piles.getFirst().stacks().getFirst().entry().count());
		assertEquals("Ender Chest 1 (2), Backpack 1", piles.getFirst().places());
		assertTrue(TidyUp.find(places, entry -> 1).stream().allMatch(pile -> pile.frees() == 1), "a larger stack than the picture allows is still the size");
	}

	@Test
	void finishingListsWhatIsMissing() {
		Map<String, Market.Price> prices = new HashMap<>(Map.of("RECOMBOBULATOR_3000", bazaar(6e6, 5e6), "HOT_POTATO_BOOK", bazaar(80_000, 70_000), "FUMING_POTATO_BOOK", bazaar(1e6, 9e5),
				"ENCHANTMENT_SHARPNESS_7", bazaar(5e7, 4e7), "ENCHANTMENT_SMITE_7", bazaar(3e6, 2e6), "ENCHANTMENT_ULTIMATE_WISE_5", bazaar(2e6, 1e6), "ENCHANTMENT_ULTIMATE_CHIMERA_5", bazaar(5e8, 4e8), "ESSENCE_WITHER", bazaar(4000, 3000)));
		prices.put("FIRST_MASTER_STAR", auction(2e7));
		Market market = new Market(new Catalog(), prices);
		FinishItem finish = new FinishItem(upgrades, tables, market, new CraftPlanner(Map.of(), market), new Catalog());
		CompoundTag tag = new CompoundTag();
		assertFalse(finish.knows(tag));
		assertTrue(finish.steps(tag).isEmpty());
		tag.putString("id", "HYPERION");
		tag.putInt("hot_potato_count", 12);
		tag.putInt("dungeon_item", 1);
		tag.putInt("upgrade_level", 4);
		CompoundTag enchants = new CompoundTag();
		enchants.putInt("sharpness", 5);
		tag.put("enchantments", enchants);
		assertTrue(finish.knows(tag));
		List<FinishItem.Step> steps = finish.steps(tag);
		List<String> names = steps.stream().map(FinishItem.Step::name).toList();
		assertTrue(names.contains("Recombobulator 3000") && names.contains("3x Fuming Potato Book") && names.contains("Star 5") && !names.contains("Star 4"), names.toString());
		assertTrue(names.stream().noneMatch(name -> name.contains("Hot Potato") || name.contains("Chimera")), names.toString());
		assertTrue(names.stream().anyMatch(name -> name.startsWith("Sharpness")) && names.stream().anyMatch(name -> name.contains("Wise")), names.toString());
		for (int i = 1; i < steps.size(); i++) assertFalse(steps.get(i).cost() < steps.get(i - 1).cost(), "the cheapest first");
		FinishItem.Step star = steps.stream().filter(step -> step.name().equals("Star 5")).findFirst().orElseThrow();
		assertEquals(1500 * 4000, star.cost());
		assertEquals(Map.of("ESSENCE_WITHER", 1500L), star.shopping());
	}

	private static List<String> missing(String id, java.util.function.Consumer<CompoundTag> change) {
		Map<String, Market.Price> prices = new HashMap<>();
		for (String one : List.of("ENCHANTMENT_ENDER_SLAYER_6", "TALISMAN_ENRICHMENT_MAGIC_FIND", "GOBLIN_OMELETTE", "SIL_EX")) prices.put(one, bazaar(5, 4));
		Market market = new Market(catalog("TALISMAN_ENRICHMENT_MAGIC_FIND", "Magic Find Enrichment", "SIL_EX", "Sil-Ex"), prices);
		CompoundTag tag = new CompoundTag();
		tag.putString("id", id);
		change.accept(tag);
		return new FinishItem(upgrades, tables, market, new CraftPlanner(Map.of(), market), catalog("TALISMAN_ENRICHMENT_MAGIC_FIND", "Magic Find Enrichment", "SIL_EX", "Sil-Ex")).steps(tag).stream()
				.flatMap(step -> step.parts().keySet().stream()).toList();
	}

	@Test
	void specialUpgradesOnlyShowWhereTheyFit() {
		List<String> hyperion = missing("HYPERION", tag -> {
			net.minecraft.nbt.ListTag scrolls = new net.minecraft.nbt.ListTag();
			scrolls.add(net.minecraft.nbt.StringTag.valueOf("IMPLOSION_SCROLL"));
			tag.put("ability_scroll", scrolls);
		});
		assertTrue(hyperion.containsAll(List.of("WITHER_SHIELD_SCROLL", "SHADOW_WARP_SCROLL", "BOOK_OF_STATS", "ENDSTONE_IDOL")), hyperion.toString());
		assertFalse(hyperion.contains("IMPLOSION_SCROLL") || hyperion.contains("SIL_EX") || hyperion.contains("TRANSMISSION_TUNER"), hyperion.toString());
		assertTrue(missing("ASPECT_OF_THE_VOID", tag -> tag.putInt("ethermerge", 1)).contains("TRANSMISSION_TUNER"));
		assertFalse(missing("ASPECT_OF_THE_VOID", tag -> tag.putInt("ethermerge", 1)).contains("ETHERWARP_CONDUIT"));
		List<String> drill = missing("DIVAN_DRILL", tag -> tag.putString("drill_part_engine", "amber_polished_drill_engine"));
		assertTrue(drill.containsAll(List.of("SIL_EX", "PERFECTLY_CUT_FUEL_TANK", "GOBLIN_OMELETTE", "POLARVOID_BOOK", "DIVAN_POWDER_COATING")), drill.toString());
		assertFalse(drill.contains("AMBER_POLISHED_DRILL_ENGINE"), drill.toString());
		String artifact = tables.accessories.entrySet().stream().filter(entry -> entry.getValue().t() == 4).findFirst().orElseThrow().getKey();
		assertEquals(java.util.Set.of("RECOMBOBULATOR_3000", "TALISMAN_ENRICHMENT_MAGIC_FIND"), java.util.Set.copyOf(missing(artifact, tag -> {
		})));
	}

	// ---- money

	private static Market market(long time) {
		Catalog catalog = catalog("ENCHANTED_COAL", "Enchanted Coal", "SWORD", "Sword");
		Market.Book book = new Market.Book(List.of(new Market.Order(100, 50), new Market.Order(90, 1000)), List.of(new Market.Order(120, 30), new Market.Order(125, 500)));
		return new Market(catalog, Map.of("ENCHANTED_COAL", bazaar(120, 100), "SWORD", auction(2e6), "ENCHANTMENT_ULTIMATE_WISE_5", bazaar(9, 8), "SHARD_BAT", bazaar(9, 8)), Map.of("ENCHANTED_COAL", book),
				Map.of("ENCHANTED_COAL", new long[]{7 * 1000, 7 * 500}), time);
	}

	@Test
	void namesLeadToTheirMarket() {
		Market market = market(0);
		assertEquals("ENCHANTED_COAL", market.find("§aEnchanted Coal"));
		assertEquals("ENCHANTMENT_ULTIMATE_WISE_5", market.find("Enchanted Book (Wise V)"));
		assertEquals("SHARD_BAT", market.find("Bat Shard"));
		assertEquals("ESSENCE_WITHER", market.find("Wither Essence"));
		assertNull(market.find("Nonsense"));
	}

	@Test
	void ordersKnowWhenTheyAreOutbid() {
		assertTrue(Orders.menu("Your Bazaar Orders"));
		Orders.Order order = Orders.parse("BUY Enchanted Coal", List.of("", "Order amount: 1,000x", "Filled: 250/1k 25%!", "", "Price per unit: 95.0 coins"), 5);
		assertEquals(1000, order.amount);
		assertEquals(250, order.filled);
		assertNull(Orders.parse("Go Back", List.of(), 5));
		Orders orders = new Orders(new ArrayList<>());
		assertTrue(orders.read(List.of(order), market(0)));
		assertFalse(orders.read(List.of(Orders.parse("BUY Enchanted Coal", List.of("Order amount: 1,000x", "Filled: 250/1k 25%!", "Price per unit: 95.0 coins"), 9)), market(0)));
		assertTrue(orders.outbid(market(1000)).isEmpty(), "these prices are older than the order");
		assertEquals(1, orders.outbid(market(100_000)).size());
		assertTrue(orders.outbid(market(200_000)).isEmpty(), "told already");
		assertEquals(100, Orders.better(orders.list().getFirst(), market(0)));
		assertEquals(50, Orders.ahead(orders.list().getFirst(), market(0)));

		assertTrue(orders.chat("[Bazaar] Sell Offer Setup! 100x Enchanted Coal for 11,850 coins.", market(0), 0));
		assertTrue(orders.outbid(market(300_000)).isEmpty(), "120 a piece less the tax is the best offer");
		assertEquals(120, orders.list().get(1).price);
		assertTrue(orders.chat("[Bazaar] Your Sell Offer for 100x Enchanted Coal was filled!", market(0), 0));
		assertTrue(orders.list().get(1).done());
		assertTrue(orders.chat("[Bazaar] Cancelled! Refunded 71,250 coins from cancelling Buy Order!", market(0), 0));
		assertEquals(1, orders.list().size());
		assertFalse(orders.chat("Alex: hello", market(0), 0));
	}

	@Test
	void sellingComparesAllWays() {
		Catalog catalog = catalog("ENCHANTED_COAL", "Enchanted Coal", "SWORD", "Sword");
		List<SellPlan.Offer> ways = SellPlan.ways("ENCHANTED_COAL", 100, market(0), catalog);
		assertEquals(SellPlan.Way.OFFER, ways.getFirst().way());
		assertEquals(119.9 * 100 * 0.9875, ways.getFirst().coins(), 0.01);
		assertEquals(8640, ways.getFirst().seconds());
		assertEquals((50 * 100 + 50 * 90) * 0.9875, ways.get(1).coins(), 0.01, "the first order is too small for all");
		assertTrue(ways.get(1).all());
		assertEquals(SellPlan.Way.NPC, ways.get(2).way());
		assertFalse(SellPlan.ways("ENCHANTED_COAL", 5000, market(0), catalog).stream().filter(way -> way.way() == SellPlan.Way.INSTANT).findFirst().orElseThrow().all());
		assertEquals(2e6 * 0.98, SellPlan.ways("SWORD", 1, market(0), catalog).getFirst().coins(), 0.01);
	}

	@Test
	void priceJumpsHaveToLast() {
		PriceJumps jumps = new PriceJumps(new HashMap<>());
		Map<String, Long> owned = Map.of("A", 10L);
		assertTrue(jumps.update(owned, id -> 1e6, 25, 1e6, 0).isEmpty());
		assertTrue(jumps.update(owned, id -> 2e6, 25, 1e6, 1).isEmpty(), "could be one strange offer");
		assertTrue(jumps.update(owned, id -> 1e6, 25, 1e6, 2).isEmpty());
		assertTrue(jumps.update(owned, id -> 2e6, 25, 1e6, 3).isEmpty());
		assertEquals(100, jumps.update(owned, id -> 2e6, 25, 1e6, 4).getFirst().change());
		assertTrue(jumps.update(owned, id -> 2e6, 25, 1e6, 5).isEmpty(), "once is enough");
		jumps.update(owned, id -> 10, 25, 1e9, 6);
		assertTrue(jumps.update(owned, id -> 10, 25, 1e9, 7).isEmpty(), "not worth a message");
	}

	@Test
	void rewardChestsAreCounted() {
		Map<String, Market.Price> prices = Map.of("ENCHANTED_COAL", bazaar(120, 100), "ESSENCE_WITHER", bazaar(4000, 3000), "ENCHANTED_RED_SAND", bazaar(1000, 900), "CORRUPTED_NETHER_STAR", auction(50_000));
		Market market = new Market(catalog("ENCHANTED_COAL", "Enchanted Coal"), prices);
		RewardChest.Value value = RewardChest.read(List.of("Contents", "Enchanted Coal", "Wither Essence x20", "Something New", "", "Cost", "10,000 Coins", "", "Click to open!"), market);
		assertEquals(60_100, value.loot());
		assertEquals(50_100, value.profit());
		assertEquals(1, value.unknown());
		assertEquals(200_000 + 2 * 1000 + 100_000, RewardChest.read(List.of("Contents", "Enchanted Coal", "", "Cost", "Kuudra Key"), market).cost());
		assertEquals(0, RewardChest.read(List.of("Contents", "Enchanted Coal", "", "Cost", "FREE"), market).cost());
		assertNull(RewardChest.read(List.of("Click to open!"), market));
	}

	@Test
	void rewardChestsKnowWhichItemIsMeant() {
		Map<String, Market.Price> prices = Map.of("STARRED_BONZO_MASK", auction(1_822_222), "BONZO_MASK", auction(640_000), "DYE_NECRON", auction(24_000_000), "PET-SPIRIT-LEGENDARY", auction(4_000_000),
				"PET-SPIRIT-EPIC", auction(2_600_000), "INFINITE_SPIRIT_LEAP", auction(55_000_000), "DUNGEON_CHEST_KEY", bazaar(500_000, 400_000));
		for (boolean fraggedFirst : new boolean[]{true, false}) {
			Market market = new Market(fraggedFirst ? catalog("STARRED_BONZO_MASK", "Bonzo's Mask", "BONZO_MASK", "Bonzo's Mask") : catalog("BONZO_MASK", "Bonzo's Mask", "STARRED_BONZO_MASK", "Bonzo's Mask"), prices);
			assertEquals(640_000, RewardChest.read(List.of("Contents", "Bonzo's Mask", "", "Cost", "FREE"), market).loot());
			assertEquals("STARRED_BONZO_MASK", market.find("⚚ Bonzo's Mask"));
		}
		Market market = new Market(catalog("INFINITE_SPIRIT_LEAP", "InfiniLeap™"), prices);
		assertEquals("INFINITE_SPIRIT_LEAP", market.find("InfiniLeap™"));
		RewardChest.Value value = RewardChest.read(List.of("Contents", "Necron Dye", "[Lvl 1] Spirit", "", "Cost", "1,000,000 Coins", "Dungeon Chest Key"), market);
		assertEquals(26_600_000, value.loot());
		assertEquals(1_500_000, value.cost());
	}

	// ---- chat

	@Test
	void calloutsUseOwnWords() {
		List<String> rules = List.of("", "The Core entrance = &aCore open", "wither key", "a = no");
		assertEquals("§aCore open", Callouts.match("The Core entrance is opening!", rules));
		assertEquals("Alex has obtained Wither Key!", Callouts.match("Alex has obtained Wither Key!", rules));
		assertNull(Callouts.match("a message", rules));
	}

	@Test
	void chatHidesOnlyWhatWasChosen() {
		Style.Chat style = new Style.Chat();
		style.words = "";
		String join = "[MVP+] Alex joined the lobby!";
		assertFalse(ChatFilter.hidden(join, style));
		style.lobby = true;
		assertTrue(ChatFilter.hidden(join, style));
		style.travel = style.bazaar = style.abilities = style.combo = style.ads = true;
		assertTrue(ChatFilter.hidden("[Bazaar] Putting goods in escrow...", style));
		assertTrue(ChatFilter.hidden("Your Implosion hit 3 enemies for 1,234,567.8 damage.", style));
		for (String kept : List.of("[MVP+] Alex: Warping...", "Party > Alex: joined the lobby!", "RARE DROP! Wither Essence", "[Bazaar] Bought 100x Enchanted Coal for 100 coins!", "Friend > Alex joined.", "")) {
			assertFalse(ChatFilter.hidden(kept, style), kept);
		}
		style.words = "free coins, x";
		assertTrue(ChatFilter.hidden("Alex: FREE COINS here", style));
		assertFalse(ChatFilter.hidden("Alex: xylophone", style), "a single letter is no word");
	}
}
