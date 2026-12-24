package dev.astravex.test;

import dev.astravex.extra.Boxes;
import dev.astravex.extra.Extras;
import dev.astravex.ui.MainScreen;
import dev.astravex.ui.OverlayHud;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import org.lwjgl.glfw.GLFW;

import static dev.astravex.test.AstravexGameTest.*;

/** The groups of the overlay, its page and what it costs. */
@SuppressWarnings("UnstableApiUsage")
public class OverlayGameTest implements FabricClientGameTest {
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
			run(game, "gamerule spawn_mobs false");
			run(game, "time set noon");
			run(game, "gamemode survival @a");
			run(game, "tp @a 0.5 -60 0.5 0 0");
			context.waitTicks(100);
			groups(context, game);
		}
	}

	/** What dies leaves something behind. */
	private static void clear(ClientGameTestContext context, TestSingleplayerContext game) {
		run(game, "kill @e[type=!player]");
		context.waitTicks(25);
		run(game, "kill @e[type=!player]");
		context.waitTicks(5);
	}

	private static int targets(ClientGameTestContext context) {
		return context.computeOnClient(client -> (int) Boxes.targets().stream().filter(Boxes.Target::seen).count());
	}

	/** Everything the groups can draw, the page and what it costs. */
	private static void groups(ClientGameTestContext context, TestSingleplayerContext game) {
		clear(context, game);
		run(game, "fill -10 -60 4 10 -56 14 air");
		run(game, "summon zombie -4 -60 8 {NoAI:1b,Silent:1b,Health:7f,equipment:{head:{id:\"minecraft:stone_button\"}}}");
		run(game, "summon pig 0.5 -60 8 {NoAI:1b,Silent:1b}");
		run(game, "summon item 3 -60 7 {Item:{id:\"minecraft:diamond\",count:12},PickupDelay:32767,Age:-32768}");
		run(game, "summon mannequin 5.5 -60 8 {CustomName:\"Friend\"}");
		run(game, "summon husk -1 -60 -6 {NoAI:1b,Silent:1b}");
		int x = -7;
		for (String ore : new String[]{"diamond_ore", "emerald_ore", "gold_ore", "iron_ore", "coal_ore", "redstone_ore", "lapis_ore", "ancient_debris", "gold_block"}) run(game, "setblock " + (x += 1) + " -58 13 " + ore);
		context.runOnClient(client -> {
			var boxes = Extras.style().boxes;
			boxes.entities.clear();
			boxes.names.clear();
			boxes.picked.clear();
			boxes.blocks.names = false;
			for (var group : java.util.List.of(boxes.players, boxes.hostile, boxes.passive, boxes.items)) {
				group.on = true;
				group.names = true;
				group.health = true;
				group.distance = true;
			}
			boxes.npcs = true;
			boxes.hostile.shape = 2;
			boxes.items.shape = 2;
			boxes.blocks.on = true;
			boxes.through = true;
		});
		context.waitTicks(40);
		shot(context, "x-groups");
		expect(targets(context) == 5, "entities: " + targets(context));
		expect(count(context) == 9, "each kind of ore: " + count(context));
		context.runOnClient(client -> {
			var boxes = Extras.style().boxes;
			for (var group : java.util.List.of(boxes.players, boxes.hostile, boxes.passive, boxes.items, boxes.blocks)) group.tracers = true;
		});
		context.waitTicks(5);
		shot(context, "x-tracers");
		// A wall in front: seen through in the own world, hidden as on a server.
		run(game, "fill -10 -60 5 10 -54 5 stone");
		context.waitTicks(20);
		shot(context, "x-wall-through");
		int all = targets(context);
		context.runOnClient(client -> Extras.style().boxes.through = false);
		context.waitTicks(30);
		shot(context, "x-wall-hidden");
		int seen = targets(context);
		expect(all == 5 && seen <= 1, "behind the wall: " + all + " and " + seen);
		run(game, "fill -10 -60 5 10 -54 5 air");

		// ---- what it costs
		clear(context, game);
		for (int i = 0; i < 200; i++) run(game, "summon cow " + (i % 20 - 10) + " -60 " + (6 + i / 20 * 2) + " {NoAI:1b,Silent:1b}");
		for (boolean through : new boolean[]{true, false}) {
			context.runOnClient(client -> Extras.style().boxes.through = through);
			context.waitTicks(60);
			int frames = context.computeOnClient(client -> client.getFps());
			long began = System.nanoTime();
			long before = context.computeOnClient(client -> Boxes.nanos() + OverlayHud.nanos());
			context.waitTicks(100);
			long spent = context.computeOnClient(client -> Boxes.nanos() + OverlayHud.nanos()) - before;
			System.out.println("OVERLAY through=" + through + " targets=" + targets(context) + " ms per frame: " + spent / 1e6 / ((System.nanoTime() - began) / 1e9 * frames) + " fps " + frames);
		}
		shot(context, "x-many");
		clear(context, game);

		// ---- the page
		command(context, "/avx overlay");
		context.waitForScreen(MainScreen.class);
		context.waitTicks(5);
		shot(context, "x-overlay");
		click(context, 500, 188);
		context.waitTicks(8);
		shot(context, "x-overlay-open");
		// The red bar of the color, then the other pages.
		click(context, 930, 340);
		context.waitTicks(2);
		int red = context.computeOnClient(client -> Extras.style().boxes.players.color >> 16);
		expect(red > 200, "red: " + red);
		for (int i = 1; i < 5; i++) {
			click(context, 430 + i * 186, 127);
			context.waitTicks(8);
			shot(context, "x-overlay-" + i);
		}
		context.getInput().resizeWindow(854, 480);
		context.waitTicks(5);
		shot(context, "x-small");
		context.getInput().resizeWindow(1280, 720);
		context.setScreen(() -> null);
		context.waitTicks(5);

		// ---- the main key
		context.getInput().pressKey(GLFW.GLFW_KEY_K);
		context.waitTicks(3);
		expect(!context.computeOnClient(client -> Extras.style().boxes.on), "the key didn't switch the overlay off");
		context.getInput().pressKey(GLFW.GLFW_KEY_K);
		context.waitTicks(3);
		expect(context.computeOnClient(client -> Extras.style().boxes.on), "the key didn't switch the overlay on");
		context.runOnClient(client -> {
			var boxes = Extras.style().boxes;
			for (var group : java.util.List.of(boxes.players, boxes.hostile, boxes.passive, boxes.items, boxes.blocks)) group.on = false;
		});
		context.waitTicks(10);
		expect(targets(context) == 0 && count(context) == 0, "all groups are off");
	}
}
