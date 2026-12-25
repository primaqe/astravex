package dev.astravex.test;

import dev.astravex.extra.Buddy;
import dev.astravex.extra.Extras;
import dev.astravex.mixin.ContainerScreenAccessor;
import dev.astravex.ui.EditScreen;
import dev.astravex.ui.MainScreen;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.CameraType;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.server.level.ParticleStatus;
import org.lwjgl.glfw.GLFW;

import static dev.astravex.test.AstravexGameTest.*;

/** Lights without particles, pets as Hypixel shows them now, missing upgrades, the editor and the helpers beside menus. */
@SuppressWarnings("UnstableApiUsage")
public class HelpersGameTest implements FabricClientGameTest {
	private static void expect(boolean good, String what) {
		if (!good) throw new AssertionError(what);
	}

	private static String item(int slot, String item, String name, String color, String id, String more) {
		return "{Slot:" + slot + "b,id:\"" + item + "\",count:1,components:{custom_name:{text:\"" + name + "\",color:\"" + color + "\",italic:false},custom_data:{id:\"" + id + "\"" + more + "}}}";
	}

	private static void menu(ClientGameTestContext context, TestSingleplayerContext game, String title, String items, String shot) {
		chest(game, title, items);
		openChest(context);
		shot(context, shot);
		context.runOnClient(client -> client.player.closeContainer());
		context.waitTicks(3);
	}

	private static void pet(TestSingleplayerContext game, double x, double z, String name, String color, String head) {
		run(game, "summon armor_stand " + x + " -60 " + z + " {Invisible:1b,NoGravity:1b,Small:1b,Tags:[\"" + color + "\"],equipment:{head:{id:\"" + head + "\",count:1}}}");
		run(game, "summon armor_stand " + x + " -58.7 " + z + " {Invisible:1b,Marker:1b,Tags:[\"" + color + "\"],CustomNameVisible:1b,CustomName:[{text:\"[\",color:\"dark_gray\"},{text:\"Lv100\",color:\"gray\"},{text:\"] \",color:\"dark_gray\"},{text:\"" + name + "\",color:\"" + color + "\"},{text:\" ✦\",color:\"dark_purple\"}]}");
	}

	private static void hover(ClientGameTestContext context, String name) {
		int[] at = context.computeOnClient(client -> {
			var menu = (AbstractContainerScreen<?>) client.gui.screen();
			var slot = menu.getMenu().slots.stream().filter(one -> one.getItem().getHoverName().getString().contains(name)).findFirst().orElseThrow();
			var place = (ContainerScreenAccessor) menu;
			return new int[]{(place.astravex$left() + slot.x + 8) * 2, (place.astravex$top() + slot.y + 8) * 2};
		});
		context.getInput().setCursorPos(at[0], at[1]);
		context.waitTicks(3);
	}

	@Override
	public void runTest(ClientGameTestContext context) {
		context.getInput().resizeWindow(1280, 720);
		scale(context, 2);
		context.runOnClient(client -> client.options.particles().set(ParticleStatus.MINIMAL));
		try (TestSingleplayerContext game = context.worldBuilder().create()) {
			run(game, "gamerule advance_time false");
			run(game, "time set midnight");
			run(game, "scoreboard objectives add sb dummy {text:\"SKYBLOCK\",color:\"yellow\",bold:true}");
			run(game, "scoreboard objectives setdisplay sidebar sb");
			sidebar(game, "Purse: 1,234,567", 5);
			sidebar(game, " ⏣ Village", 6);
			tab(context, "Profile: Lemon");
			run(game, "gamemode survival @a");
			run(game, "tp @a 0.5 -60 0.5 0 0");
			context.waitTicks(140);

			// ---- trails and auras with particles set to minimal
			context.runOnClient(client -> {
				client.options.setCameraType(CameraType.THIRD_PERSON_BACK);
				Extras.style().trail.on = true;
				Extras.style().trail.rainbow = true;
			});
			String[] names = {"trail", "halo", "orbit", "ring"};
			for (int kind = 0; kind < names.length; kind++) {
				int chosen = kind;
				context.runOnClient(client -> Extras.style().trail.kind = chosen);
				if (kind == 0) context.getInput().holdKeyFor(options -> options.keyUp, 16);
				else context.waitTicks(12);
				shot(context, "p-aura-" + names[kind]);
			}
			context.runOnClient(client -> client.options.setCameraType(CameraType.FIRST_PERSON));
			context.runOnClient(client -> Extras.style().trail.kind = 2);
			context.waitTicks(5);
			shot(context, "p-aura-first-1");
			context.waitTicks(12);
			shot(context, "p-aura-first-2");
			context.runOnClient(client -> Extras.style().trail.kind = 3);
			run(game, "tp @a 0.5 -60 0.5 0 55");
			context.waitTicks(5);
			shot(context, "p-aura-first-ring");
			context.runOnClient(client -> Extras.style().trail.on = false);
			run(game, "time set noon");
			run(game, "tp @a 0.5 -60 0.5 0 0");

			// ---- pets: the own one is known by its name, among two others that are closer
			pet(game, 1.7, 3.2, "Golden Dragon", "gold", "dragon_head");
			pet(game, -0.8, 3.2, "Blaze", "red", "zombie_head");
			run(game, "summon zombie 3.5 -60 4 {NoAI:1b,Silent:1b,CustomNameVisible:1b,CustomName:\"[Lv100] Golden Dragon 2,000/2,000❤\"}");
			tellraw(game, "§aYou summoned your §6Golden Dragon§a!");
			context.waitTicks(15);
			expect(context.computeOnClient(client -> dev.astravex.extra.Pets.found()), "the pet was not found");
			shot(context, "p-pet-normal");
			context.runOnClient(client -> {
				Extras.style().pet.size = 2;
				Extras.style().pet.glow = true;
			});
			context.waitTicks(8);
			shot(context, "p-pet-large");
			context.runOnClient(client -> Extras.style().pet.hide = true);
			context.waitTicks(8);
			shot(context, "p-pet-hidden");
			context.runOnClient(client -> Extras.style().pet.hide = false);
			context.runOnClient(client -> Extras.style().buddy.on = true);
			run(game, "kill @e[type=armor_stand]");
			run(game, "kill @e[type=zombie]");
			tellraw(game, "§aYou despawned your §6Golden Dragon§a!");
			context.waitTicks(8);
			expect(!context.computeOnClient(client -> Buddy.there()), "the buddy should have left");
			// A horse is a real one, and its picture comes from the menu.
			chest(game, "Pets", "{Slot:10b,id:\"horn_coral\",count:1,components:{custom_name:{text:\"[Lvl 80] Horse\",italic:false},custom_data:{id:\"PET\"},lore:[{text:\"Click to despawn!\"}]}}");
			openChest(context);
			context.runOnClient(client -> client.player.closeContainer());
			run(game, "setblock 0 -60 3 air");
			run(game, "summon horse 1.7 -60 3.5 {NoAI:1b,Silent:1b,Tame:1b}");
			run(game, "summon armor_stand 1.7 -58.6 3.5 {Invisible:1b,Marker:1b,CustomNameVisible:1b,CustomName:[{text:\"[Lv80] \",color:\"gray\"},{text:\"Horse\",color:\"gold\"}]}");
			context.waitTicks(60);
			expect(context.computeOnClient(client -> dev.astravex.extra.Pets.found()), "the horse was not found");
			expect(context.computeOnClient(client -> Buddy.there()), "no picture of the pet");
			context.runOnClient(client -> client.options.setCameraType(CameraType.THIRD_PERSON_FRONT));
			context.waitTicks(4);
			shot(context, "p-horse");
			context.runOnClient(client -> client.options.setCameraType(CameraType.FIRST_PERSON));
			run(game, "kill @e[type=!player]");

			// ---- what is missing on an item
			run(game, "give @a iron_sword[custom_name={text:\"Heroic Hyperion\",color:\"gold\",italic:false},custom_data={id:\"HYPERION\",uuid:\"abc\",dungeon_item:1,upgrade_level:3,hot_potato_count:10,enchantments:{sharpness:5}}]");
			context.waitTicks(10);
			context.getInput().pressKey(options -> options.keyInventory);
			context.waitTicks(3);
			hover(context, "Hyperion");
			shot(context, "p-hint");
			context.getInput().holdKey(GLFW.GLFW_KEY_LEFT_SHIFT);
			context.waitTicks(3);
			shot(context, "p-missing");
			context.getInput().scroll(-12);
			context.waitTicks(3);
			shot(context, "p-missing-end");
			context.getInput().releaseKey(GLFW.GLFW_KEY_LEFT_SHIFT);
			context.getInput().setCursorPos(5, 5);
			context.setScreen(() -> null);

			// ---- helpers beside their menus
			menu(context, game, "Accessory Bag (1/2)", item(0, "red_dye", "Speed Talisman", "white", "SPEED_TALISMAN", "") + "," + item(1, "blue_dye", "Bat Ring", "blue", "BAT_RING", ""), "p-accessories");
			menu(context, game, "Museum ➜ Combat", "{Slot:10b,id:\"gray_dye\",count:1,components:{custom_name:{text:\"Aspect of the End\",italic:false}}}," + item(11, "iron_sword", "Hyperion", "gold", "HYPERION", ""), "p-museum");
			menu(context, game, "The Forge", "", "p-forge");
			menu(context, game, "Your Skills", "", "p-skills");
			context.runOnClient(client -> Extras.mod().shopping().add("ENCHANTED_DIAMOND", 64));
			menu(context, game, "Bazaar ➜ Mining", "", "p-bazaar");
			menu(context, game, "Large Chest", "", "p-none");
			context.runOnClient(client -> Extras.mod().shopping().sorted().forEach(need -> need.got = need.need));
			sidebar(game, " ⏣ Village", 0);
			run(game, "scoreboard players reset " + quoted(" ⏣ Village") + " sb");
			sidebar(game, " ⏣ Museum", 6);
			context.waitTicks(20);
			shot(context, "p-at-museum");

			// ---- the editor
			command(context, "/avx edit");
			context.waitForScreen(EditScreen.class);
			context.waitTicks(5);
			shot(context, "p-edit");
			// The scoreboard to the lower left, larger.
			context.getInput().setCursorPos(1180, 360);
			context.waitTicks(2);
			context.getInput().holdMouse(GLFW.GLFW_MOUSE_BUTTON_LEFT);
			context.getInput().setCursorPos(400, 500);
			context.waitTicks(2);
			shot(context, "p-edit-drag");
			context.getInput().releaseMouse(GLFW.GLFW_MOUSE_BUTTON_LEFT);
			context.getInput().setCursorPos(130, 250);
			context.waitTicks(2);
			context.getInput().scroll(1);
			context.waitTicks(2);
			shot(context, "p-edit-moved");
			expect(context.computeOnClient(client -> Extras.style().places.containsKey("BOARD") && Extras.style().places.get("CARDS").size == 1.5f), "the editor didn't change the places: " + context.computeOnClient(client -> Extras.style().places.keySet().toString()));
			// The cards are chosen by now: the key switches them off, the button the scoreboard.
			context.getInput().pressKey(GLFW.GLFW_KEY_DELETE);
			context.waitTicks(3);
			shot(context, "p-edit-deleted");
			expect(!context.computeOnClient(client -> Extras.style().cards), "the Delete key didn't switch the cards off");
			click(context, 400, 500);
			context.waitTicks(3);
			shot(context, "p-edit-button");
			expect(context.computeOnClient(client -> Extras.style().board.on), "choosing the scoreboard changed it");
			click(context, 706, 572);
			context.waitTicks(3);
			expect(!context.computeOnClient(client -> Extras.style().board.on), "the button didn't switch the scoreboard off");
			// The switch in the box brings it back.
			click(context, 836, 535);
			context.waitTicks(3);
			shot(context, "p-edit-back");
			expect(context.computeOnClient(client -> Extras.style().board.on), "the switch didn't bring the scoreboard back");
			context.runOnClient(client -> Extras.style().cards = true);
			// Dungeons get an arrangement of their own, everywhere else stays as it is.
			click(context, 640, 490);
			context.waitTicks(3);
			shot(context, "p-edit-list");
			click(context, 638, 348);
			context.waitTicks(3);
			click(context, 400, 500);
			context.waitTicks(2);
			context.getInput().pressKey(GLFW.GLFW_KEY_DELETE);
			context.getInput().setCursorPos(130, 250);
			context.waitTicks(2);
			context.getInput().scroll(-1);
			context.waitTicks(3);
			shot(context, "p-edit-dungeons");
			expect(context.computeOnClient(client -> Extras.style().board.on && Extras.style().hiddenAt.equals(java.util.Set.of("DUNGEONS:BOARD"))), "deleting for dungeons went wrong: " + context.computeOnClient(client -> Extras.style().hiddenAt.toString()));
			expect(context.computeOnClient(client -> Extras.style().places.get("CARDS").size == 1.5f && Extras.style().places.get("DUNGEONS:CARDS").size == 1), "dungeons have no size of their own");
			// Off everywhere and then on in one place only.
			context.runOnClient(client -> Extras.style().cards = false);
			click(context, 836, 535);
			context.waitTicks(2);
			expect(context.computeOnClient(client -> Extras.style().cards && Extras.style().hiddenAt.contains("CARDS") && Extras.style().hiddenAt.contains("HUB:CARDS") && !Extras.style().hiddenAt.contains("DUNGEONS:CARDS")), "the cards came back in other places too");
			click(context, 434, 490);
			context.waitTicks(2);
			for (int i = 0; i < 3; i++) click(context, 434, 490);
			context.waitTicks(2);
			click(context, 130, 250);
			context.waitTicks(2);
			click(context, 836, 535);
			context.waitTicks(2);
			shot(context, "p-edit-everywhere");
			expect(context.computeOnClient(client -> Extras.style().hiddenAt.equals(java.util.Set.of("DUNGEONS:BOARD"))), "the cards are not back everywhere: " + context.computeOnClient(client -> Extras.style().hiddenAt.toString()));
			// The two panels beside menus have their own places and switches.
			click(context, 640, 490);
			context.waitTicks(2);
			click(context, 638, 424);
			context.waitTicks(3);
			shot(context, "p-edit-menus");
			click(context, 846, 490);
			context.waitTicks(3);
			shot(context, "p-edit-reward");
			click(context, 1000, 190);
			context.waitTicks(2);
			context.getInput().pressKey(GLFW.GLFW_KEY_DELETE);
			context.waitTicks(3);
			expect(context.computeOnClient(client -> !Extras.style().chests.on && Extras.style().helpers.on), "the chest profit was not switched off alone");
			context.runOnClient(client -> Extras.style().chests.on = true);
			context.getInput().pressKey(GLFW.GLFW_KEY_ESCAPE);
			context.waitTicks(5);
			shot(context, "p-edited");
			expect(shared().getAsJsonObject("settings").getAsJsonObject("style").getAsJsonObject("places").has("BOARD"), "the places were not saved");
			run(game, "scoreboard players reset " + quoted(" ⏣ Museum") + " sb");
			sidebar(game, " ⏣ The Catacombs (F7)", 6);
			context.waitTicks(30);
			shot(context, "p-dungeon");
			context.getInput().resizeWindow(1920, 1080);
			scale(context, 3);
			context.waitTicks(5);
			command(context, "/avx customize");
			context.waitForScreen(MainScreen.class);
			context.waitTicks(5);
			shot(context, "p-customize");
			context.setScreen(() -> null);
		}
	}
}
