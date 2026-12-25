package dev.astravex.ui;

import dev.astravex.ui.Ui.Type;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/** Says above an anvil that a name was kept back, because the server then takes it off the item. */
public final class AnvilNote {
	private static final String TITLE = "This name is a translation and was not sent";
	private static final String TEXT = "Taking the result removes it from the item";

	private AnvilNote() {
	}

	/** With the menu's corner as the origin. @param menu how wide the menu is */
	public static void draw(GuiGraphicsExtractor graphics, int menu) {
		int width = Math.max(Ui.width(Type.BODY, TITLE), Ui.width(Type.SMALL, TEXT)) + 16;
		int x = (menu - width) / 2;
		Ui.round(graphics, x, -34, width, 29, 6, 0xF00C0C12);
		Ui.border(graphics, x, -34, width, 29, 6, Ui.alpha(Ui.GOLD, 0x90));
		Ui.text(graphics, Type.BODY, TITLE, x + 8, -28, Ui.TEXT);
		Ui.text(graphics, Type.SMALL, TEXT, x + 8, -17, Ui.MUTED);
	}
}
