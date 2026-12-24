package dev.astravex.ui;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Options;
import net.minecraft.client.resources.language.I18n;

import java.util.Arrays;
import java.util.List;
import java.util.stream.Stream;

/** The mod's keys. They are the ones from the game's controls, so a change shows in both places. */
final class Hotkeys {
	static final List<String> ALL = List.of("open", "find", "wheel", "lock", "emotes", "inspect", "box", "overlay", "through", "players", "hostile", "passive", "items", "blocks");

	private Hotkeys() {
	}

	static KeyMapping get(String name) {
		return KeyMapping.get("key.astravex." + name);
	}

	private static boolean is(KeyMapping key, String name) {
		return key.getName().equals("key.astravex." + name);
	}

	static String title(String name) {
		return switch (name) {
			case "open" -> "Open Astravex";
			case "find" -> "Find an item";
			case "wheel" -> "Quick wheel";
			case "lock" -> "Slot lock";
			case "emotes" -> "Emotes";
			case "box" -> "Mark what you look at";
			case "overlay" -> "Overlay on or off";
			case "through" -> "Overlay through blocks";
			case "players" -> "Overlay: players";
			case "hostile" -> "Overlay: hostile mobs";
			case "passive" -> "Overlay: passive mobs";
			case "items" -> "Overlay: dropped items";
			case "blocks" -> "Overlay: ores and blocks";
			default -> "Item inspect";
		};
	}

	static String when(KeyMapping key) {
		if (is(key, "lock")) return "Works in your inventory";
		if (is(key, "inspect")) return "Press it once, or hold it";
		return is(key, "wheel") || is(key, "emotes") ? "Hold it" : "Press it";
	}

	static String name(KeyMapping key) {
		return key.isUnbound() ? "No key" : key.getTranslatedKeyMessage().getString();
	}

	/** A text about what a key does, or that there is none. */
	static String text(String name, String withKey) {
		KeyMapping key = get(name);
		return key.isUnbound() ? "Choose a hotkey in the options first" : withKey.replace("%s", name(key));
	}

	static void set(KeyMapping key, InputConstants.Key to) {
		key.setKey(to);
		KeyMapping.resetMapping();
		Minecraft.getInstance().options.save();
	}

	/** @return what else reacts to the same key at the same time, or null */
	static String clash(KeyMapping key) {
		if (key.isUnbound()) return null;
		Options options = Minecraft.getInstance().options;
		// The debug keys only work together with F3. Slots are locked in the inventory, where most keys of the game do nothing.
		Stream<KeyMapping> others = is(key, "lock")
				? Stream.concat(Stream.of(options.keyInventory, options.keyDrop, options.keySwapOffhand, options.keyPickItem), Arrays.stream(options.keyHotbarSlots))
				: Arrays.stream(options.keyMappings).filter(other -> !is(other, "lock") && other.getCategory() != KeyMapping.Category.DEBUG);
		return others.filter(other -> other != key && other.same(key)).findFirst().map(other -> I18n.get(other.getName())).orElse(null);
	}
}
