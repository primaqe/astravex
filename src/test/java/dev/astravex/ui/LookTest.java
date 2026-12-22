package dev.astravex.ui;

import dev.astravex.Style;
import org.junit.jupiter.api.Test;

import java.awt.Color;

import static org.junit.jupiter.api.Assertions.*;

class LookTest {
	@Test
	void linesOfTheScoreboardCanBeHidden() {
		Style.Board board = new Style.Board();
		for (String line : new String[]{"12/23/26 m123AB", "Late Winter 14th", "10:40pm ☽", "⏣ Village", "Purse: 1,000", "Bits: 200", "Objective"}) assertTrue(SideBoard.shown(line, board), line);
		assertFalse(SideBoard.shown("www.hypixel.net", board));
		board.date = board.time = board.place = board.coins = board.bits = false;
		for (String line : new String[]{"12/23/26 m123AB", "Late Winter 14th", "Winter 1st", "10:40pm ☽", " ⏣ Village", "Piggy: 1,000", "Bits: 200"}) assertFalse(SideBoard.shown(line, board), line);
		assertTrue(SideBoard.shown("Slayer Quest", board));
		board.hidden = "objective, , Travel";
		assertFalse(SideBoard.shown("Objective", board));
		assertTrue(SideBoard.shown("Slayer Quest", board));
	}

	@Test
	void shadesKeepTheirHue() {
		assertEquals(0xFF0000, CustomizePage.shaded(0, 0.5));
		assertEquals(0xFFFFFF, CustomizePage.shaded(0.4f, 1));
		assertEquals(0, CustomizePage.shaded(0.4f, 0));
		for (double shade = 0.03; shade <= 0.98; shade += 0.05) {
			int color = CustomizePage.shaded(0.6f, shade);
			assertEquals(0.6f, Color.RGBtoHSB(color >> 16 & 0xFF, color >> 8 & 0xFF, color & 0xFF, null)[0], 0.08f, "at " + shade);
		}
	}
}
