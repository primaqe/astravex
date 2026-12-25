package dev.astravex.ui;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class SituationTest {
	@Test
	void placesAreKnownByTheirNames() {
		assertEquals(Situation.DUNGEONS, Situation.of("Catacombs", ""));
		assertEquals(Situation.DUNGEONS, Situation.of("Dungeon Hub", "The Catacombs (F7)"), "the player list is slower");
		assertEquals(Situation.HUB, Situation.of("Dungeon Hub", "Dungeon Hub"));
		assertEquals(Situation.KUUDRA, Situation.of("", "Kuudra's Hollow (T5)"));
		assertEquals(Situation.MINING, Situation.of("Crystal Hollows", "Jungle"));
		assertEquals(Situation.HOME, Situation.of("Private Island", "Your Island"));
		assertEquals(Situation.EVERYWHERE, Situation.of("Somewhere new", ""));
	}

	@Test
	void panelsShrinkOnlyWhereTheyWouldCoverTheMenu() {
		assertEquals(2, Layout.fitting(2, 160, 224), "enough room");
		assertEquals(3, Layout.fitting(4, 160, 144));
		assertEquals(2, Layout.fitting(3, 160, 117));
		assertEquals(2, Layout.fitting(3, 160, 20), "never smaller than half");
	}

	@Test
	void onlyPlacesDiffer() {
		assertFalse(Situation.EVERYWHERE.place() || Situation.MENU.place() || Situation.REWARD.place());
		assertTrue(Situation.DUNGEONS.place());
	}
}
