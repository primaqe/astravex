package dev.astravex.test;

import com.google.gson.JsonObject;
import com.mojang.authlib.GameProfile;
import dev.astravex.Style;
import dev.astravex.extra.Extras;
import dev.astravex.ui.Island;
import dev.astravex.ui.MainScreen;
import dev.astravex.ui.WheelScreen;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;

import java.lang.reflect.Field;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;

import static dev.astravex.test.AstravexGameTest.*;

/** Tries everything on the Customize page in a real client. */
@SuppressWarnings("UnstableApiUsage")
public class CustomizeGameTest implements FabricClientGameTest {
	private static void style(ClientGameTestContext context, Consumer<Style> change) {
		context.runOnClient(client -> change.accept(Extras.style()));
	}

	private static void expect(boolean good, String what) {
		if (!good) throw new AssertionError(what);
	}

	/** Puts lines into the player list like Hypixel does, which a world for one player can't have. */
	@SuppressWarnings("unchecked")
	private static void fillList(Minecraft client) {
		try {
			Field field = ClientPacketListener.class.getDeclaredField("listedPlayers");
			field.setAccessible(true);
			Set<PlayerInfo> listed = (Set<PlayerInfo>) field.get(client.player.connection);
			String[] info = {"§b§lInfo", "§3§lServer Info", "Area: Dwarven Mines", " Server: §8mini12A", " Gems: §a0", "", "§6§lForges:", " 1) §6Refined Mithril: §e2h 14m", " 2) §6Golden Plate: §aReady!", " 3) §7EMPTY", "", "§e§lPet:", " §7[Lvl 100] §6Golden Dragon", " §6MAX LEVEL"};
			for (int i = 0; i < 60; i++) {
				PlayerInfo player = new PlayerInfo(new GameProfile(UUID.randomUUID(), "!" + (char) ('A' + i / 20) + "-" + (char) ('a' + i % 20)), false);
				String text = i < 40 ? i % 20 == 0 ? "§a§lPlayers §f(38)" : "§8[§b" + (400 - i * 7) + "§8] §b" + "Adventurer" + i + " §7♲" : i - 40 < info.length ? info[i - 40] : "";
				player.setTabListDisplayName(Component.literal(text));
				listed.add(player);
			}
			client.gui.hud.getTabList().setHeader(Component.literal("§bYou are playing on §e§lMC.HYPIXEL.NET\n"));
			client.gui.hud.getTabList().setFooter(Component.literal("\n§a§lActive Effects\n§7You have a §cGod Potion§7 active! §d23 hours\n\n§aRanks, Boosters & MORE! §c§lSTORE.HYPIXEL.NET"));
		} catch (ReflectiveOperationException e) {
			throw new AssertionError(e);
		}
	}

	@Override
	public void runTest(ClientGameTestContext context) {
		context.getInput().resizeWindow(1280, 720);
		scale(context, 2);
		try (TestSingleplayerContext game = context.worldBuilder().create()) {
			String name = context.computeOnClient(client -> client.player.getGameProfile().name());
			run(game, "scoreboard objectives add sb dummy {text:\"SKYBLOCK\",color:\"yellow\",bold:true}");
			run(game, "scoreboard objectives setdisplay sidebar sb");
			int score = 14;
			for (String line : List.of("§712/23/26 §8m123AB", "§1", "Late Winter 14th", "§710:40pm §b☽", " §7⏣ §bVillage", "§2", "Purse: §61,234,567", "Bits: §b2,400", "§3", "Slayer Quest", "§5Voidgloom Seraph IV", "§e(1,200§7/§c4.8k) Combat XP", "§4", "§ewww.hypixel.net")) {
				sidebar(game, line, score--);
			}
			tab(context, "Profile: Apple");
			run(game, "gamemode survival @a");
			run(game, "effect give @a resistance infinite 5 true");
			run(game, "tp @a 0.5 -60 0.5 0 0");
			String lore = "{text:\"Damage: +260\",color:\"gray\"},{text:\"Ability: Ice Storm RIGHT CLICK\",color:\"gold\"},{text:\"Cooldown: 10s\",color:\"dark_gray\"}" + ",{text:\"A long line about this weapon\",color:\"gray\"}".repeat(38) + ",{text:\"LEGENDARY SWORD\",color:\"gold\",bold:true}";
			run(game, "item replace entity @a hotbar.0 with iron_sword[custom_name={text:\"Heroic Hyperion\",color:\"gold\",italic:false},lore=[" + lore + "],custom_data={id:\"HYPERION\",uuid:\"abc\",rarity_upgrades:1,hot_potato_count:15,enchantments:{ultimate_wise:5}}]");
			run(game, "item replace entity @a armor.chest with leather_chestplate[custom_name=\"Wise Dragon Chestplate\",custom_data={id:\"WISE_DRAGON_CHESTPLATE\",uuid:\"def\"}]");
			context.waitTicks(130);
			shot(context, "c-board");
			style(context, style -> style.hand.on = false);
			context.waitTicks(10);
			shot(context, "c-n1");
			style(context, style -> style.swing.on = false);
			context.waitTicks(10);
			shot(context, "c-n2");
			style(context, style -> style.hand.on = style.swing.on = true);

			// ---- the page: open a feature, drag its slider, change to the live view
			command(context, "/avx customize");
			context.waitForScreen(MainScreen.class);
			context.waitTicks(5);
			shot(context, "c-looks");
			click(context, 500, 188);
			context.waitTicks(10);
			shot(context, "c-hand");
			// "This item", then the size
			click(context, 1150, 252);
			drag(context, 900, 316, 1064, 316);
			expect(context.computeOnClient(client -> Extras.style().hand.own.get("abc").size) > 1.5, "size of the item in hand");
			click(context, 1150, 60);
			context.waitTicks(5);
			shot(context, "c-live");
			style(context, style -> {
				style.hand.own.get("abc").turnZ = 40;
				Style.Skin skin = new Style.Skin();
				skin.item = "LIVID_DAGGER";
				skin.name = "&bMy &dDagger";
				style.skins.items.put("abc", skin);
				Style.Skin chest = new Style.Skin();
				chest.color = 0xFF2299;
				style.skins.items.put("def", chest);
			});
			context.waitTicks(5);
			shot(context, "c-live-skin");
			context.setScreen(() -> null);
			expect(context.computeOnClient(client -> client.player.getMainHandItem().getHoverName().getString()).equals("Heroic Hyperion"), "the item itself was changed");
			context.waitTicks(2);
			context.getInput().pressKey(options -> options.keyHotbarSlots[1]);
			context.waitTicks(3);
			context.getInput().pressKey(options -> options.keyHotbarSlots[0]);
			context.waitTicks(8);
			shot(context, "c-held-name");

			// ---- tooltip: worth, craft cost, and scrolling to the end
			context.getInput().pressKey(options -> options.keyInventory);
			context.waitTicks(3);
			context.getInput().setCursorPos(484, 510);
			context.waitTicks(5);
			shot(context, "c-tooltip");
			context.getInput().scroll(-40);
			context.waitTicks(3);
			shot(context, "c-tooltip-end");
			context.setScreen(() -> null);

			// ---- player list, wheel, island
			context.runOnClient(CustomizeGameTest::fillList);
			context.waitTicks(25);
			context.getInput().holdKey(options -> options.keyPlayerList);
			context.waitTicks(5);
			shot(context, "c-tab");
			context.getInput().releaseKey(options -> options.keyPlayerList);
			context.getInput().holdKey(GLFW.GLFW_KEY_V);
			context.waitForScreen(WheelScreen.class);
			context.getInput().setCursorPos(830, 360);
			context.waitTicks(8);
			shot(context, "c-wheel");
			context.getInput().releaseKey(GLFW.GLFW_KEY_V);
			context.waitTicks(3);
			expect(context.computeOnClient(client -> client.gui.screen() == null), "the wheel stayed open");
			tellraw(game, "§b[MVP§c+§b] Steve§f §ehas invited you to join their party!");
			context.waitTicks(12);
			shot(context, "c-invite");
			context.runOnClient(client -> Island.hide(Island.INVITE));
			context.runOnClient(client -> Island.forge(List.of("Refined Mithril")));
			context.waitTicks(12);
			shot(context, "c-forge");

			// ---- fights: cooldown, numbers, slayer, hits and a kill
			style(context, style -> style.hits.on = true);
			context.waitTicks(20);
			run(game, "title @a actionbar \"-150 Mana (Ice Storm)\"");
			for (int i = 0; i < 6; i++) {
				run(game, "summon armor_stand " + (-1.2 + i * 0.7) + " -58.5 4 {Invisible:1b,Marker:1b,CustomNameVisible:1b,CustomName:\"" + (i % 2 == 0 ? "12," + (410 + i) : "✧2,345,1" + (10 + i) + "✧") + "\"}");
			}
			sidebar(game, "§e(1,200§7/§c4.8k) Combat XP", -5);
			run(game, "scoreboard players reset " + quoted("§e(1,200§7/§c4.8k) Combat XP") + " sb");
			sidebar(game, "§cSlay the boss!", 3);
			tellraw(game, "   §5Enderman Slayer LVL 7 §5- §7Next LVL in §d120,000 XP§7!");
			context.waitTicks(40);
			shot(context, "c-fight");
			expect(shared().get("bestHit") != null, "record");
			run(game, "summon pig 0.5 -60 2.5 {NoAI:1b,Health:3f}");
			run(game, "tp @a 0.5 -60 0.5 0 20");
			run(game, "kill @e[type=armor_stand]");
			context.waitTicks(10);
			context.getInput().pressKey(options -> options.keyAttack);
			context.waitTicks(3);
			shot(context, "c-kill");
			context.waitTicks(30);
			run(game, "summon pig 0.5 -60 2.5 {NoAI:1b,Health:3f}");
			context.waitTicks(5);
			context.getInput().pressKey(options -> options.keyAttack);
			context.waitTicks(3);
			shot(context, "c-streak");
			run(game, "tp @a 0.5 -60 0.5 0 0");
			run(game, "kill @e[type=pig]");

			// ---- pet, trail and the giant camera
			run(game, "summon armor_stand 1.6 -60 3 {Invisible:1b,NoGravity:1b,Small:1b,equipment:{head:{id:\"dragon_head\",count:1}}}");
			run(game, "summon armor_stand 1.6 -58.7 3 {Invisible:1b,Marker:1b,CustomNameVisible:1b,CustomName:[{text:\"[Lv100] \",color:\"gray\"},{text:\"" + name + "'s Golden Dragon\",color:\"gold\"}]}");
			context.waitTicks(15);
			shot(context, "c-pet-normal");
			style(context, style -> {
				style.pet.size = 2.5f;
				style.pet.glow = true;
			});
			context.waitTicks(10);
			shot(context, "c-pet");
			style(context, style -> style.pet.hide = true);
			context.waitTicks(8);
			shot(context, "c-pet-hidden");
			style(context, style -> {
				style.trail.on = true;
				style.trail.kind = 1;
				style.trail.rainbow = true;
			});
			context.getInput().pressKey(options -> options.keyTogglePerspective);
			context.waitTicks(20);
			shot(context, "c-halo");
			context.runOnClient(client -> {
				dev.astravex.Settings settings = Extras.mod().settings();
				settings.sizeX = settings.sizeY = settings.sizeZ = 4;
			});
			style(context, style -> style.trail.kind = 3);
			context.waitTicks(20);
			shot(context, "c-giant");
			context.runOnClient(client -> {
				dev.astravex.Settings settings = Extras.mod().settings();
				settings.sizeX = settings.sizeY = settings.sizeZ = 1;
			});
			context.getInput().pressKey(options -> options.keyTogglePerspective);
			context.getInput().pressKey(options -> options.keyTogglePerspective);

			// ---- world: a violet evening, then thick fog, with an outlined block
			run(game, "setblock 0 -59 3 gold_block");
			style(context, style -> style.sky.on = true);
			context.waitTicks(30);
			shot(context, "c-sky");
			style(context, style -> {
				style.sky.fog = 3;
				style.sky.time = 12;
				style.sky.color = 0x40C0FF;
			});
			context.waitTicks(20);
			shot(context, "c-fog");
			style(context, style -> {
				style.sky.on = false;
				style.saver.on = true;
				style.saver.always = true;
			});
			context.waitTicks(40);
			expect(context.computeOnClient(client -> Extras.saving() && Extras.hideParticles()), "performance mode");
			shot(context, "c-saver");

			// ---- the other tabs, themes and a large interface
			command(context, "/avx customize");
			context.waitForScreen(MainScreen.class);
			click(context, 80 * 2, 60);
			context.waitTicks(2);
			shot(context, "c-page-live");
			click(context, 600, 60);
			context.waitTicks(4);
			click(context, 640, 128);
			context.waitTicks(4);
			style(context, style -> {
				style.theme.preset = 1;
				style.theme.background = 2;
			});
			click(context, 500, 188);
			context.waitTicks(10);
			shot(context, "c-theme-blur");
			context.setScreen(() -> null);
			style(context, style -> style.theme.background = 1);
			command(context, "/avx settings");
			context.waitForScreen(MainScreen.class);
			context.waitTicks(4);
			shot(context, "c-settings-dark");
			context.setScreen(() -> null);
			scale(context, 3);
			command(context, "/avx customize");
			context.waitForScreen(MainScreen.class);
			context.waitTicks(5);
			shot(context, "c-large-gui");
			context.setScreen(() -> null);
			context.waitTicks(2);
			JsonObject saved = shared().getAsJsonObject("settings").getAsJsonObject("style");
			expect(saved.getAsJsonObject("theme").get("preset").getAsInt() == 1 && saved.getAsJsonObject("skins").getAsJsonObject("items").has("abc"), "saved: " + saved);
			expect(shared().get("bestHit").getAsDouble() > 2_000_000, "record hit: " + shared().get("bestHit"));

			// ---- everything off: the game looks like it always did
			style(context, style -> {
				style.board.on = style.island.on = style.slayer.on = style.hand.on = style.skins.on = style.saver.on = style.trail.on = style.damage.on = false;
				style.pet.on = style.view.on = style.tooltips.on = style.ring.on = style.hits.on = style.swing.on = style.wheel.on = style.theme.on = false;
			});
			scale(context, 2);
			context.waitTicks(15);
			shot(context, "c-off");
			context.getInput().pressKey(GLFW.GLFW_KEY_V);
			context.waitTicks(2);
			expect(context.computeOnClient(client -> client.gui.screen() == null), "the wheel opened although it is off");
		}
	}

	private static void drag(ClientGameTestContext context, double x, double y, double toX, double toY) {
		context.getInput().setCursorPos(x, y);
		context.getInput().holdMouse(GLFW.GLFW_MOUSE_BUTTON_LEFT);
		context.waitTicks(1);
		context.getInput().setCursorPos(toX, toY);
		context.waitTicks(2);
		context.getInput().releaseMouse(GLFW.GLFW_MOUSE_BUTTON_LEFT);
		context.waitTicks(1);
	}
}
