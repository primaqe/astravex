package dev.astravex.ui;

import dev.astravex.Astravex;
import dev.astravex.Style;
import dev.astravex.feature.Accessories;
import dev.astravex.feature.Bestiary;
import dev.astravex.feature.Collections;
import dev.astravex.feature.CraftFlips;
import dev.astravex.feature.ItemIndex;
import dev.astravex.feature.Museum;
import dev.astravex.feature.Orders;
import dev.astravex.feature.ShoppingList;
import dev.astravex.feature.Skills;
import dev.astravex.feature.TidyUp;
import dev.astravex.game.Text;
import dev.astravex.ui.SidePanel.Content;
import dev.astravex.ui.SidePanel.Row;
import dev.astravex.ui.Ui.Icon;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.ContainerScreen;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Shows each helper where it is of use: next to the menu it is about, or while the player is at the right place. */
public final class Helpers {
	enum Kind { ACCESSORIES, MUSEUM, BESTIARY, COLLECTIONS, SKILLS, ORDERS, SHOPPING, STORAGE, FORGE }

	private static final long REFRESH_MS = 1500;
	/** A menu that was just opened is still filling. */
	private static final long FIRST_MS = 250;
	private static final String CLICK = "Click one to find it";

	/** What was shown last. */
	private static String key = "";
	private static long time;
	private static long opened;
	private static Content content;
	private static List<CraftFlips.Flip> flips = List.of();
	private static long flipsTime = -1;

	private Helpers() {
	}

	// ---- where

	/** @return the helper for a menu, or null */
	static Kind menu(String title) {
		if (Orders.menu(title)) return Kind.ORDERS;
		if (Museum.menu(title) || title.matches("(Your )?Museum")) return Kind.MUSEUM;
		if (title.equals("Your Skills")) return Kind.SKILLS;
		if (title.matches("The Forge|Select Process|Item Casting|Refine Ore")) return Kind.FORGE;
		if (title.matches("Bazaar( ➜ .*)?|Auctions Browser|Auctions: .*|Craft Item")) return Kind.SHOPPING;
		if (Collections.menu(title)) return Kind.COLLECTIONS;
		if (title.matches("Bestiary( ➜ .*)?|(\\(\\d+/\\d+\\) )?(Bestiary|Fishing) ➜ .+")) return Kind.BESTIARY;
		ItemIndex.Storage storage = ItemIndex.storage(title);
		if (title.equals("Storage")) return Kind.STORAGE;
		if (storage == null) return null;
		if (storage.key().startsWith("accessories:")) return Kind.ACCESSORIES;
		return storage.key().startsWith("ender:") || storage.key().startsWith("backpack:") ? Kind.STORAGE : null;
	}

	/** @param place what the scoreboard says @return the helper for a place in the world, or null */
	static Kind world(String place) {
		return switch (place) {
			case "Museum" -> Kind.MUSEUM;
			case "Thaumaturgist" -> Kind.ACCESSORIES;
			case "Bazaar Alley" -> Kind.ORDERS;
			case "The Forge", "Forge Basin" -> Kind.FORGE;
			default -> null;
		};
	}

	private static boolean on(Kind kind, Style style) {
		Style.Helpers helpers = style.helpers;
		return helpers.on && switch (kind) {
			case ACCESSORIES -> helpers.accessories && style.goals.accessories;
			case MUSEUM -> helpers.museum && style.goals.museum;
			case BESTIARY -> helpers.bestiary && style.bestiary.on;
			case COLLECTIONS -> helpers.collections && style.goals.collections;
			case SKILLS -> helpers.skills && style.goals.skills;
			case ORDERS -> helpers.orders && style.orders.on;
			case SHOPPING -> helpers.shopping && style.shopping.on;
			case STORAGE -> helpers.storage && style.belongings.tidy;
			case FORGE -> helpers.forge && style.goals.flips;
		};
	}

	// ---- what

	/** @param about the end of the menu's title, to only show what belongs there */
	private static Content content(Astravex mod, Kind kind, String about, int most) {
		return switch (kind) {
			case ACCESSORIES -> accessories(mod, most);
			case MUSEUM -> museum(mod, about, most);
			case BESTIARY -> bestiary(mod, about, most);
			case COLLECTIONS -> collections(mod, about, most);
			case SKILLS -> skills(mod, most);
			case ORDERS -> orders(mod, most);
			case SHOPPING -> shopping(mod, most);
			case STORAGE -> storage(mod, most);
			case FORGE -> forge(mod, most);
		};
	}

	private static <T> List<T> first(List<T> list, int most) {
		return list.subList(0, Math.min(most, list.size()));
	}

	private static String cost(double cost) {
		return Double.isNaN(cost) ? "-" : cost == 0 ? "Free" : Text.coins(cost);
	}

	private static int costColor(double cost) {
		return Double.isNaN(cost) ? Ui.FAINT : cost == 0 ? Ui.GOOD : Ui.GOLD;
	}

	private static Content accessories(Astravex mod, int most) {
		List<ItemIndex.Entry> entries = new ArrayList<>();
		boolean seen = false;
		for (Map.Entry<String, ItemIndex.Place> place : mod.profile().places.entrySet()) {
			boolean bag = place.getKey().startsWith("accessories:");
			seen |= bag;
			if (bag || place.getKey().equals("inventory")) entries.addAll(place.getValue().entries);
		}
		if (!seen) return new Content(Icon.GOALS, "Accessory helper", "", List.of(), "Open every page of your bag once");
		Map<String, Integer> owned = mod.accessories.owned(entries);
		List<Row> rows = first(mod.accessories.steps(owned, mod.index().owned(), mod.planner), most).stream().map(step -> new Row(
				step.way() == Accessories.Way.RECOMBOBULATE ? "Recombobulate one" : mod.catalog.name(step.id()), "+" + step.gain(), cost(step.cost()), costColor(step.cost()), step.id())).toList();
		return new Content(Icon.GOALS, "Accessory helper", Text.count(mod.accessories.power(owned)) + " power", rows, rows.isEmpty() ? "Nothing is missing" : CLICK);
	}

	private static Content museum(Astravex mod, String about, int most) {
		String category = about.toLowerCase(Locale.ROOT);
		boolean fits = mod.tables.museum.values().stream().anyMatch(exhibit -> exhibit.c().equals(category));
		List<Museum.Donation> donations = mod.museum().donations(mod.index().owned(), mod.planner, mod.catalog::name).stream()
				.filter(donation -> !fits || mod.tables.museum.get(donation.id()).c().equals(category)).toList();
		List<Row> rows = first(donations, most).stream().map(donation -> new Row(donation.name(), "+" + donation.xp() + " XP", donation.owned() ? "Yours" : cost(donation.cost()),
				donation.owned() ? Ui.GOOD : costColor(donation.cost()), donation.parts() == 1 && !donation.owned() ? donation.id() : null)).toList();
		return new Content(Icon.GOALS, "Museum helper", mod.museum().count() + "/" + mod.museum().size(), rows, !mod.museum().known() ? "Open every category once" : rows.isEmpty() ? "Everything is donated" : CLICK);
	}

	private static Content bestiary(Astravex mod, String about, int most) {
		List<Bestiary.Family> here = Bestiary.nearest(mod.profile().bestiary, about);
		List<Bestiary.Family> families = (here.isEmpty() ? Bestiary.nearest(mod.profile().bestiary, null) : here).stream().filter(family -> family.left() > 0).toList();
		List<Row> rows = first(families, most).stream().map(family -> new Row(family.name + " " + family.tier, "", Text.count(family.left()) + " left", Ui.ACCENT_TEXT, null)).toList();
		return new Content(Icon.BESTIARY, "Closest tiers", here.isEmpty() ? "" : about, rows, rows.isEmpty() ? "Look at an area to add it" : "");
	}

	private static Content collections(Astravex mod, String about, int most) {
		long now = System.currentTimeMillis();
		String category = about.replaceAll(" Collections?$", "");
		boolean fits = mod.tables.collections.values().stream().anyMatch(collection -> collection.c().equals(category));
		List<Row> rows = mod.tables.collections.entrySet().stream().filter(entry -> !fits || entry.getValue().c().equals(category)).map(entry -> mod.collections().goal(entry.getKey(), now))
				.filter(goal -> goal != null && goal.tier() > 0).sorted(Comparator.comparingDouble(Collections.Goal::part).reversed()).limit(most)
				.map(goal -> new Row(goal.name() + " " + goal.tier(), Math.round(goal.part() * 100) + "%", Text.coins(goal.left()), Ui.TEXT, null)).toList();
		return new Content(Icon.GOALS, "Closest tiers", fits ? category : "", rows, rows.isEmpty() ? "Look at a category to add it" : "How much is left to collect");
	}

	private static Content skills(Astravex mod, int most) {
		long now = System.currentTimeMillis();
		List<Row> rows = mod.tables.skills.keySet().stream().map(name -> mod.skills().of(name, now)).filter(goal -> goal != null && goal.level() < mod.skills().most(goal.name()))
				.sorted(Comparator.comparingDouble(Skills.Goal::left)).limit(most)
				.map(goal -> new Row(goal.name() + " " + goal.level() + " to " + goal.goal(), "", goal.seconds() >= 0 ? Text.duration(goal.seconds()) : Text.coins(goal.left()) + " XP", Ui.ACCENT_TEXT, null)).toList();
		return new Content(Icon.SKILL, "Skill goals", "", rows, rows.isEmpty() ? mod.tables.skills.keySet().stream().anyMatch(name -> mod.skills().of(name, now) != null) ? "All known skills are maxed" : "Your skills are not known yet" : "Change goals with /avx skills");
	}

	private static Content orders(Astravex mod, int most) {
		List<Row> rows = first(mod.orders().list(), most).stream().map(order -> {
			double better = Orders.better(order, mod.market);
			boolean known = order.done() || mod.market.book(order.id) != null;
			String state = order.done() ? "Filled" : !known ? "?" : Double.isNaN(better) ? "Best" : Text.coins(better);
			return new Row((order.buy ? "Buy " : "Sell ") + order.item, "", state, !known ? Ui.FAINT : Double.isNaN(better) ? Ui.GOOD : Ui.BAD, order.id);
		}).toList();
		long outbid = mod.orders().list().stream().filter(order -> !Double.isNaN(Orders.better(order, mod.market))).count();
		return new Content(Icon.TRADES, "Your orders", rows.isEmpty() ? "" : outbid == 0 ? "" : outbid + " outbid", rows, rows.isEmpty() ? "No open orders" : outbid > 0 ? "Red is the price to beat" : CLICK);
	}

	private static Content shopping(Astravex mod, int most) {
		List<ShoppingList.Need> needs = mod.shopping().sorted().stream().filter(need -> !need.done()).toList();
		if (needs.isEmpty()) return null;
		double sum = needs.stream().mapToDouble(need -> mod.planner.price(need.id) * (need.need - need.got)).filter(cost -> !Double.isNaN(cost)).sum();
		List<Row> rows = first(needs, most).stream().map(need -> new Row(Text.count(need.need - need.got) + "x " + mod.catalog.name(need.id), "", cost(mod.planner.price(need.id) * (need.need - need.got)), costColor(mod.planner.price(need.id)), need.id)).toList();
		return new Content(Icon.CART, "Shopping list", Text.coins(sum), rows, CLICK);
	}

	private static Content storage(Astravex mod, int most) {
		List<TidyUp.Pile> piles = TidyUp.find(mod.profile().places, entry -> entry.look() == null ? 64 : entry.look().stack().getMaxStackSize());
		if (piles.isEmpty()) return null;
		List<Row> rows = first(piles, most).stream().map(pile -> new Row(pile.name(), "", pile.frees() + (pile.frees() == 1 ? " slot" : " slots"), Ui.GOOD, null)).toList();
		return new Content(Icon.ITEMS, "Tidy up", piles.stream().mapToInt(TidyUp.Pile::frees).sum() + " slots", rows, "Put these stacks together, see /avx tidy");
	}

	private static Content forge(Astravex mod, int most) {
		if (flipsTime != mod.market.time()) {
			flipsTime = mod.market.time();
			flips = CraftFlips.find(mod.planner, mod.market, CraftFlips.Place.FORGE, false);
		}
		List<Row> rows = first(flips, most).stream().map(flip -> new Row(mod.catalog.name(flip.id()), Text.duration(flip.seconds()), "+" + Text.coins(flip.profit()), Ui.GOOD, flip.id())).toList();
		return new Content(Icon.FLIPS, "Best to forge", "profit", rows, rows.isEmpty() ? "Nothing is worth it right now" : CLICK);
	}

	// ---- drawing

	private static Content current(Astravex mod, Kind kind, String about, int most) {
		String wanted = kind + "/" + about + "/" + most + "/" + mod.skyBlock.profile();
		long now = System.currentTimeMillis();
		boolean other = !wanted.equals(key);
		if (other) opened = now;
		if (other || now - time > (now - opened < REFRESH_MS ? FIRST_MS : REFRESH_MS)) {
			key = wanted;
			time = now;
			content = content(mod, kind, about, most);
		}
		return content;
	}

	private static Content beside(AbstractContainerScreen<?> menu, Astravex mod) {
		if (!mod.skyBlock.on() || !(menu instanceof ContainerScreen)) return null;
		String title = Text.plain(menu.getTitle());
		Kind kind = menu(title);
		Style style = mod.settings().style;
		return kind == null || !on(kind, style) ? null : current(mod, kind, title.replaceFirst("^.* ➜ ", ""), Math.round(style.helpers.lines));
	}

	public static void draw(GuiGraphicsExtractor graphics, AbstractContainerScreen<?> menu, Astravex mod, int mouseX, int mouseY) {
		Content shown = beside(menu, mod);
		// Where it lies under the menu, the mouse is meant for the menu.
		if (shown != null && SidePanel.of(menu).contains(mouseX, mouseY)) mouseX = -1;
		if (shown != null) SidePanel.draw(graphics, SidePanel.of(menu), shown, mouseX, mouseY);
	}

	/** @return whether the click belongs to the panel and not to the menu, where it would drop the held item */
	public static boolean click(AbstractContainerScreen<?> menu, Astravex mod, double x, double y) {
		Content shown = beside(menu, mod);
		Area area = Layout.area(Layout.Part.PANEL);
		if (shown == null || area == null || !area.contains(x, y) || SidePanel.of(menu).contains(x, y)) return false;
		int row = SidePanel.at(shown, x, y);
		// Items in the mouse's hand would fall to the ground when the menu closes.
		if (row >= 0 && shown.rows().get(row).id() != null && menu.getMenu().getCarried().isEmpty()) Page.market(mod, shown.rows().get(row).id());
		return true;
	}

	/** @return whether the shopping list is already next to the open menu */
	static boolean shopping(Astravex mod) {
		return Minecraft.getInstance().gui.screen() instanceof AbstractContainerScreen<?> menu && menu(Text.plain(menu.getTitle())) == Kind.SHOPPING && beside(menu, mod) != null;
	}

	/** @return what to show on the screen at this place, or null */
	static Content here(Astravex mod) {
		Style style = mod.settings().style;
		Kind kind = style.helpers.world ? world(mod.skyBlock.place()) : null;
		return kind == null || !on(kind, style) ? null : current(mod, kind, "", 5);
	}

	/** For the editor. */
	static Content example() {
		return new Content(Icon.GOALS, "Accessory helper", "842 power", List.of(new Row("Speed Artifact", "+4", "1.2M", Ui.GOLD, null), new Row("Recombobulate one", "+5", "5.8M", Ui.GOLD, null),
				new Row("Titanium Relic", "+4", "9.1M", Ui.GOLD, null), new Row("Bat Artifact", "+4", "Free", Ui.GOOD, null)), CLICK);
	}
}
