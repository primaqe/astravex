package dev.astravex.test;

import dev.astravex.extra.Extras;
import dev.astravex.ui.MainScreen;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import org.lwjgl.glfw.GLFW;

import static dev.astravex.test.AstravexGameTest.*;
import static dev.astravex.test.BelongingsGameTest.*;

/** Chat, callouts, own name, matching colors and the fitting room in a real client. */
@SuppressWarnings("UnstableApiUsage")
public class ChatGameTest implements FabricClientGameTest {
	private static int lines(ClientGameTestContext context, String part) {
		return context.computeOnClient(client -> {
			try {
				var field = net.minecraft.client.gui.components.ChatComponent.class.getDeclaredField("allMessages");
				field.setAccessible(true);
				return (int) ((java.util.List<?>) field.get(client.gui.hud.getChat())).stream().filter(message -> ((net.minecraft.client.multiplayer.chat.GuiMessage) message).content().getString().contains(part)).count();
			} catch (ReflectiveOperationException e) {
				throw new AssertionError(e);
			}
		});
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

			// ---- clean chat, own name, callouts
			String own = context.computeOnClient(client -> client.getUser().getName());
			context.runOnClient(client -> {
				client.gui.hud.getChat().clearMessages(true);
				Extras.style().nameTag.on = true;
				Extras.style().nameTag.kind = 1;
				Extras.style().nameTag.icon = 1;
				Extras.style().chat.time = true;
				Extras.style().chat.travel = true;
				Extras.style().callouts.on = true;
				Extras.style().callouts.rules.set(0, "blood mobs = &cBlood done");
			});
			for (int i = 0; i < 3; i++) tellraw(game, "§cThere are blocks here!");
			tellraw(game, "§7Warping...");
			tellraw(game, "§b[MVP§c+§b] " + own + "§f: nice drop");
			tellraw(game, "§eThe blood mobs are dead");
			context.waitTicks(8);
			shot(context, "b-callout");
			expect(lines(context, "blocks here") == 1 && lines(context, "(3)") == 1, "three messages should be one");
			expect(lines(context, "Warping") == 0, "hidden message is there");
			context.getInput().pressKey(options -> options.keyChat);
			context.waitTicks(3);
			int bottom = 720 - 80;
			click(context, 100, bottom - 2 * 9 - 9);
			context.waitTicks(1);
			shot(context, "b-copied");
			String copied = context.computeOnClient(client -> client.keyboardHandler.getClipboard());
			expect(copied.equals("[MVP+] " + own + ": nice drop"), "copied: " + copied);
			context.setScreen(() -> null);
			context.getInput().pressKey(options -> options.keyTogglePerspective);
			context.waitTicks(5);
			shot(context, "b-name");
			context.getInput().pressKey(options -> options.keyTogglePerspective);
			context.getInput().pressKey(options -> options.keyTogglePerspective);

			// ---- match the armor
			run(game, "item replace entity @a armor.chest with leather_chestplate[dyed_color=14692896]");
			context.runOnClient(client -> Extras.style().match.on = true);
			context.waitTicks(100);
			page(context, "customize", "b-matched");
			int matched = context.computeOnClient(client -> Extras.style().trail.color);
			expect((matched >> 16 & 0xFF) > 180 && (matched & 0xFF) < 80, "trail color: " + Integer.toHexString(matched));
			context.runOnClient(client -> Extras.style().match.on = false);

			// ---- fitting room: armor, a set, a dye, a skin
			page(context, "fitting", "b-fitting");
			context.getInput().typeChars("necron");
			context.waitTicks(5);
			context.getInput().setCursorPos(600, 280);
			context.waitTicks(3);
			shot(context, "b-fitting-search");
			context.getInput().pressKey(GLFW.GLFW_KEY_ENTER);
			context.waitTicks(4);
			shot(context, "b-fitting-worn");
			click(context, 770, 284);
			context.waitTicks(4);
			shot(context, "b-fitting-set");
			click(context, 570, 176);
			context.waitTicks(3);
			click(context, 500, 340);
			context.waitTicks(3);
			shot(context, "b-fitting-dye");
			click(context, 758, 176);
			context.waitTicks(3);
			click(context, 500, 340);
			context.waitTicks(20);
			shot(context, "b-fitting-skin");
			for (String feature : new String[]{"big callouts", "clean chat", "name style", "match my armor", "price jump", "chest value"}) {
				context.setScreen(() -> null);
				command(context, "/avx search " + feature);
				context.waitForScreen(MainScreen.class);
				context.waitTicks(3);
				context.getInput().pressKey(GLFW.GLFW_KEY_ENTER);
				context.waitTicks(4);
				shot(context, "b-option-" + feature.replace(' ', '-'));
			}
			page(context, "size", "b-size");
			context.runOnClient(client -> {
				Extras.style().belongings.history = Extras.style().belongings.loans = Extras.style().belongings.tidy = false;
			});
			page(context, "items", "b-no-tabs");
			page(context, "help", "b-help");
			context.setScreen(() -> null);
			scale(context, 3);
			context.runOnClient(client -> Extras.style().belongings.history = Extras.style().belongings.loans = Extras.style().belongings.tidy = true);
			page(context, "fitting", "b-fitting-small");
			page(context, "loans", "b-loans-small");
			context.setScreen(() -> null);
			context.getInput().resizeWindow(1920, 1080);
			page(context, "fitting", "b-fitting-large");
		}
	}
}
