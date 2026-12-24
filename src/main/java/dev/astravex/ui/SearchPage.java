package dev.astravex.ui;

import dev.astravex.Astravex;
import dev.astravex.feature.ItemIndex;
import dev.astravex.game.Catalog;
import dev.astravex.game.Look;
import dev.astravex.game.Text;
import dev.astravex.ui.Ui.Icon;
import dev.astravex.ui.Ui.Type;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.function.BooleanSupplier;

/** One search for everything: pages, features, their options, settings, commands, your items and recipes. */
final class SearchPage extends Page {
	private static final int MOST = 8;

	/**
	 * @param more words it can be found with that are not shown
	 * @param get  whether it is on, or null if it has no switch
	 */
	record Found(String group, Icon icon, String name, String text, String more, BooleanSupplier get, Runnable flip, Runnable open, Look look, int color) {
		static Found of(String group, Icon icon, String name, String text, String more, Runnable open) {
			return new Found(group, icon, name, text, more, null, null, open, null, 0);
		}
	}

	private final Astravex mod;
	private final Input search;
	private final List<Found> pages;
	private final List<Found> all = new ArrayList<>();
	private List<Found> found = List.of();
	private int chosen;

	SearchPage(Area area, Astravex mod, String query, List<MainScreen.Part> parts) {
		super(area);
		this.mod = mod;
		pages = parts.stream().map(part -> Found.of("Pages", part.icon, part.title, help(part.name()), "", () -> go(part, ""))).toList();
		all.addAll(pages);
		all.addAll(MainScreen.find(mod));
		all.addAll(GoalsPage.find());
		all.addAll(new CustomizePage(area, mod, false).find());
		all.addAll(new CustomizePage(area, mod, true).find());
		all.addAll(SettingsPage.find(mod));
		for (HelpPage.Entry entry : HelpPage.COMMANDS) all.add(Found.of("Commands", Icon.CHEVRON, entry.command(), entry.text(), "command", () -> HelpPage.use(entry)));
		search = new Input(new Area(this.area.x(), toolbarY(), this.area.width(), LINE), "Features, options, commands, items...", Icon.SEARCH, this::search);
		inputs.add(search);
		focus(search);
		search.set(query);
	}

	static void go(MainScreen.Part part, String query) {
		if (Minecraft.getInstance().gui.screen() instanceof MainScreen screen) screen.go(part, query);
	}

	static String help(String name) {
		return HelpPage.COMMANDS.stream().filter(entry -> entry.name().equalsIgnoreCase(name)).findFirst().map(HelpPage.Entry::text).orElse("");
	}

	/** Every word has to be the beginning of one in the text, so that "hat" doesn't find "what". */
	private static boolean has(String text, String[] words) {
		String[] there = text.toLowerCase(Locale.ROOT).split("[^\\p{L}\\p{N}]+");
		return Arrays.stream(words).allMatch(word -> Arrays.stream(there).anyMatch(one -> one.startsWith(word)));
	}

	/** @return 0 for the best, or -1 if it doesn't fit */
	private static int rank(Found entry, String query, String[] words) {
		if (entry.name.toLowerCase(Locale.ROOT).startsWith(query)) return 0;
		if (has(entry.name, words)) return 1;
		return has(entry.name + " " + entry.text + " " + entry.more, words) ? 2 : -1;
	}

	private void search() {
		chosen = 0;
		toTop();
		String query = search.text.strip().toLowerCase(Locale.ROOT);
		String[] words = Arrays.stream(query.split("[^\\p{L}\\p{N}]+")).filter(word -> !word.isEmpty()).toArray(String[]::new);
		if (words.length == 0) {
			found = query.startsWith("/") ? all.stream().filter(entry -> entry.group.equals("Commands")).toList() : pages;
			return;
		}
		List<Found> result = new ArrayList<>();
		for (String group : List.of("Pages", "Features", "Options", "Settings", "Commands")) {
			if (query.startsWith("/") && !group.equals("Commands")) continue;
			all.stream().filter(entry -> entry.group.equals(group) && rank(entry, query, words) >= 0).sorted(Comparator.comparingInt(entry -> rank(entry, query, words))).limit(MOST).forEach(result::add);
		}
		if (query.length() > 1 && !query.startsWith("/")) {
			List<ItemIndex.Hit> hits = mod.index().search(search.text);
			for (ItemIndex.Hit hit : hits.subList(0, Math.min(5, hits.size()))) {
				ItemIndex.Entry entry = hit.entry();
				result.add(new Found("Your items", null, entry.name(), hit.place().label + "  ·  x" + Text.count(entry.count()), "", null, null, () -> Finder.go(mod, hit), entry.look(), entry.color()));
			}
			String text = search.text;
			if (hits.size() > 5) result.add(Found.of("Your items", Icon.ITEMS, "Show all " + hits.size(), "Opens the item finder", "", () -> {
				MainScreen.tab(MainScreen.Part.ITEMS, 0);
				go(MainScreen.Part.ITEMS, text);
			}));
			mod.catalog.search(search.text, 60).stream().filter(item -> mod.planner.canCraft(item.id())).limit(5).forEach((Catalog.Item item) ->
					result.add(new Found("Crafting", null, item.name(), "What it needs and costs", "", null, null, () -> CraftPage.show(item.id()), item.look(), item.color())));
		}
		found = result;
	}

	@Override
	int toolbar() {
		return LINE + 8;
	}

	@Override
	String title() {
		return "Search";
	}

	@Override
	String subtitle() {
		return "Click a result to go there, or use the arrow keys and Enter";
	}

	@Override
	int rowHeight() {
		return 26;
	}

	@Override
	int rowCount() {
		return found.size();
	}

	@Override
	String section(int index) {
		String group = found.get(index).group;
		return index > 0 && found.get(index - 1).group.equals(group) ? null : group;
	}

	@Override
	String emptyText() {
		return "Nothing found\nTry fewer letters or another word";
	}

	@Override
	void drawRow(GuiGraphicsExtractor graphics, int index, Area row, boolean hovered, int mouseX, int mouseY) {
		Found entry = found.get(index);
		Ui.surface(graphics, row.x(), row.y(), row.width(), row.height(), hovered);
		if (index == chosen) Ui.border(graphics, row.x(), row.y(), row.width(), row.height(), 5, Ui.alpha(Ui.ACCENT, 0x90));
		if (entry.icon == null) item(graphics, entry.look, entry.color, row.x() + 4, row.y() + 3);
		else Ui.icon(graphics, entry.icon, row.x() + 9, row.y() + 8, 10, entry.icon.color);
		words(graphics, row, row.x() + 31, row.right() - (entry.get == null ? 9 : 36), entry.name, entry.text);
		if (entry.get != null) Ui.toggle(graphics, row.right() - 26, row.y() + 9, entry.get.getAsBoolean() ? 1 : 0);
	}

	@Override
	boolean clickRow(int index, Area row, double x, double y) {
		Found entry = found.get(index);
		chosen = index;
		if (entry.flip != null && x > row.right() - 32) entry.flip.run();
		else entry.open.run();
		return true;
	}

	@Override
	void enter() {
		if (chosen < found.size()) found.get(chosen).open.run();
	}

	@Override
	boolean step(int by) {
		if (found.isEmpty()) return true;
		chosen = Math.clamp(chosen + by, 0, found.size() - 1);
		reveal(chosen);
		return true;
	}
}
