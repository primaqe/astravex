package dev.astravex.ui;

import dev.astravex.Astravex;
import dev.astravex.feature.ShoppingList;
import dev.astravex.game.Catalog;
import dev.astravex.game.Text;
import dev.astravex.ui.Ui.Icon;
import dev.astravex.ui.Ui.Type;
import net.minecraft.client.gui.GuiGraphicsExtractor;

import java.util.List;

/** What is still to be bought or gathered. */
final class ShoppingPage extends Page {
	private final Astravex mod;
	private final Input item;
	private final Input amount;
	private List<Catalog.Item> suggestions = List.of();

	ShoppingPage(Area area, Astravex mod) {
		super(area);
		this.mod = mod;
		item = new Input(new Area(this.area.x(), toolbarY(), this.area.width() - 60, LINE), "Add an item", Icon.SEARCH, this::suggest);
		amount = new Input(new Area(this.area.right() - 54, toolbarY(), 54, LINE), "Amount", null, () -> {
		});
		amount.text = "1";
		inputs.addAll(List.of(item, amount));
		focus(item);
	}

	private void suggest() {
		suggestions = item.text.isBlank() ? List.of() : mod.catalog.search(item.text, 40);
		toTop();
	}

	private boolean suggesting() {
		return !item.text.isBlank();
	}

	private void add(Catalog.Item chosen) {
		mod.shopping().add(chosen.id(), Math.clamp((long) Text.number(amount.text), 1, 1_000_000));
		mod.changed();
		item.set("");
		amount.text = "1";
	}

	@Override
	int toolbar() {
		return LINE + 8;
	}

	@Override
	String title() {
		return "Shopping list";
	}

	@Override
	String subtitle() {
		if (suggesting()) return "Click the item to put it on your list";
		double cost = 0;
		for (ShoppingList.Need need : mod.shopping().needs()) {
			double each = mod.planner.price(need.id);
			if (!Double.isNaN(each)) cost += each * (need.need - need.got);
		}
		return mod.shopping().left() == 0 ? "What you get ticks itself off" : mod.shopping().left() + " missing  ·  about " + Text.coins(cost) + " coins. What you get ticks itself off";
	}

	private Area clear() {
		return new Area(area.right() - 70, area.y() - 2, 70, 17);
	}

	private boolean clearable() {
		return mod.shopping().needs().stream().anyMatch(ShoppingList.Need::done);
	}

	@Override
	void drawHeading(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
		if (clearable()) button(graphics, clear(), "Clear done", false, mouseX, mouseY);
	}

	@Override
	boolean clickHeading(double x, double y) {
		if (!clearable() || !clear().contains(x, y)) return false;
		mod.shopping().clearDone();
		mod.changed();
		return true;
	}

	@Override
	int rowHeight() {
		return 26;
	}

	@Override
	int rowCount() {
		return suggesting() ? suggestions.size() : mod.shopping().needs().size();
	}

	@Override
	String emptyText() {
		return suggesting() ? "No item with that name" : "Your list is empty\nAdd items above, or use \"Pin list\" on a recipe's shopping list";
	}

	private static Area box(Area row) {
		return new Area(row.x() + 7, row.y() + 7, 12, 12);
	}

	@Override
	void drawRow(GuiGraphicsExtractor graphics, int index, Area row, boolean hovered, int mouseX, int mouseY) {
		Ui.surface(graphics, row.x(), row.y(), row.width(), row.height(), hovered);
		if (suggesting()) {
			Catalog.Item found = suggestions.get(index);
			item(graphics, found.look(), found.color(), row.x() + 4, row.y() + 3);
			Ui.text(graphics, Type.BODY, found.name(), row.x() + 31, row.y() + 9, Ui.TEXT);
			return;
		}
		ShoppingList.Need need = mod.shopping().sorted().get(index);
		Area box = box(row);
		Ui.round(graphics, box.x(), box.y(), 12, 12, 3, need.done() ? Ui.ACCENT : Ui.TRACK);
		if (need.done()) Ui.icon(graphics, Icon.CHECK, box.x() + 2, box.y() + 2, 8, 0xFFFFFFFF);
		else if (box.contains(mouseX, mouseY)) Ui.border(graphics, box.x(), box.y(), 12, 12, 3, Ui.ACCENT_TEXT);
		picture(graphics, mod, need.id, row.x() + 25, row.y() + 3);
		int right = row.right() - 26;
		double each = mod.planner.price(need.id);
		if (!need.done() && !Double.isNaN(each)) Ui.right(graphics, Type.BODY, Text.coins(each * (need.need - need.got)), right, row.y() + 9, Ui.GOLD);
		words(graphics, row, row.x() + 52, right - 50, mod.catalog.name(need.id), need.done() ? "Done" : Text.count(need.got) + " of " + Text.count(need.need) + "  ·  " + source(mod, need.id));
		cross(graphics, row, mouseX, mouseY);
	}

	@Override
	boolean clickRow(int index, Area row, double x, double y) {
		if (suggesting()) {
			add(suggestions.get(index));
			return true;
		}
		ShoppingList.Need need = mod.shopping().sorted().get(index);
		if (remove(row).contains(x, y)) mod.shopping().remove(need);
		else if (x < row.x() + 23) mod.shopping().tick(need);
		else return market(mod, need.id);
		mod.changed();
		return true;
	}

	@Override
	void enter() {
		if (suggesting() && !suggestions.isEmpty()) add(suggestions.getFirst());
	}
}
