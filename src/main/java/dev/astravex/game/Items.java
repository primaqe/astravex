package dev.astravex.game;

import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.ItemLore;

import java.util.List;
import java.util.Locale;

/** Reads SkyBlock's own data from item stacks. */
public final class Items {
	private Items() {
	}

	/** @return the id the markets use, or null if this is no SkyBlock item */
	public static String id(ItemStack stack) {
		if (stack.isEmpty()) return null;
		CustomData data = stack.get(DataComponents.CUSTOM_DATA);
		return data == null ? null : id(data.copyTag());
	}

	static String id(CompoundTag tag) {
		String id = tag.getStringOr("id", "");
		return switch (id) {
			case "" -> null;
			case "PET" -> pet(tag.getStringOr("petInfo", ""));
			case "ENCHANTED_BOOK" -> single(tag.getCompoundOrEmpty("enchantments"), "ENCHANTMENT_", "_", id);
			case "RUNE", "UNIQUE_RUNE" -> single(tag.getCompoundOrEmpty("runes"), "RUNE-", "-", id);
			case "POTION" -> "POTION-" + tag.getStringOr("potion", "").toUpperCase(Locale.ROOT) + "-" + tag.getIntOr("potion_level", 1);
			default -> id.replace(':', '-');
		};
	}

	private static String single(CompoundTag levels, String prefix, String separator, String fallback) {
		if (levels.keySet().size() != 1) return fallback;
		String key = levels.keySet().iterator().next();
		return prefix + key.toUpperCase(Locale.ROOT) + separator + levels.getIntOr(key, 1);
	}

	private static String pet(String info) {
		try {
			JsonObject pet = JsonParser.parseString(info).getAsJsonObject();
			return "PET-" + pet.get("type").getAsString() + "-" + pet.get("tier").getAsString();
		} catch (JsonParseException | IllegalStateException | NullPointerException e) {
			return "PET";
		}
	}

	public static String name(ItemStack stack) {
		return Text.plain(stack.getHoverName());
	}

	public static List<String> lore(ItemStack stack) {
		return stack.getOrDefault(DataComponents.LORE, ItemLore.EMPTY).lines().stream().map(Text::plain).toList();
	}

	/** The rarity's color is the one the name is written in. */
	public static int color(ItemStack stack) {
		int[] color = {0xFFFFFF};
		stack.getHoverName().visit((style, text) -> {
			if (text.isBlank() || style.getColor() == null) return java.util.Optional.empty();
			color[0] = style.getColor().getValue();
			return java.util.Optional.of(true);
		}, net.minecraft.network.chat.Style.EMPTY);
		return color[0];
	}
}
