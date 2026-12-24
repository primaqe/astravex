package dev.astravex.ui;

import org.junit.jupiter.api.Test;

import static dev.astravex.ui.Helpers.Kind.*;
import static org.junit.jupiter.api.Assertions.*;

class HelpersTest {
	@Test
	void everyMenuGetsItsHelper() {
		assertEquals(ACCESSORIES, Helpers.menu("Accessory Bag"));
		assertEquals(ACCESSORIES, Helpers.menu("Accessory Bag (2/3)"));
		assertEquals(MUSEUM, Helpers.menu("Your Museum"));
		assertEquals(MUSEUM, Helpers.menu("Museum ➜ Combat"));
		assertEquals(BESTIARY, Helpers.menu("Bestiary ➜ Hub"));
		assertEquals(COLLECTIONS, Helpers.menu("Mining Collections"));
		assertEquals(SKILLS, Helpers.menu("Your Skills"));
		assertEquals(ORDERS, Helpers.menu("Your Bazaar Orders"));
		assertEquals(SHOPPING, Helpers.menu("Bazaar ➜ Farming"));
		assertEquals(STORAGE, Helpers.menu("Ender Chest (2/9)"));
		assertEquals(FORGE, Helpers.menu("The Forge"));
		assertNull(Helpers.menu("Large Chest"));
		assertNull(Helpers.menu("Obsidian Chest"));
		assertNull(Helpers.menu("Wardrobe (1/2)"));
	}

	@Test
	void placesInTheWorld() {
		assertEquals(MUSEUM, Helpers.world("Museum"));
		assertEquals(ACCESSORIES, Helpers.world("Thaumaturgist"));
		assertNull(Helpers.world(""));
		assertNull(Helpers.world("Village"));
	}
}
