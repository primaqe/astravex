package dev.astravex.test;

import com.google.gson.JsonObject;
import com.mojang.authlib.GameProfile;
import dev.astravex.Style;
import dev.astravex.extra.Extras;
import dev.astravex.ui.MainScreen;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.network.chat.Component;

import java.lang.reflect.Field;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;

import static dev.astravex.test.AstravexGameTest.*;

/** Bestiary, combo, pet card and low health in a real client. */
@SuppressWarnings("UnstableApiUsage")
public class ProgressGameTest implements FabricClientGameTest {
	private static void style(ClientGameTestContext context, Consumer<Style> change) {
		context.runOnClient(client -> change.accept(Extras.style()));
	}

	private static void expect(boolean good, String what) {
		if (!good) throw new AssertionError(what);
	}

	@SuppressWarnings("unchecked")
	private static void list(ClientGameTestContext context, List<String> lines) {
		context.runOnClient(client -> {
			try {
				Field field = ClientPacketListener.class.getDeclaredField("listedPlayers");
				field.setAccessible(true);
				Set<PlayerInfo> listed = (Set<PlayerInfo>) field.get(client.player.connection);
				listed.removeIf(info -> info.getProfile().name().startsWith("!"));
				for (int i = 0; i < lines.size(); i++) {
					PlayerInfo player = new PlayerInfo(new GameProfile(UUID.randomUUID(), "!C-" + (char) ('a' + i)), false);
					player.setTabListDisplayName(Component.literal(lines.get(i)));
					listed.add(player);
				}
			} catch (ReflectiveOperationException e) {
				throw new AssertionError(e);
			}
		});
	}

	@Override
	public void runTest(ClientGameTestContext context) {
		scale(context, 2);
		try (TestSingleplayerContext game = context.worldBuilder().create()) {
			
			run(game, "gamerule advance_time false");
			run(game, "time set noon");
			run(game, "scoreboard objectives add sb dummy {text:\"SKYBLOCK\",color:\"yellow\",bold:true}");
			run(game, "scoreboard objectives setdisplay sidebar sb");
			sidebar(game, "Purse: 1,234,567", 5);
			tab(context, "Profile: Apple");
			run(game, "gamemode survival @a");
			run(game, "effect give @a resistance infinite 5 true");
			run(game, "tp @a 0.5 -60 0.5 0 0");
			run(game, "item replace entity @a hotbar.0 with diamond_sword[custom_name=\"Hyperion\",custom_data={id:\"HYPERION\",uuid:\"abc\"}]");
			run(game, "item replace entity @a armor.legs with diamond_leggings");
			context.waitTicks(60);

			// ---- bestiary menu, then kills that count on from there
			run(game, "setblock 0 -60 2 chest{CustomName:\"Bestiary ➜ Hub\"}");
			String[][] mobs = {{"Crypt Ghoul XIV", "XV", "197/200"}, {"Zombie 7", "8", "1.2k/1.4k"}, {"Wolf II", "III", "9/10"}, {"Lapis Zombie IX", "X", "12/750"}};
			for (int i = 0; i < mobs.length; i++) {
				run(game, "item replace block 0 -60 2 container." + (10 + i) + " with zombie_head[custom_name=\"" + mobs[i][0] + "\",lore=[\"Kills: 5,197\",\"\",\"Progress to Tier " + mobs[i][1] + ": 50%\",\"§2§l§m          §f§l§m          §r §e" + mobs[i][2] + "\"]]");
			}
			run(game, "tp @a 0.5 -60 0.5 0 40");
			context.waitTicks(10);
			context.getInput().pressKey(options -> options.keyUse);
			context.waitTicks(25);
			shot(context, "p-bestiary-menu");
			context.runOnClient(client -> client.player.closeContainer());
			context.waitTicks(5);
			run(game, "setblock 0 -60 2 air");
			run(game, "kill @e[type=item]");
			command(context, "/av bestiary");
			context.waitForScreen(MainScreen.class);
			context.waitTicks(5);
			shot(context, "p-bestiary");
			context.setScreen(() -> null);
			JsonObject families = context.computeOnClient(client -> new com.google.gson.Gson().toJsonTree(Extras.mod().profile().bestiary).getAsJsonObject());
			expect(families.size() == 4 && families.getAsJsonObject("Crypt Ghoul").get("have").getAsInt() == 197, "bestiary: " + families);

			run(game, "tp @a 0.5 -60 0.5 0 20");
			for (int kill = 0; kill < 3; kill++) {
				run(game, "summon husk 0.5 -60 2.5 {NoAI:1b,Health:3f,Silent:1b}");
				run(game, "summon armor_stand 0.5 -58 2.5 {Invisible:1b,Marker:1b,CustomNameVisible:1b,CustomName:\"[Lv30] Crypt Ghoul 2,000/2,000❤\"}");
				context.waitTicks(14);
				context.getInput().pressKey(options -> options.keyAttack);
				context.waitTicks(4);
				if (kill == 1) shot(context, "p-combo-2");
				run(game, "kill @e[type=armor_stand]");
				context.waitTicks(12);
			}
			shot(context, "p-combo-3");
			long left = context.computeOnClient(client -> Extras.mod().profile().bestiary.get("Crypt Ghoul").left());
			expect(left == 0, "kills left: " + left);

			// Many at once, none of them hit by hand: nobody else is here, so they count.
			for (int wave = 0; wave < 3; wave++) {
				for (int i = 0; i < 5; i++) run(game, "summon husk " + (-2 + i) + " -60 6 {NoAI:1b,Silent:1b}");
				context.waitTicks(5);
				context.getInput().pressKey(options -> options.keyAttack);
				run(game, "kill @e[type=husk]");
				context.waitTicks(6);
			}
			shot(context, "p-combo-high");

			// ---- pet card and low health
			for (int i = 0; i < 4; i++) {
				list(context, List.of("§e§lPet:", " §7[Lvl 67] §6T-Rex", " §e" + (33_900 + i * 2500) + "§6/§e179.7k XP §6(18.9%)"));
				context.waitTicks(115);
			}
			run(game, "title @a actionbar \"§c900/4,800❤     §a927❈ Defense     §b525/1,355✎ Mana\"");
			context.waitTicks(10);
			shot(context, "p-health");

			// ---- everything off
			style(context, style -> style.vignette.on = style.combo.on = style.petCard.on = style.bestiary.on = false);
			run(game, "title @a actionbar \"§c900/4,800❤     §a927❈ Defense     §b525/1,355✎ Mana\"");
			context.waitTicks(10);
			shot(context, "p-off");
		}
	}
}
