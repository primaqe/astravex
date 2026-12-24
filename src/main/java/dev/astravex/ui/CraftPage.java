package dev.astravex.ui;

import dev.astravex.Astravex;
import dev.astravex.feature.CraftPlanner.Plan;
import dev.astravex.feature.CraftPlanner.Step;
import dev.astravex.feature.CraftPlanner.Way;
import dev.astravex.game.Catalog;
import dev.astravex.game.Market;
import dev.astravex.game.Text;
import dev.astravex.ui.Ui.Icon;
import dev.astravex.ui.Ui.Type;
import net.minecraft.client.gui.GuiGraphicsExtractor;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** The whole way to an item: what to buy, what to craft and how long the forge takes. */
final class CraftPage extends Page {
	private record Row(Step step, int depth) {
	}

	/** What another page wants to see here. */
	private static String wanted;

	private final Astravex mod;
	private final Input search;
	private final Input amount;
	private final Map<String, Way> forced = new HashMap<>();
	private List<Catalog.Item> found = List.of();
	private Catalog.Item chosen;
	private Plan plan;
	private List<Row> tree = List.of();
	private List<Map.Entry<String, Long>> shopping = List.of();
	private boolean list;
	private boolean useOwned = true;

	CraftPage(Area area, Astravex mod) {
		super(area);
		this.mod = mod;
		int width = this.area.width();
		search = new Input(new Area(this.area.x(), toolbarY(), width - 60, LINE), "What do you want to make?", Icon.SEARCH, this::search);
		amount = new Input(new Area(this.area.right() - 54, toolbarY(), 54, LINE), "Amount", null, this::replan);
		inputs.add(search);
		inputs.add(amount);
		focus(search);
		amount.text = "1";
		Catalog.Item item = mod.catalog.byId(wanted);
		wanted = null;
		if (item != null) choose(item);
	}

	static void show(String id) {
		wanted = id;
		MainScreen.tab(MainScreen.Part.CRAFTING, 0);
		if (net.minecraft.client.Minecraft.getInstance().gui.screen() instanceof MainScreen screen) screen.open(MainScreen.Part.CRAFTING);
	}

	private void search() {
		chosen = null;
		plan = null;
		found = mod.catalog.search(search.text, 400).stream().filter(item -> mod.planner.canCraft(item.id())).limit(60).toList();
		toTop();
	}

	private void choose(Catalog.Item item) {
		chosen = item;
		forced.clear();
		search.text = item.name();
		list = false;
		toTop();
		replan();
	}

	private void replan() {
		if (chosen == null) return;
		long wanted = Math.clamp((long) Text.number(amount.text), 1, 100_000);
		plan = mod.planner.plan(chosen.id(), wanted, useOwned ? mod.index().owned() : Map.of(), forced);
		tree = new ArrayList<>();
		flatten(plan.root(), 0);
		shopping = List.copyOf(plan.shopping().entrySet());
	}

	private void flatten(Step step, int depth) {
		tree.add(new Row(step, depth));
		for (Step part : step.parts()) flatten(part, depth + 1);
	}

	@Override
	int toolbar() {
		return LINE + 8;
	}

	private Area tabs() {
		return new Area(area.right() - 150, area.y() - 2, 150, 17);
	}

	/** The shopping list can go on the screen, where it ticks itself off. */
	private boolean pinnable() {
		return list && !shopping.isEmpty() && mod.settings().style.shopping.on;
	}

	private Area ownedButton() {
		return new Area(area.right() - 206, area.y() - 2, 52, 17);
	}

	@Override
	String title() {
		return "Crafting";
	}

	@Override
	String subtitle() {
		if (plan == null) return mod.planner.recipeCount() + " recipes, always the cheapest way";
		String cost = Double.isNaN(plan.cost()) ? "Some parts can't be bought" : "Costs " + Text.coins(plan.cost());
		if (!Double.isNaN(plan.buyFinished())) cost += "  ·  finished one: " + Text.coins(plan.buyFinished());
		return plan.forgeSeconds() > 0 ? cost + "  ·  forging: " + Text.duration(plan.forgeSeconds()) : cost;
	}

	@Override
	int rowHeight() {
		return 26;
	}

	@Override
	int rowCount() {
		return plan == null ? found.size() : list ? shopping.size() : tree.size();
	}

	@Override
	String emptyText() {
		return plan != null ? "You already own everything" : search.text.isBlank() ? "Type the name of an item\nYou'll see every part, what you already own and the cheapest way to get the rest" : "No recipe found";
	}

	@Override
	void drawHeading(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
		if (plan == null) return;
		tabs(graphics, tabs(), List.of("Steps", "Shopping list"), list ? 1 : 0, mouseX, mouseY);
		if (pinnable()) button(graphics, ownedButton(), "Pin list", true, mouseX, mouseY);
		else button(graphics, ownedButton(), useOwned ? "My items" : "Buy all", useOwned, mouseX, mouseY);
	}

	@Override
	boolean clickHeading(double x, double y) {
		if (plan == null) return false;
		int tab = tabAt(tabs(), 2, x, y);
		if (tab >= 0) {
			list = tab == 1;
			toTop();
			return true;
		}
		if (!ownedButton().contains(x, y)) return false;
		if (pinnable()) {
			mod.shopping().addAll(plan.shopping());
			mod.changed();
			MainScreen.tab(MainScreen.Part.CRAFTING, 1);
			SearchPage.go(MainScreen.Part.CRAFTING, "");
			return true;
		}
		useOwned = !useOwned;
		replan();
		return true;
	}

	@Override
	void drawRow(GuiGraphicsExtractor graphics, int index, Area row, boolean hovered, int mouseX, int mouseY) {
		if (plan == null) {
			Catalog.Item item = found.get(index);
			Ui.surface(graphics, row.x(), row.y(), row.width(), row.height(), hovered);
			item(graphics, item.look(), item.color(), row.x() + 4, row.y() + 3);
			Ui.text(graphics, Type.BODY, item.name(), row.x() + 31, row.y() + 9, Ui.TEXT);
			Market.Price price = mod.market.of(item.id());
			if (price != null) Ui.right(graphics, Type.BODY, Text.coins(price.buy()), row.right() - 9, row.y() + 9, Ui.GOLD);
			return;
		}
		if (list) {
			String id = shopping.get(index).getKey();
			long count = shopping.get(index).getValue();
			Market.Price price = mod.market.of(id);
			double each = mod.planner.price(id);
			Ui.surface(graphics, row.x(), row.y(), row.width(), row.height(), hovered);
			picture(graphics, mod, id, row.x() + 4, row.y() + 3);
			words(graphics, row, row.x() + 31, row.right() - 70, Text.count(count) + "x " + mod.catalog.name(id),
					mod.planner.fromShop(id) ? "Sold by an NPC" : price == null ? "Not for sale" : price.bazaar() ? "Bazaar  ·  click to open" : "Auction house  ·  click to open");
			if (!Double.isNaN(each)) Ui.right(graphics, Type.BOLD, Text.coins(each * count), row.right() - 9, row.y() + 9, Ui.GOLD);
			return;
		}
		Step step = tree.get(index).step;
		int indent = Math.min(tree.get(index).depth, 9) * 14;
		if (indent > 0) {
			graphics.fill(row.x() + indent - 8, row.y() - 4, row.x() + indent - 7, row.y() + 13, 0x24FFFFFF);
			graphics.fill(row.x() + indent - 7, row.y() + 12, row.x() + indent - 2, row.y() + 13, 0x24FFFFFF);
		}
		int x = row.x() + indent;
		Ui.surface(graphics, x, row.y(), row.right() - x, row.height(), hovered);
		picture(graphics, mod, step.id(), x + 4, row.y() + 3);
		String way = switch (step.way()) {
			case OWNED -> "You have it";
			case BUY -> "Buy";
			case SHOP -> "Buy from an NPC";
			case CRAFT -> "Craft";
			case FORGE -> "Forge  ·  " + Text.duration(step.forgeSeconds());
			case UNKNOWN -> "Not for sale";
		};
		if (step.owned() > 0 && step.way() != Way.OWNED) way += "  ·  you have " + Text.count(step.owned());
		if (index > 0 && step.canCraft() && step.way() != Way.OWNED) way += bought(step) ? "  ·  click to craft it instead" : "  ·  click to buy it instead";
		words(graphics, row, x + 31, row.right() - 56, Text.count(step.amount()) + "x " + mod.catalog.name(step.id()), way);
		if (step.way() == Way.OWNED) Ui.icon(graphics, Icon.CHECK, row.right() - 18, row.y() + 9, 9, Ui.GOOD);
		else Ui.right(graphics, Type.BODY, Double.isNaN(step.cost()) ? "?" : Text.coins(step.cost()), row.right() - 9, row.y() + 9, bought(step) ? Ui.GOLD : Ui.MUTED);
	}

	private static boolean bought(Step step) {
		return step.way() == Way.BUY || step.way() == Way.SHOP || step.way() == Way.UNKNOWN;
	}

	@Override
	boolean clickRow(int index, Area row, double x, double y) {
		if (plan == null) {
			choose(found.get(index));
			return true;
		}
		if (list) {
			String id = shopping.get(index).getKey();
			return !mod.planner.fromShop(id) && market(mod, id);
		}
		Step step = tree.get(index).step;
		if (index == 0 || !step.canCraft() || step.way() == Way.OWNED) return false;
		forced.put(step.id(), bought(step) ? Way.CRAFT : Way.BUY);
		replan();
		return true;
	}

	@Override
	void enter() {
		if (plan == null && !found.isEmpty()) choose(found.getFirst());
	}
}
