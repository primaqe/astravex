package dev.astravex.ui;

import dev.astravex.Astravex;
import dev.astravex.Style;
import dev.astravex.extra.Boxes;
import dev.astravex.extra.Extras;
import dev.astravex.ui.Ui.Icon;
import dev.astravex.ui.Ui.Type;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.SpawnEggItem;
import net.minecraft.world.level.block.Block;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Where the player ticks what gets a box. */
final class BoxesPage extends Page {
	private static final List<String> TABS = List.of("Mobs and more", "Blocks");
	private static int tab;

	/** @param list 0 for entities, 1 for blocks */
	static void show(int list) {
		tab = list;
		SearchPage.go(MainScreen.Part.BOXES, "");
	}

	/** @param look null if nothing in the game shows it */
	private record Entry(Map<String, Integer> ticked, String key, String name, String text, ItemStack look) {
		private boolean on() {
			return ticked.containsKey(key);
		}
	}

	private final Astravex mod;
	private final Style.Boxes style = Extras.style().boxes;
	private final Input search;
	private final List<Entry> rows = new ArrayList<>();
	/** How many rows stand above the ones without a tick. */
	private int ticked;

	BoxesPage(Area area, Astravex mod) {
		super(area);
		this.mod = mod;
		search = new Input(new Area(this.area.x(), toolbarY() + 24, this.area.width() - 6, 18), "Search, or type a name like Zealot", Icon.SEARCH, this::refresh);
		inputs.add(search);
		focus(search);
		refresh();
	}

	/** What is ticked comes first. It only moves there with the next search, so nothing jumps away below the mouse. */
	private void refresh() {
		rows.clear();
		String query = search.text.strip();
		List<Entry> all = new ArrayList<>();
		if (tab == 0) {
			for (String name : style.names.keySet()) all.add(named(name));
			if (query.length() > 1 && style.names.keySet().stream().noneMatch(query::equalsIgnoreCase)) all.add(named(query));
		}
		all.addAll(tab == 0 ? entities() : blocks());
		String[] words = query.toLowerCase(Locale.ROOT).split("\\s+");
		all.removeIf(entry -> {
			String name = entry.name.toLowerCase(Locale.ROOT);
			for (String word : words) if (!name.contains(word)) return true;
			return false;
		});
		all.stream().filter(Entry::on).forEach(rows::add);
		ticked = rows.size();
		all.stream().filter(entry -> !entry.on()).forEach(rows::add);
		toTop();
	}

	private Entry named(String name) {
		return new Entry(style.names, name, "Named \"" + name + "\"", "Everything with this in its name tag", ItemStack.EMPTY);
	}

	private List<Entry> entities() {
		List<Entry> result = new ArrayList<>();
		for (EntityType<?> type : BuiltInRegistries.ENTITY_TYPE) {
			result.add(new Entry(style.entities, Boxes.id(type), type.getDescription().getString(), "", SpawnEggItem.byId(type).map(egg -> new ItemStack(egg)).orElse(ItemStack.EMPTY)));
		}
		result.sort(Comparator.comparing(Entry::name));
		return result;
	}

	private List<Entry> blocks() {
		List<Entry> result = new ArrayList<>();
		for (Block block : BuiltInRegistries.BLOCK) {
			if (!block.defaultBlockState().isAir()) result.add(new Entry(style.picked, Boxes.id(block), block.getName().getString(), "", new ItemStack(block)));
		}
		result.sort(Comparator.comparing(Entry::name));
		return result;
	}

	@Override
	String title() {
		return "Chosen mobs and blocks";
	}

	@Override
	String subtitle() {
		if (!style.on) return "Switched off right now";
		int count = style.entities.size() + style.names.size() + style.picked.size();
		return count + " ticked  ·  " + (Boxes.through() ? "Seen through blocks" : "Hidden behind blocks");
	}

	@Override
	int rowHeight() {
		return 24;
	}

	@Override
	int rowCount() {
		return rows.size();
	}

	@Override
	int toolbar() {
		return 48;
	}

	@Override
	String section(int index) {
		if (index == 0 && ticked > 0) return "Ticked";
		return index == ticked ? "All" : null;
	}

	@Override
	String emptyText() {
		return "Nothing is called that";
	}

	private Area tabs() {
		return new Area(area.x(), toolbarY(), area.width() - 6, 20);
	}

	private Area options() {
		return new Area(area.right() - 76, area.y() - 2, 70, 17);
	}

	private Area clear() {
		return new Area(area.right() - 152, area.y() - 2, 70, 17);
	}

	private Area swatch(Area row) {
		return new Area(row.right() - 56, row.y() + 6, 12, 12);
	}

	@Override
	void drawHeading(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
		button(graphics, options(), "Back", true, mouseX, mouseY);
		button(graphics, clear(), "Untick all", false, mouseX, mouseY);
		tabs(graphics, tabs(), TABS, tab, mouseX, mouseY);
	}

	@Override
	boolean clickHeading(double x, double y) {
		if (options().contains(x, y)) {
			SearchPage.go(MainScreen.Part.OVERLAY, "");
			return true;
		}
		if (clear().contains(x, y)) {
			if (tab == 0) {
				style.entities.clear();
				style.names.clear();
			} else {
				style.picked.clear();
			}
			mod.changed();
			refresh();
			return true;
		}
		int chosen = tabAt(tabs(), TABS.size(), x, y);
		if (chosen < 0) return false;
		tab = chosen;
		refresh();
		focus(search);
		return true;
	}

	@Override
	void drawRow(GuiGraphicsExtractor graphics, int index, Area row, boolean hovered, int mouseX, int mouseY) {
		Entry entry = rows.get(index);
		Integer color = entry.ticked.get(entry.key);
		if (color != null) Ui.tinted(graphics, row.x(), row.y(), row.width(), row.height(), 0xFF000000 | color, hovered);
		else Ui.surface(graphics, row.x(), row.y(), row.width(), row.height(), hovered);
		int x = row.x() + 9;
		if (!entry.look.isEmpty()) graphics.fakeItem(entry.look, row.x() + 6, row.y() + 4);
		if (!entry.look.isEmpty() || entry.text.isEmpty()) x = row.x() + 30;
		if (entry.text.isEmpty()) Ui.text(graphics, Type.BODY, Ui.trim(Type.BODY, entry.name, row.right() - 62 - x), x, row.y() + 9, Ui.TEXT);
		else words(graphics, row, x, row.right() - 62, entry.name, entry.text);
		if (color != null) {
			Area swatch = swatch(row);
			Ui.round(graphics, swatch.x(), swatch.y(), 12, 12, 4, 0xFF000000 | color);
			if (swatch.inset(-2).contains(mouseX, mouseY)) {
				Ui.border(graphics, swatch.x() - 1, swatch.y() - 1, 14, 14, 5, Ui.TEXT);
				tooltip = List.of(Ui.Line.of(Type.BODY, "Click for another color", Ui.TEXT));
			}
		}
		Ui.toggle(graphics, row.right() - 30, row.y() + 7, color != null ? 1 : 0);
	}

	@Override
	boolean clickRow(int index, Area row, double x, double y) {
		Entry entry = rows.get(index);
		if (entry.on() && swatch(row).inset(-2).contains(x, y)) Boxes.nextColor(entry.ticked, entry.key);
		else Boxes.toggle(entry.ticked, entry.key);
		mod.changed();
		return true;
	}
}
