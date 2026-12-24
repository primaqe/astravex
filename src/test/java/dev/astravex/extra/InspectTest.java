package dev.astravex.extra;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class InspectTest {
	@Test
	void theKnifeStartsAndEndsInTheHand() {
		Inspect.Pose start = Inspect.at(0.0001);
		Inspect.Pose end = Inspect.at(Inspect.LENGTH - 0.0001);
		assertEquals(0, start.y(), 0.01);
		assertEquals(0, end.y(), 0.01);
		assertEquals(0, Math.IEEEremainder(end.flip(), 360), 1, "a whole number of turns");
		assertEquals(0, end.turn(), 1);
	}

	@Test
	void itNeverJumps() {
		double step = 1 / 240.0;
		for (double time = step; time < Inspect.LENGTH; time += step) {
			Inspect.Pose a = Inspect.at(time - step);
			Inspect.Pose b = Inspect.at(time);
			assertTrue(Math.hypot(a.x() - b.x(), Math.hypot(a.y() - b.y(), a.z() - b.z())) < 0.035, "jumps at " + time);
			assertTrue(Math.abs(a.flip() - b.flip()) < 20 && Math.abs(a.turn() - b.turn()) < 20, "turns too fast at " + time);
		}
	}

	@Test
	void petTagsOfToday() {
		assertEquals("Golden Dragon", Pets.pet("[Lv100] Golden Dragon", "Me"));
		assertEquals("Golden Dragon", Pets.pet("[Lv100] Golden Dragon ✦", "Me"));
		assertEquals("Bee", Pets.pet("[Lv7] Me's Bee", "Me"));
		assertNull(Pets.pet("[Lv7] Other's Bee", "Me"));
		assertNull(Pets.pet("[Lv30] Crypt Ghoul 2,000/2,000❤", "Me"));
		assertNull(Pets.pet("[Lv200] Zealot 13k❤", "Me"));
		assertNull(Pets.pet("Bee", "Me"));
		assertTrue(Pets.same("Golden Dragon", null) && Pets.same("Golden Dragon", "Golden Dragon ✦"));
		assertFalse(Pets.same("Bee", "Golden Dragon"));
	}
}
