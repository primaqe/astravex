package dev.astravex.ui;

import java.util.List;
import java.util.Set;

/** Where the player is. Each can have its own arrangement of the screen; what is not changed there is as everywhere. */
enum Situation {
	EVERYWHERE("Everywhere"), HUB("Hub", "Hub", "Dungeon Hub"), HOME("Your island", "Private Island"), GARDEN("Garden", "Garden", "The Garden"),
	DUNGEONS("Dungeons", "Catacombs", "The Catacombs"), KUUDRA("Kuudra", "Kuudra", "Kuudra's Hollow"),
	MINING("Mining", "Gold Mine", "Deep Caverns", "Dwarven Mines", "Crystal Hollows", "Mineshaft"),
	COMBAT("Combat", "Spider's Den", "The End", "Crimson Isle"), FORAGING("Foraging", "The Park", "Galatea"), RIFT("The Rift", "The Rift"),
	/** These two are no places but menus. */
	MENU("Beside menus"), REWARD("Reward chests");

	final String title;
	private final Set<String> areas;

	Situation(String title, String... areas) {
		this.title = title;
		this.areas = Set.of(areas);
	}

	boolean menu() {
		return this == MENU || this == REWARD;
	}

	/** @return whether it can differ from everywhere */
	boolean place() {
		return this != EVERYWHERE && !menu();
	}

	/** @param area the island as the player list calls it @param place the part of it the scoreboard names */
	static Situation of(String area, String place) {
		// The scoreboard knows about dungeons first and adds the floor.
		if (place.startsWith("The Catacombs")) return DUNGEONS;
		if (place.startsWith("Kuudra's Hollow")) return KUUDRA;
		return List.of(values()).stream().filter(one -> one.areas.contains(area)).findFirst().orElse(EVERYWHERE);
	}
}
