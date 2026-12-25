package dev.astravex.feature;

import dev.astravex.extra.Extras;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.PlainTextContents;

/**
 * Signs and anvils send the text they show back to the server, also when the player typed nothing. Where the server used
 * translations or key names, that text comes from the player's own language, resource packs, mods and controls. Such text
 * stays here until the player changes it. It makes no difference whose translation it is, or whether there is one at all.
 */
public final class TextPrivacy {
	private TextPrivacy() {
	}

	/** In singleplayer there is nobody to tell, and items keep their translated names. */
	public static boolean on() {
		Minecraft client = Minecraft.getInstance();
		return Extras.style().textPrivacy && !client.hasSingleplayerServer();
	}

	/** @return whether the text is the same for every player */
	public static boolean plain(Component text) {
		return text.getContents() instanceof PlainTextContents && text.getSiblings().stream().allMatch(TextPrivacy::plain);
	}

	/** @param typed what the anvil's field holds, which cuts long names off @return whether it is still only the item's own name */
	public static boolean untouched(Component name, String typed) {
		return !typed.isEmpty() && !plain(name) && name.getString().startsWith(typed) && (typed.length() == name.getString().length() || typed.length() >= 50);
	}

	/**
	 * @param before the sign's lines as the server sent them
	 * @param shown how they looked when the screen opened
	 * @param now how they look now
	 * @return what to send, or null for nothing at all
	 */
	public static String[] lines(Component[] before, String[] shown, String[] now) {
		boolean typed = false;
		boolean withheld = false;
		String[] lines = now.clone();
		for (int i = 0; i < lines.length; i++) {
			if (!now[i].equals(shown[i])) {
				typed = true;
			} else if (!plain(before[i])) {
				// The packet always holds all four lines and has no way to say "unchanged".
				lines[i] = "";
				withheld = true;
			}
		}
		return withheld && !typed ? null : lines;
	}
}
