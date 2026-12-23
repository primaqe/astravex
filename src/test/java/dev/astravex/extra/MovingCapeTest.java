package dev.astravex.extra;

import org.junit.jupiter.api.Test;

import javax.imageio.IIOImage;
import javax.imageio.ImageIO;
import javax.imageio.ImageTypeSpecifier;
import javax.imageio.ImageWriter;
import javax.imageio.metadata.IIOMetadata;
import javax.imageio.metadata.IIOMetadataNode;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

public class MovingCapeTest {
	/** A square that changes its color, 100 ms for each picture. */
	public static byte[] gif(int... colors) throws IOException {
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

	@Test
	void gifsKeepTheirPicturesAndTimes() throws IOException {
		List<MovingCape.Frame> frames = new ArrayList<>();
		MovingCape.gif(new ByteArrayInputStream(gif(0xFF0000, 0x00FF00, 0x0000FF)), frames::add);
		assertEquals(3, frames.size());
		assertEquals(100, frames.getFirst().millis());
	}

	@Test
	void designsMoveAndCloseTheirLoop() {
		for (String design : MovingCape.DESIGNS) {
			int[] same = {0};
			for (int i = 0; i < 400; i++) {
				double x = i % 20 / 20.0;
				double y = i / 20 / 20.0;
				if (MovingCape.color(design, x, y, 0) == MovingCape.color(design, x, y, 0.5)) same[0]++;
				int start = MovingCape.color(design, x, y, 0);
				int end = MovingCape.color(design, x, y, 1);
				for (int shift = 0; shift < 24; shift += 8) assertEquals(start >> shift & 255, end >> shift & 255, 3, design + " jumps");
			}
			assertTrue(same[0] < 390, design + " stands still");
		}
	}
}
