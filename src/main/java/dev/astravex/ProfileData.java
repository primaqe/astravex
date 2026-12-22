package dev.astravex;

import dev.astravex.feature.Bestiary;
import dev.astravex.feature.Forge;
import dev.astravex.feature.ItemIndex;
import dev.astravex.feature.MoneyCoach;
import dev.astravex.feature.ReadyCheck;
import dev.astravex.feature.Trades;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/** Everything remembered about one SkyBlock profile. */
public final class ProfileData {
	public Map<String, ItemIndex.Place> places = new TreeMap<>();
	public Map<String, ReadyCheck.Setup> setups = new TreeMap<>();
	public List<Trades.Lot> lots = new ArrayList<>();
	public List<Trades.Sale> sales = new ArrayList<>();
	public List<MoneyCoach.Session> sessions = new ArrayList<>();
	public Map<Integer, Forge.Slot> forges = new TreeMap<>();
	public Map<String, Bestiary.Family> bestiary = new TreeMap<>();
	/** The family whose card stays on the screen; null for the one fought last. */
	public String followed;
}
