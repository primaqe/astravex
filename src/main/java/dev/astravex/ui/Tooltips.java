package dev.astravex.ui;

import dev.astravex.Astravex;
import dev.astravex.Style;
import dev.astravex.extra.Extras;
import dev.astravex.extra.Skins;
import dev.astravex.feature.FinishItem;
import dev.astravex.feature.ItemValue;
import dev.astravex.game.Items;
import dev.astravex.game.Market;
import dev.astravex.game.Text;
import net.minecraft.client.Minecraft;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import org.joml.Vector2i;
import org.joml.Vector2ic;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;

/** Adds what an item is worth to its description, and lets long ones scroll. */
public final class Tooltips {
	private static final int LABEL = 0x9C9CA8;
	private static final int COINS = 0xE0BE6C;
	private static final int STORY = 0xD6D6DE;
	private static final int DONE = 0x6FE39B;
	private static final int FAINT = 0x6A6A78;

	private static CustomData known;
	private static boolean knownAll;
	private static int knownCount;
	private static long knownTime;
	private static List<Component> knownLines = List.of();

	private static double offset;
	private static int range;
	private static long tallTime;

	private Tooltips() {
	}

	/** Called whenever the game puts a description together. */
	public static void add(Astravex mod, ItemStack stack, List<Component> lines) {
		if (!mod.skyBlock.on() || lines.isEmpty()) return;
		lines.set(0, Skins.name(stack, lines.getFirst()));
		CustomData data = stack.get(DataComponents.CUSTOM_DATA);
		Style.Tooltips style = Extras.style().tooltips;
		if (!style.on && !style.missing && !Extras.style().belongings.story || data == null) return;
		boolean all = style.missing && Minecraft.getInstance().hasShiftDown();
		long now = System.currentTimeMillis();
		if (data != known || stack.getCount() != knownCount || all != knownAll) offset = 0;
		if (data != known || all != knownAll || stack.getCount() != knownCount || now - knownTime > 1000) {
			known = data;
			knownAll = all;
			knownCount = stack.getCount();
			knownTime = now;
			knownLines = describe(mod, stack, data, all);
		}
		lines.addAll(knownLines);
	}

	private static List<Component> describe(Astravex mod, ItemStack stack, CustomData data, boolean all) {
		Style.Tooltips style = Extras.style().tooltips;
		String id = Items.id(stack);
		List<Component> lines = new ArrayList<>();
		List<FinishItem.Step> missing = style.missing && stack.getCount() == 1 && mod.finisher.knows(data.copyTag()) ? mod.finisher.steps(data.copyTag()) : null;
		if (all && missing != null) return missing(missing);
		if (id == null) return lines;
		if (style.on && style.price) {
			Market.Price price = mod.market.of(id);
			int count = stack.getCount();
			if (price != null && price.bazaar()) {
				lines.add(line("Buy", price.buy(), count));
				lines.add(line("Sell", price.sell(), count));
			} else if (price != null) {
				lines.add(line("Lowest BIN", price.buy(), count));
			}
		}
		if (style.on && style.craft && mod.planner.canCraft(id)) {
			double cost = mod.planner.plan(id, 1, Map.of(), Map.of()).cost();
			if (cost > 0 && Double.isFinite(cost)) lines.add(line("Craft cost", cost, 1));
		}
		if (style.on && style.upgrades) {
			record Part(String name, double worth) {
			}
			List<Part> parts = new ArrayList<>();
			double total = 0;
			for (Map.Entry<String, Integer> upgrade : ItemValue.upgrades(data.copyTag()).entrySet()) {
				double worth = mod.planner.price(upgrade.getKey()) * upgrade.getValue();
				if (!(worth > 0)) continue;
				total += worth;
				parts.add(new Part((upgrade.getValue() > 1 ? upgrade.getValue() + "x " : "") + mod.catalog.name(upgrade.getKey()), worth));
			}
			if (total > 0) {
				lines.add(line("Upgrades in it", total, 1));
				parts.sort(Comparator.comparingDouble(Part::worth).reversed());
				for (Part part : parts.subList(0, Math.min(3, parts.size()))) lines.add(line("  " + part.name, part.worth, 1));
				if (parts.size() > 3) lines.add(Component.literal("  and " + (parts.size() - 3) + " more").withColor(LABEL));
			}
		}
		if (Extras.style().belongings.story) {
			for (String[] line : mod.stories().lines(data.copyTag(), Extras.style().belongings.kills, java.time.ZoneId.systemDefault())) {
				lines.add(Component.literal(line[0] + ": ").withColor(LABEL).append(Component.literal(line[1]).withColor(STORY)));
			}
		}
		if (style.hint && missing != null && !missing.isEmpty()) {
			lines.add(Component.literal("Hold Shift: ").withColor(LABEL).append(Component.literal(missing.size() == 1 ? "1 upgrade missing" : missing.size() + " upgrades missing").withColor(STORY)));
		}
		if (!lines.isEmpty()) lines.addFirst(Component.empty());
		return lines;
	}

	/** Every upgrade that is not on the item yet, the cheapest first. */
	private static List<Component> missing(List<FinishItem.Step> steps) {
		List<Component> lines = new ArrayList<>(List.of(Component.empty()));
		if (steps.isEmpty()) {
			lines.add(Component.literal("Nothing is missing").withColor(DONE));
			return lines;
		}
		double sum = steps.stream().mapToDouble(FinishItem.Step::cost).filter(cost -> !Double.isNaN(cost)).sum();
		lines.add(Component.literal(steps.size() + " missing: ").withColor(STORY).append(Component.literal(Text.coins(sum)).withColor(COINS)));
		for (FinishItem.Step step : steps) {
			boolean unknown = Double.isNaN(step.cost());
			lines.add(Component.literal("  " + step.name() + ": ").withColor(LABEL).append(Component.literal(unknown ? "no price" : Text.coins(step.cost())).withColor(unknown ? FAINT : COINS)));
		}
		return lines;
	}

	private static Component line(String label, double value, int count) {
		return Component.literal(label + ": ").withColor(LABEL).append(Component.literal(Text.coins(value * count)).withColor(COINS))
				.append(Component.literal(count > 1 ? "  (" + Text.coins(value) + " each)" : "").withColor(LABEL));
	}

	/** Descriptions taller than the screen start at the top and move with the mouse wheel. */
	public static Vector2ic place(Vector2ic place, int screenHeight, int height) {
		Style.Tooltips style = Extras.style().tooltips;
		if (!style.on && !style.missing || !style.scroll || height + 10 <= screenHeight) return place;
		range = height + 12 - screenHeight;
		tallTime = System.currentTimeMillis();
		offset = Math.clamp(offset, 0, range);
		return new Vector2i(place.x(), 6 - (int) offset);
	}

	/** @return whether a long description used the mouse wheel */
	public static boolean scroll(double ticks) {
		if (System.currentTimeMillis() - tallTime > 150) return false;
		offset = Math.clamp(offset - ticks * 14, 0, range);
		return true;
	}
}
