package dev.astravex.test;

import dev.astravex.Style;
import dev.astravex.extra.Capes;
import dev.astravex.extra.Extras;
import dev.astravex.ui.MainScreen;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.gui.screens.inventory.ContainerScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import org.lwjgl.glfw.GLFW;

import java.util.List;
import java.util.function.Consumer;

import static dev.astravex.test.AstravexGameTest.*;

/** Slot locks, buff rings, casts and the new pages in a real client. */
@SuppressWarnings("UnstableApiUsage")
public class LocksGameTest implements FabricClientGameTest {
	private static void style(ClientGameTestContext context, Consumer<Style> change) {
		context.runOnClient(client -> change.accept(Extras.style()));
	}

	private static void expect(boolean good, String what) {
		if (!good) throw new AssertionError(what);
	}

	/** Moves the mouse over one of the player's slots in the open inventory. */
	private static void hover(ClientGameTestContext context, int slot) {
		int x = slot < 36 ? 8 + slot % 9 * 18 : 8;
		int y = slot < 9 ? 142 : slot < 36 ? 84 + (slot / 9 - 1) * 18 : 8 + (39 - slot) * 18;
		int[] corner = context.computeOnClient(client -> new int[]{((dev.astravex.mixin.ContainerScreenAccessor) client.gui.screen()).astravex$left(), ((dev.astravex.mixin.ContainerScreenAccessor) client.gui.screen()).astravex$top()});
		context.getInput().setCursorPos((corner[0] + x + 8) * 2, (corner[1] + y + 8) * 2);
		context.waitTicks(2);
	}

	private static String item(ClientGameTestContext context, int slot) {
		return context.computeOnClient(client -> client.player.getInventory().getItem(slot).getHoverName().getString());
	}

	private static void expectItem(ClientGameTestContext context, int slot, String name, String what) {
		String found = item(context, slot);
		expect(found.equals(name), what + ": slot " + slot + " has " + found);
	}

	private static void inventory(ClientGameTestContext context) {
		context.getInput().pressKey(options -> options.keyInventory);
		context.waitForScreen(InventoryScreen.class);
		context.waitTicks(3);
	}

	private static void close(ClientGameTestContext context) {
		context.runOnClient(client -> client.player.closeContainer());
		context.waitTicks(4);
	}

	/** The test's own mouse forgets that shift is held, so the click is made here. */
	private static void shift(ClientGameTestContext context) {
		context.runOnClient(client -> {
			var click = new net.minecraft.client.input.MouseButtonEvent(client.mouseHandler.getScaledXPos(client.getWindow()), client.mouseHandler.getScaledYPos(client.getWindow()),
					new net.minecraft.client.input.MouseButtonInfo(GLFW.GLFW_MOUSE_BUTTON_LEFT, GLFW.GLFW_MOD_SHIFT));
			client.gui.screen().mouseClicked(click, false);
			client.gui.screen().mouseReleased(click);
		});
		context.waitTicks(4);
	}

	private static void shiftClick(ClientGameTestContext context, int slot) {
		hover(context, slot);
		shift(context);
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
			run(game, "item replace entity @a hotbar.0 with diamond_sword[custom_name=\"Hyperion\",custom_data={id:\"HYPERION\"},lore=[\"Ability: Wither Impact  RIGHT CLICK\",\"Mana Cost: 300\"]]");
			run(game, "item replace entity @a hotbar.1 with bow[custom_name=\"Juju\"]");
			run(game, "item replace entity @a hotbar.2 with stick[custom_name=\"Aspect\"]");
			run(game, "item replace entity @a inventory.0 with diamond_pickaxe[custom_name=\"Drill\"]");
			run(game, "item replace entity @a inventory.1 with cobblestone[custom_name=\"Cobble\"] 32");
			run(game, "item replace entity @a armor.legs with diamond_leggings[custom_name=\"Pants\"]");
			context.waitTicks(60);

			// ---- L in the world does nothing
			context.getInput().pressKey(GLFW.GLFW_KEY_L);
			context.waitTicks(3);
			expect(context.computeOnClient(client -> Extras.mod().locks().count()) == 0, "locked without an open inventory");
			context.setScreen(() -> null);

			// ---- lock, and everything that must not work then
			inventory(context);
			hover(context, 0);
			context.getInput().pressKey(GLFW.GLFW_KEY_L);
			context.waitTicks(2);
			hover(context, 10);
			context.getInput().pressKey(GLFW.GLFW_KEY_L);
			context.waitTicks(2);
			hover(context, 37);
			context.getInput().pressKey(GLFW.GLFW_KEY_L);
			context.waitTicks(2);
			expect(context.computeOnClient(client -> Extras.mod().locks().locked(0) && Extras.mod().locks().locked(10) && Extras.mod().locks().locked(37)), "L did not lock");
			shot(context, "k-locked");
			hover(context, 0);
			context.getInput().pressMouse(GLFW.GLFW_MOUSE_BUTTON_LEFT);
			context.waitTicks(3);
			expect(context.computeOnClient(client -> client.player.containerMenu.getCarried().isEmpty()), "picked up a locked item");
			shiftClick(context, 0);
			expectItem(context, 0, "Hyperion", "shift-click");
			shiftClick(context, 37);
			expectItem(context, 37, "Pants", "armor");
			hover(context, 9);
			context.getInput().pressKey(GLFW.GLFW_KEY_1);
			context.waitTicks(3);
			expectItem(context, 0, "Hyperion", "number key");
			hover(context, 10);
			context.getInput().pressKey(GLFW.GLFW_KEY_Q);
			context.waitTicks(3);
			expectItem(context, 10, "Cobble", "Q in the inventory");
			close(context);
			context.getInput().pressKey(GLFW.GLFW_KEY_Q);
			context.waitTicks(4);
			expectItem(context, 0, "Hyperion", "Q in the world");
			// Switching away right before Q is caught as well.
			context.getInput().pressKey(GLFW.GLFW_KEY_2);
			context.waitTicks(10);
			context.getInput().pressKey(GLFW.GLFW_KEY_Q);
			context.waitTicks(4);
			expect(!item(context, 1).equals("Juju"), "an unlocked item can't be dropped");
			run(game, "kill @e[type=item]");
			run(game, "item replace entity @a hotbar.1 with bow[custom_name=\"Juju\"]");
			context.getInput().pressKey(GLFW.GLFW_KEY_1);
			context.waitTicks(3);

			// ---- bind: hold L and move to the hotbar
			inventory(context);
			hover(context, 9);
			context.getInput().holdKey(GLFW.GLFW_KEY_L);
			context.waitTicks(2);
			hover(context, 12);
			shot(context, "k-pair-wrong");
			hover(context, 2);
			shot(context, "k-pair");
			context.getInput().releaseKey(GLFW.GLFW_KEY_L);
			context.waitTicks(2);
			expect(context.computeOnClient(client -> Extras.mod().locks().bound(9) == 2 && Extras.mod().locks().bound(2) == 9 && !Extras.mod().locks().locked(9)), "not bound");
			hover(context, 9);
			shot(context, "k-bound");
			shiftClick(context, 9);
			expectItem(context, 2, "Drill", "swap");
			expectItem(context, 9, "Aspect", "swap");
			shiftClick(context, 2);
			expectItem(context, 2, "Aspect", "swap back");
			expectItem(context, 9, "Drill", "swap back");

			// ---- the recipe book still takes the letter
			context.runOnClient(client -> ((InventoryScreen) client.gui.screen()).children().stream().filter(net.minecraft.client.gui.components.ImageButton.class::isInstance).map(net.minecraft.client.gui.components.ImageButton.class::cast)
					.findFirst().orElseThrow().onPress(new net.minecraft.client.input.KeyEvent(GLFW.GLFW_KEY_ENTER, 0, 0)));
			context.waitTicks(5);
			hover(context, 13);
			int before = context.computeOnClient(client -> Extras.mod().locks().count());
			// The search field lies left of the menu.
			context.getInput().setCursorPos(240, 114);
			context.waitTicks(2);
			context.getInput().pressMouse(GLFW.GLFW_MOUSE_BUTTON_LEFT);
			context.waitTicks(2);
			hover(context, 13);
			context.getInput().pressKey(GLFW.GLFW_KEY_L);
			context.getInput().typeChars("l");
			context.waitTicks(4);
			shot(context, "k-recipes");
			expect(context.computeOnClient(client -> Extras.mod().locks().count()) == before, "writing an l locked a slot");
			close(context);

			// ---- chests: protected, but L changes nothing
			run(game, "setblock 0 -60 2 chest{CustomName:\"Large Chest\"}");
			run(game, "tp @a 0.5 -60 0.5 0 40");
			context.waitTicks(10);
			context.getInput().pressKey(options -> options.keyUse);
			context.waitForScreen(ContainerScreen.class);
			context.waitTicks(20);
			int count = context.computeOnClient(client -> Extras.mod().locks().count());
			int[] corner = context.computeOnClient(client -> new int[]{((dev.astravex.mixin.ContainerScreenAccessor) client.gui.screen()).astravex$left(), ((dev.astravex.mixin.ContainerScreenAccessor) client.gui.screen()).astravex$top()});
			context.getInput().setCursorPos((corner[0] + 8 + 18 + 8) * 2, (corner[1] + 85 + 8) * 2);
			context.waitTicks(3);
			context.getInput().pressKey(GLFW.GLFW_KEY_L);
			context.waitTicks(3);
			expect(context.computeOnClient(client -> Extras.mod().locks().count()) == count, "L worked in a chest");
			shot(context, "k-chest");
			shift(context);
			expectItem(context, 10, "Cobble", "shift-click into a chest");
			style(context, style -> style.menu.on = true);
			context.waitTicks(5);
			shot(context, "k-theme-chest");
			style(context, style -> {
				style.menu.picture = "Lava";
				style.menu.dark = 0.3f;
			});
			close(context);
			run(game, "setblock 0 -60 2 air");
			style(context, style -> style.menu.picture = Capes.menus().getFirst());
			inventory(context);
			hover(context, 9);
			shot(context, "k-theme-inventory");
			close(context);
			style(context, style -> style.menu.on = false);

			// ---- rings and casts
			ProgressGameTest.list(context, List.of("§a§lActive Effects: §r(3)", " §bSmoldering Polarization I§f: 58s", " §bMushed Glowy Tonic I§f: 43m", " §bGod Potion§f: 4d", "", "§e§lSkills:", " Farming 35: §a12.4%", " Mining 17: §a22,922/75k", " Combat 60: §cMAX", " Fishing 21: §a50%"));
			run(game, "summon armor_stand 2.5 -60 4 {Invisible:1b,Marker:1b,CustomNameVisible:1b,CustomName:\"Plasmaflux 42s\"}");
			run(game, "title @a actionbar \"§c4,800/4,800❤     §a927❈ Defense     §b1,900/3,355✎ Mana\"");
			context.waitTicks(110);
			run(game, "data merge entity @e[type=armor_stand,limit=1] {CustomName:\"Plasmaflux 37s\"}");
			for (int i = 0; i < 4; i++) {
				run(game, "title @a actionbar \"§c4,800/4,800❤     §b-150 Mana (§6Wither Impact§b)     §b" + (1700 - i * 150) + "/3,355✎ Mana\"");
				context.waitTicks(10);
			}
			shot(context, "k-gauges");
			run(game, "title @a actionbar \"§c4,800/4,800❤     §3+6.3 Mining (30,000/75,000)     §b100/3,355✎ Mana\"");
			context.waitTicks(10);
			shot(context, "k-gauges-empty");
			run(game, "kill @e[type=armor_stand]");

			// ---- collections, accessories and museum read from their menus
			String[][] menus = {
					{"Farming Collections", "wheat[custom_name=\"Wheat VIII\",lore=[\"Progress to Wheat IX: 60%\",\"          15,100/25k\"]]", "carrot[custom_name=\"Carrot IX\",lore=[\"Progress to Carrot X: 10%\",\"      60,000/100k\"]]"},
					{"Accessory Bag (1/1)", "paper[custom_name={text:\"Speed Talisman\",color:\"white\"},custom_data={id:\"SPEED_TALISMAN\"}]", "paper[custom_name={text:\"Zombie Ring\",color:\"blue\"},custom_data={id:\"ZOMBIE_RING\"}]"},
					{"Museum ➜ Weapons", "stick[custom_name=\"Aspect of the End\",custom_data={id:\"ASPECT_OF_THE_END\"}]", "gray_dye[custom_name=\"Hyperion\"]"}};
			for (String[] menu : menus) {
				run(game, "setblock 0 -60 2 chest{CustomName:\"" + menu[0] + "\"}");
				run(game, "item replace block 0 -60 2 container.10 with " + menu[1]);
				run(game, "item replace block 0 -60 2 container.11 with " + menu[2]);
				context.waitTicks(4);
				context.getInput().pressKey(options -> options.keyUse);
				context.waitForScreen(ContainerScreen.class);
				context.waitTicks(25);
				close(context);
				run(game, "setblock 0 -60 2 air");
				run(game, "kill @e[type=item]");
			}
			expect(context.computeOnClient(client -> Extras.mod().profile().collections.size() == 2 && Extras.mod().profile().skills.size() == 4 && Extras.mod().profile().museum.contains("ASPECT_OF_THE_END") && !Extras.mod().profile().museum.contains("HYPERION")),
					context.computeOnClient(client -> Extras.mod().profile().collections + " " + Extras.mod().profile().skills.keySet() + " " + Extras.mod().profile().museum));
			for (String page : List.of("flips", "collections", "skills", "accessories", "museum")) {
				command(context, "/avx " + page);
				context.waitForScreen(MainScreen.class);
				context.waitTicks(12);
				shot(context, "k-page-" + page);
				if (page.equals("flips")) {
					click(context, 700, 160);
					context.waitTicks(8);
					shot(context, "k-page-flips-2");
				}
				context.setScreen(() -> null);
			}

			// ---- the list of commands is complete, and a click runs one
			for (var node : net.fabricmc.fabric.api.client.command.v2.ClientCommands.getActiveDispatcher().getRoot().getChild("avx").getChildren()) {
				expect(dev.astravex.ui.HelpPage.COMMANDS.stream().anyMatch(entry -> entry.name().equals(node.getName())), "/avx " + node.getName() + " is missing in the help");
			}
			// Hypixel opens the anvil with this one.
			expect(net.fabricmc.fabric.api.client.command.v2.ClientCommands.getActiveDispatcher().getRoot().getChild("av") == null, "/av is taken");
			command(context, "/avx help");
			context.waitForScreen(MainScreen.class);
			context.waitTicks(8);
			shot(context, "k-help");
			context.getInput().setCursorPos(600, 300);
			context.getInput().scroll(-30);
			context.waitTicks(5);
			shot(context, "k-help-end");
			click(context, 600, 432);
			context.waitTicks(8);
			shot(context, "k-help-clicked");
			context.setScreen(() -> null);

			// ---- the search also knows what the player owns
			command(context, "/avx search hyperion");
			context.waitForScreen(MainScreen.class);
			context.waitTicks(5);
			shot(context, "k-search-own");
			context.setScreen(() -> null);

			// ---- everything off
			style(context, style -> {
				style.locks.on = style.buffs.on = style.mana.on = false;
				style.goals.flips = style.goals.collections = style.goals.skills = style.goals.accessories = style.goals.museum = false;
			});
			context.waitTicks(5);
			shot(context, "k-off");
			command(context, "/avx");
			context.waitForScreen(MainScreen.class);
			context.waitTicks(5);
			shot(context, "k-off-menu");
			context.setScreen(() -> null);
			inventory(context);
			shiftClick(context, 0);
			expect(!item(context, 0).equals("Hyperion"), "still locked although it is off");
			shot(context, "k-off-inventory");
			close(context);
		}
	}
}
