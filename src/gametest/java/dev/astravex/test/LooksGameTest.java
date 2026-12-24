package dev.astravex.test;

import dev.astravex.Settings;
import dev.astravex.Style;
import dev.astravex.extra.Capes;
import dev.astravex.extra.Emotes;
import dev.astravex.extra.Extras;
import dev.astravex.ui.MainScreen;
import dev.astravex.ui.WheelScreen;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.CameraType;
import org.lwjgl.glfw.GLFW;

import javax.imageio.ImageIO;
import java.awt.Color;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.util.function.Consumer;

import static dev.astravex.test.AstravexGameTest.*;

/** Outfits, capes, emotes and inspecting in a real client. */
@SuppressWarnings("UnstableApiUsage")
public class LooksGameTest implements FabricClientGameTest {
	private static void style(ClientGameTestContext context, Consumer<Style> change) {
		context.runOnClient(client -> change.accept(Extras.style()));
	}

	private static void expect(boolean good, String what) {
		if (!good) throw new AssertionError(what);
	}

	private static void camera(ClientGameTestContext context, CameraType type) {
		context.runOnClient(client -> client.options.setCameraType(type));
	}

	private static void picture() {
		BufferedImage image = new BufferedImage(300, 480, BufferedImage.TYPE_INT_RGB);
		Graphics2D graphics = image.createGraphics();
		graphics.setPaint(new GradientPaint(0, 0, Color.YELLOW, 0, 480, Color.MAGENTA));
		graphics.fillRect(0, 0, 300, 480);
		graphics.setColor(Color.BLACK);
		graphics.fillOval(75, 100, 150, 150);
		graphics.dispose();
		try {
			Files.createDirectories(Capes.folder());
			ImageIO.write(image, "png", Capes.folder().resolve("my cape.png").toFile());
			Files.writeString(Capes.folder().resolve("broken.png"), "this is no picture");
		} catch (IOException e) {
			throw new UncheckedIOException(e);
		}
	}

	@Override
	public void runTest(ClientGameTestContext context) {
		picture();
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
			run(game, "item replace entity @a hotbar.0 with diamond_sword[custom_name=\"Hyperion\",custom_data={id:\"HYPERION\",uuid:\"abc\"}]");
			run(game, "item replace entity @a armor.legs with diamond_leggings");
			context.waitTicks(60);

			// ---- capes and wings
			camera(context, CameraType.THIRD_PERSON_BACK);
			context.waitTicks(5);
			shot(context, "l-plain");
			String[][] looks = {{"Aurora", "Angel"}, {"Galaxy", "Dragon"}, {"Flame", "Butterfly"}, {"Plain", "None"}, {"my cape.png", "None"}, {"broken.png", "broken.png"}};
			for (String[] look : looks) {
				style(context, style -> {
					style.cape.on = true;
					style.cape.cape = look[0];
					style.cape.wings = look[1];
					style.cape.wingColor = look[1].equals("Dragon") ? 0xB03048 : look[1].equals("Butterfly") ? 0x50B0FF : 0xF4F4F7;
				});
				context.waitTicks(6);
				shot(context, "l-cape-" + look[0].replace(' ', '-').toLowerCase());
			}
			expect(context.computeOnClient(client -> Capes.capes().contains("my cape.png")), "own picture is not in the list");

			// ---- emotes: from the wheel, then every one of them
			style(context, style -> {
				style.cape.cape = "Aurora";
				style.cape.wings = "None";
			});
			camera(context, CameraType.FIRST_PERSON);
			context.getInput().holdKey(GLFW.GLFW_KEY_B);
			context.waitForScreen(WheelScreen.class);
			context.getInput().setCursorPos(830, 360);
			context.waitTicks(4);
			shot(context, "l-wheel");
			context.getInput().releaseKey(GLFW.GLFW_KEY_B);
			context.waitTicks(3);
			expect(context.computeOnClient(client -> Emotes.playing() == Emotes.Kind.FLOSS && client.options.getCameraType() == CameraType.THIRD_PERSON_FRONT), "the wheel didn't start the emote");
			context.getInput().holdKeyFor(options -> options.keyUp, 6);
			context.waitTicks(12);
			expect(context.computeOnClient(client -> Emotes.playing() == null && client.options.getCameraType() == CameraType.FIRST_PERSON), "walking didn't end the emote");
			run(game, "tp @a 0.5 -60 0.5 0 0");
			context.waitTicks(10);
			for (Emotes.Kind kind : Emotes.Kind.values()) {
				context.runOnClient(client -> Emotes.play(kind));
				context.waitTicks(kind == Emotes.Kind.BOW ? 22 : 14);
				shot(context, "l-emote-" + kind.title.toLowerCase());
			}
			context.runOnClient(client -> Emotes.stop());
			context.waitTicks(10);
			camera(context, CameraType.FIRST_PERSON);

			// ---- inspecting the held item
			context.waitTicks(5);
			shot(context, "l-hand");
			context.getInput().holdKey(GLFW.GLFW_KEY_H);
			for (int i = 0; i < 16; i++) {
				context.waitTicks(i == 0 ? 2 : 3);
				shot(context, "l-inspect-" + i);
				// A short press is enough for all of it.
				if (i == 0) context.getInput().releaseKey(GLFW.GLFW_KEY_H);
			}
			context.waitTicks(40);
			expect(!context.computeOnClient(client -> dev.astravex.extra.Inspect.playing()), "the inspect doesn't end");
			shot(context, "l-inspect-end");
			context.getInput().pressKey(GLFW.GLFW_KEY_H);
			context.waitTicks(6);
			expect(context.computeOnClient(client -> dev.astravex.extra.Inspect.playing()), "the inspect didn't start");
			context.getInput().pressKey(options -> options.keyAttack);
			context.waitTicks(3);
			expect(!context.computeOnClient(client -> dev.astravex.extra.Inspect.playing()), "fighting has to end the inspect");

			// ---- outfits: save, change, put on again
			command(context, "/avx customize");
			context.waitForScreen(MainScreen.class);
			context.getInput().setCursorPos(800, 500);
			context.getInput().scroll(-30);
			context.waitTicks(5);
			shot(context, "l-page");
			context.setScreen(() -> null);
			context.runOnClient(client -> {
				Settings settings = Extras.mod().settings();
				settings.style.cape.wings = "Dragon";
				settings.sizeY = 1.5f;
				dev.astravex.extra.Outfits.save(settings, 1);
				settings.style.cape.wings = "None";
				settings.sizeY = 1;
			});
			command(context, "/avx outfit 2");
			context.waitTicks(5);
			expect(context.computeOnClient(client -> Extras.style().cape.wings.equals("Dragon") && Extras.mod().settings().sizeY == 1.5f), "outfit");
			context.runOnClient(client -> Extras.mod().settings().sizeY = 1);

			// ---- everything off
			style(context, style -> style.cape.on = style.emotes.on = style.inspect.on = style.outfits.on = false);
			context.waitTicks(5);
			context.getInput().pressKey(GLFW.GLFW_KEY_B);
			context.getInput().holdKey(GLFW.GLFW_KEY_H);
			context.waitTicks(10);
			shot(context, "l-off-hand");
			expect(context.computeOnClient(client -> client.gui.screen() == null), "the emote wheel opened although it is off");
			context.getInput().releaseKey(GLFW.GLFW_KEY_H);
			camera(context, CameraType.THIRD_PERSON_BACK);
			context.waitTicks(5);
			shot(context, "l-off");
			camera(context, CameraType.FIRST_PERSON);
		}
	}
}
