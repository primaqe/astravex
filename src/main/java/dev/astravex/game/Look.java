package dev.astravex.game;

import com.google.common.collect.ImmutableMultimap;
import com.mojang.authlib.GameProfile;
import com.mojang.authlib.properties.Property;
import com.mojang.authlib.properties.PropertyMap;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.DyedItemColor;
import net.minecraft.world.item.component.ResolvableProfile;

import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** What an item looks like, small enough to be stored: null and -1 mean "nothing special". */
public record Look(String item, String model, String skin, int color, boolean glint) {
	private static final Map<Look, ItemStack> STACKS = new HashMap<>();
	private static boolean cachedWithPack;

	public static Look of(ItemStack stack) {
		String item = BuiltInRegistries.ITEM.getKey(stack.getItem()).toString();
		Identifier model = stack.get(DataComponents.ITEM_MODEL);
		ResolvableProfile profile = stack.get(DataComponents.PROFILE);
		String skin = null;
		if (profile != null) {
			for (Property property : profile.partialProfile().properties().get("textures")) skin = property.value();
		}
		DyedItemColor color = stack.get(DataComponents.DYED_COLOR);
		return new Look(item, model == null || model.toString().equals(item) ? null : model.toString(), skin, color == null ? -1 : color.rgb(), stack.hasFoil());
	}

	private static final Map<String, String> TEXTURES = new HashMap<>();

	/** @return which picture a head wears, or an empty text */
	public static String texture(ItemStack head) {
		ResolvableProfile profile = head.get(DataComponents.PROFILE);
		if (profile == null) return "";
		for (Property property : profile.partialProfile().properties().get("textures")) {
			if (TEXTURES.size() > 2000) TEXTURES.clear();
			return TEXTURES.computeIfAbsent(property.value(), value -> {
				try {
					String text = new String(Base64.getDecoder().decode(value), StandardCharsets.UTF_8);
					int start = text.indexOf("/texture/") + 9;
					return start < 9 || text.indexOf('"', start) < 0 ? "" : text.substring(start, text.indexOf('"', start));
				} catch (IllegalArgumentException e) {
					return "";
				}
			});
		}
		return "";
	}

	public ItemStack stack() {
		// Hypixel's own item models only exist while its server resource pack is loaded.
		boolean pack = net.minecraft.client.Minecraft.getInstance().getResourceManager().getNamespaces().contains("hypixel_skyblock");
		if (pack != cachedWithPack || STACKS.size() > 4000) {
			STACKS.clear();
			cachedWithPack = pack;
		}
		return STACKS.computeIfAbsent(this, look -> look.create(pack));
	}

	private ItemStack create(boolean pack) {
		Identifier id = Identifier.tryParse(item);
		ItemStack stack = (id == null ? java.util.Optional.<net.minecraft.world.item.Item>empty() : BuiltInRegistries.ITEM.getOptional(id))
				.map(ItemStack::new).orElseGet(() -> new ItemStack(Items.PAPER));
		if (skin != null) {
			String value = skin.length() > 100 ? skin : Base64.getEncoder().encodeToString(
					("{\"textures\":{\"SKIN\":{\"url\":\"http://textures.minecraft.net/texture/" + skin + "\"}}}").getBytes(StandardCharsets.UTF_8));
			PropertyMap properties = new PropertyMap(ImmutableMultimap.of("textures", new Property("textures", value)));
			stack.set(DataComponents.PROFILE, ResolvableProfile.createResolved(new GameProfile(UUID.nameUUIDFromBytes(skin.getBytes(StandardCharsets.UTF_8)), "", properties)));
		}
		Identifier custom = model == null ? null : Identifier.tryParse(model);
		if (custom != null && (pack || !custom.getNamespace().equals("hypixel_skyblock"))) stack.set(DataComponents.ITEM_MODEL, custom);
		if (color >= 0) stack.set(DataComponents.DYED_COLOR, new DyedItemColor(color));
		if (glint) stack.set(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, true);
		return stack;
	}
}
