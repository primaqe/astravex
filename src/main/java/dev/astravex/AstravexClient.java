package dev.astravex;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.google.gson.JsonParser;
import dev.astravex.extra.Auras;
import dev.astravex.extra.Boxes;
import dev.astravex.extra.Extras;
import dev.astravex.extra.Inspect;
import dev.astravex.extra.Outfits;
import dev.astravex.feature.CraftPlanner;
import dev.astravex.game.Catalog;
import dev.astravex.game.Market;
import dev.astravex.game.Tables;
import dev.astravex.game.Upgrades;
import dev.astravex.ui.ChestValue;
import dev.astravex.ui.EditScreen;
import dev.astravex.ui.Finder;
import dev.astravex.ui.Galaxy;
import dev.astravex.ui.Helpers;
import dev.astravex.ui.Hud;
import dev.astravex.ui.MainScreen;
import dev.astravex.ui.OverlayHud;
import dev.astravex.ui.SlotLocker;
import dev.astravex.ui.Tooltips;
import dev.astravex.ui.WheelScreen;
import dev.astravex.ui.WorldMarks;
import dev.astravex.update.Updater;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.item.v1.ItemTooltipCallback;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelExtractionEvents;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenKeyboardEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenMouseEvents;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.InteractionResult;
import org.lwjgl.glfw.GLFW;

import java.io.IOException;
import java.io.InputStreamReader;
import java.io.Reader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Objects;

public final class AstravexClient implements ClientModInitializer {
	private Astravex mod;
	private Watcher watcher;
	private Updater updater;
	/** Opened next tick: chat closes itself after a command and would close it again. */
	private Screen pending;

	@Override
	public void onInitializeClient() {
		try (Reader items = asset("items.json"); Reader recipes = asset("recipes.json"); Reader tables = asset("progress.json"); Reader upgrades = asset("upgrades.json")) {
			Catalog catalog = Catalog.load(items);
			Path folder = FabricLoader.getInstance().getConfigDir().resolve("astravex");
			Market market = new Market(catalog, folder.resolve("cache").resolve("prices.json"));
			market.teach(catalog);
			mod = new Astravex(catalog, market, CraftPlanner.load(recipes), Tables.load(tables), Upgrades.load(upgrades), folder.resolve(Minecraft.getInstance().getUser().getProfileId().toString()));
			String repository;
			try (Reader source = asset("update.json")) {
				repository = JsonParser.parseReader(source).getAsJsonObject().get("repository").getAsString();
			}
			updater = new Updater(folder.resolve("update"), version("astravex"), version("minecraft"), repository);
			watcher = new Watcher(mod, updater);
			PlayerSize.use(mod.settings());
			Extras.use(mod);
			Extras.onActionBar(watcher::onActionBar);
		} catch (IOException e) {
			throw new UncheckedIOException("Astravex could not load its data", e);
		}

		KeyMapping.Category category = KeyMapping.Category.register(id("main"));
		KeyMapping openKey = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.astravex.open", GLFW.GLFW_KEY_UNKNOWN, category));
		KeyMapping findKey = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.astravex.find", GLFW.GLFW_KEY_UNKNOWN, category));
		ClientLifecycleEvents.CLIENT_STARTED.register(Galaxy::preload);
		KeyMapping wheelKey = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.astravex.wheel", GLFW.GLFW_KEY_V, category));
		KeyMapping emoteKey = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.astravex.emotes", GLFW.GLFW_KEY_B, category));
		KeyMapping inspectKey = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.astravex.inspect", GLFW.GLFW_KEY_H, category));
		KeyMapping boxKey = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.astravex.box", GLFW.GLFW_KEY_J, category));
		Map<String, KeyMapping> overlayKeys = new java.util.LinkedHashMap<>();
		for (String name : List.of("overlay", "through", "players", "hostile", "passive", "items", "blocks")) {
			overlayKeys.put(name, KeyMappingHelper.registerKeyMapping(new KeyMapping("key.astravex." + name, name.equals("overlay") ? GLFW.GLFW_KEY_K : GLFW.GLFW_KEY_UNKNOWN, category)));
		}
		// Only the inventory listens to this one, see SlotLocker.
		SlotLocker.use(KeyMappingHelper.registerKeyMapping(new KeyMapping("key.astravex.lock", GLFW.GLFW_KEY_L, category)));
		ClientLifecycleEvents.CLIENT_STOPPING.register(client -> {
			mod.save();
			updater.install(FabricLoader.getInstance().getModContainer("astravex").orElseThrow().getOrigin().getPaths().getFirst());
		});
		ClientReceiveMessageEvents.GAME.register((message, overlay) -> {
			if (!overlay) watcher.onMessage(message);
		});
		// Both only take note of what the player does and leave it to the game.
		UseBlockCallback.EVENT.register((player, level, hand, hit) -> {
			if (level.isClientSide()) watcher.onUseBlock(hit.getBlockPos());
			return InteractionResult.PASS;
		});
		AttackEntityCallback.EVENT.register((player, level, hand, entity, hit) -> {
			if (level.isClientSide()) watcher.onAttack(entity);
			return InteractionResult.PASS;
		});
		HudElementRegistry.addFirst(id("overlay"), (graphics, delta) -> OverlayHud.draw(graphics));
		HudElementRegistry.addLast(id("hud"), (graphics, delta) -> {
			if (mod.skyBlock.on()) Hud.draw(graphics, mod, watcher);
		});
		ItemTooltipCallback.EVENT.register((stack, context, flag, lines) -> {
			// The game also asks for descriptions in the background, to search them.
			if (Minecraft.getInstance().isSameThread()) Tooltips.add(mod, stack, lines);
		});
		LevelRenderEvents.COLLECT_SUBMITS.register(context -> Auras.draw(context.poseStack(), context.submitNodeCollector(), context.levelState().cameraRenderState));
		LevelExtractionEvents.END_EXTRACTION.register(context -> WorldMarks.draw(mod, context.camera()));
		ScreenEvents.AFTER_INIT.register((client, screen, width, height) -> {
			if (screen instanceof net.minecraft.client.gui.screens.ChatScreen) ScreenEvents.afterExtract(screen).register((drawn, graphics, mouseX, mouseY, delta) -> Hud.drawCopied(graphics));
			if (screen instanceof AbstractContainerScreen<?> menu) {
				ScreenEvents.afterExtract(screen).register((drawn, graphics, mouseX, mouseY, delta) -> {
					Finder.mark(graphics, menu);
					ChestValue.draw(graphics, menu, mod);
					Helpers.draw(graphics, menu, mod, mouseX, mouseY);
				});
				SlotLocker.release();
				ScreenKeyboardEvents.afterKeyRelease(screen).register((released, event) -> {
					if (SlotLocker.key().matches(event)) SlotLocker.release();
				});
				ScreenMouseEvents.allowMouseClick(screen).register((clicked, event) -> !SlotLocker.key().matchesMouse(event) || !SlotLocker.press(menu));
				ScreenMouseEvents.allowMouseClick(screen).register((clicked, event) -> !Helpers.click(menu, mod, event.x(), event.y()));
				ScreenMouseEvents.beforeMouseRelease(screen).register((released, event) -> {
					if (SlotLocker.key().matchesMouse(event)) SlotLocker.release();
				});
				ScreenMouseEvents.allowMouseScroll(screen).register((scrolled, x, y, scrollX, scrollY) -> !Tooltips.scroll(scrollY));
			}
		});
		ClientTickEvents.END_CLIENT_TICK.register(client -> {
			watcher.tick(client);
			SlotLocker.tick(client.player);
			Extras.tick(client);
			Boxes.tick(client);
			updater.tick(mod.settings().updates, System.currentTimeMillis());
			if (updater.pollNews()) Hud.notice("Astravex " + updater.offered() + " is here", List.of("Open /avx settings and click Update"), true, mod.settings().sounds);
			if (mod.skyBlock.on()) {
				mod.market.tick(mod.settings().livePrices, System.currentTimeMillis(), error -> Astravex.LOGGER.warn("Could not download market prices: {}", error.toString()));
				if (mod.market.pollFresh()) watcher.onMarket();
			}
			while (openKey.consumeClick()) open(null, "");
			while (findKey.consumeClick()) open(MainScreen.Part.ITEMS, "");
			while (wheelKey.consumeClick()) {
				if (mod.settings().style.wheel.on && mod.skyBlock.on()) client.gui.setScreen(WheelScreen.places(wheelKey));
			}
			while (emoteKey.consumeClick()) {
				if (mod.settings().style.emotes.on && client.player != null) client.gui.setScreen(WheelScreen.emotes(emoteKey));
			}
			while (boxKey.consumeClick()) {
				String said = mod.settings().style.boxes.on && client.gui.screen() == null ? Boxes.look() : null;
				if (said == null) continue;
				mod.changed();
				client.player.sendOverlayMessage(Component.literal(said));
			}
			overlayKeys.forEach((name, key) -> {
				while (key.consumeClick()) {
					if (client.player == null || client.gui.screen() != null) continue;
					client.player.sendOverlayMessage(Component.literal(Boxes.press(name)));
					mod.changed();
				}
			});
			// A quick tap is over before the tick ends.
			boolean inspect = inspectKey.isDown();
			while (inspectKey.consumeClick()) inspect = true;
			Inspect.key(inspect && client.gui.screen() == null);
			if (pending != null) {
				client.gui.setScreen(pending);
				pending = null;
			}
		});
		ClientCommandRegistrationCallback.EVENT.register((dispatcher, context) -> {
			dispatcher.register(command("astravex"));
			dispatcher.register(command("avx"));
		});
		Astravex.LOGGER.info("Loaded {} items and {} recipes", mod.catalog.items().size(), mod.planner.recipeCount());
	}

	private static String version(String id) {
		return FabricLoader.getInstance().getModContainer(id).orElseThrow().getMetadata().getVersion().getFriendlyString();
	}

	private static Identifier id(String path) {
		return Identifier.fromNamespaceAndPath("astravex", path);
	}

	private static Reader asset(String name) {
		return new InputStreamReader(Objects.requireNonNull(AstravexClient.class.getResourceAsStream("/assets/astravex/" + name)), StandardCharsets.UTF_8);
	}

	private int open(MainScreen.Part part, String query) {
		// Goals stay where they were.
		if (part != null && part != MainScreen.Part.GOALS) MainScreen.tab(part, 0);
		return show(part, query);
	}

	private int show(MainScreen.Part part, String query) {
		pending = new MainScreen(mod, watcher, part, query);
		return 1;
	}

	private LiteralArgumentBuilder<FabricClientCommandSource> page(String name, MainScreen.Part part, int tab) {
		return ClientCommands.literal(name).executes(context -> {
			MainScreen.tab(part, tab);
			return show(part, "");
		});
	}

	private LiteralArgumentBuilder<FabricClientCommandSource> command(String name) {
		LiteralArgumentBuilder<FabricClientCommandSource> command = ClientCommands.literal(name).executes(context -> open(null, ""));
		for (MainScreen.Part part : MainScreen.Part.values()) {
			command.then(ClientCommands.literal(part.name().toLowerCase(java.util.Locale.ROOT)).executes(context -> open(part, "")));
		}
		return command
				.then(ClientCommands.literal("wheel").executes(context -> {
					pending = WheelScreen.places(null);
					return 1;
				}))
				.then(ClientCommands.literal("edit").executes(context -> {
					pending = new EditScreen(mod, null);
					return 1;
				}))
				.then(ClientCommands.literal("emotes").executes(context -> {
					if (mod.settings().style.emotes.on) pending = WheelScreen.emotes(null);
					return 1;
				}))
				.then(ClientCommands.literal("outfit").then(ClientCommands.argument("number", IntegerArgumentType.integer(1, Outfits.COUNT)).executes(context -> {
					int index = IntegerArgumentType.getInteger(context, "number") - 1;
					if (Outfits.wear(mod.settings(), index)) {
						mod.changed();
						return 1;
					}
					context.getSource().sendError(Component.literal("There is no saved outfit with this number, or outfits are switched off. See /avx customize"));
					return 0;
				})))
				.then(page("flips", MainScreen.Part.FLIPS, 0)).then(page("collections", MainScreen.Part.GOALS, 0)).then(page("skills", MainScreen.Part.GOALS, 1))
				.then(page("history", MainScreen.Part.ITEMS, 1)).then(page("loans", MainScreen.Part.ITEMS, 2)).then(page("tidy", MainScreen.Part.ITEMS, 3)).then(page("shopping", MainScreen.Part.CRAFTING, 1)).then(page("upgrades", MainScreen.Part.CRAFTING, 2)).then(page("orders", MainScreen.Part.TRADES, 1)).then(page("sell", MainScreen.Part.TRADES, 2)).then(page("fitting", MainScreen.Part.SIZE, 1))
				.then(page("accessories", MainScreen.Part.GOALS, 2)).then(page("museum", MainScreen.Part.GOALS, 3))
				.then(ClientCommands.literal("update").executes(context -> open(MainScreen.Part.SETTINGS, "")))
				.then(ClientCommands.literal("search").then(ClientCommands.argument("text", StringArgumentType.greedyString())
						.executes(context -> open(MainScreen.Part.SEARCH, StringArgumentType.getString(context, "text")))))
				.then(ClientCommands.literal("find").then(ClientCommands.argument("item", StringArgumentType.greedyString())
						.executes(context -> open(MainScreen.Part.ITEMS, StringArgumentType.getString(context, "item")))))
				.then(ClientCommands.literal("finish").executes(context -> {
					if (MainScreen.finishRoute(mod)) return 1;
					context.getSource().sendError(Component.literal("No route on this island is waiting for its finish. Create one with /avx ghosts"));
					return 0;
				}));
	}
}
