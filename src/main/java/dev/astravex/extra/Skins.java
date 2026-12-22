package dev.astravex.extra;

import com.google.common.collect.MapMaker;
import dev.astravex.Style;
import dev.astravex.game.Catalog;
import dev.astravex.game.Items;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.DyedItemColor;

import java.util.Map;

/** Gives items another look. Only copies made for drawing are changed, never the items themselves. */
public final class Skins {
	/** By identity: reading the item's data anew for every frame would be slow. */
	private static final Map<CustomData, String> KEYS = new MapMaker().weakKeys().makeMap();

	private Skins() {
	}

	/** @return what stays the same about one particular item, or null if this is no SkyBlock item */
	public static String key(ItemStack stack) {
		CustomData data = stack.get(DataComponents.CUSTOM_DATA);
		if (data == null) return null;
		String key = KEYS.computeIfAbsent(data, d -> {
			CompoundTag tag = d.copyTag();
			String id = Items.id(stack);
			return id == null ? "" : tag.getStringOr("uuid", id);
		});
		return key.isEmpty() ? null : key;
	}

	private static Style.Skin of(ItemStack stack) {
		Style.Skins skins = Extras.style().skins;
		if (!skins.on || skins.items.isEmpty() || stack.isEmpty()) return null;
		String key = key(stack);
		return key == null ? null : skins.items.get(key);
	}

	public static ItemStack look(ItemStack stack) {
		Style.Skin skin = of(stack);
		if (skin == null || skin.item == null && skin.color < 0) return stack;
		ItemStack copy = stack.copy();
		Catalog.Item other = skin.item == null || Extras.mod() == null ? null : Extras.mod().catalog.byId(skin.item);
		if (other != null) {
			ItemStack look = other.look().stack();
			take(DataComponents.ITEM_MODEL, look, copy);
			take(DataComponents.PROFILE, look, copy);
			take(DataComponents.DYED_COLOR, look, copy);
		}
		if (skin.color >= 0) copy.set(DataComponents.DYED_COLOR, new DyedItemColor(skin.color));
		return copy;
	}

	private static <T> void take(DataComponentType<T> type, ItemStack from, ItemStack to) {
		T value = from.get(type);
		if (value != null) to.set(type, value);
		else to.remove(type);
	}

	/** @return the item's own name in this mod's notation, or the original */
	public static Component name(ItemStack stack, Component original) {
		Style.Skin skin = of(stack);
		if (skin == null || skin.name == null || skin.name.isBlank()) return original;
		int color = Items.color(stack);
		return Component.literal(skin.name.replaceAll("&([0-9a-fk-orA-FK-OR])", "§$1")).withStyle(style -> style.withColor(color).withItalic(false));
	}
}
