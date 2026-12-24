package dev.astravex;

import dev.astravex.feature.Bestiary;
import dev.astravex.feature.Forge;
import dev.astravex.feature.ItemHistory;
import dev.astravex.feature.ItemIndex;
import dev.astravex.feature.ItemStories;
import dev.astravex.feature.Loans;
import dev.astravex.feature.MoneyCoach;
import dev.astravex.feature.Orders;
import dev.astravex.feature.PriceJumps;
import dev.astravex.feature.ReadyCheck;
import dev.astravex.feature.ShoppingList;
import dev.astravex.feature.Skills;
import dev.astravex.feature.SlotLocks;
import dev.astravex.feature.Trades;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;

/** Everything remembered about one SkyBlock profile. */
public final class ProfileData {
	public Map<String, ItemIndex.Place> places = new TreeMap<>();
	public Map<String, ReadyCheck.Setup> setups = new TreeMap<>();
	public List<Trades.Lot> lots = new ArrayList<>();
	public List<Trades.Sale> sales = new ArrayList<>();
	public List<MoneyCoach.Session> sessions = new ArrayList<>();
	public Map<Integer, Forge.Slot> forges = new TreeMap<>();
	public Map<String, Bestiary.Family> bestiary = new TreeMap<>();
	/** How much of each collection there is. */
	public Map<String, Long> collections = new TreeMap<>();
	/** The collection whose card stays on the screen; null for the one gathered last. */
	public String followedCollection;
	public Map<String, Skills.Skill> skills = new TreeMap<>();
	public Map<String, Integer> skillGoals = new TreeMap<>();
	public Set<String> museum = new TreeSet<>();
	public SlotLocks.Data slots = new SlotLocks.Data();
	/** The Rift has an inventory of its own. */
	public SlotLocks.Data riftSlots = new SlotLocks.Data();
	public List<ItemHistory.Event> history = new ArrayList<>();
	public List<Loans.Loan> loans = new ArrayList<>();
	/** The last trades with other players. */
	public List<Loans.Trade> playerTrades = new ArrayList<>();
	/** By the item's own number. */
	public Map<String, ItemStories.Story> stories = new HashMap<>();
	public List<ShoppingList.Need> shopping = new ArrayList<>();
	public List<Orders.Order> orders = new ArrayList<>();
	public Map<String, PriceJumps.Base> prices = new HashMap<>();
	/** The family whose card stays on the screen; null for the one fought last. */
	public String followed;
}
