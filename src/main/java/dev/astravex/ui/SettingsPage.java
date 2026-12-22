package dev.astravex.ui;

import dev.astravex.Astravex;
import dev.astravex.Settings;
import dev.astravex.ui.Ui.Type;
import dev.astravex.update.Updater;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.util.Util;

import java.util.List;
import java.util.function.BiConsumer;
import java.util.function.Predicate;

final class SettingsPage extends Page {
	private record Row(String name, String text, Predicate<Settings> get, BiConsumer<Settings, Boolean> set) {
	}

	private static final List<Row> ROWS = List.of(
			new Row("Live prices", "Downloads public market prices every 3 minutes while you're on SkyBlock", s -> s.livePrices, (s, on) -> s.livePrices = on),
			new Row("Money on screen", "Shows what your current activity earns", s -> s.moneyHud, (s, on) -> s.moneyHud = on),
			new Row("Ready check", "Warns when your gear is wrong as a fight begins", s -> s.readyCheck, (s, on) -> s.readyCheck = on),
			new Row("Remember island chests", "So the item finder can lead you to them", s -> s.chests, (s, on) -> s.chests = on),
			new Row("Ghost runs", "Shows your routes and the ghost of your best run", s -> s.ghosts, (s, on) -> s.ghosts = on),
			new Row("Sounds", "For alerts, warnings and records", s -> s.sounds, (s, on) -> s.sounds = on),
			new Row("Look for updates", "Checks for a new Astravex once an hour and tells you about it", s -> s.updates, (s, on) -> s.updates = on));

	private final Astravex mod;
	private final Updater updater;
	private final double[] knobs = new double[ROWS.size()];
	private long lastFrame = Util.getMillis();

	SettingsPage(Area area, Astravex mod, Updater updater) {
		super(area);
		this.mod = mod;
		this.updater = updater;
		for (int i = 0; i < knobs.length; i++) knobs[i] = ROWS.get(i).get.test(mod.settings()) ? 1 : 0;
	}

	@Override
	String title() {
		return "Settings";
	}

	@Override
	String subtitle() {
		return "Everything is saved right away";
	}

	@Override
	int rowHeight() {
		return 28;
	}

	@Override
	int rowCount() {
		return ROWS.size() + 1;
	}

	@Override
	String emptyText() {
		return "";
	}

	private Area move() {
		return new Area(area.right() - 96, area.y() - 2, 96, 17);
	}

	@Override
	void drawHeading(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
		long now = Util.getMillis();
		double seconds = Math.min(0.1, (now - lastFrame) / 1000.0);
		lastFrame = now;
		for (int i = 0; i < knobs.length; i++) knobs[i] = Ui.approach(knobs[i], ROWS.get(i).get.test(mod.settings()) ? 1 : 0, seconds, 16);
		button(graphics, move(), "Move display", false, mouseX, mouseY);
	}

	@Override
	boolean clickHeading(double x, double y) {
		if (!move().contains(x, y)) return false;
		Minecraft client = Minecraft.getInstance();
		client.gui.setScreen(new Hud.MoveScreen(mod, client.gui.screen()));
		return true;
	}

	private static Area act(Area row) {
		return new Area(row.right() - 70, row.y() + 5, 60, 18);
	}

	private String button() {
		return switch (updater.state()) {
			case IDLE, CURRENT -> "Check now";
			case AVAILABLE -> "Update";
			case FAILED -> "Try again";
			default -> null;
		};
	}

	@Override
	void drawRow(GuiGraphicsExtractor graphics, int index, Area row, boolean hovered, int mouseX, int mouseY) {
		if (index == ROWS.size()) {
			Updater.State state = updater.state();
			boolean news = state == Updater.State.AVAILABLE || state == Updater.State.READY;
			if (news) Ui.tinted(graphics, row.x(), row.y(), row.width(), row.height(), Ui.ACCENT, hovered);
			else Ui.surface(graphics, row.x(), row.y(), row.width(), row.height(), hovered);
			String button = button();
			words(graphics, row, row.x() + 10, row.right() - (button == null ? 10 : 80), "Astravex " + updater.version().replaceFirst("\\+.*", ""), switch (state) {
				case UNCONNECTED -> "Updates start working once Astravex has a download page";
				case IDLE -> "Not checked yet";
				case CHECKING -> "Checking...";
				case CURRENT -> "You have the newest version";
				case AVAILABLE -> "Version " + updater.offered() + " is here";
				case LOADING -> "Downloading...";
				case READY -> "Version " + updater.offered() + " will be there after a restart";
				case FAILED -> "That didn't work, please try again";
			});
			if (button != null) button(graphics, act(row), button, news, mouseX, mouseY);
			return;
		}
		Row data = ROWS.get(index);
		Ui.surface(graphics, row.x(), row.y(), row.width(), row.height(), hovered);
		words(graphics, row, row.x() + 10, row.right() - 36, data.name, data.text);
		Ui.toggle(graphics, row.right() - 26, row.y() + 10, knobs[index]);
	}

	@Override
	boolean clickRow(int index, Area row, double x, double y) {
		if (index == ROWS.size()) {
			if (button() == null || !act(row).contains(x, y)) return false;
			if (updater.offered() != null) updater.download();
			else updater.check(System.currentTimeMillis());
			return true;
		}
		Row data = ROWS.get(index);
		data.set.accept(mod.settings(), !data.get.test(mod.settings()));
		mod.changed();
		return true;
	}
}
