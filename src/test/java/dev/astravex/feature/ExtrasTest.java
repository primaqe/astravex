package dev.astravex.feature;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.TagParser;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

import static org.junit.jupiter.api.Assertions.*;

class ExtrasTest {
	private static final List<String> LORE = List.of("Damage: +260", "", "Ability: Wither Impact  RIGHT CLICK", "Teleport 10 blocks ahead", "Mana Cost: 300", "", "Ability: Ice Storm RIGHT CLICK", "Cooldown: 10s");

	private static long time(String text) {
		return Instant.parse(text).toEpochMilli();
	}

	private static Calendar.Event event(String name, long now) {
		return Calendar.next(now).stream().filter(event -> event.name().equals(name)).findFirst().orElseThrow();
	}

	@Test
	void contestsStartEveryHourAtQuarterPastAndDarkAuctionsFiveMinutesBeforeTheHour() {
		for (int hour = 0; hour < 24; hour++) {
			long now = time("2026-12-23T%02d:03:20Z".formatted(hour));
			assertEquals(time("2026-12-23T%02d:15:00Z".formatted(hour)), event("Farming Contest", now).start());
			assertEquals(time("2026-12-23T%02d:55:00Z".formatted(hour)), event("Dark Auction", now).start());
		}
		assertTrue(event("Farming Contest", time("2026-12-23T10:20:00Z")).running(time("2026-12-23T10:20:00Z")));
		assertTrue(event("Dark Auction", time("2026-12-23T10:57:00Z")).running(time("2026-12-23T10:57:00Z")));
		assertEquals(time("2026-12-23T11:55:00Z"), event("Dark Auction", time("2026-12-23T11:00:00Z")).start());
	}

	@Test
	void bigEventsComeOncePerSkyBlockYearAndNeverLieInThePast() {
		for (long now = time("2026-12-01T00:00:00Z"); now < time("2026-12-12T00:00:00Z"); now += 7 * 60_000) {
			for (Calendar.Event event : Calendar.next(now)) {
				assertTrue(event.end() > now, event + " is over");
				assertTrue(event.start() - now <= Calendar.YEAR);
			}
		}
		Calendar.Event spooky = event("Spooky Festival", time("2026-12-01T00:00:00Z"));
		assertEquals(60 * 60_000, spooky.end() - spooky.start());
	}

	@Test
	void cooldownStartsWhenTheAbilityIsUsed() {
		assertEquals(Map.of("Ice Storm", 10), Cooldowns.read(LORE));
		Cooldowns cooldowns = new Cooldowns();
		cooldowns.actionBar("1,200/1,200❤     -150 Mana (Ice Storm)     500/650✎", LORE, 1000);
		assertEquals(10_000, cooldowns.of(LORE, 1000, 0).left(1000));
		// The text stays for a while, which is no new use.
		cooldowns.actionBar("-150 Mana (Ice Storm)", LORE, 2500);
		assertEquals(8500, cooldowns.of(LORE, 2500, 0).left(2500));
		assertEquals(0.5, cooldowns.of(LORE, 6000, 0).done(6000), 1e-9);
		assertNull(cooldowns.of(LORE, 11_001, 0));
		cooldowns.actionBar("", LORE, 12_000);
		cooldowns.actionBar("-150 Mana (Ice Storm)", LORE, 13_000);
		assertEquals(10_000, cooldowns.of(LORE, 13_000, 0).left(13_000));
		// The server's word wins.
		cooldowns.chat("This ability is on cooldown for 4s.", LORE, 14_000);
		assertEquals(4000, cooldowns.of(LORE, 14_000, 0).left(14_000));
		assertNull(cooldowns.of(List.of("Damage: +5"), 14_000, 0));
	}

	@Test
	void slayerBossesAreTimedAndCountedDown() {
		SlayerLog log = new SlayerLog();
		List<String> hunting = List.of("Slayer Quest", "Voidgloom Seraph IV", " (1,200/4.8k) Combat XP");
		List<String> fight = List.of("Slayer Quest", "Voidgloom Seraph IV", "Slay the boss!");
		List<String> slain = List.of("Slayer Quest", "Voidgloom Seraph IV", "Boss slain!");
		log.sidebar(hunting, 0);
		assertTrue(log.active());
		assertEquals(-1, log.fight(0));
		log.sidebar(fight, 1000);
		assertEquals(4000, log.fight(5000));
		log.sidebar(slain, 61_000);
		log.sidebar(hunting, 70_000);
		log.sidebar(fight, 80_000);
		log.sidebar(slain, 100_000);
		assertEquals(20_000, log.last());
		assertEquals(40_000, log.average());
		assertEquals("Voidgloom Seraph IV", log.title());
		log.chat("   Enderman Slayer LVL 7 - Next LVL in 120,250 XP!");
		assertEquals(8, log.nextLevel());
		assertEquals(241, log.bossesLeft());
		log.paid(100_000);
		log.paid(50_000);
		assertEquals(75_000, log.cost());
		// A failed boss is no kill.
		log.sidebar(fight, 200_000);
		log.sidebar(List.of(), 205_000);
		assertEquals(2, log.kills());
		assertFalse(log.active());
		log.sidebar(List.of("Slayer Quest", "Revenant Horror V"), 300_000);
		assertEquals(0, log.kills());
		assertEquals(-1, log.bossesLeft());
	}

	@Test
	void forgeItemsFinishOnce() {
		Map<Integer, Forge.Slot> slots = new TreeMap<>();
		assertTrue(Forge.read(slots, List.of("1) Refined Mithril: 1h 5m", "2) EMPTY", "3) Golden Plate: Ready!"), 0));
		assertEquals(List.of("Golden Plate"), Forge.finished(slots, 0));
		assertFalse(Forge.read(slots, List.of("1) Refined Mithril: 1h 4m", "2) EMPTY", "3) Golden Plate: Ready!"), 60_000));
		assertEquals(List.of(), Forge.finished(slots, 60_000));
		// Somewhere else the list is not shown, but time goes on.
		assertFalse(Forge.read(slots, List.of(), 3_900_000));
		assertEquals(List.of("Refined Mithril"), Forge.finished(slots, 3_900_000));
		assertFalse(Forge.read(slots, List.of("1) Refined Mithril: Ready!"), 4_000_000));
		assertEquals(List.of(), Forge.finished(slots, 4_000_000));
		assertTrue(Forge.read(slots, List.of("1) EMPTY"), 4_100_000));
		assertFalse(slots.containsKey(1));
	}

	@Test
	void upgradesAreFoundInTheItem() throws Exception {
		CompoundTag tag = TagParser.parseCompoundFully("{id:\"HYPERION\",rarity_upgrades:1,hot_potato_count:15,upgrade_level:7,ability_scroll:[\"IMPLOSION_SCROLL\",\"SHADOW_WARP_SCROLL\"],"
				+ "enchantments:{ultimate_wise:5,sharpness:7},gems:{SAPPHIRE_0:\"PERFECT\",COMBAT_0:{uuid:\"x\",quality:\"FINE\"},COMBAT_0_gem:\"JASPER\",unlocked_slots:[\"SAPPHIRE_0\"]}}");
		assertEquals(Map.ofEntries(Map.entry("RECOMBOBULATOR_3000", 1), Map.entry("HOT_POTATO_BOOK", 10), Map.entry("FUMING_POTATO_BOOK", 5), Map.entry("FIRST_MASTER_STAR", 1), Map.entry("SECOND_MASTER_STAR", 1),
				Map.entry("IMPLOSION_SCROLL", 1), Map.entry("SHADOW_WARP_SCROLL", 1), Map.entry("ENCHANTMENT_ULTIMATE_WISE_5", 1), Map.entry("ENCHANTMENT_SHARPNESS_7", 1),
				Map.entry("PERFECT_SAPPHIRE_GEM", 1), Map.entry("FINE_JASPER_GEM", 1)), ItemValue.upgrades(tag));
		assertEquals(Map.of(), ItemValue.upgrades(TagParser.parseCompoundFully("{id:\"ENCHANTED_BOOK\",enchantments:{sharpness:7}}")));
	}
}
