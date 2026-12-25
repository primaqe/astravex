package dev.astravex.test;

import com.google.gson.JsonObject;
import dev.astravex.extra.Extras;
import dev.astravex.ui.MainScreen;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import org.lwjgl.glfw.GLFW;

import static dev.astravex.test.AstravexGameTest.*;

/** History, loans, shopping, orders, reward chests and item stories in a real client. */
@SuppressWarnings("UnstableApiUsage")
public class BelongingsGameTest implements FabricClientGameTest {
	static void expect(boolean good, String what) {
		if (!good) throw new AssertionError(what);
	}

	static void page(ClientGameTestContext context, String command, String shot) {
		context.setScreen(() -> null);
		command(context, "/avx " + command);
		context.waitForScreen(MainScreen.class);
		context.waitTicks(6);
		shot(context, shot);
	}

	private static String item(int slot, String item, int count, String name, String id, String more) {
		return "{Slot:" + slot + "b,id:\"" + item + "\",count:" + count + ",components:{custom_name:{text:\"" + name + "\",color:\"gold\",italic:false},custom_data:{id:\"" + id + "\"" + more + "}}}";
	}

	private static String lore(int slot, String item, String name, String... lore) {
		StringBuilder lines = new StringBuilder();
		for (String line : lore) lines.append(lines.isEmpty() ? "" : ",").append("{text:\"").append(line).append("\"}");
		return "{Slot:" + slot + "b,id:\"" + item + "\",count:1,components:{custom_name:{text:\"" + name + "\",italic:false},lore:[" + lines + "]}}";
	}

	@Override
	public void runTest(ClientGameTestContext context) {
		context.getInput().resizeWindow(1280, 720);
		scale(context, 2);
		try (TestSingleplayerContext game = context.worldBuilder().create()) {
			run(game, "scoreboard objectives add sb dummy {text:\"SKYBLOCK\",color:\"yellow\"}");
			run(game, "scoreboard objectives setdisplay sidebar sb");
			sidebar(game, "Purse: 1,000,000", 5);
			tab(context, "Profile: Kiwi");
			context.waitTicks(25);
			tab(context, "Area: Private Island");
			run(game, "gamemode survival @a");
			run(game, "tp @a 0.5 -60 0.5 0 0");
			context.waitTicks(130);
			context.runOnClient(client -> Extras.style().chat.on = true);

			// ---- history, tidy-up: take something out of the ender chest
			chest(game, "Ender Chest (2/9)", item(12, "iron_sword", 1, "Heroic Hyperion", "HYPERION", ",uuid:\"abc\",timestamp:1700000000000L,dungeon_item:1,upgrade_level:3,hot_potato_count:10,enchantments:{sharpness:5}") + ","
					+ item(13, "diamond", 32, "Enchanted Diamond", "ENCHANTED_DIAMOND", "") + "," + item(20, "diamond", 9, "Enchanted Diamond", "ENCHANTED_DIAMOND", ""));
			openChest(context);
			context.runOnClient(client -> client.gameMode.handleContainerInput(client.player.containerMenu.containerId, 12, 0, net.minecraft.world.inventory.ContainerInput.QUICK_MOVE, client.player));
			context.waitTicks(10);
			context.runOnClient(client -> client.player.closeContainer());
			context.waitTicks(15);
			run(game, "give @a coal[custom_name=\"Enchanted Coal\",custom_data={id:\"ENCHANTED_COAL\"}] 20");
			context.waitTicks(15);
			page(context, "history", "b-history");
			page(context, "tidy", "b-tidy");
			page(context, "upgrades", "b-finish");
			JsonObject profile = profile("Kiwi");
			expect(profile.getAsJsonArray("history").size() == 2, "history: " + profile.get("history"));
			expect(profile.getAsJsonArray("history").get(0).getAsJsonObject().get("where").getAsString().contains("Ender Chest"), "history: " + profile.get("history"));

			// ---- a trade, then lending out of it
			context.setScreen(() -> null);
			chest(game, "You                  Alex", "");
			openChest(context);
			context.runOnClient(client -> {
				int from = client.player.containerMenu.slots.stream().filter(slot -> slot.container == client.player.getInventory() && slot.getItem().getHoverName().getString().equals("Enchanted Coal")).findFirst().orElseThrow().index;
				client.gameMode.handleContainerInput(client.player.containerMenu.containerId, from, 0, net.minecraft.world.inventory.ContainerInput.QUICK_MOVE, client.player);
			});
			context.waitTicks(20);
			context.runOnClient(client -> client.player.closeContainer());
			context.waitTicks(60);
			page(context, "loans", "b-loans");
			context.getInput().typeChars("Steve");
			context.getInput().pressKey(GLFW.GLFW_KEY_TAB);
			context.getInput().typeChars("Aspect of the End");
			context.waitTicks(3);
			shot(context, "b-loans-typed");
			context.runOnClient(client -> Extras.mod().loans().note(Extras.mod().loans().trades().getFirst(), true, System.currentTimeMillis()));
			context.runOnClient(client -> Extras.mod().loans().add("Steve", "ASPECT_OF_THE_END", "Aspect of the End", 1, false, System.currentTimeMillis()));
			page(context, "loans", "b-loans-open");
			context.setScreen(() -> null);
			tellraw(game, "Friend > Alex joined.");
			context.waitTicks(12);
			shot(context, "b-reminder");

			// ---- the shopping list on the screen
			context.runOnClient(client -> {
				Extras.mod().shopping().add("ENCHANTED_DIAMOND", 64);
				Extras.mod().shopping().add("ENCHANTED_COAL", 20);
				Extras.mod().shopping().add("WITHER_BLOOD", 1);
			});
			run(game, "give @a coal[custom_name=\"Enchanted Coal\",custom_data={id:\"ENCHANTED_COAL\"}] 20");
			run(game, "give @a diamond[custom_name=\"Enchanted Diamond\",custom_data={id:\"ENCHANTED_DIAMOND\"}] 12");
			context.waitTicks(20);
			shot(context, "b-card");
			expect(context.computeOnClient(client -> Extras.mod().shopping().left()) == 2, "coal should be ticked off");
			page(context, "shopping", "b-shopping");
			context.getInput().typeChars("enchanted iron");
			context.waitTicks(3);
			shot(context, "b-shopping-add");
			page(context, "crafting", "b-crafting");

			// ---- orders and selling
			context.setScreen(() -> null);
			chest(game, "Your Bazaar Orders", lore(10, "coal", "BUY Enchanted Coal", "Worth 1k coins", "", "Order amount: 1,000x", "Filled: 250/1k 25%!", "", "Price per unit: 1.0 coins")
					+ "," + lore(11, "diamond", "SELL Enchanted Diamond", "Worth 64k coins", "", "Offer amount: 640x", "Filled: 640/640 100%!", "", "Price per unit: 1,300.0 coins"));
			openChest(context);
			context.runOnClient(client -> client.player.closeContainer());
			page(context, "orders", "b-orders");
			expect(context.computeOnClient(client -> Extras.mod().orders().list().size()) == 2, "orders were not read");
			page(context, "sell", "b-sell");
			context.getInput().setCursorPos(700, 233);
			context.waitTicks(3);
			shot(context, "b-sell-tooltip");
			context.getInput().setCursorPos(5, 5);

			// ---- reward chests: one that is open, and a list of them
			context.setScreen(() -> null);
			chest(game, "Obsidian Chest", lore(13, "chest", "Open Reward Chest", "Contents", "Enchanted Book (Rejuvenate III)", "Wither Essence x80", "Undead Essence x100", "Recombobulator 3000", "Strange Thing", "", "Cost", "1,000,000 Coins"));
			openChest(context);
			shot(context, "b-chest");
			// The item's text goes above the panel, also where there is little room.
			context.getInput().setCursorPos(640, 280);
			context.waitTicks(3);
			shot(context, "b-chest-hover");
			context.runOnClient(client -> client.player.closeContainer());
			AstravexGameTest.scale(context, 3);
			context.getInput().setCursorPos(5, 5);
			openChest(context);
			shot(context, "b-chest-narrow");
			context.getInput().setCursorPos(639, 240);
			context.waitTicks(3);
			shot(context, "b-chest-narrow-hover");
			context.getInput().setCursorPos(5, 5);
			// Even when the player puts it right on the chest.
			context.runOnClient(client -> {
				dev.astravex.Style.Spot spot = new dev.astravex.Style.Spot();
				spot.x = 0.5;
				spot.y = 0.4;
				Extras.style().places.put("CHEST", spot);
			});
			context.waitTicks(3);
			shot(context, "b-chest-under");
			context.runOnClient(client -> Extras.style().places.remove("CHEST"));
			AstravexGameTest.scale(context, 2);
			context.runOnClient(client -> client.player.closeContainer());
			chest(game, "Catacombs - Floor VII", lore(10, "chest", "Wood Chest", "Contents", "Undead Essence x20", "", "Cost", "FREE") + "," + lore(11, "chest", "Obsidian Chest", "Contents", "Recombobulator 3000", "", "Cost", "1,000,000 Coins")
					+ "," + lore(12, "chest", "Bedrock Chest", "Contents", "Undead Essence x100", "", "Cost", "2,000,000 Coins"));
			openChest(context);
			shot(context, "b-chests");
			context.runOnClient(client -> client.player.closeContainer());

			// ---- the item's story
			context.getInput().pressKey(options -> options.keyInventory);
			context.waitTicks(3);
			context.runOnClient(client -> Extras.mod().stories().kill("abc"));
			int[] at = context.computeOnClient(client -> {
				var menu = (net.minecraft.client.gui.screens.inventory.AbstractContainerScreen<?>) client.gui.screen();
				var slot = menu.getMenu().slots.stream().filter(one -> one.getItem().getHoverName().getString().contains("Hyperion")).findFirst().orElseThrow();
				var place = (dev.astravex.mixin.ContainerScreenAccessor) menu;
				return new int[]{(place.astravex$left() + slot.x + 8) * 2, (place.astravex$top() + slot.y + 8) * 2};
			});
			context.getInput().setCursorPos(at[0], at[1]);
			context.waitTicks(3);
			shot(context, "b-story");
			context.getInput().setCursorPos(5, 5);
			context.setScreen(() -> null);
		}
	}

	private static JsonObject profile(String name) {
		return AstravexGameTest.read(name + ".json");
	}
}
