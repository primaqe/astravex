package dev.astravex.ui;

import dev.astravex.Astravex;
import dev.astravex.Settings;
import dev.astravex.game.Text;
import dev.astravex.ui.Ui.Type;
import dev.astravex.update.Updater;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.util.Util;

import java.util.List;
import java.util.function.BiConsumer;
import java.util.function.Predicate;
import java.util.stream.Stream;

final class SettingsPage extends Page {
	private sealed interface Row {
		String group();
	}

	private record Switch(String group, String name, String text, Predicate<Settings> get, BiConsumer<Settings, Boolean> set) implements Row {
	}

	private record Version(String group) implements Row {
	}

	private record Hotkey(String group, String name) implements Row {
	}

	private static final List<Row> ROWS = Stream.<Row>concat(Stream.of(
			new Version("Updates"),
			new Switch("Updates", "Look for updates", "Checks for a new Astravex once an hour and tells you about it", s -> s.updates, (s, on) -> s.updates = on),
			new Switch("On your screen", "Money on screen", "Shows what your current activity earns", s -> s.moneyHud, (s, on) -> s.moneyHud = on),
			new Switch("On your screen", "Ready check", "Warns when your gear is wrong as a fight begins", s -> s.readyCheck, (s, on) -> s.readyCheck = on),
			new Switch("On your screen", "Ghost runs", "Shows your routes and the ghost of your best run", s -> s.ghosts, (s, on) -> s.ghosts = on),
			new Switch("Sound and data", "Sounds", "For alerts, warnings and records", s -> s.sounds, (s, on) -> s.sounds = on),
			new Switch("Sound and data", "Live prices", "Downloads public market prices every 3 minutes while you're on SkyBlock", s -> s.livePrices, (s, on) -> s.livePrices = on),
			new Switch("Sound and data", "Remember island chests", "So the item finder can lead you to them", s -> s.chests, (s, on) -> s.chests = on)), Hotkeys.ALL.stream().map(name -> new Hotkey("Hotkeys", name))).toList();

	/** Where a search led to. */
	private static String wanted;

	private final Astravex mod;
	private final Updater updater;
	private final double[] knobs = new double[ROWS.size()];
	private long lastFrame = Util.getMillis();

	SettingsPage(Area area, Astravex mod, Updater updater) {
		super(area);
		this.mod = mod;
		this.updater = updater;
		for (int i = 0; i < knobs.length; i++) knobs[i] = on(i);
		for (int i = 0; i < ROWS.size(); i++) {
			if (wanted != null && name(ROWS.get(i)).equals(wanted)) mark(i);
		}
		wanted = null;
	}

	private static String name(Row row) {
		return switch (row) {
			case Switch data -> data.name;
			case Hotkey data -> "Hotkey: " + Hotkeys.title(data.name);
			case Version ignored -> "Version and updates";
		};
	}

	/** Everything on this page for the search. */
	static List<SearchPage.Found> find(Astravex mod) {
		return ROWS.stream().map(row -> {
			Runnable open = () -> {
				wanted = name(row);
				SearchPage.go(MainScreen.Part.SETTINGS, "");
			};
			return row instanceof Switch data ? new SearchPage.Found("Settings", Ui.Icon.SETTINGS, data.name, data.text, "", () -> data.get.test(mod.settings()), () -> {
				data.set.accept(mod.settings(), !data.get.test(mod.settings()));
				mod.changed();
			}, open, null, 0) : SearchPage.Found.of("Settings", Ui.Icon.SETTINGS, name(row), row instanceof Hotkey data ? "Now: " + Hotkeys.name(Hotkeys.get(data.name)) : "Look for a new Astravex",
					row instanceof Hotkey ? "hotkeys keys keybinds controls" : "download", open);
		}).toList();
	}

	@Override
	String title() {
		return "Settings";
	}

	@Override
	String subtitle() {
		return "Everything is saved right away  ·  " + prices(mod);
	}

	static String prices(Astravex mod) {
		return mod.market.time() == 0 ? "No prices yet" : "Prices: " + Text.ago(mod.market.time(), System.currentTimeMillis());
	}

	@Override
	int rowHeight() {
		return 28;
	}

	@Override
	int rowCount() {
		return ROWS.size();
	}

	@Override
	String section(int index) {
		String group = ROWS.get(index).group();
		return index > 0 && ROWS.get(index - 1).group().equals(group) ? null : group;
	}

	private int on(int index) {
		return ROWS.get(index) instanceof Switch data && data.get.test(mod.settings()) ? 1 : 0;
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
		for (int i = 0; i < knobs.length; i++) knobs[i] = Ui.approach(knobs[i], on(i), seconds, 16);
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
		if (ROWS.get(index) instanceof Hotkey data) {
			Ui.surface(graphics, row.x(), row.y(), row.width(), row.height(), hovered);
			hotkey(graphics, row, Hotkeys.title(data.name), Hotkeys.get(data.name), mouseX, mouseY);
			return;
		}
		if (!(ROWS.get(index) instanceof Switch data)) {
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
		Ui.surface(graphics, row.x(), row.y(), row.width(), row.height(), hovered);
		words(graphics, row, row.x() + 10, row.right() - 36, data.name, data.text);
		Ui.toggle(graphics, row.right() - 26, row.y() + 10, knobs[index]);
	}

	@Override
	boolean clickRow(int index, Area row, double x, double y) {
		if (ROWS.get(index) instanceof Hotkey data) return clickHotkey(row, Hotkeys.get(data.name), x, y);
		if (!(ROWS.get(index) instanceof Switch data)) {
			if (button() == null || !act(row).contains(x, y)) return false;
			if (updater.offered() != null) updater.download();
			else updater.check(System.currentTimeMillis());
			return true;
		}
		data.set.accept(mod.settings(), !data.get.test(mod.settings()));
		mod.changed();
		return true;
	}
}
