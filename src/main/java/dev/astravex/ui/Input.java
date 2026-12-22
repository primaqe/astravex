package dev.astravex.ui;

import dev.astravex.ui.Ui.Icon;
import dev.astravex.ui.Ui.Type;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.util.Util;
import org.lwjgl.glfw.GLFW;

/** A line of text to type into. */
final class Input {
	Area area;
	/** Drawn by its row instead of the page. */
	boolean inRow;
	private final String hint;
	private final Icon icon;
	Runnable changed;
	String text = "";
	boolean focused;

	Input(Area area, String hint, Icon icon, Runnable changed) {
		this.area = area;
		this.hint = hint;
		this.icon = icon;
		this.changed = changed;
	}

	void set(String text) {
		this.text = text;
		changed.run();
	}

	void draw(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
		Ui.surface(graphics, area.x(), area.y(), area.width(), area.height(), area.contains(mouseX, mouseY));
		if (focused) Ui.border(graphics, area.x(), area.y(), area.width(), area.height(), 5, Ui.alpha(Ui.ACCENT, 0xA0));
		int x = area.x() + 7;
		int y = area.y() + (area.height() - 7) / 2;
		if (icon != null) {
			Ui.icon(graphics, icon, x, y - 1, 8, text.isEmpty() ? Ui.FAINT : Ui.ACCENT_TEXT);
			x += 13;
		}
		int room = area.right() - 7 - x;
		// Show the end of a text that is too long, because that is where the typing happens.
		String shown = text;
		while (Ui.width(Type.BODY, shown) > room) shown = shown.substring(1);
		boolean caret = focused && Util.getMillis() / 500 % 2 == 0;
		if (text.isEmpty()) Ui.text(graphics, Type.BODY, Ui.trim(Type.BODY, hint, room), x + 2, y, Ui.FAINT);
		else Ui.text(graphics, Type.BODY, shown, x, y, Ui.TEXT);
		int end = text.isEmpty() ? x : x + Ui.width(Type.BODY, shown) + 1;
		if (caret) graphics.fill(end, y - 2, end + 1, y + 9, Ui.ACCENT_TEXT);
	}

	boolean type(CharacterEvent event) {
		if (!focused || !event.isAllowedChatCharacter() || text.length() >= 60) return false;
		set(text + event.codepointAsString());
		return true;
	}

	boolean key(KeyEvent event) {
		if (!focused) return false;
		boolean control = Minecraft.getInstance().hasControlDown();
		if (event.key() == GLFW.GLFW_KEY_BACKSPACE) {
			if (!text.isEmpty()) set(control ? text.stripTrailing().replaceAll("\\S+$", "") : text.substring(0, text.offsetByCodePoints(text.length(), -1)));
			return true;
		}
		if (control && event.key() == GLFW.GLFW_KEY_V) {
			String pasted = (text + Minecraft.getInstance().keyboardHandler.getClipboard().replaceAll("\\s+", " "));
			set(pasted.substring(0, Math.min(60, pasted.length())));
			return true;
		}
		return false;
	}
}
