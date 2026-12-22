package dev.astravex.feature;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Compares what the player carries with the setup they saved for a fight. */
public final class ReadyCheck {
	static final int FEW_ARROWS = 300;
	public static final List<String> PIECES = List.of("Helmet", "Chestplate", "Leggings", "Boots");
	public static final List<String> ACTIVITIES = List.of("Dungeons", "Kuudra", "Revenant Horror", "Tarantula Broodfather", "Sven Packmaster",
			"Voidgloom Seraph", "Inferno Demonlord", "Riftstalker Bloodfiend");

	/** Something worn or carried; two items are the same if their ids are. */
	public record Gear(String id, String name) {
	}

	/** @param armor four pieces from helmet to boots, null where nothing is worn
	 * @param items what must be in the inventory */
	public record Setup(List<Gear> armor, List<Gear> items, String pet, boolean potion) {
	}

	/** @param pet null if unknown, empty if none is out
	 * @param potion null if unknown
	 * @param arrows -1 if unknown */
	public record State(List<Gear> armor, Set<String> carried, String pet, Boolean potion, int arrows, boolean usesArrows, int freeSlots) {
	}

	private ReadyCheck() {
	}

	/** @return what is wrong, most important first; empty if everything fits */
	public static List<String> problems(Setup setup, State state) {
		List<String> problems = new ArrayList<>();
		for (int i = 0; i < PIECES.size(); i++) {
			Gear worn = state.armor.get(i);
			Gear wanted = setup == null ? null : setup.armor.get(i);
			if (worn == null && (setup == null || wanted != null)) {
				problems.add(wanted == null ? "No " + PIECES.get(i).toLowerCase(java.util.Locale.ROOT) : "Put on " + wanted.name);
			} else if (wanted != null && !wanted.id.equals(worn.id)) {
				problems.add("Wear " + wanted.name + ", not " + worn.name);
			}
		}
		if (state.pet != null) {
			if (setup != null && setup.pet != null && !setup.pet.isEmpty() && !setup.pet.equals(state.pet)) {
				problems.add(state.pet.isEmpty() ? "Summon your " + setup.pet : "Pet: " + setup.pet + ", not " + state.pet);
			} else if (setup == null && state.pet.isEmpty()) {
				problems.add("No pet summoned");
			}
		}
		if (setup != null) {
			Set<String> named = new HashSet<>();
			for (Gear item : setup.items) {
				if (!state.carried.contains(item.id) && named.add(item.id)) problems.add("Missing: " + item.name);
			}
		}
		if (Boolean.FALSE.equals(state.potion) && (setup == null || setup.potion)) problems.add("No God Potion active");
		if (state.usesArrows && state.arrows >= 0 && state.arrows < FEW_ARROWS) {
			problems.add(state.arrows == 0 ? "Your quiver is empty" : "Only " + state.arrows + " arrows left");
		}
		if (state.freeSlots < 3) problems.add(state.freeSlots == 0 ? "Your inventory is full" : "Only " + state.freeSlots + " free slot" + (state.freeSlots == 1 ? "" : "s"));
		return problems;
	}

	/** @return which fight a menu or place leads to, or null */
	public static String fight(String title, List<String> sidebar) {
		if (title != null) {
			if (title.matches("Catacombs Gate|Start Dungeon\\?|Catacombs - .*|Master Mode - .*|Ready Up")) return "Dungeons";
			if (title.matches("Kuudra - .*|Kuudra Gate.*")) return "Kuudra";
		}
		for (String line : sidebar) {
			if (line.contains("The Catacombs (")) return "Dungeons";
			if (line.contains("Kuudra's Hollow (")) return "Kuudra";
		}
		return slayer(sidebar);
	}

	/** @return the boss of the running slayer quest, or null */
	public static String slayer(List<String> sidebar) {
		for (int i = 0; i + 1 < sidebar.size(); i++) {
			if (!sidebar.get(i).strip().equals("Slayer Quest")) continue;
			for (String boss : ACTIVITIES) {
				if (sidebar.get(i + 1).contains(boss)) return boss;
			}
		}
		return null;
	}

}
