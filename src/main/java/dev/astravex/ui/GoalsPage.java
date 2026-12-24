package dev.astravex.ui;

import dev.astravex.Astravex;
import dev.astravex.Style;
import dev.astravex.feature.Accessories;
import dev.astravex.feature.Collections;
import dev.astravex.feature.ItemIndex;
import dev.astravex.feature.Museum;
import dev.astravex.feature.Skills;
import dev.astravex.game.Catalog;
import dev.astravex.game.Tables;
import dev.astravex.game.Text;
import dev.astravex.ui.Ui.Type;
import net.minecraft.client.gui.GuiGraphicsExtractor;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;

/** What is left to do: collections, skills, magical power and the museum. */
final class GoalsPage extends Page {
	private static final List<String> TABS = List.of("Collections", "Skills", "Accessories", "Museum");
	private static final List<String> COMMANDS = List.of("collection", "skills", "accessories", "");
	private static final long REFRESH_MS = 1500;
	static int tab;

	private final Astravex mod;
	private final List<Integer> shown = new ArrayList<>();
	private List<Collections.Goal> collections = List.of();
	private List<Skills.Goal> skills = List.of();
	private List<Accessories.Step> steps = List.of();
	private List<Museum.Donation> donations = List.of();
	private int power;
	private int accessories;
	private long time;

	GoalsPage(Area area, Astravex mod) {
		super(area);
		this.mod = mod;
		Style.Goals goals = mod.settings().style.goals;
		boolean[] on = {goals.collections, goals.skills, goals.accessories, goals.museum};
		for (int i = 0; i < on.length; i++) {
			if (on[i]) shown.add(i);
		}
		if (!shown.contains(tab)) tab = shown.getFirst();
		refresh();
	}

	private void refresh() {
		long now = System.currentTimeMillis();
		if (now - time < REFRESH_MS) return;
		time = now;
		switch (tab) {
			case 0 -> {
				String followed = mod.profile().followedCollection;
				collections = mod.tables.collections.keySet().stream().map(id -> mod.collections().goal(id, now)).filter(java.util.Objects::nonNull)
						.sorted(Comparator.comparing((Collections.Goal goal) -> !goal.id().equals(followed)).thenComparing(goal -> goal.perHour() <= 0).thenComparing(goal -> goal.tier() == 0)
								.thenComparing(goal -> -goal.part()).thenComparing(Collections.Goal::name)).toList();
			}
			case 1 -> skills = mod.tables.skills.keySet().stream().map(name -> mod.skills().of(name, now)).filter(java.util.Objects::nonNull).toList();
			case 2 -> {
				List<ItemIndex.Entry> entries = new ArrayList<>();
				mod.profile().places.forEach((key, place) -> {
					if (key.startsWith("accessories:") || key.equals("inventory")) entries.addAll(place.entries);
				});
				Map<String, Integer> owned = mod.accessories.owned(entries);
				power = mod.accessories.power(owned);
				accessories = owned.size();
				steps = seenBag() ? mod.accessories.steps(owned, mod.index().owned(), mod.planner) : List.of();
			}
			default -> donations = mod.museum().donations(mod.index().owned(), mod.planner, mod.catalog::name);
		}
	}

	private boolean seenBag() {
		return mod.profile().places.keySet().stream().anyMatch(key -> key.startsWith("accessories:"));
	}

	@Override
	String title() {
		return "Goals";
	}

	@Override
	String subtitle() {
		return switch (tab) {
			case 0 -> "Click a collection to keep its card on your screen";
			case 1 -> "Choose the level you want with the arrows";
			case 2 -> steps.isEmpty() ? "The cheapest magical power first" : "About " + Text.count(power) + " magical power from " + accessories + " accessories. The cheapest is first";
			default -> mod.museum().known() ? mod.museum().count() + " of " + mod.museum().size() + " donated. Most XP for your coins first" : "Open every category of your museum once, so it knows what you donated";
		};
	}

	@Override
	int rowHeight() {
		return 28;
	}

	@Override
	int rowCount() {
		return switch (tab) {
			case 0 -> collections.size();
			case 1 -> skills.size();
			case 2 -> steps.size();
			default -> donations.size();
		};
	}

	@Override
	int toolbar() {
		return 26;
	}

	@Override
	String emptyText() {
		return switch (tab) {
			case 0 -> "Nothing here yet\nOpen your collections in SkyBlock, every page you look at is added";
			case 1 -> "Nothing here yet\nOpen your skills in SkyBlock once, or gain some XP";
			case 2 -> "Nothing here yet\nOpen every page of your accessory bag once";
			default -> "Everything is donated\nThat is impressive";
		};
	}

	private Area tabs() {
		return new Area(area.x(), toolbarY(), area.width() - 6, 20);
	}

	private Area open() {
		return new Area(area.right() - 86, area.y() - 2, 80, 17);
	}

	@Override
	void drawHeading(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
		refresh();
		tabs(graphics, tabs(), shown.stream().map(TABS::get).toList(), shown.indexOf(tab), mouseX, mouseY);
		if (!COMMANDS.get(tab).isEmpty()) button(graphics, open(), "Open menu", true, mouseX, mouseY);
	}

	@Override
	boolean clickHeading(double x, double y) {
		if (!COMMANDS.get(tab).isEmpty() && open().contains(x, y)) {
			MainScreen.run(COMMANDS.get(tab));
			return true;
		}
		int chosen = tabAt(tabs(), shown.size(), x, y);
		if (chosen < 0) return false;
		tab = shown.get(chosen);
		time = 0;
		toTop();
		refresh();
		return true;
	}

	private static Area less(Area row) {
		return new Area(row.right() - 76, row.y() + 5, 18, 18);
	}

	private static Area more(Area row) {
		return new Area(row.right() - 24, row.y() + 5, 18, 18);
	}

	@Override
	void drawRow(GuiGraphicsExtractor graphics, int index, Area row, boolean hovered, int mouseX, int mouseY) {
		switch (tab) {
			case 0 -> {
				Collections.Goal goal = collections.get(index);
				if (goal.id().equals(mod.profile().followedCollection)) Ui.tinted(graphics, row.x(), row.y(), row.width(), row.height(), Ui.ACCENT, hovered);
				else Ui.surface(graphics, row.x(), row.y(), row.width(), row.height(), hovered);
				Catalog.Item item = mod.catalog.byId(goal.id());
				item(graphics, item == null ? null : item.look(), Ui.TEXT, row.x() + 5, row.y() + 4);
				int bar = Math.min(150, row.width() / 3);
				int x = row.right() - bar - 10;
				words(graphics, row, row.x() + 31, x - 6, goal.name(), goal.tier() == 0 ? "All tiers reached" : "To tier " + goal.tier() + (goal.perHour() > 0 ? "  ·  " + Text.coins(goal.perHour()) + "/h" : ""));
				Ui.text(graphics, Type.BOLD, goal.tier() == 0 ? "Maxed" : goal.seconds() >= 0 ? Text.duration(goal.seconds()) : Text.coins(goal.left()) + " left", x, row.y() + 6, goal.tier() == 0 ? Ui.GOOD : Ui.TEXT);
				Ui.right(graphics, Type.SMALL, goal.tier() == 0 ? Text.coins(goal.have()) : Text.coins(goal.have()) + " / " + Text.coins(goal.need()), row.right() - 10, row.y() + 7, Ui.MUTED);
				Ui.bar(graphics, x, row.y() + 19, bar, 3, goal.part());
			}
			case 1 -> {
				Skills.Goal goal = skills.get(index);
				boolean most = goal.level() >= mod.skills().most(goal.name());
				Ui.surface(graphics, row.x(), row.y(), row.width(), row.height(), hovered);
				int right = less(row).x() - 8;
				String time = most ? "Maxed" : goal.seconds() >= 0 ? Text.duration(goal.seconds()) : Text.coins(goal.left()) + " XP";
				words(graphics, row, row.x() + 10, right - 62, goal.name() + " " + goal.level(), most ? "Highest level" : Text.coins(goal.left()) + " XP left" + (goal.perHour() > 0 ? "  ·  " + Text.coins(goal.perHour()) + "/h" : ""));
				Ui.right(graphics, Type.BOLD, time, most ? row.right() - 10 : right, row.y() + 6, most ? Ui.GOOD : Ui.TEXT);
				if (most) return;
				Ui.bar(graphics, right - 56, row.y() + 19, 56, 3, goal.part());
				button(graphics, less(row), "<", false, mouseX, mouseY);
				button(graphics, more(row), ">", false, mouseX, mouseY);
				Ui.center(graphics, Type.BOLD, String.valueOf(goal.goal()), row.right() - 41, row.y() + 11, Ui.ACCENT_TEXT);
			}
			case 2 -> {
				Accessories.Step step = steps.get(index);
				Catalog.Item item = mod.catalog.byId(step.id());
				String name = mod.catalog.name(step.id());
				String text = switch (step.way()) {
					case BUY -> "New accessory";
					case UPGRADE -> "Better than your " + mod.catalog.name(step.from());
					case RECOMBOBULATE -> "Works on " + step.count() + " of your " + RARITIES.get(step.tier()) + " accessories";
					case EARN -> "Can't be bought" + (step.from() == null ? "" : ", better than your " + mod.catalog.name(step.from()));
				};
				value(graphics, row, hovered, item, name, text, "+" + step.gain() + " power", step.cost(), Text.coins(step.each()) + " each");
			}
			default -> {
				Museum.Donation donation = donations.get(index);
				Tables.Exhibit exhibit = mod.tables.museum.get(donation.id());
				Catalog.Item item = mod.catalog.byId(exhibit.i() == null ? donation.id() : exhibit.i().stream().filter(id -> id.contains("CHESTPLATE")).findFirst().orElse(exhibit.i().getFirst()));
				String text = Text.title(exhibit.c()) + (donation.parts() > 1 ? "  ·  " + donation.have() + " of " + donation.parts() + " parts" : "");
				if (donation.owned()) value(graphics, row, hovered, item, donation.name(), text, "+" + donation.xp() + " XP", 0, "You own it");
				else value(graphics, row, hovered, item, donation.name(), text, "+" + donation.xp() + " XP", donation.cost(), Text.coins(donation.cost() / Math.max(1, donation.xp())) + " each");
			}
		}
	}

	private static final List<String> RARITIES = List.of("common", "uncommon", "rare", "epic", "legendary", "mythic", "divine", "special", "very special");

	private static void value(GuiGraphicsExtractor graphics, Area row, boolean hovered, Catalog.Item item, String name, String text, String gain, double cost, String each) {
		Ui.surface(graphics, row.x(), row.y(), row.width(), row.height(), hovered);
		item(graphics, item == null ? null : item.look(), item == null ? Ui.TEXT : item.color(), row.x() + 5, row.y() + 4);
		words(graphics, row, row.x() + 31, row.right() - 130, name, text);
		Ui.right(graphics, Type.BOLD, gain, row.right() - 66, row.y() + 11, Ui.ACCENT_TEXT);
		if (Double.isNaN(cost)) {
			Ui.right(graphics, Type.SMALL, "Not for sale", row.right() - 10, row.y() + 11, Ui.FAINT);
			return;
		}
		Ui.right(graphics, Type.BOLD, cost == 0 ? "Free" : Text.coins(cost), row.right() - 10, row.y() + 6, cost == 0 ? Ui.GOOD : Ui.GOLD);
		Ui.right(graphics, Type.SMALL, each, row.right() - 10, row.y() + 17, Ui.MUTED);
	}

	@Override
	boolean clickRow(int index, Area row, double x, double y) {
		switch (tab) {
			case 0 -> {
				String id = collections.get(index).id();
				mod.profile().followedCollection = id.equals(mod.profile().followedCollection) ? null : id;
			}
			case 1 -> {
				int step = less(row).contains(x, y) ? -1 : more(row).contains(x, y) ? 1 : 0;
				if (step == 0) return false;
				mod.skills().move(skills.get(index).name(), step);
			}
			case 2 -> {
				return look(steps.get(index).id());
			}
			default -> {
				return donations.get(index).parts() == 1 && look(donations.get(index).id());
			}
		}
		mod.changed();
		time = 0;
		return true;
	}

	/** The recipe if there is one, or else the place that sells it. */
	private boolean look(String id) {
		if (mod.planner.canCraft(id)) {
			CraftPage.show(id);
			return true;
		}
		if (mod.market.of(id) == null) return false;
		MainScreen.run((mod.market.of(id).bazaar() ? "bz " : "ahs ") + mod.catalog.name(id));
		return true;
	}

	/** The tabs for the search. */
	static List<SearchPage.Found> find() {
		return TABS.stream().map(name -> SearchPage.Found.of("Pages", Ui.Icon.GOALS, name, SearchPage.help(name), "goals", () -> {
			tab = TABS.indexOf(name);
			SearchPage.go(MainScreen.Part.GOALS, "");
		})).toList();
	}
}
