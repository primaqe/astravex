package dev.astravex.ui;

import dev.astravex.Astravex;
import dev.astravex.Style;
import dev.astravex.Watcher;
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
import org.lwjgl.glfw.GLFW;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;
import java.util.stream.Stream;

/** The mod's menu: parts on the left, the chosen one on the right. */
public final class MainScreen extends Screen {
	private static final int NAV_WIDTH = 116;

	/** The parts of the mod in the order of the menu, with what belongs together next to each other. */
	public enum Part {
		ITEMS("Inventory", "Items", Icon.ITEMS), CRAFTING("Inventory", "Crafting", Icon.CRAFT),
		MONEY("Economy", "Money", Icon.MONEY), TRADES("Economy", "Trades", Icon.TRADES), FLIPS("Economy", "Craft flips", Icon.FLIPS),
		GOALS("Progress", "Goals", Icon.GOALS), BESTIARY("Progress", "Bestiary", Icon.BESTIARY),
		READY("Fights and runs", "Ready check", Icon.READY), LAB("Fights and runs", "Gear lab", Icon.LAB), GHOSTS("Fights and runs", "Ghost runs", Icon.GHOST),
		SIZE("Looks", "Your player", Icon.SIZE), CUSTOMIZE("Looks", "Customize", Icon.CUSTOMIZE), OVERLAY("Looks", "Overlay", Icon.OVERLAY),
		SETTINGS("", "Settings", Icon.SETTINGS),
		/** These have no place in the list. */
		BOXES("", "Chosen mobs and blocks", Icon.OVERLAY),		HELP("", "Commands", Icon.SEARCH), SEARCH("", "Search", Icon.SEARCH);

		final String group;
		final String title;
		final Icon icon;

		Part(String group, String title, Icon icon) {
			this.group = group;
			this.title = title;
			this.icon = icon;
		}
	}

	private static Part last = Part.ITEMS;

	/** One of several pages of a part. */
	private record Tab(Part part, String title, String command, Predicate<Style> on) {
	}

	private static final List<Tab> TABS = List.of(
			new Tab(Part.ITEMS, "Find", "items", style -> true), new Tab(Part.ITEMS, "History", "history", style -> style.belongings.history),
			new Tab(Part.ITEMS, "Loans", "loans", style -> style.belongings.loans), new Tab(Part.ITEMS, "Tidy up", "tidy", style -> style.belongings.tidy),
			new Tab(Part.CRAFTING, "Recipes", "crafting", style -> true), new Tab(Part.CRAFTING, "Shopping list", "shopping", style -> style.shopping.on),
			new Tab(Part.CRAFTING, "Finish item", "upgrades", style -> style.belongings.finish),
			new Tab(Part.TRADES, "Trades", "trades", style -> true), new Tab(Part.TRADES, "Orders", "orders", style -> style.orders.on), new Tab(Part.TRADES, "Sell planner", "sell", style -> style.seller),
			new Tab(Part.SIZE, "Size", "size", style -> true), new Tab(Part.SIZE, "Fitting room", "fitting", style -> style.fitting));
	private static final Map<Part, Integer> CHOSEN = new EnumMap<>(Part.class);

	private static List<Tab> tabs(Part part) {
		return TABS.stream().filter(tab -> tab.part == part).toList();
	}

	/** Chooses the page a part will open with. */
	public static void tab(Part part, int tab) {
		if (part == Part.GOALS) GoalsPage.tab = tab;
		else CHOSEN.put(part, tab);
	}

	/** Those that are switched on, or none if there is nothing to choose. */
	private List<Tab> shownTabs() {
		List<Tab> shown = tabs(last).stream().filter(tab -> tab.on.test(mod.settings().style)).toList();
		return shown.size() > 1 && !live() ? shown : List.of();
	}

	private int chosenTab(Part part) {
		int tab = CHOSEN.getOrDefault(part, 0);
		List<Tab> all = tabs(part);
		return tab < all.size() && all.get(tab).on.test(mod.settings().style) ? tab : 0;
	}

	private Area tabArea() {
		return new Area(main.x() + 10, main.y() + 9, main.width() - 20, 18);
	}

	/** For the search. */
	static List<SearchPage.Found> find(Astravex mod) {
		return TABS.stream().filter(tab -> tabs(tab.part).indexOf(tab) > 0 && tab.on.test(mod.settings().style)).map(tab -> SearchPage.Found.of("Pages", tab.part.icon, tab.title, SearchPage.help(tab.command), "", () -> {
			tab(tab.part, tabs(tab.part).indexOf(tab));
			SearchPage.go(tab.part, "");
		})).toList();
	}

	/** Whether the player sees the world and not a menu. */
	public static boolean showsWorld() {
		Screen screen = Minecraft.getInstance().gui.screen();
		return screen == null || screen instanceof net.minecraft.client.gui.screens.ChatScreen || screen instanceof MainScreen main && main.live();
	}

	/** The theme with a color of the player's choice. */
	public static int ownTheme() {
		return Ui.THEMES.size() - 1;
	}

	/** Parts can be switched off like everything else. */
	private List<Part> parts() {
		Style.Goals goals = mod.settings().style.goals;
		return Stream.of(Part.values()).filter(part -> switch (part) {
			case FLIPS -> goals.flips;
			case GOALS -> goals.collections || goals.skills || goals.accessories || goals.museum;
			case BOXES, HELP, SEARCH -> false;
			default -> true;
		}).toList();
	}

	private final Astravex mod;
	private final Watcher watcher;
	private String query;
	private Area nav;
	private Area main;
	private Page page;
	/** Smaller on small screens, so that all parts fit. */
	private int navRow;
	/** Space between two groups. With enough of it they have titles, otherwise only a line. */
	private int navGap;
	private boolean pricesShown;
	private double marker = -1;
	private long lastFrame = Util.getMillis();

	/** @param part null for the one that was open last */
	public MainScreen(Astravex mod, Watcher watcher, Part part, String query) {
		super(Component.literal("Astravex"));
		this.mod = mod;
		this.watcher = watcher;
		this.query = query;
		if (part != null) last = part;
		else if (hidden(last)) last = Part.ITEMS;
	}

	private static boolean hidden(Part part) {
		return part == Part.BOXES || part == Part.HELP || part == Part.SEARCH;
	}

	/** Opens a part from anywhere, also from the live view. */
	void go(Part part, String query) {
		this.query = query;
		last = part;
		layout();
	}

	@Override
	protected void init() {
		layout();
	}

	boolean live() {
		return (last == Part.CUSTOMIZE || last == Part.OVERLAY) && CustomizePage.live() && minecraft.level != null;
	}

	/** The live view leaves the right side free for the game. */
	void layout() {
		Ui.theme(mod.settings().style.theme);
		int totalWidth = Math.min(width - 24, 760);
		int totalHeight = Math.min(height - 24, 470);
		int x = (width - totalWidth) / 2;
		int y = (height - totalHeight) / 2;
		nav = new Area(x, y, NAV_WIDTH, totalHeight);
		int room = totalHeight - 36 - 44;
		int rows = parts().size() - 1;
		int groups = (int) parts().stream().map(part -> part.group).distinct().count() - 1;
		navGap = (room - 16 - groups * 15) / rows >= 14 ? 15 : 5;
		navRow = Math.min(19, titled() ? (room - 16 - groups * navGap) / rows : (totalHeight - 64 - (groups - 1) * navGap) / (rows + 1));
		// Then the age of the prices is only in the settings.
		pricesShown = navRow >= 12;
		if (!pricesShown) navRow = Math.min(12, (totalHeight - 52 - (groups - 1) * navGap) / (rows + 1));
		main = live() ? new Area(10, y, Math.min(330, width / 2), totalHeight) : new Area(x + NAV_WIDTH + 6, y, totalWidth - NAV_WIDTH - 6, totalHeight);
		open(last);
	}

	void open(Part part) {
		if (!hidden(part) && !parts().contains(part)) part = Part.CUSTOMIZE;
		last = part;
		Area main = shownTabs().isEmpty() ? this.main : new Area(this.main.x(), this.main.y() + 24, this.main.width(), this.main.height() - 24);
		int tab = chosenTab(part);
		page = switch (part) {
			case ITEMS -> switch (tab) {
				case 1 -> new HistoryPage(main, mod);
				case 2 -> new LoansPage(main, mod);
				case 3 -> new TidyPage(main, mod);
				default -> new ItemsPage(main, mod, query);
			};
			case CRAFTING -> switch (tab) {
				case 1 -> new ShoppingPage(main, mod);
				case 2 -> new FinishPage(main, mod);
				default -> new CraftPage(main, mod);
			};
			case MONEY -> new MoneyPage(main, mod);
			case TRADES -> switch (tab) {
				case 1 -> new OrdersPage(main, mod);
				case 2 -> new SellPage(main, mod);
				default -> new TradesPage(main, mod);
			};
			case FLIPS -> new FlipsPage(main, mod);
			case GOALS -> new GoalsPage(main, mod);
			case READY -> new ReadyPage(main, mod, watcher);
			case GHOSTS -> new GhostPage(main, mod);
			case LAB -> new LabPage(main, mod, watcher);
			case BESTIARY -> new BestiaryPage(main, mod);
			case SIZE -> tab == 1 ? new FittingPage(main, mod) : new SizePage(main, mod);
			case BOXES -> new BoxesPage(main, mod);
			case HELP -> new HelpPage(main);
			case SEARCH -> new SearchPage(main, mod, query, parts());
			case CUSTOMIZE -> new CustomizePage(main, mod, false);
			case OVERLAY -> new CustomizePage(main, mod, true);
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

	/** Small screens only have room for the icon. */
	private Area searchBox() {
		return titled() ? new Area(nav.x() + 7, nav.y() + 31, nav.width() - 14, 16) : new Area(nav.right() - 21, nav.y() + 10, 15, 15);
	}

	private boolean titled() {
		return navGap > 5;
	}

	private boolean first(Part part) {
		int index = parts().indexOf(part);
		return index == 0 || !parts().get(index - 1).group.equals(part.group);
	}

	private Area navRow(Part part) {
		int y = nav.bottom() - 8 - navRow;
		if (part != Part.SETTINGS) {
			List<Part> before = parts().subList(0, parts().indexOf(part) + 1);
			int gaps = (int) before.stream().filter(this::first).count() - (titled() ? 0 : 1);
			y = nav.y() + (titled() ? 50 : 36) + (before.size() - 1) * navRow + gaps * navGap;
		}
		return new Area(nav.x() + 6, y, nav.width() - 12, navRow > 13 ? navRow - 2 : navRow);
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
		List<Tab> tabs = shownTabs();
		if (!tabs.isEmpty()) Page.tabs(graphics, tabArea(), tabs.stream().map(Tab::title).toList(), tabs.indexOf(tabs(last).get(chosenTab(last))), mouseX, mouseY);
		page.draw(graphics, mouseX, mouseY);
		if (!page.tooltip.isEmpty()) Ui.tooltip(graphics, page.tooltip, mouseX, mouseY, last.icon.color);
	}

	private void drawNav(GuiGraphicsExtractor graphics, int mouseX, int mouseY, double seconds) {
		Ui.panel(graphics, nav.x(), nav.y(), nav.width(), nav.height());
		Ui.glow(graphics, nav.x() + 17, nav.y() + 17, 15, Ui.alpha(Ui.ACCENT, 0xA0));
		Ui.icon(graphics, Icon.LOGO, nav.x() + 11, nav.y() + 11, 12, 0xFFFFFFFF);
		Ui.text(graphics, Type.TITLE, "Astra", nav.x() + 29, nav.y() + 9, Ui.TEXT);
		Ui.text(graphics, Type.TITLE, "vex", nav.x() + 29 + Ui.width(Type.TITLE, "Astra"), nav.y() + 9, Ui.ACCENT_TEXT);

		Area search = searchBox();
		boolean onSearch = search.contains(mouseX, mouseY);
		if (titled()) {
			Ui.surface(graphics, search.x(), search.y(), search.width(), search.height(), onSearch || last == Part.SEARCH);
			Ui.icon(graphics, Icon.SEARCH, search.x() + 6, search.y() + 4, 8, onSearch ? Ui.TEXT : Ui.FAINT);
			Ui.text(graphics, Type.BODY, "Search", search.x() + 18, search.y() + 5, onSearch ? Ui.TEXT : Ui.MUTED);
			Ui.right(graphics, Type.SMALL, "Ctrl F", search.right() - 6, search.y() + 5, Ui.FAINT);
		} else {
			if (onSearch || last == Part.SEARCH) Ui.round(graphics, search.x(), search.y(), search.width(), search.height(), 4, Ui.ELEMENT);
			Ui.icon(graphics, Icon.SEARCH, search.x() + 3, search.y() + 3, 9, onSearch || last == Part.SEARCH ? Ui.ACCENT_TEXT : Ui.MUTED);
		}
		if (hidden(last)) {
			marker = -1;
		} else {
			int target = navRow(last).y();
			marker = marker < 0 ? target : Ui.approach(marker, target, seconds, 18);
			Ui.round(graphics, nav.x() + 6, (int) Math.round(marker), nav.width() - 12, navRow(last).height(), 4, Ui.alpha(last.icon.color, 0x38));
		}
		for (Part part : parts()) {
			Area row = navRow(part);
			if (first(part) && part != Part.SETTINGS) {
				if (titled()) {
					Ui.text(graphics, Type.SMALL, part.group, row.x() + 7, row.y() - 9, Ui.FAINT);
					int line = row.x() + 13 + Ui.width(Type.SMALL, part.group);
					Ui.hairline(graphics, line, row.y() - 5, row.right() - 4 - line, Ui.DIVIDER);
				} else if (part != parts().getFirst()) {
					Ui.hairline(graphics, row.x() + 4, row.y() - 4, row.width() - 8, Ui.DIVIDER);
				}
			}
			boolean over = row.contains(mouseX, mouseY);
			if (over && part != last) Ui.round(graphics, row.x(), row.y(), row.width(), row.height(), 4, Ui.ELEMENT);
			Ui.icon(graphics, part.icon, row.x() + 7, row.y() + (row.height() - 9) / 2, 9, part.icon.color);
			Ui.text(graphics, part == last ? Type.BOLD : Type.BODY, part.title, row.x() + 22, row.y() + (row.height() - 7) / 2, part == last ? 0xFFFFFFFF : over ? Ui.TEXT : Ui.MUTED);
		}
		Area settings = navRow(Part.SETTINGS);
		Ui.hairline(graphics, settings.x() + 4, settings.y() - (pricesShown ? 18 : 5), settings.width() - 8, Ui.DIVIDER);
		if (pricesShown) Ui.text(graphics, Type.SMALL, SettingsPage.prices(mod), settings.x() + 7, settings.y() - 12, Ui.FAINT);
	}

	private void click() {
		minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK.value(), 1.2f, 0.18f));
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		if (event.button() != 0) return page.otherButton(event) || super.mouseClicked(event, doubleClick);
		for (Part part : parts()) {
			if (live() || !navRow(part).contains(event.x(), event.y())) continue;
			go(part, query);
			click();
			return true;
		}
		if (!live() && searchBox().contains(event.x(), event.y())) {
			go(Part.SEARCH, "");
			click();
			return true;
		}
		List<Tab> tabs = shownTabs();
		int tab = tabs.isEmpty() ? -1 : Page.tabAt(tabArea(), tabs.size(), event.x(), event.y());
		if (tab >= 0) {
			tab(last, tabs(last).indexOf(tabs.get(tab)));
			go(last, "");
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
		return page.move(event.x(), event.y()) || super.mouseDragged(event, dx, dy);
	}

	@Override
	public boolean mouseReleased(MouseButtonEvent event) {
		page.letGo();
		return super.mouseReleased(event);
	}

	@Override
	public boolean mouseScrolled(double x, double y, double scrollX, double scrollY) {
		page.scroll(scrollY);
		return true;
	}

	@Override
	public boolean keyPressed(KeyEvent event) {
		if (event.key() == GLFW.GLFW_KEY_F && minecraft.hasControlDown() && !page.waiting()) {
			go(Part.SEARCH, "");
			return true;
		}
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
