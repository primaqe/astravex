package dev.astravex.ui;

import dev.astravex.Astravex;
import dev.astravex.feature.FinishItem;
import dev.astravex.game.Items;
import dev.astravex.game.Text;
import dev.astravex.ui.Ui.Type;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;

import java.util.ArrayList;
import java.util.List;

/** What an item still lacks. */
final class FinishPage extends Page {
	private static final int BOX = 22;
	private static final int MOST = 14;

	private final Astravex mod;
	private final List<ItemStack> items = new ArrayList<>();
	private int chosen;
	private List<FinishItem.Step> steps = List.of();

	FinishPage(Area area, Astravex mod) {
		super(area);
		this.mod = mod;
		LocalPlayer player = Minecraft.getInstance().player;
		if (player != null) {
			add(player.getMainHandItem());
			for (EquipmentSlot slot : List.of(EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET)) add(player.getItemBySlot(slot));
			for (int i = 0; i < 36; i++) add(player.getInventory().getItem(i));
		}
		choose(0);
	}

	private void add(ItemStack stack) {
		CustomData data = stack.get(DataComponents.CUSTOM_DATA);
		if (data != null && items.size() < MOST && !items.contains(stack) && mod.finisher.knows(data.copyTag())) items.add(stack);
	}

	private void choose(int index) {
		chosen = index;
		steps = index < items.size() ? mod.finisher.steps(items.get(index).get(DataComponents.CUSTOM_DATA).copyTag()) : List.of();
		toTop();
	}

	@Override
	int toolbar() {
		return items.isEmpty() ? 0 : BOX + 8;
	}

	@Override
	String title() {
		return "Finish this item";
	}

	@Override
	String subtitle() {
		if (items.isEmpty()) return "Enchants, stars, books and gems, the cheapest first";
		double cost = steps.stream().mapToDouble(FinishItem.Step::cost).filter(one -> !Double.isNaN(one)).sum();
		return Items.name(items.get(chosen)) + (steps.isEmpty() ? " is finished" : ": " + steps.size() + " things for " + Text.coins(cost) + " coins, the cheapest first");
	}

	private Area box(int index) {
		return new Area(area.x() + index * (BOX + 3), toolbarY(), BOX, BOX);
	}

	@Override
	void drawHeading(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
		for (int i = 0; i < items.size() && box(i).right() <= area.right(); i++) {
			Area box = box(i);
			if (i == chosen) Ui.tinted(graphics, box.x(), box.y(), BOX, BOX, Ui.ACCENT, true);
			else Ui.surface(graphics, box.x(), box.y(), BOX, BOX, box.contains(mouseX, mouseY));
			graphics.fakeItem(items.get(i), box.x() + 3, box.y() + 3);
		}
	}

	@Override
	boolean clickHeading(double x, double y) {
		for (int i = 0; i < items.size() && box(i).right() <= area.right(); i++) {
			if (!box(i).contains(x, y)) continue;
			choose(i);
			return true;
		}
		return false;
	}

	@Override
	int rowHeight() {
		return 26;
	}

	@Override
	int rowCount() {
		return steps.size();
	}

	@Override
	String emptyText() {
		return items.isEmpty() ? "No item to finish\nHold a weapon or tool, or wear some armor" : "This one is finished\nThere is nothing left to add";
	}

	private static Area list(Area row) {
		return new Area(row.right() - 24, row.y() + 4, 18, 18);
	}

	@Override
	void drawRow(GuiGraphicsExtractor graphics, int index, Area row, boolean hovered, int mouseX, int mouseY) {
		FinishItem.Step step = steps.get(index);
		Ui.surface(graphics, row.x(), row.y(), row.width(), row.height(), hovered);
		picture(graphics, mod, step.id(), row.x() + 4, row.y() + 3);
		int right = row.right() - (mod.settings().style.shopping.on ? 30 : 9);
		String cost = Double.isNaN(step.cost()) ? "Not for sale" : Text.coins(step.cost());
		Ui.right(graphics, Type.BOLD, cost, right, row.y() + 9, Double.isNaN(step.cost()) ? Ui.FAINT : Ui.GOLD);
		words(graphics, row, row.x() + 31, right - Ui.width(Type.BOLD, cost) - 8, step.name(), step.text());
		if (mod.settings().style.shopping.on) button(graphics, list(row), mod.shopping().wants(step.id()) ? "✔" : "+", !mod.shopping().wants(step.id()), mouseX, mouseY);
		if (hovered && step.parts().size() > 1) {
			List<Ui.Line> lines = new ArrayList<>();
			step.parts().forEach((id, count) -> {
				boolean coins = id.equals("COINS");
				lines.add(new Ui.Line(Type.BODY, coins ? "Coins" : Text.count(count) + "x " + mod.catalog.name(id), Ui.TEXT, Text.coins(coins ? count : mod.planner.price(id) * count), Ui.GOLD));
			});
			tooltip = lines;
		}
	}

	@Override
	boolean clickRow(int index, Area row, double x, double y) {
		FinishItem.Step step = steps.get(index);
		if (mod.settings().style.shopping.on && list(row).contains(x, y)) {
			if (mod.shopping().wants(step.id())) return false;
			mod.shopping().addAll(step.shopping());
			mod.changed();
			return true;
		}
		return market(mod, step.id());
	}
}
