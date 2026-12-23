package dev.astravex.test;

import dev.astravex.Style;
import dev.astravex.extra.Capes;
import dev.astravex.extra.Extras;
import dev.astravex.ui.MainScreen;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.CameraType;

import javax.imageio.IIOImage;
import javax.imageio.ImageIO;
import javax.imageio.ImageTypeSpecifier;
import javax.imageio.ImageWriter;
import javax.imageio.metadata.IIOMetadata;
import javax.imageio.metadata.IIOMetadataNode;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.util.List;
import java.util.function.Consumer;

import static dev.astravex.test.AstravexGameTest.*;

/** Hats, moving capes, glint and the shoulder buddy in a real client. */
@SuppressWarnings("UnstableApiUsage")
public class HatsGameTest implements FabricClientGameTest {
	private static void style(ClientGameTestContext context, Consumer<Style> change) {
		context.runOnClient(client -> change.accept(Extras.style()));
	}

	private static void expect(boolean good, String what) {
		if (!good) throw new AssertionError(what);
	}

	@Override
	public void runTest(ClientGameTestContext context) {
		try {
			Files.createDirectories(Capes.folder());
			Files.write(Capes.folder().resolve("my moving.gif"), gif(0xFF3030, 0x30FF30, 0x3030FF, 0xFFFF30));
		} catch (IOException e) {
			throw new UncheckedIOException(e);
		}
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
			run(game, "item replace entity @a hotbar.0 with diamond_sword[custom_name=\"Hyperion\",custom_data={id:\"HYPERION\"},enchantment_glint_override=true]");
			run(game, "item replace entity @a armor.chest with diamond_chestplate[enchantment_glint_override=true]");
			String name = context.computeOnClient(client -> client.player.getGameProfile().name());
			context.waitTicks(60);

			context.runOnClient(client -> client.options.setCameraType(CameraType.THIRD_PERSON_FRONT));
			for (int kind = 0; kind < 6; kind++) {
				int shape = kind;
				style(context, style -> {
					style.hat.on = true;
					style.hat.kind = shape;
				});
				context.waitTicks(5);
				shot(context, "h-hat-" + kind);
			}
			style(context, style -> {
				style.hat.rainbow = true;
				style.hat.kind = 0;
			});
			run(game, "item replace entity @a armor.head with diamond_helmet");
			context.waitTicks(5);
			shot(context, "h-hat-helmet");
			run(game, "item replace entity @a armor.head with air");

			// ---- the pet becomes small and sits down
			run(game, "summon armor_stand 1.6 -60 1.5 {Invisible:1b,NoGravity:1b,Small:1b,equipment:{head:{id:\"dragon_head\",count:1}}}");
			run(game, "summon armor_stand 1.6 -58.7 1.5 {Invisible:1b,Marker:1b,CustomNameVisible:1b,CustomName:[{text:\"[Lv100] \",color:\"gray\"},{text:\"" + name + "'s Golden Dragon\",color:\"gold\"}]}");
			style(context, style -> {
				style.hat.on = false;
				style.buddy.on = true;
			});
			context.waitTicks(20);
			shot(context, "h-buddy");
			style(context, style -> style.buddy.side = 1);
			run(game, "item replace entity @e[type=armor_stand,limit=1,nbt={Small:1b}] armor.head with zombie_head");
			context.waitTicks(15);
			context.waitTicks(5);
			shot(context, "h-buddy-right");
			run(game, "kill @e[type=armor_stand]");
			style(context, style -> style.buddy.on = false);

			// ---- moving capes
			run(game, "item replace entity @a armor.chest with air");
			context.runOnClient(client -> client.options.setCameraType(CameraType.THIRD_PERSON_BACK));
			expect(context.computeOnClient(client -> Capes.capes().contains("my moving.gif")), "the GIF is not in the list");
			for (String cape : List.of("Living aurora", "Living galaxy", "Lava", "Starfall", "Rainbow flow", "my moving.gif")) {
				style(context, style -> {
					style.cape.on = true;
					style.cape.wings = "None";
					style.cape.cape = cape;
				});
				context.waitTicks(30);
				String file = "h-cape-" + cape.replaceAll("[ .]", "-").toLowerCase();
				shot(context, file + "-1");
				context.waitTicks(19);
				shot(context, file + "-2");
				int frames = context.computeOnClient(client -> Capes.frames());
				expect(frames >= (cape.endsWith("gif") ? 4 : 10), cape + " has " + frames + " pictures");
			}
			style(context, style -> style.cape.on = false);

			// ---- glint
			context.runOnClient(client -> client.options.setCameraType(CameraType.FIRST_PERSON));
			context.waitTicks(5);
			shot(context, "h-glint-normal");
			style(context, style -> {
				style.glint.on = true;
				style.glint.color = 0xFF3040;
			});
			context.waitTicks(5);
			shot(context, "h-glint-red");
			style(context, style -> style.glint.rainbow = true);
			context.waitTicks(5);
			shot(context, "h-glint-rainbow");
			style(context, style -> style.glint.on = false);
			context.waitTicks(5);
			shot(context, "h-glint-off");
			for (int i = 0; i < 3; i++) {
				command(context, "/avx customize");
				context.waitForScreen(MainScreen.class);
				context.getInput().setCursorPos(800, 500);
				context.getInput().scroll(-15 * i);
				context.waitTicks(5);
				shot(context, "h-page-" + i);
				context.setScreen(() -> null);
			}
			// The new options opened, on every tab that has some.
			int[][] rows = {{477, 0}, {477, 1}, {602, 1}, {602, 2}};
			for (int i = 0; i < rows.length; i++) {
				command(context, "/avx customize");
				context.waitForScreen(MainScreen.class);
				context.waitTicks(3);
				click(context, rows[i][0], 128);
				context.getInput().setCursorPos(500, 300);
				context.getInput().scroll(-rows[i][1]);
				context.waitTicks(5);
				click(context, 500, 250);
				context.waitTicks(8);
				shot(context, "h-options-" + i);
				context.getInput().scroll(-3);
				context.waitTicks(8);
				shot(context, "h-more-" + i);
				context.setScreen(() -> null);
			}
		}
	}

	/** A square that changes its color, 100 ms for each picture. */
	private static byte[] gif(int... colors) throws IOException {
		ByteArrayOutputStream bytes = new ByteArrayOutputStream();
		ImageWriter writer = ImageIO.getImageWritersByFormatName("gif").next();
		try (var out = ImageIO.createImageOutputStream(bytes)) {
			writer.setOutput(out);
			writer.prepareWriteSequence(null);
			for (int color : colors) {
				BufferedImage image = new BufferedImage(20, 32, BufferedImage.TYPE_INT_RGB);
				for (int i = 0; i < 640; i++) image.setRGB(i % 20, i / 20, color);
				IIOMetadata data = writer.getDefaultImageMetadata(new ImageTypeSpecifier(image), null);
				IIOMetadataNode root = (IIOMetadataNode) data.getAsTree("javax_imageio_gif_image_1.0");
				IIOMetadataNode control = (IIOMetadataNode) root.getElementsByTagName("GraphicControlExtension").item(0);
				control.setAttribute("delayTime", "10");
				data.setFromTree("javax_imageio_gif_image_1.0", root);
				writer.writeToSequence(new IIOImage(image, null, data), null);
			}
			writer.endWriteSequence();
		}
		return bytes.toByteArray();
	}
}
