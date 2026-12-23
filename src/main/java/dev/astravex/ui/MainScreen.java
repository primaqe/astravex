package dev.astravex.ui;

import dev.astravex.Astravex;
import dev.astravex.Style;
import dev.astravex.Watcher;
import dev.astravex.game.Text;
import dev.astravex.ui.Ui.Icon;
import dev.astravex.ui.Ui.Type;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Util;

import java.util.List;
import java.util.stream.Stream;

/** The mod's menu: parts on the left, the chosen one on the right. */
public final class MainScreen extends Screen {
	private static final int NAV_WIDTH = 116;

	/** The parts of the mod in the order of the menu. */
	public enum Part {
		ITEMS("Items", Icon.ITEMS), CRAFTING("Crafting", Icon.CRAFT), MONEY("Money", Icon.MONEY), TRADES("Trades", Icon.TRADES), FLIPS("Craft flips", Icon.FLIPS), GOALS("Goals", Icon.GOALS),
		READY("Ready check", Icon.READY), GHOSTS("Ghost runs", Icon.GHOST), LAB("Gear lab", Icon.LAB), BESTIARY("Bestiary", Icon.BESTIARY), SIZE("Player size", Icon.SIZE), CUSTOMIZE("Customize", Icon.CUSTOMIZE),
		SETTINGS("Settings", Icon.SETTINGS),
		/** Only opens with its command and has no place in the menu. */
		HELP("Commands", Icon.SEARCH);

		final String title;
		final Icon icon;

		Part(String title, Icon icon) {
			this.title = title;
			this.icon = icon;
		}
	}

	private static Part last = Part.ITEMS;

	/** Chooses the tab the goals will open with. */
	public static void tab(int tab) {
		GoalsPage.tab = tab;
	}

	/** Parts can be switched off like everything else. */
	private List<Part> parts() {
		Style.Goals goals = mod.settings().style.goals;
		return Stream.of(Part.values()).filter(part -> switch (part) {
			case FLIPS -> goals.flips;
			case GOALS -> goals.collections || goals.skills || goals.accessories || goals.museum;
			case HELP -> false;
			default -> true;
		}).toList();
	}

	private final Astravex mod;
	private final Watcher watcher;
	private final String query;
	private Area nav;
	private Area main;
	private Page page;
	/** Smaller on small screens, so that all parts fit. */
	private int navRow;
	private double marker = -1;
	private long lastFrame = Util.getMillis();

	/** @param part null for the one that was open last */
	public MainScreen(Astravex mod, Watcher watcher, Part part, String query) {
		super(Component.literal("Astravex"));
		this.mod = mod;
		this.watcher = watcher;
		this.query = query;
		if (part != null) last = part;
		else if (last == Part.HELP) last = Part.ITEMS;
	}

	@Override
	protected void init() {
		layout();
	}

	boolean live() {
		return last == Part.CUSTOMIZE && CustomizePage.live() && minecraft.level != null;
	}

	/** The live view leaves the right side free for the game. */
	void layout() {
		Ui.theme(mod.settings().style.theme);
		int totalWidth = Math.min(width - 24, 760);
		int totalHeight = Math.min(height - 24, 470);
		int x = (width - totalWidth) / 2;
		int y = (height - totalHeight) / 2;
		nav = new Area(x, y, NAV_WIDTH, totalHeight);
		navRow = Math.min(19, (totalHeight - 36 - 48) / (parts().size() - 1));
		main = live() ? new Area(10, y, Math.min(330, width / 2), totalHeight) : new Area(x + NAV_WIDTH + 6, y, totalWidth - NAV_WIDTH - 6, totalHeight);
		open(last);
	}

	void open(Part part) {
		if (part != Part.HELP && !parts().contains(part)) part = Part.CUSTOMIZE;
		last = part;
		page = switch (part) {
			case ITEMS -> new ItemsPage(main, mod, query);
			case CRAFTING -> new CraftPage(main, mod);
			case MONEY -> new MoneyPage(main, mod);
			case TRADES -> new TradesPage(main, mod);
			case FLIPS -> new FlipsPage(main, mod);
			case GOALS -> new GoalsPage(main, mod);
			case READY -> new ReadyPage(main, mod, watcher);
			case GHOSTS -> new GhostPage(main, mod);
			case LAB -> new LabPage(main, mod, watcher);
			case BESTIARY -> new BestiaryPage(main, mod);
			case SIZE -> new SizePage(main, mod);
			case HELP -> new HelpPage(main);
			case CUSTOMIZE -> new CustomizePage(main, mod);
			case SETTINGS -> new SettingsPage(main, mod, watcher.updater());
		};
	}

	/** Closes the menu and sends a command; only ever used for something the player just clicked. */
	static void run(String command) {
		Minecraft client = Minecraft.getInstance();
		client.gui.setScreen(null);
		client.player.connection.sendCommand(command);
	}

	/** @return whether there was a route waiting for its finish */
	public static boolean finishRoute(Astravex mod) {
		return GhostPage.finish(mod);
	}

	private Area navRow(Part part) {
		int y = part == Part.SETTINGS ? nav.bottom() - 8 - navRow : nav.y() + 36 + parts().indexOf(part) * navRow;
		return new Area(nav.x() + 6, y, nav.width() - 12, navRow - 2);
	}

	@Override
	public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
		if (live()) {
			Ui.round(graphics, main.x(), main.y(), main.width(), main.height(), 8, 0xA00A0A10);
			return;
		}
		Style.Theme theme = mod.settings().style.theme;
		// Without a world there is nothing to look at behind the menu.
		switch (!theme.on || minecraft.level == null ? 0 : theme.background) {
			case 1 -> {
				graphics.fillGradient(0, 0, width, height, 0xFF0C0C12, 0xFF050507);
				Ui.glow(graphics, width / 2, 0, height, Ui.alpha(Ui.ACCENT, 0x30));
			}
			case 2 -> {
				extractBlurredBackground(graphics);
				graphics.fill(0, 0, width, height, 0x50000000);
			}
			case 3 -> graphics.fill(0, 0, width, height, 0x38000000);
			default -> Galaxy.draw(graphics, width, height, mouseX * 2f / width - 1, mouseY * 2f / height - 1, Util.getMillis());
		}
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
		super.extractRenderState(graphics, mouseX, mouseY, delta);
		long now = Util.getMillis();
		double seconds = Math.min(0.1, (now - lastFrame) / 1000.0);
		lastFrame = now;
		if (!live()) drawNav(graphics, mouseX, mouseY, seconds);
		Ui.panel(graphics, main.x(), main.y(), main.width(), main.height());
		page.draw(graphics, mouseX, mouseY);
		if (!page.tooltip.isEmpty()) Ui.tooltip(graphics, page.tooltip, mouseX, mouseY, last.icon.color);
	}

	private void drawNav(GuiGraphicsExtractor graphics, int mouseX, int mouseY, double seconds) {
		Ui.panel(graphics, nav.x(), nav.y(), nav.width(), nav.height());
		Ui.glow(graphics, nav.x() + 17, nav.y() + 17, 15, Ui.alpha(Ui.ACCENT, 0xA0));
		Ui.icon(graphics, Icon.LOGO, nav.x() + 11, nav.y() + 11, 12, 0xFFFFFFFF);
		Ui.text(graphics, Type.TITLE, "Astra", nav.x() + 29, nav.y() + 9, Ui.TEXT);
		Ui.text(graphics, Type.TITLE, "vex", nav.x() + 29 + Ui.width(Type.TITLE, "Astra"), nav.y() + 9, Ui.ACCENT_TEXT);

		if (last != Part.HELP) {
			int target = navRow(last).y();
			marker = marker < 0 ? target : Ui.approach(marker, target, seconds, 18);
			Ui.round(graphics, nav.x() + 6, (int) Math.round(marker), nav.width() - 12, navRow - 2, 4, Ui.alpha(last.icon.color, 0x38));
		}
		for (Part part : parts()) {
			Area row = navRow(part);
			boolean over = row.contains(mouseX, mouseY);
			if (over && part != last) Ui.round(graphics, row.x(), row.y(), row.width(), row.height(), 4, Ui.ELEMENT);
			Ui.icon(graphics, part.icon, row.x() + 7, row.y() + (row.height() - 9) / 2, 9, part.icon.color);
			Ui.text(graphics, part == last ? Type.BOLD : Type.BODY, part.title, row.x() + 22, row.y() + (row.height() - 7) / 2, part == last ? 0xFFFFFFFF : over ? Ui.TEXT : Ui.MUTED);
		}
		Area settings = navRow(Part.SETTINGS);
		Ui.hairline(graphics, settings.x() + 4, settings.y() - 18, settings.width() - 8, Ui.DIVIDER);
		String prices = mod.market.time() == 0 ? "No prices yet" : "Prices: " + Text.ago(mod.market.time(), System.currentTimeMillis());
		Ui.text(graphics, Type.SMALL, prices, settings.x() + 7, settings.y() - 12, Ui.FAINT);
	}

	private void click() {
		minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK.value(), 1.2f, 0.18f));
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		if (event.button() != 0) return super.mouseClicked(event, doubleClick);
		for (Part part : parts()) {
			if (live() || !navRow(part).contains(event.x(), event.y())) continue;
			open(part);
			click();
			return true;
		}
		if (page.click(event.x(), event.y())) {
			click();
			return true;
		}
		return super.mouseClicked(event, doubleClick);
	}

	@Override
	public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
		return page.drag(event.x()) || super.mouseDragged(event, dx, dy);
	}

	@Override
	public boolean mouseReleased(MouseButtonEvent event) {
		page.release();
		return super.mouseReleased(event);
	}

	@Override
	public boolean mouseScrolled(double x, double y, double scrollX, double scrollY) {
		page.scroll(scrollY);
		return true;
	}

	@Override
	public boolean keyPressed(KeyEvent event) {
		return page.key(event) || super.keyPressed(event);
	}

	@Override
	public boolean charTyped(CharacterEvent event) {
		return page.type(event) || super.charTyped(event);
	}

	@Override
	public void removed() {
		mod.save();
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}
}
