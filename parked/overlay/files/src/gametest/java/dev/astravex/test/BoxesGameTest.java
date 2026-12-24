package dev.astravex.test;

import dev.astravex.extra.Boxes;
import dev.astravex.extra.Extras;
import dev.astravex.ui.MainScreen;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import org.lwjgl.glfw.GLFW;

import static dev.astravex.test.AstravexGameTest.*;

/** Boxes around ticked blocks, entities and names. */
@SuppressWarnings("UnstableApiUsage")
public class BoxesGameTest implements FabricClientGameTest {
	private static void expect(boolean good, String what) {
		if (!good) throw new AssertionError(what);
	}

	private static int count(ClientGameTestContext context) {
		return context.computeOnClient(client -> Boxes.count());
	}

	@Override
	public void runTest(ClientGameTestContext context) {
		context.getInput().resizeWindow(1280, 720);
		scale(context, 2);
		try (TestSingleplayerContext game = context.worldBuilder().create()) {
			run(game, "gamerule advance_time false");
			run(game, "time set noon");
			run(game, "gamemode survival @a");
			run(game, "tp @a 0.5 -60 0.5 0 0");
			// To the left in the open, to the right behind a wall, and one ore that is covered on all sides.
			run(game, "setblock 3 -60 7 diamond_ore");
			run(game, "setblock 2 -60 7 chest");
			run(game, "fill -6 -60 6 -1 -57 6 stone");
			run(game, "setblock -3 -59 8 diamond_ore");
			run(game, "fill 6 -60 8 8 -58 10 stone");
			run(game, "setblock 7 -59 9 diamond_ore");
			run(game, "summon cow 4.5 -60 5.5 {NoAI:1b,Silent:1b}");
			run(game, "summon cow -2.5 -60 9.5 {NoAI:1b,Silent:1b}");
			run(game, "summon enderman 0.8 -60 9.5 {NoAI:1b,Silent:1b}");
			run(game, "summon armor_stand 0.8 -57 9.5 {Marker:1b,Invisible:1b,CustomNameVisible:1b,CustomName:\"[Lv55] Zealot 13,000/13,000❤\"}");
			context.waitTicks(140);
			expect(count(context) == 0, "nothing is ticked yet");
			context.runOnClient(client -> {
				var boxes = Extras.style().boxes;
				boxes.blocks.names = true;
				Boxes.toggle(boxes.picked, "minecraft:diamond_ore");
				Boxes.toggle(boxes.picked, "minecraft:chest");
				Boxes.toggle(boxes.entities, "minecraft:cow");
				boxes.names.put("zealot", 0xC48BFF);
			});
			context.waitTicks(30);
			shot(context, "x-through");
			expect(count(context) == 4, "through blocks: " + count(context));
			// As on a server.
			context.runOnClient(client -> Extras.style().boxes.through = false);
			context.waitTicks(30);
			shot(context, "x-hidden");
			expect(count(context) == 3, "the covered ore must not have a box: " + count(context));
			run(game, "setblock 3 -60 7 air");
			context.waitTicks(30);
			expect(count(context) == 2, "a broken block keeps its box");

			// ---- the key
			run(game, "tp @a 0.5 -60 0.5 0 45");
			context.waitTicks(5);
			context.getInput().pressKey(GLFW.GLFW_KEY_J);
			context.waitTicks(20);
			shot(context, "x-looked-at");
			expect(context.computeOnClient(client -> Extras.style().boxes.picked.containsKey("minecraft:grass_block")), "the key ticked nothing");
			context.runOnClient(client -> Extras.style().boxes.picked.put("minecraft:chest", 0xFFD84A));
			int many = count(context);
			expect(many > 100 && many <= 800, "grass: " + many);
			context.getInput().pressKey(GLFW.GLFW_KEY_J);
			context.waitTicks(10);
			expect(!context.computeOnClient(client -> Extras.style().boxes.picked.containsKey("minecraft:grass_block")), "the key didn't take the tick away");

			// ---- the list
			command(context, "/avx boxes");
			context.waitForScreen(MainScreen.class);
			context.waitTicks(5);
			shot(context, "x-page");
			context.getInput().typeChars("zomb");
			context.waitTicks(3);
			shot(context, "x-search");
			// The first row is the typed name.
			click(context, 700, 240);
			context.waitTicks(3);
			shot(context, "x-ticked");
			expect(context.computeOnClient(client -> Extras.style().boxes.names.containsKey("zomb")), "the name was not ticked");
			click(context, 990, 127);
			context.waitTicks(3);
			shot(context, "x-blocks");
			for (int i = 0; i < 4; i++) context.getInput().pressKey(GLFW.GLFW_KEY_BACKSPACE);
			context.getInput().typeChars("ore");
			context.waitTicks(3);
			shot(context, "x-blocks-ore");
			click(context, 1165, 55);
			context.waitTicks(8);
			shot(context, "x-options");
			context.setScreen(() -> null);
			context.runOnClient(client -> {
				var boxes = Extras.style().boxes;
				boxes.on = false;
			});
			context.waitTicks(5);
			shot(context, "x-off");
			expect(count(context) == 0, "switched off");
			context.runOnClient(client -> Extras.style().boxes.on = true);
			command(context, "/avx boxes");
			context.waitForScreen(MainScreen.class);
			context.runOnClient(client -> dev.astravex.extra.Extras.mod().save());
			expect(shared().getAsJsonObject("settings").getAsJsonObject("style").getAsJsonObject("boxes").getAsJsonObject("picked").has("minecraft:chest"), "the ticks were not saved");
			context.setScreen(() -> null);
		}
	}
}
