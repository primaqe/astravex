package dev.astravex.test;

import dev.astravex.extra.Extras;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestDedicatedServerConnection;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestDedicatedServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.gui.screens.inventory.AbstractSignEditScreen;
import net.minecraft.client.gui.screens.inventory.AnvilScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.world.inventory.AnvilMenu;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.level.block.SignBlock;
import net.minecraft.world.level.block.entity.SignBlockEntity;

import java.util.Arrays;
import java.util.List;

/** What really arrives at the server from signs and anvils. */
@SuppressWarnings("UnstableApiUsage")
public class PrivacyGameTest implements FabricClientGameTest {
	private static final BlockPos ANVIL = new BlockPos(2, -60, 0);
	private static final BlockPos SIGN = new BlockPos(0, -60, 3);

	private static void expect(Object wanted, Object got, String what) {
		if (!wanted.equals(got)) throw new AssertionError(what + ": wanted " + wanted + ", got " + got);
	}

	/** @param keys what to type; > goes to the end of the text and v to the next line */
	private static void type(ClientGameTestContext context, String keys) {
		for (String key : keys.split("")) {
			if (key.equals(">")) context.getInput().pressKey(org.lwjgl.glfw.GLFW.GLFW_KEY_END);
			else if (key.equals("v")) context.getInput().pressKey(org.lwjgl.glfw.GLFW.GLFW_KEY_DOWN);
			else if (!key.isEmpty()) context.getInput().typeChars(key);
			context.waitTicks(1);
		}
	}

	/** @return the sign's text on the server after the player closed the editor */
	private static List<String> sign(ClientGameTestContext context, TestServerContext game, String type, String... lines) {
		game.runCommand("setblock 0 -60 3 air");
		game.runCommand("setblock 0 -60 3 oak_sign{front_text:{messages:[" + String.join(",", lines) + "]}}");
		context.waitTicks(5);
		game.runOnServer(server -> {
			var player = server.getPlayerList().getPlayers().getFirst();
			((SignBlock) server.overworld().getBlockState(SIGN).getBlock()).openTextEdit(player, (SignBlockEntity) server.overworld().getBlockEntity(SIGN), true);
		});
		context.waitFor(client -> client.gui.screen() instanceof AbstractSignEditScreen);
		context.waitTicks(3);
		type(context, type);
		context.waitTicks(2);
		context.setScreen(() -> null);
		context.waitTicks(10);
		return game.computeOnServer(server -> Arrays.stream(((SignBlockEntity) server.overworld().getBlockEntity(SIGN)).getFrontText().getMessages(false))
				.map(line -> line.getContents() + "|" + line.getString()).toList());
	}

	private static String literal(String text) {
		return net.minecraft.network.chat.Component.literal(text).getContents() + "|" + text;
	}

	/** @return the name the server's anvil got */
	private static String anvil(ClientGameTestContext context, TestServerContext game, String name, String type) {
		game.runCommand("clear @a");
		game.runCommand("execute at @a run tp @a 0.5 -60 0.5");
		game.runCommand("setblock 2 -60 0 anvil");
		game.runCommand("item replace entity @a hotbar.0 with stone[custom_name=" + name + "]");
		game.runOnServer(server -> {
			var player = server.getPlayerList().getPlayers().getFirst();
			player.openMenu(new net.minecraft.world.SimpleMenuProvider((id, inventory, who) -> new AnvilMenu(id, inventory, net.minecraft.world.inventory.ContainerLevelAccess.create(server.overworld(), ANVIL)), net.minecraft.network.chat.Component.literal("Anvil")));
		});
		context.waitFor(client -> client.gui.screen() instanceof AnvilScreen);
		context.waitTicks(3);
		context.runOnClient(client -> client.gameMode.handleContainerInput(client.player.containerMenu.containerId, 30, 0, ContainerInput.QUICK_MOVE, client.player));
		context.waitTicks(5);
		type(context, type);
		context.waitTicks(10);
		AstravexGameTest.shot(context, "anvil-" + (type.isEmpty() ? "kept" : "typed"));
		String got = game.computeOnServer(server -> {
			var menu = (AnvilMenu) server.getPlayerList().getPlayers().getFirst().containerMenu;
			if (!menu.getSlot(0).hasItem()) throw new AssertionError("the item is not in the anvil");
			try {
				var field = AnvilMenu.class.getDeclaredField("itemName");
				field.setAccessible(true);
				return String.valueOf(field.get(menu));
			} catch (ReflectiveOperationException e) {
				throw new AssertionError(e);
			}
		});
		context.runOnClient(client -> client.player.closeContainer());
		context.waitTicks(5);
		return got;
	}

	@Override
	public void runTest(ClientGameTestContext context) {
		String known = "{translate:\"key.astravex.open\"}";
		try (TestDedicatedServerContext game = context.worldBuilder().createServer(); TestDedicatedServerConnection connection = game.connect()) {
			connection.waitForChunksDownload();
			game.runCommand("tp @a 0.5 -60 0.5");
			context.waitTicks(10);
			game.runCommand("gamemode survival @a");
			game.runCommand("xp set @a 30 levels");
			String unknown = "{translate:\"no.such.mod.key\"}";
			String key = "{keybind:\"key.jump\"}";

			// ---- as the game does it: this is the leak
			context.runOnClient(client -> Extras.style().textPrivacy = false);
			expect(literal("Open Astravex"), sign(context, game, "", known, "\"\"", "\"\"", "\"\"").getFirst(), "without protection a sign tells");
			expect("Open Astravex", anvil(context, game, known, ""), "without protection an anvil tells");

			// ---- protected
			context.runOnClient(client -> Extras.style().textPrivacy = true);
			for (String text : List.of(known, unknown, key)) {
				List<String> before = sign(context, game, "", text, "\"Search\"", "\"\"", "\"\"");
				if (before.getFirst().startsWith("literal")) throw new AssertionError("the sign was sent: " + before);
				expect(literal("Search"), before.get(1), "the untouched sign changed");
				expect("", anvil(context, game, text, ""), "the anvil got a name nobody typed, " + text);
			}
			// Typing goes to the first line; the second one stays here.
			expect(List.of(literal("abc"), literal(""), literal("x"), literal("")), sign(context, game, "abc", "\"\"", known, "\"x\"", "\"\""), "a sign with one typed line");
			expect("abc", anvil(context, game, known, "abc"), "typing replaces a translated name");
			expect("Open Astravexabc", anvil(context, game, known, ">abc"), "editing it on purpose still works");
			expect(List.of(literal("abc"), literal(""), literal(""), literal("")), sign(context, game, "abc", known, key, "\"\"", "\"\""), "typing replaces the first line");
			expect(List.of(literal(""), literal("abc"), literal(""), literal("")), sign(context, game, "vabc", known, key, "\"\"", "\"\""), "typing replaces another line");
			expect(literal("Open Astravexab"), sign(context, game, ">ab", known, "\"\"", "\"\"", "\"\"").getFirst(), "editing a line on purpose still works");
			expect("Hyperionabc", anvil(context, game, "\"Hyperion\"", "abc"), "normal names are not selected");
			context.runOnClient(client -> Extras.style().textPrivacy = false);
			expect("Open Astravexabc", anvil(context, game, known, "abc"), "switched off, the game does what it always does");
			context.runOnClient(client -> Extras.style().textPrivacy = true);
			// Menus that ask through a sign, and names without translations, work as ever.
			expect(List.of(literal("12"), literal("^^^^"), literal("Enter price"), literal("")), sign(context, game, "12", "\"\"", "\"^^^^\"", "\"Enter price\"", "\"\""), "a menu's sign");
			expect("Hyperion", anvil(context, game, "\"Hyperion\"", ""), "a normal name");
		}
		// In singleplayer, items keep their translated names.
		try (TestSingleplayerContext game = context.worldBuilder().create()) {
			game.getServer().runCommand("gamemode survival @a");
			expect("Open Astravex", anvil(context, game.getServer(), known, ""), "singleplayer keeps names");
			context.getInput().resizeWindow(1280, 720);
			AstravexGameTest.scale(context, 2);
			AstravexGameTest.command(context, "/avx search");
			context.waitTicks(5);
			context.getInput().typeChars("quiet signs");
			context.waitTicks(5);
			context.getInput().pressKey(org.lwjgl.glfw.GLFW.GLFW_KEY_ENTER);
			context.waitTicks(20);
			AstravexGameTest.shot(context, "v-switch");
			context.setScreen(() -> null);
		}
	}
}
