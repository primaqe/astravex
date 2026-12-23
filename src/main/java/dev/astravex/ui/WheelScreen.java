package dev.astravex.ui;

import dev.astravex.extra.Emotes;
import dev.astravex.extra.Extras;
import dev.astravex.ui.Ui.Icon;
import dev.astravex.ui.Ui.Type;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Util;

import java.util.Arrays;
import java.util.List;

/** Places, menus or emotes in a circle: hold the key, point at one, let go. */
public final class WheelScreen extends Screen {
	private static final int DEAD_ZONE = 22;

	/** @param run called after the wheel has closed */
	private record Entry(String name, Runnable run) {
	}

	private final KeyMapping key;
	private final List<Entry> entries;
	private final String emptyText;
	private final long opened = Util.getMillis();
	private int chosen = -1;

	/** @param key letting go of it chooses; null to choose with a click only */
	private WheelScreen(KeyMapping key, String title, List<Entry> entries, String emptyText) {
		super(Component.literal(title));
		this.key = key;
		this.entries = entries;
		this.emptyText = emptyText;
	}

	public static WheelScreen places(KeyMapping key) {
		return new WheelScreen(key, "Quick wheel", Extras.style().wheel.entries.stream().filter(entry -> !entry.name().isBlank() && !entry.command().isBlank())
				.map(entry -> new Entry(entry.name(), () -> MainScreen.run(entry.command().strip().replaceFirst("^/", "")))).toList(), "Your wheel is empty, fill it with /avx customize");
	}

	public static WheelScreen emotes(KeyMapping key) {
		return new WheelScreen(key, "Emotes", Arrays.stream(Emotes.Kind.values()).map(kind -> new Entry(kind.title, () -> Emotes.play(kind))).toList(), "");
	}

	private int radius() {
		return Math.min(92, height / 2 - 34);
	}

	private int at(double mouseX, double mouseY) {
		double x = mouseX - width / 2.0;
		double y = mouseY - height / 2.0;
		if (entries.isEmpty() || Math.hypot(x, y) < DEAD_ZONE) return -1;
		double turn = Math.atan2(x, -y) / (Math.PI * 2);
		return Math.floorMod(Math.round(turn * entries.size()), entries.size());
	}

	private void choose(double mouseX, double mouseY) {
		int index = at(mouseX, mouseY);
		minecraft.gui.setScreen(null);
		if (index >= 0) entries.get(index).run.run();
	}

	@Override
	public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
		graphics.fill(0, 0, width, height, Ui.alpha(0, (int) (0x70 * Ui.easeOut((Util.getMillis() - opened) / 160.0))));
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
		super.extractRenderState(graphics, mouseX, mouseY, delta);
		int x = width / 2;
		int y = height / 2;
		chosen = at(mouseX, mouseY);
		double open = Ui.easeOut((Util.getMillis() - opened) / 200.0);
		double radius = radius() * (0.7 + 0.3 * open);
		Ui.arc(graphics, x, y, radius, 1, 0, 1, 0x28FFFFFF);
		int count = entries.size();
		if (chosen >= 0) {
			double middle = chosen / (double) count;
			double half = 0.5 / count;
			double from = Math.floorMod((long) Math.round((middle - half) * 72), 72) / 72.0;
			double to = from + half * 2;
			Ui.arc(graphics, x, y, DEAD_ZONE + 5, 3, from, to, Ui.ACCENT);
		}
		Ui.round(graphics, x - DEAD_ZONE, y - DEAD_ZONE, DEAD_ZONE * 2, DEAD_ZONE * 2, DEAD_ZONE, 0xE00C0C12);
		Ui.icon(graphics, chosen < 0 ? Icon.CLOSE : Icon.LOGO, x - 6, y - 6, 12, chosen < 0 ? Ui.MUTED : Ui.ACCENT_TEXT);
		for (int i = 0; i < count; i++) {
			double angle = i * Math.PI * 2 / count;
			String name = Ui.trim(Type.BODY, entries.get(i).name(), 90);
			int w = Math.max(58, Ui.width(Type.BODY, name) + 20);
			int h = 21;
			// Wide labels on the sides need more room than those above and below.
			int left = x + (int) Math.round(Math.sin(angle) * (radius + 18)) - w / 2;
			int top = y - (int) Math.round(Math.cos(angle) * radius) - h / 2;
			Ui.shadow(graphics, left, top, w, h, 0x70000000);
			Ui.round(graphics, left, top, w, h, 6, 0xE80C0C12);
			if (i == chosen) Ui.tinted(graphics, left, top, w, h, Ui.ACCENT, true);
			else Ui.border(graphics, left, top, w, h, 6, Ui.DIVIDER);
			Ui.center(graphics, i == chosen ? Type.BOLD : Type.BODY, name, left + w / 2, top + 7, i == chosen ? 0xFFFFFFFF : Ui.TEXT);
		}
		if (count == 0) Ui.center(graphics, Type.BODY, emptyText, x, y + 40, Ui.TEXT);
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		if (event.button() == 0) choose(event.x(), event.y());
		return true;
	}

	@Override
	public boolean mouseReleased(MouseButtonEvent event) {
		if (key != null && key.matchesMouse(event)) choose(event.x(), event.y());
		return true;
	}

	@Override
	public boolean keyReleased(KeyEvent event) {
		if (key == null || !key.matches(event)) return super.keyReleased(event);
		choose(minecraft.mouseHandler.getScaledXPos(minecraft.getWindow()), minecraft.mouseHandler.getScaledYPos(minecraft.getWindow()));
		return true;
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}
}
