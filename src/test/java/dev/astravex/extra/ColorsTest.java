package dev.astravex.extra;

import dev.astravex.Style;
import net.minecraft.network.chat.Component;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class ColorsTest {
	@Test
	void armorGivesTheMostStrikingColor() {
		assertNull(ArmorMatch.pick(List.of()));
		int[] colors = ArmorMatch.pick(List.of(new ArmorMatch.Piece(0x202020, 1), new ArmorMatch.Piece(0xE02020, 0.75), new ArmorMatch.Piece(0x2020E0, 0.4)));
		assertEquals(0xE02020, colors[0]);
		assertEquals(0x2020E0, colors[1]);
		int black = ArmorMatch.pick(List.of(new ArmorMatch.Piece(0x050505, 1)))[0];
		assertTrue((black & 0xFF) > 100, "black armor would be invisible as a glow");
	}

	@Test
	void theOldColorsComeBack() {
		Style style = new Style();
		style.trail.color = 0x123456;
		style.trail.rainbow = true;
		int theme = style.theme.preset;
		assertFalse(ArmorMatch.restore(style));
		style.match.trail = style.match.theme = true;
		style.match.hat = false;
		int hat = style.hat.color;
		ArmorMatch.apply(style, new int[]{0xFF0000, 0x00FF00}, 99);
		ArmorMatch.apply(style, new int[]{0x0000FF, 0x00FF00}, 99);
		assertEquals(0x0000FF, style.trail.color);
		assertFalse(style.trail.rainbow);
		assertEquals(99, style.theme.preset);
		assertEquals(hat, style.hat.color);
		assertTrue(ArmorMatch.restore(style));
		assertEquals(0x123456, style.trail.color);
		assertTrue(style.trail.rainbow);
		assertEquals(theme, style.theme.preset);
	}

	@Test
	void onlyTheOwnNameIsPainted() {
		Style.NameTag style = new Style.NameTag();
		style.kind = 1;
		style.icon = 1;
		style.first = 0xFF0000;
		style.second = 0x0000FF;
		Component text = Component.literal("§aParty > Alexander, Alex: hi");
		Component painted = NameTags.apply(text, "Alex", style, 0);
		assertEquals("§aParty > Alexander, ★ Alex§a: hi", painted.getString());
		assertSame(text, NameTags.apply(text, "Steve", style, 0));
		assertEquals(0xFF0000, NameTags.color(style, 0, 0));
		assertEquals(0x0000FF, NameTags.color(style, 0, 0.5), "halfway through it shows the second color");
	}
}
