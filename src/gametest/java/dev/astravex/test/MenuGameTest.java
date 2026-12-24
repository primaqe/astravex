package dev.astravex.test;

import dev.astravex.extra.Extras;
import dev.astravex.ui.MainScreen;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.KeyMapping;
import org.lwjgl.glfw.GLFW;

import java.lang.reflect.Field;

import static dev.astravex.test.AstravexGameTest.*;

/** The order of the menu, the scroll bar and choosing hotkeys in a real client. */
@SuppressWarnings("UnstableApiUsage")
public class MenuGameTest implements FabricClientGameTest {
	private static void expect(boolean good, String what) {
		if (!good) throw new AssertionError(what);
	}

	private static Object read(Object owner, Class<?> type, String name) throws ReflectiveOperationException {
		Field field = type.getDeclaredField(name);
		field.setAccessible(true);
		return field.get(owner);
	}

	private static double scrolled(ClientGameTestContext context) {
		return context.computeOnClient(client -> {
			try {
				return (double) read(read(client.gui.screen(), MainScreen.class, "page"), Class.forName("dev.astravex.ui.Page"), "scroll");
			} catch (ReflectiveOperationException e) {
				throw new AssertionError(e);
			}
		});
	}

	private static void page(ClientGameTestContext context, int tab, String opened) {
		context.setScreen(() -> null);
		context.runOnClient(client -> {
			try {
				Class<?> page = Class.forName("dev.astravex.ui.CustomizePage");
				Field field = page.getDeclaredField("tab");
				field.setAccessible(true);
				field.setInt(null, tab);
				field = page.getDeclaredField("opened");
				field.setAccessible(true);
				field.set(null, opened);
			} catch (ReflectiveOperationException e) {
				throw new AssertionError(e);
			}
		});
		command(context, "/avx customize");
		context.waitForScreen(MainScreen.class);
		context.waitTicks(4);
	}

	private static String open(ClientGameTestContext context) {
		return context.computeOnClient(client -> {
			try {
				return read(client.gui.screen(), MainScreen.class, "page").getClass().getSimpleName();
			} catch (ReflectiveOperationException e) {
				throw new AssertionError(e);
			}
		});
	}

	private static String opened(ClientGameTestContext context) {
		return context.computeOnClient(client -> {
			try {
				return (String) read(null, Class.forName("dev.astravex.ui.CustomizePage"), "opened");
			} catch (ReflectiveOperationException e) {
				throw new AssertionError(e);
			}
		});
	}

	private static void search(ClientGameTestContext context, String text, String shot) {
		context.setScreen(() -> null);
		command(context, "/avx search " + text);
		context.waitForScreen(MainScreen.class);
		context.waitTicks(4);
		shot(context, shot);
	}

	private static void move(ClientGameTestContext context, int x, int y) {
		int scale = context.computeOnClient(client -> client.getWindow().getGuiScale());
		context.getInput().setCursorPos(x * scale, y * scale);
	}

	private static void press(ClientGameTestContext context, int x, int y) {
		move(context, x, y);
		context.getInput().pressMouse(GLFW.GLFW_MOUSE_BUTTON_LEFT);
		context.waitTicks(3);
	}

	private static String key(ClientGameTestContext context, String name) {
		return context.computeOnClient(client -> KeyMapping.get("key.astravex." + name).saveString());
	}

	@Override
	public void runTest(ClientGameTestContext context) {
		scale(context, 2);
		try (TestSingleplayerContext game = context.worldBuilder().create()) {
			context.waitTicks(20);
			for (int tab = 0; tab < 5; tab++) {
				page(context, tab, "");
				shot(context, "m-tab-" + tab);
			}

			// ---- the scroll bar: drag it, let go, click below it
			page(context, 0, "");
			int right = context.computeOnClient(client -> {
				int width = client.getWindow().getGuiScaledWidth();
				int total = Math.min(width - 24, 760);
				return (width - total) / 2 + total - 10;
			});
			int height = context.computeOnClient(client -> client.getWindow().getGuiScaledHeight());
			expect(scrolled(context) == 0, "starts at the top");
			move(context, right - 2, 85);
			context.getInput().holdMouse(GLFW.GLFW_MOUSE_BUTTON_LEFT);
			context.waitTicks(2);
			expect(scrolled(context) == 0, "holding the thumb moved it");
			move(context, right - 2, 125);
			context.waitTicks(2);
			double half = scrolled(context);
			shot(context, "m-dragging");
			move(context, right - 60, height - 5);
			context.waitTicks(2);
			double end = scrolled(context);
			expect(half > 20 && end > half, "dragging the scroll bar: " + half + ", " + end);
			context.getInput().releaseMouse(GLFW.GLFW_MOUSE_BUTTON_LEFT);
			move(context, right - 60, 90);
			context.waitTicks(2);
			expect(scrolled(context) == end, "it still follows the mouse");
			shot(context, "m-end");
			press(context, right - 2, 86);
			expect(scrolled(context) < half, "a click on the track: " + scrolled(context));

			// ---- a hotkey in the options of its feature
			page(context, 1, "Slot lock");
			move(context, 300, 150);
			context.getInput().scroll(-3);
			context.waitTicks(3);
			// The options follow the fourth feature.
			int y = 80 + 12 + 4 * 32 + 14 - 96;
			int button = right - 8 - 45;
			press(context, button, y);
			shot(context, "m-waiting");
			context.getInput().pressKey(GLFW.GLFW_KEY_K);
			context.waitTicks(3);
			shot(context, "m-chosen");
			expect(key(context, "lock").equals("key.keyboard.k"), "lock is on " + key(context, "lock"));
			press(context, button, y);
			context.getInput().pressKey(GLFW.GLFW_KEY_E);
			context.waitTicks(3);
			shot(context, "m-clash");
			press(context, button, y);
			context.getInput().pressKey(GLFW.GLFW_KEY_ESCAPE);
			context.waitTicks(3);
			expect(key(context, "lock").equals("key.keyboard.unknown") && context.computeOnClient(client -> client.gui.screen() instanceof MainScreen), "Escape removes the key and leaves the menu open");
			shot(context, "m-none");
			press(context, button, y);
			context.getInput().pressMouse(GLFW.GLFW_MOUSE_BUTTON_4);
			context.waitTicks(3);
			expect(key(context, "lock").equals("key.mouse.4"), "lock is on " + key(context, "lock"));
			// The reset button left of it
			press(context, right - 8 - 110, y);
			expect(key(context, "lock").equals("key.keyboard.l"), "reset left it on " + key(context, "lock"));
			press(context, button, y);
			press(context, 200, 60);
			context.getInput().pressKey(GLFW.GLFW_KEY_J);
			context.waitTicks(2);
			expect(key(context, "lock").equals("key.keyboard.l"), "a click elsewhere stops waiting");

			// ---- all keys in the settings, and the new key works
			context.setScreen(() -> null);
			command(context, "/avx settings");
			context.waitForScreen(MainScreen.class);
			context.waitTicks(4);
			shot(context, "m-settings");
			move(context, 300, 150);
			context.getInput().scroll(-40);
			context.waitTicks(3);
			shot(context, "m-settings-keys");
			// Emotes, brought to the place of the second to last row
			context.getInput().scroll(8);
			context.waitTicks(3);
			shot(context, "m-settings-emotes");
			press(context, button, height - 22 - 28 - 4 - 14);
			context.getInput().pressKey(GLFW.GLFW_KEY_N);
			context.waitTicks(2);
			expect(key(context, "emotes").equals("key.keyboard.n"), "emotes are on " + key(context, "emotes"));
			context.setScreen(() -> null);
			context.runOnClient(client -> Extras.style().emotes.on = true);
			context.getInput().pressKey(GLFW.GLFW_KEY_B);
			context.waitTicks(3);
			expect(context.computeOnClient(client -> client.gui.screen() == null), "the old key still works");
			context.getInput().holdKey(GLFW.GLFW_KEY_N);
			context.waitTicks(3);
			expect(context.computeOnClient(client -> client.gui.screen() != null), "the new key does nothing");
			context.getInput().releaseKey(GLFW.GLFW_KEY_N);
			context.waitTicks(3);
			page(context, 0, "Emotes");
			shot(context, "m-text");

			// ---- the search: from anywhere, to an option, a setting and a page
			context.getInput().holdKey(GLFW.GLFW_KEY_LEFT_CONTROL);
			context.getInput().pressKey(GLFW.GLFW_KEY_F);
			context.getInput().releaseKey(GLFW.GLFW_KEY_LEFT_CONTROL);
			context.waitTicks(3);
			shot(context, "m-search");
			context.getInput().typeChars("hat");
			context.waitTicks(3);
			shot(context, "m-search-hat");
			context.getInput().typeChars(" size");
			context.waitTicks(3);
			context.getInput().pressKey(GLFW.GLFW_KEY_ENTER);
			context.waitTicks(4);
			shot(context, "m-found-option");
			expect(open(context).equals("CustomizePage") && opened(context).equals("Hats and halos"), "searching for hat size led to " + open(context) + ", " + opened(context));
			search(context, "fps", "m-search-fps");
			boolean before = context.computeOnClient(client -> Extras.style().saver.on);
			press(context, right - 8 - 18, 80 + 12 + 13 - 8);
			expect(before != context.computeOnClient(client -> Extras.style().saver.on), "the switch in the results");
			context.runOnClient(client -> Extras.style().saver.on = before);
			search(context, "hotkey", "m-search-hotkey");
			context.getInput().pressKey(GLFW.GLFW_KEY_DOWN);
			context.getInput().pressKey(GLFW.GLFW_KEY_DOWN);
			context.waitTicks(2);
			context.getInput().pressKey(GLFW.GLFW_KEY_ENTER);
			context.waitTicks(4);
			shot(context, "m-found-key");
			expect(open(context).equals("SettingsPage"), "searching for hotkey led to " + open(context));
			search(context, "museum", "m-search-museum");
			context.getInput().pressKey(GLFW.GLFW_KEY_ENTER);
			context.waitTicks(4);
			expect(open(context).equals("GoalsPage"), "searching for museum led to " + open(context));
			search(context, "hyperion", "m-search-item");
			search(context, "/", "m-search-commands");
			search(context, "qqqq", "m-search-nothing");
			context.getInput().pressKey(GLFW.GLFW_KEY_ENTER);
			context.waitTicks(2);

			// ---- a common screen
			context.setScreen(() -> null);
			context.getInput().resizeWindow(1920, 1080);
			scale(context, 3);
			page(context, 2, "Skill goals");
			shot(context, "m-large");
			context.setScreen(() -> null);
			scale(context, 4);
			page(context, 3, "");
			shot(context, "m-large-4");
			context.setScreen(() -> null);
			scale(context, 2);
			search(context, "color", "m-large-search");
		}
	}
}
