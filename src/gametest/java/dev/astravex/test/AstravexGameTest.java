package dev.astravex.test;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.astravex.ui.MainScreen;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.gui.screens.inventory.ContainerScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.stream.Stream;

/** Plays through the mod in a real client: a fake SkyBlock sidebar and player list, real items, menus, chat and movement. */
@SuppressWarnings("UnstableApiUsage")
public class AstravexGameTest implements FabricClientGameTest {
	private static final String BLADE = "id:\"HYPERION\"";

	@Override
	public void runTest(ClientGameTestContext context) {
		context.getInput().resizeWindow(1280, 720);
		scale(context, 2);
		try (TestSingleplayerContext game = context.worldBuilder().create()) {
			run(game, "scoreboard objectives add sb dummy {text:\"SKYBLOCK\",color:\"yellow\"}");
			run(game, "scoreboard objectives setdisplay sidebar sb");
			sidebar(game, "Purse: 1,000,000", 5);
			tab(context, "Profile: Apple");
			context.waitTicks(25);
			tab(context, "Area: Private Island");
			run(game, "gamemode survival @a");
			run(game, "tp @a 0.5 -60 0.5 0 0");
			context.waitTicks(110);

			// ---- item finder: an ender chest page, a sack and an island chest
			chest(game, "Ender Chest (2/9)", "{Slot:12b,id:\"iron_sword\",count:1,components:{custom_name:{text:\"Heroic Hyperion\",color:\"gold\",italic:false},custom_data:{" + BLADE + "}}},"
					+ "{Slot:13b,id:\"diamond\",count:32,components:{custom_name:{text:\"Enchanted Diamond\",color:\"green\",italic:false},custom_data:{id:\"ENCHANTED_DIAMOND\"}}}");
			openChest(context);
			context.runOnClient(client -> client.player.closeContainer());
			chest(game, "Mining Sack", "{Slot:10b,id:\"diamond\",count:1,components:{custom_name:{text:\"Enchanted Diamond\",color:\"green\",italic:false},lore:[{text:\"\"},{text:\"Stored: 28,183/60.5k\"}]}}");
			openChest(context);
			context.runOnClient(client -> client.player.closeContainer());
			chest(game, null, "{Slot:4b,id:\"diamond_helmet\",count:1,components:{custom_name:{text:\"Diamond Atom Helmet\",italic:false},custom_data:{id:\"OLD_HELMET\"}}}");
			openChest(context);
			context.runOnClient(client -> client.player.closeContainer());
			context.waitTicks(3);

			command(context, "/avx find diamond");
			context.waitForScreen(MainScreen.class);
			context.waitTicks(20);
			shot(context, "items");

			// Enter goes to the first hit: the chest on the island. Step back to see the marker.
			context.getInput().pressKey(GLFW.GLFW_KEY_ENTER);
			context.waitTicks(2);
			check(places(), "ender:2", "sack:Mining Sack", "chest:0,-60,3");
			run(game, "tp @a 0.5 -60 -4.5 25 5");
			context.waitTicks(15);
			shot(context, "chest-marker");
			run(game, "tp @a 0.5 -60 0.5 0 0");
			context.waitTicks(5);
			openChest(context);
			shot(context, "slot-marker");
			context.runOnClient(client -> client.player.closeContainer());

			// ---- ready check
			context.waitTicks(5);
			run(game, "item replace entity @a armor.head with iron_helmet[custom_name=\"Wither Goggles\",custom_data={id:\"WITHER_GOGGLES\"}]");
			run(game, "item replace entity @a armor.chest with iron_chestplate[custom_name=\"Storm's Chestplate\",custom_data={id:\"WISE_WITHER_CHESTPLATE\"}]");
			run(game, "item replace entity @a hotbar.0 with iron_sword[custom_name=\"Hyperion\",custom_data={" + BLADE + "}]");
			tellraw(game, "§aYou summoned your §r§6Golden Dragon§r§a!");
			context.waitTicks(25);
			command(context, "/avx ready");
			context.waitForScreen(MainScreen.class);
			context.waitTicks(10);
			click(context, 1118, 135);
			context.waitTicks(5);
			shot(context, "ready");
			context.setScreen(() -> null);
			JsonObject setup = profile().getAsJsonObject("setups").getAsJsonObject("Dungeons");
			if (!setup.getAsJsonArray("armor").get(0).getAsJsonObject().get("id").getAsString().equals("WITHER_GOGGLES") || setup.getAsJsonArray("items").size() != 1
					|| !setup.get("pet").getAsString().equals("Golden Dragon")) {
				throw new AssertionError("setup: " + setup);
			}
			run(game, "clear @a iron_helmet");
			run(game, "clear @a iron_sword");
			tellraw(game, "§aYou summoned your §r§dRabbit§r§9 ✦§r§a!");
			sidebar(game, " ⏣ The Catacombs (F7)", 4);
			context.waitTicks(30);
			shot(context, "not-ready");

			// ---- money coach: time, purse and goods in a dungeon
			for (int i = 0; i < 4; i++) {
				context.getInput().holdKeyFor(options -> options.keyUp, 5);
				context.waitTicks(20);
			}
			run(game, "scoreboard players reset " + quoted("Purse: 1,000,000") + " sb");
			sidebar(game, "Purse: 1,250,000", 5);
			run(game, "give @a diamond[custom_name=\"Enchanted Diamond\",custom_data={id:\"ENCHANTED_DIAMOND\"}] 64");
			context.waitTicks(30);
			run(game, "scoreboard players reset " + quoted(" ⏣ The Catacombs (F7)") + " sb");
			command(context, "/avx money");
			context.waitForScreen(MainScreen.class);
			context.waitTicks(10);
			context.getInput().setCursorPos(600, 130);
			context.waitTicks(3);
			shot(context, "money");
			context.setScreen(() -> null);
			JsonObject dungeon = profile().getAsJsonArray("sessions").get(0).getAsJsonObject();
			if (!dungeon.get("activity").getAsString().equals("Dungeons F7") || dungeon.getAsJsonObject("sources").get("Coins").getAsDouble() != 250_000
					|| !dungeon.getAsJsonObject("sources").has("Enchanted Diamond")) throw new AssertionError("income was not counted: " + dungeon);

			// ---- trades
			tellraw(game, "[Bazaar] Bought 100x Enchanted Diamond for 100,000 coins!");
			tellraw(game, "You purchased Heroic Hyperion ✪✪✪✪✪ for 900,000,000 coins!");
			tellraw(game, "[Bazaar] Sold 40x Enchanted Diamond for 60,000 coins!");
			context.waitTicks(15);
			shot(context, "sold");
			command(context, "/avx trades");
			context.waitForScreen(MainScreen.class);
			context.waitTicks(10);
			shot(context, "trades");
			// An alert, typed in completely
			click(context, 1180, 46);
			context.getInput().typeChars("booster cookie");
			context.waitTicks(3);
			shot(context, "alert-suggestions");
			context.getInput().pressKey(GLFW.GLFW_KEY_ENTER);
			context.getInput().typeChars("1k");
			context.getInput().pressKey(GLFW.GLFW_KEY_ENTER);
			context.waitTicks(3);
			shot(context, "alerts");
			context.setScreen(() -> null);

			// ---- ghost runs: two runs down a line, the second one slower
			tab(context, "Area: Hub");
			run(game, "tp @a 20.5 -60 0.5 0 0");
			context.waitTicks(30);
			command(context, "/avx ghosts");
			context.waitForScreen(MainScreen.class);
			context.getInput().typeChars("Hub sprint");
			context.getInput().pressKey(GLFW.GLFW_KEY_ENTER);
			run(game, "tp @a 20.5 -60 14.5 0 0");
			context.waitTicks(10);
			command(context, "/avx finish");
			context.waitTicks(5);
			for (int i = 0; i < 2; i++) {
				run(game, "tp @a 20.5 -60 0.5 0 0");
				context.waitTicks(8);
				if (i == 0) shot(context, "ghost-start");
				if (i == 1) {
					context.getInput().holdKeyFor(options -> options.keyUp, 12);
					context.waitTicks(14);
					shot(context, "ghost");
				}
				context.getInput().holdKeyFor(options -> options.keyUp, 75);
				context.waitTicks(5);
			}
			shot(context, "ghost-result");
			command(context, "/avx ghosts");
			context.waitForScreen(MainScreen.class);
			context.waitTicks(5);
			shot(context, "ghosts");
			context.setScreen(() -> null);
			if (shared().getAsJsonArray("courses").get(0).getAsJsonObject().get("runs").getAsInt() != 2) throw new AssertionError("runs were not counted: " + shared().get("courses").toString().substring(0, 200));

			// ---- gear lab: damage numbers appear while recording A
			command(context, "/avx lab");
			context.waitForScreen(MainScreen.class);
			context.waitTicks(5);
			click(context, 1139, 144);
			for (int i = 0; i < 12; i++) {
				run(game, "summon armor_stand 22 -59 18 {Invisible:1b,Marker:1b,CustomNameVisible:1b,CustomName:\"" + (i % 3 == 0 ? "8,4" + (10 + i) : "✧25,1" + (10 + i) + "✧") + "\"}");
				context.waitTicks(4);
			}
			shot(context, "recording");
			command(context, "/avx lab");
			context.waitForScreen(MainScreen.class);
			click(context, 1139, 144);
			context.waitTicks(3);
			shot(context, "lab");
			context.setScreen(() -> null);
			if (shared().getAsJsonObject("labA").getAsJsonArray("hits").size() != 12) throw new AssertionError("hits: " + shared().get("labA"));

			// ---- player size: a slider dragged to the right end, seen in the menu, the world and the inventory
			command(context, "/avx size");
			context.waitForScreen(MainScreen.class);
			context.waitTicks(5);
			shot(context, "size");
			context.getInput().setCursorPos(500, 215);
			context.getInput().holdMouse(GLFW.GLFW_MOUSE_BUTTON_LEFT);
			context.waitTicks(1);
			context.getInput().setCursorPos(1270, 215);
			context.waitTicks(2);
			context.getInput().releaseMouse(GLFW.GLFW_MOUSE_BUTTON_LEFT);
			context.waitTicks(2);
			shot(context, "size-tall");
			context.setScreen(() -> null);
			JsonObject size = shared().getAsJsonObject("settings");
			if (size.get("sizeY").getAsFloat() != 5 || size.get("sizeX").getAsFloat() != 1 || size.get("sizeZ").getAsFloat() != 1) throw new AssertionError("size: " + size);
			context.getInput().pressKey(options -> options.keyInventory);
			context.waitTicks(5);
			shot(context, "size-inventory");
			context.setScreen(() -> null);
			command(context, "/avx size");
			context.waitForScreen(MainScreen.class);
			click(context, 780, 424);
			context.waitTicks(2);
			shot(context, "size-preset");
			context.setScreen(() -> null);
			size = shared().getAsJsonObject("settings");
			if (size.get("sizeX").getAsFloat() != 3 || size.get("sizeY").getAsFloat() != 3 || size.get("sizeZ").getAsFloat() != 3) throw new AssertionError("preset: " + size);
			context.getInput().pressKey(options -> options.keyTogglePerspective);
			context.waitTicks(5);
			shot(context, "size-world");
			context.getInput().pressKey(options -> options.keyTogglePerspective);
			context.getInput().pressKey(options -> options.keyTogglePerspective);

			// ---- the rest of the menu, and other sizes
			command(context, "/avx crafting");
			context.waitForScreen(MainScreen.class);
			context.getInput().typeChars("hyperion");
			context.waitTicks(5);
			shot(context, "crafting-search");
			context.getInput().pressKey(GLFW.GLFW_KEY_ENTER);
			context.waitTicks(3);
			shot(context, "crafting-plan");
			click(context, 1165, 46);
			context.waitTicks(3);
			shot(context, "shopping");
			context.setScreen(() -> null);
			command(context, "/avx settings");
			context.waitForScreen(MainScreen.class);
			context.waitTicks(5);
			shot(context, "settings");
			context.setScreen(() -> null);
			context.getInput().resizeWindow(2560, 1440);
			scale(context, 3);
			command(context, "/avx find diamond");
			context.waitForScreen(MainScreen.class);
			context.getInput().setCursorPos(5, 5);
			context.waitTicks(20);
			shot(context, "items-1440p");
			context.getInput().resizeWindow(1280, 720);
			scale(context, 3);
			context.waitTicks(10);
			shot(context, "large-gui-scale");
			context.setScreen(() -> null);
			command(context, "/avx size");
			context.waitForScreen(MainScreen.class);
			context.waitTicks(5);
			shot(context, "size-large-gui");
			// Another profile must not see these items.
			context.setScreen(() -> null);
			tellraw(game, "§aYou are playing on profile: §eBanana");
			context.waitTicks(5);
			command(context, "/avx find hyperion");
			context.waitForScreen(MainScreen.class);
			context.waitTicks(5);
			shot(context, "other-profile");
		}
	}

	/** The game's own popups would cover the picture. */
	static void shot(ClientGameTestContext context, String name) {
		context.runOnClient(client -> client.gui.toastManager().clear());
		context.waitTicks(1);
		context.takeScreenshot(name);
	}

	static void scale(ClientGameTestContext context, int scale) {
		context.runOnClient(client -> client.options.guiScale().set(scale));
		context.runOnClient(client -> client.resizeGui());
	}

	/** The one player in the list stands for the lines Hypixel shows there. */
	static void tab(ClientGameTestContext context, String text) {
		context.runOnClient(client -> client.player.connection.getPlayerInfo(client.player.getUUID()).setTabListDisplayName(Component.literal(text)));
	}

	static void run(TestSingleplayerContext game, String command) {
		game.getServer().runCommand(command);
	}

	static String quoted(String line) {
		return line.replaceAll("[^A-Za-z0-9]", "_");
	}

	static void sidebar(TestSingleplayerContext game, String line, int score) {
		run(game, "scoreboard players set " + quoted(line) + " sb " + score);
		run(game, "scoreboard players display name " + quoted(line) + " sb \"" + line + "\"");
	}

	private static void chest(TestSingleplayerContext game, String name, String items) {
		run(game, "setblock 0 -60 3 air");
		run(game, "setblock 0 -60 3 chest{" + (name == null ? "" : "CustomName:\"" + name + "\",") + "Items:[" + items + "]}");
	}

	private static void openChest(ClientGameTestContext context) {
		context.waitTicks(4);
		context.getInput().lookAt(new BlockPos(0, -60, 3));
		context.waitTicks(3);
		context.getInput().pressKey(options -> options.keyUse);
		context.waitForScreen(ContainerScreen.class);
		context.waitTicks(25);
	}

	static void command(ClientGameTestContext context, String command) {
		context.getInput().pressKey(options -> options.keyChat);
		context.waitTicks(3);
		context.getInput().typeChars(command);
		context.getInput().pressKey(GLFW.GLFW_KEY_ENTER);
		context.waitTicks(2);
	}

	static void click(ClientGameTestContext context, double x, double y) {
		context.getInput().setCursorPos(x, y);
		context.getInput().pressMouse(GLFW.GLFW_MOUSE_BUTTON_LEFT);
		context.waitTicks(1);
	}

	static void tellraw(TestSingleplayerContext game, String text) {
		run(game, "tellraw @a \"" + text + "\"");
	}

	private static void check(JsonObject places, String... keys) {
		for (String key : keys) {
			if (!places.has(key)) throw new AssertionError(key + " is missing in " + places.keySet());
		}
	}

	private static JsonObject places() {
		return profile().getAsJsonObject("places");
	}

	private static JsonObject profile() {
		return read("Apple.json");
	}

	static JsonObject shared() {
		return read("shared.json");
	}

	private static JsonObject read(String name) {
		// Closing the menu saves; before that the file may be older.
		try (Stream<Path> files = Files.walk(FabricLoader.getInstance().getConfigDir().resolve("astravex"))) {
			Path file = files.filter(path -> path.getFileName().toString().equals(name)).findFirst().orElseThrow();
			JsonElement json = JsonParser.parseString(Files.readString(file));
			return json.getAsJsonObject();
		} catch (IOException e) {
			throw new UncheckedIOException(e);
		}
	}
}
