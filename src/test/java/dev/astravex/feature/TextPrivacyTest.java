package dev.astravex.feature;

import net.minecraft.network.chat.Component;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class TextPrivacyTest {
	private static final Component PLAIN = Component.literal("Enter a price");
	private static final Component KNOWN = Component.translatable("gui.done");
	private static final Component UNKNOWN = Component.translatable("some.mod.key");
	private static final Component FALLBACK = Component.translatableWithFallback("some.mod.key", "nothing");

	private static String[] shown(Component... lines) {
		return java.util.Arrays.stream(lines).map(Component::getString).toArray(String[]::new);
	}

	@Test
	void onlyLiteralTextIsPlain() {
		assertTrue(TextPrivacy.plain(PLAIN) && TextPrivacy.plain(Component.empty()));
		assertFalse(TextPrivacy.plain(KNOWN) || TextPrivacy.plain(UNKNOWN) || TextPrivacy.plain(FALLBACK) || TextPrivacy.plain(Component.keybind("key.jump")));
		assertFalse(TextPrivacy.plain(Component.literal("a").append(Component.literal("b").append(KNOWN))), "deep inside");
	}

	@Test
	void signsSendOnlyWhatWasTyped() {
		Component[] literal = {PLAIN, Component.empty(), Component.empty(), Component.empty()};
		assertArrayEquals(shown(literal), TextPrivacy.lines(literal, shown(literal), shown(literal)), "menus that ask through a sign get their answer");
		// The same for a key that exists and for one that does not.
		for (Component key : new Component[]{KNOWN, UNKNOWN, FALLBACK, Component.keybind("key.jump")}) {
			Component[] lines = {PLAIN, key, Component.empty(), Component.empty()};
			assertNull(TextPrivacy.lines(lines, shown(lines), shown(lines)));
			String[] now = shown(lines);
			now[2] = "mine";
			assertArrayEquals(new String[]{"Enter a price", "", "mine", ""}, TextPrivacy.lines(lines, shown(lines), now));
			now[1] = "typed over";
			assertArrayEquals(new String[]{"Enter a price", "typed over", "mine", ""}, TextPrivacy.lines(lines, shown(lines), now));
		}
	}

	@Test
	void anvilsKnowWhatWasTyped() {
		assertTrue(TextPrivacy.untouched(UNKNOWN, UNKNOWN.getString()));
		assertFalse(TextPrivacy.untouched(UNKNOWN, "some.mod.ke"));
		assertFalse(TextPrivacy.untouched(UNKNOWN, "Sword"));
		assertFalse(TextPrivacy.untouched(PLAIN, "Enter a price"));
		assertTrue(TextPrivacy.untouched(Component.translatable("k".repeat(80)), "k".repeat(50)), "the field cuts long names off");
	}
}
