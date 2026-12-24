package dev.astravex.extra;

import com.google.common.collect.MapMaker;
import dev.astravex.Style;
import dev.astravex.feature.ChatFilter;
import dev.astravex.game.Text;
import net.minecraft.client.multiplayer.chat.GuiMessage;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;

/** Changes how the chat looks. The other features still read every message. */
public final class ChatCleaner {
	private static final DateTimeFormatter CLOCK = DateTimeFormatter.ofPattern("HH:mm");
	private static final int GRAY = 0x7A7A86;

	private record Known(String text, int count, long time) {
	}

	private static final Map<GuiMessage, Known> KNOWN = new MapMaker().weakKeys().makeMap();
	private static Known next;

	private ChatCleaner() {
	}

	/** @param messages the newest first @param lines what of them is shown @return how to show the new one, or null to hide it */
	public static Component add(Component text, List<GuiMessage> messages, List<GuiMessage.Line> lines) {
		next = null;
		Style.Chat style = Extras.style().chat;
		Component named = NameTags.chat(text);
		if (!style.on) return named;
		String plain = Text.plain(text);
		if (ChatFilter.hidden(plain, style)) return null;
		long now = System.currentTimeMillis();
		int count = 1;
		if (style.stack && ChatFilter.stacks(plain)) {
			for (GuiMessage message : messages) {
				Known known = KNOWN.get(message);
				if (known == null || !known.text.equals(plain)) continue;
				if (now - known.time > style.within * 1000) break;
				count = known.count + 1;
				messages.remove(message);
				lines.removeIf(line -> line.parent() == message);
				break;
			}
		}
		next = new Known(plain, count, now);
		// Empty lines and those moved to the middle by spaces belong to a picture.
		boolean clock = style.time && !text.getString().startsWith(" ") && ChatFilter.stacks(plain);
		if (count == 1 && !clock) return named;
		MutableComponent shown = Component.empty();
		if (clock) shown.append(Component.literal(CLOCK.format(LocalTime.now()) + " ").withColor(GRAY));
		shown.append(named);
		if (count > 1) shown.append(Component.literal(" (" + count + ")").withColor(GRAY));
		return shown;
	}

	/** The game made this out of it. */
	public static void added(GuiMessage message) {
		if (next != null) KNOWN.put(message, next);
		next = null;
	}

	public static String text(GuiMessage message) {
		Known known = KNOWN.get(message);
		return known == null ? Text.plain(message.content()) : known.text;
	}

	public static boolean copies() {
		return Extras.style().chat.on && Extras.style().chat.copy;
	}
}
