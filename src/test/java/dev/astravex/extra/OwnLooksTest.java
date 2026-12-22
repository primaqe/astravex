package dev.astravex.extra;

import dev.astravex.Settings;
import dev.astravex.Style;
import org.junit.jupiter.api.Test;

import java.util.Arrays;

import static org.junit.jupiter.api.Assertions.*;

class OwnLooksTest {
	@Test
	void outfitsKeepTheirOwnCopy() {
		Settings settings = new Settings();
		assertFalse(Outfits.wear(settings, 0), "nothing saved yet");
		settings.style.trail.on = true;
		settings.style.cape.wings = "Dragon";
		settings.sizeY = 2;
		Style.Skin skin = new Style.Skin();
		skin.name = "&bMine";
		settings.style.skins.items.put("abc", skin);
		Outfits.save(settings, 0);

		settings.style.trail.on = false;
		settings.style.cape.wings = "None";
		settings.sizeY = 1;
		skin.name = "&cOther";
		assertTrue(Outfits.wear(settings, 0));
		assertTrue(settings.style.trail.on);
		assertEquals("Dragon", settings.style.cape.wings);
		assertEquals(2, settings.sizeY);
		assertEquals("&bMine", settings.style.skins.items.get("abc").name);

		settings.style.cape.wings = "Angel";
		Outfits.wear(settings, 0);
		assertEquals("Dragon", settings.style.cape.wings, "changes after wearing must not reach the saved outfit");
		settings.style.outfits.on = false;
		assertFalse(Outfits.wear(settings, 0));
	}

	@Test
	void picturesAreCutToTheCapeAndNeverTransparent() {
		int[] pixels = new int[400 * 100];
		Arrays.fill(pixels, 0xFF0000FF);
		for (int y = 0; y < 100; y++) Arrays.fill(pixels, y * 400 + 180, y * 400 + 220, 0xFFFF0000);
		Capes.Picture cape = Capes.layout(new Capes.Picture(400, 100, pixels), 0xFFFFFF);
		assertEquals(2 * cape.height(), cape.width());
		int detail = cape.width() / 64;
		assertEquals(0xFFFF0000, cape.pixels()[9 * detail * cape.width() + 6 * detail], "the middle of the picture is in the middle of the cape");
		Capes.Picture empty = Capes.layout(new Capes.Picture(10, 16, new int[160]), 0xFFFFFF);
		assertTrue(Arrays.stream(empty.pixels()).allMatch(pixel -> pixel >>> 24 == 255));
	}

	@Test
	void wingsKeepTheirShape() {
		int[] pixels = new int[200];
		Arrays.fill(pixels, 0xFFFFFFFF);
		Capes.Picture wing = new Capes.Picture(20, 10, pixels).resize(40, 40, false);
		assertEquals(0, wing.pixels()[0] >>> 24);
		assertEquals(255, wing.pixels()[20 * 40 + 20] >>> 24);
	}
}
