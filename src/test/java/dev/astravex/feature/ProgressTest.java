package dev.astravex.feature;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.TreeMap;

import static org.junit.jupiter.api.Assertions.*;

class ProgressTest {
	@Test
	void fastKillsClimbTheRanksAndAPauseEndsIt() {
		Combo combo = new Combo();
		long now = 1_000_000;
		assertFalse(combo.active(now));
		assertTrue(combo.kill(now));
		assertEquals("D", Combo.RANKS.get(combo.rank(now)));
		for (int i = 0; i < 12; i++) combo.kill(now += 400);
		assertEquals("S", Combo.RANKS.get(combo.rank(now)));
		assertEquals(13, combo.kills());
		assertTrue(combo.progress(now) <= 1);
		assertEquals("S", Combo.RANKS.get(combo.rank(now + 2000)), "short breaks cost nothing");
		assertTrue(combo.rank(now + 6000) < 4);
		assertFalse(combo.active(now + 60_000));
		assertEquals(0, combo.kills());
		assertEquals(13, combo.best());
	}

	@Test
	void slowKillsStayLow() {
		Combo combo = new Combo();
		long now = 1_000_000;
		for (int i = 0; i < 20; i++) combo.kill(now += 5000);
		assertTrue(combo.rank(now) <= 1);
	}

	@Test
	void healthComesFromTheTextAndFallsBackToTheHearts() {
		Health health = new Health();
		assertEquals(0.5, health.part(0.5, 100_000));
		health.actionBar("1,200/4,800❤     927❈ Defense", 100_000);
		assertEquals(0.25, health.part(1, 101_000));
		assertEquals(0.9, health.part(0.9, 110_000), "old text no longer counts");
		health.actionBar("6,171/4,422❤", 120_000);
		assertEquals(1, health.part(0.1, 120_000));
	}

	@Test
	void petShowsWhatIsLeftHowFastAndWhatCandyCosts() {
		PetXp pet = new PetXp();
		pet.read(List.of("[Lvl 67] [122✦] T-Rex ✦", "33,900/179.7k XP (18.9%)"), 1000);
		assertTrue(pet.active());
		assertEquals("T-Rex", pet.name());
		assertEquals(67, pet.level());
		assertEquals(145_800, pet.left(), 1);
		assertEquals(-1, pet.perHour(1000));
		for (int i = 1; i <= 6; i++) pet.read(List.of("[Lvl 67] T-Rex", (33_900 + i * 1000) + "/179.7k XP"), 1000 + i * 10_000);
		assertEquals(360_000, pet.perHour(61_000), 1);
		assertEquals(-1, pet.perHour(400_000), "an old speed says nothing");
		Map<String, Double> prices = Map.of("GREAT_CARROT_CANDY", 1e6, "SUPERB_CARROT_CANDY", 3e6);
		assertEquals(new PetXp.Offer("GREAT_CARROT_CANDY", 1, 1e6), pet.candy(id -> prices.getOrDefault(id, 0.0)));
		assertNull(pet.candy(id -> 0));
		pet.read(List.of("[Lvl 100] T-Rex", "MAX LEVEL"), 70_000);
		assertFalse(pet.active());
		pet.read(List.of("No pet selected"), 80_000);
		assertFalse(pet.active());
	}

	@Test
	void petLevelUpCountsBothSides() {
		PetXp pet = new PetXp();
		pet.read(List.of("[Lvl 5] Bee", "900/1,000 XP (90%)"), 0);
		pet.read(List.of("[Lvl 6] Bee", "100/1,200 XP (8%)"), 20_000);
		pet.read(List.of("[Lvl 6] Bee", "300/1,200 XP (25%)"), 40_000);
		assertEquals(400 * 90, pet.perHour(40_000), 1);
	}

	@Test
	void bestiaryReadsMenusAndCountsOn() {
		Map<String, Bestiary.Family> families = new TreeMap<>();
		assertEquals("The Catacombs", Bestiary.place("(1/2) Bestiary ➜ The Catacombs"));
		assertEquals("Spooky", Bestiary.place("Fishing ➜ Spooky"));
		assertNull(Bestiary.place("Ender Chest (1/9)"));
		assertTrue(Bestiary.read(families, "Crypts", "Crypt Ghoul XIV", List.of("Kills: 1,234", "", "Progress to Tier XV: 57.1%", "                    198/200", "")));
		assertFalse(Bestiary.read(families, "Crypts", "Crypt Ghoul XIV", List.of("Progress to Tier XV: 57.1%", "198/200")));
		assertTrue(Bestiary.read(families, "The End", "Zealot 3", List.of("Progress to Tier 4: 10%", "1.2k/12k")));
		assertFalse(Bestiary.read(families, "The End", "Locked", List.of("You haven't unlocked this Family yet!")));
		Bestiary.Family ghoul = families.get("Crypt Ghoul");
		assertEquals(15, ghoul.tier);
		assertEquals(2, ghoul.left());
		assertEquals(List.of("Crypt Ghoul", "Zealot"), Bestiary.nearest(families, null).stream().map(family -> family.name).toList());

		assertEquals("Crypt Ghoul", Bestiary.mob("[Lv30]  Crypt Ghoul 2,000/2,000❤"));
		assertNull(Bestiary.mob("12,345"));
		assertSame(ghoul, Bestiary.kill(families, "Golden Crypt Ghoul"));
		assertSame(ghoul, Bestiary.kill(families, "crypt ghoul"));
		assertEquals(0, ghoul.left());
		assertNull(Bestiary.kill(families, "Zealots Friend"));
		assertEquals("Zealot", Bestiary.nearest(families, null).getFirst().name, "finished ones go last");

		// The rounded number of the menu must not undo what was counted.
		Bestiary.kill(families, "Zealot");
		assertFalse(Bestiary.read(families, "The End", "Zealot 3", List.of("Progress to Tier 4: 10%", "1.2k/12k")));
		assertEquals(1201, families.get("Zealot").have);
		assertTrue(Bestiary.read(families, "The End", "Zealot 25", List.of("Overall Progress: 100% (MAX!)", "12k/12k")));
		assertFalse(families.containsKey("Zealot"));
	}

	@Test
	void tiersAreWrittenBothWays() {
		assertEquals(14, Bestiary.number("XIV"));
		assertEquals(9, Bestiary.number("IX"));
		assertEquals(41, Bestiary.number("XLI"));
		assertEquals(23, Bestiary.number("23"));
	}
}
