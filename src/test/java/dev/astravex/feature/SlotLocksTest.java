package dev.astravex.feature;

import dev.astravex.feature.SlotLocks.Way;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class SlotLocksTest {
	private final SlotLocks locks = new SlotLocks(new SlotLocks.Data());

	private Way way(int slot, int number, boolean shift) {
		return locks.click(slot, number, shift, true, false).way();
	}

	@Test
	void lockedSlotsRefuseEveryClick() {
		assertTrue(locks.toggle(12));
		assertEquals(Way.BLOCK, way(12, -1, false));
		assertEquals(Way.BLOCK, way(12, -1, true));
		assertEquals(Way.BLOCK, way(12, 3, false));
		assertEquals(Way.PASS, way(13, -1, false));
		locks.toggle(3);
		assertEquals(Way.BLOCK, way(13, 3, false), "a number key would take the item out of the hotbar");
		assertEquals(Way.BLOCK, way(-1, 3, false), "also from a chest");
		assertFalse(locks.toggle(12));
		assertEquals(Way.PASS, way(12, -1, false));
		assertFalse(locks.toggle(SlotLocks.MENU));
	}

	@Test
	void shiftClicksExchangeTiedSlots() {
		assertTrue(locks.bind(20, 2));
		assertEquals(new SlotLocks.Answer(Way.SWAP, 20, 2), locks.click(20, -1, true, true, false));
		assertEquals(new SlotLocks.Answer(Way.SWAP, 20, 2), locks.click(2, -1, true, true, false));
		assertEquals(Way.PASS, way(20, -1, false));
		assertEquals(Way.BLOCK, locks.click(20, -1, false, true, true).way());
		assertEquals(Way.PASS, locks.click(20, -1, true, false, false).way(), "binding switched off");
		// The place in the hotbar follows the slot that was used last.
		locks.bind(21, 2);
		assertEquals(21, locks.click(2, -1, true, true, false).slot());
		locks.click(20, -1, true, true, false);
		assertEquals(20, locks.click(2, -1, true, true, false).slot());
	}

	@Test
	void onlyTheHotbarCanBeTied() {
		assertFalse(locks.bind(20, 21));
		assertFalse(locks.bind(1, 2));
		assertFalse(locks.bind(20, SlotLocks.MENU));
		locks.toggle(4);
		assertFalse(locks.bind(20, 4));
	}

	@Test
	void lockingEndsBindings() {
		locks.bind(20, 2);
		locks.bind(21, 2);
		locks.toggle(2);
		assertEquals(-1, locks.bound(20));
		assertEquals(-1, locks.bound(21));
		locks.toggle(2);
		locks.bind(20, 2);
		assertTrue(locks.release(20));
		assertEquals(-1, locks.bound(20));
		assertEquals(-1, locks.bound(2));
		assertEquals(0, locks.count());
	}

	@Test
	void brokenFilesStartEmpty() {
		SlotLocks.Data data = new SlotLocks.Data();
		data.bound = new int[]{99};
		assertEquals(0, new SlotLocks(data).count());
	}
}
