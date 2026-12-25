package dev.astravex.ui;

import dev.astravex.Style;
import dev.astravex.extra.Extras;
import dev.astravex.feature.Calendar;
import dev.astravex.game.Text;
import dev.astravex.mixin.BossBarAccessor;
import dev.astravex.ui.Ui.Icon;
import dev.astravex.ui.Ui.Type;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.util.Util;

import java.util.ArrayList;
import java.util.List;

/** A small pill at the top that grows when there is something to tell. */
public final class Island {
	public static final String INVITE = "Party invite";
	private static final long SOON_MS = 5 * 60_000;

	private record Message(Icon icon, String title, String text, long until) {
	}

	private static final List<Message> MESSAGES = new ArrayList<>();
	private static double width;
	private static double height;
	private static double top;
	private static long lastFrame;

	private Island() {
	}

	private static void show(Icon icon, String title, String text, long millis) {
		hide(title);
		MESSAGES.add(new Message(icon, title, text, System.currentTimeMillis() + millis));
	}

	public static void forge(List<String> items) {
		show(Icon.CRAFT, "Forge finished", String.join(", ", items), 15_000);
	}

	public static void invite(String name) {
		show(Icon.PARTY, INVITE, name + " wants you in their party", 60_000);
	}

	public static void hide(String title) {
		MESSAGES.removeIf(message -> message.title.equals(title));
	}

	private static Calendar.Event event(Style.Island style, long now) {
		List<Calendar.Event> events = Calendar.next(now).stream().filter(event -> switch (event.kind()) {
			case CONTEST -> style.contests;
			case AUCTION -> style.auction;
			case BIG -> style.big;
		}).toList();
		// What starts soon matters more than what already runs.
		return events.stream().filter(event -> !event.running(now) && event.start() - now < SOON_MS).findFirst()
				.orElse(events.stream().filter(event -> event.running(now)).reduce((first, second) -> second).orElse(events.isEmpty() ? null : events.getFirst()));
	}

	/** @return where free space starts below it */
	static int bottom() {
		Area area = Layout.area(Layout.Part.ISLAND);
		return width == 0 || area == null || Layout.moved(Layout.Part.ISLAND) ? 10 : area.bottom() + 7;
	}

	static void draw(GuiGraphicsExtractor graphics) {
		draw(graphics, false);
	}

	/** For the editor: also while it is off or has nothing to tell. */
	static void example(GuiGraphicsExtractor graphics) {
		draw(graphics, true);
	}

	private static void draw(GuiGraphicsExtractor graphics, boolean always) {
		Style.Island style = Extras.style().island;
		if (!always && !Layout.shown(Layout.Part.ISLAND)) {
			width = 0;
			return;
		}
		long now = System.currentTimeMillis();
		MESSAGES.removeIf(message -> message.until < now);
		Message message = MESSAGES.isEmpty() ? null : MESSAGES.getLast();
		Calendar.Event event = message == null ? event(style, now) : null;
		if (message == null && event == null && always) message = new Message(Icon.CRAFT, "Forge finished", "Refined Mithril", 0);
		if (message == null && event == null) {
			width = 0;
			return;
		}
		String title;
		String value = "";
		Icon icon;
		if (message != null) {
			title = message.title;
			icon = message.icon;
		} else {
			title = event.name();
			icon = Icon.CALENDAR;
			value = event.running(now) ? Text.duration((event.end() - now) / 1000) + " left" : "in " + Text.duration((event.start() - now) / 1000);
		}
		int wantedWidth = 26 + (message == null ? Ui.width(Type.SMALL, title) + 5 + Ui.width(Type.SMALL, value) : Math.max(Ui.width(Type.BOLD, title), Ui.width(Type.BODY, message.text)) + 14);
		wantedWidth = Math.min(wantedWidth, graphics.guiWidth() - 20);
		int wantedHeight = message == null ? 15 : 31;
		int bosses = ((BossBarAccessor) Minecraft.getInstance().gui.hud.getBossOverlay()).astravex$events().size();
		int wantedTop = 5 + bosses * 19;
		long frame = Util.getMillis();
		double seconds = Math.min(0.1, (frame - lastFrame) / 1000.0);
		lastFrame = frame;
		if (width == 0) {
			width = wantedWidth;
			height = wantedHeight;
			top = wantedTop;
		}
		width = Ui.approach(width, wantedWidth, seconds, 13);
		height = Ui.approach(height, wantedHeight, seconds, 13);
		top = Ui.approach(top, wantedTop, seconds, 13);
		int w = (int) Math.round(width);
		int h = (int) Math.round(height);
		int x = (graphics.guiWidth() - w) / 2;
		int y = (int) Math.round(top);
		Layout.begin(graphics, Layout.Part.ISLAND, new Area(x, y, w, h));
		Ui.shadow(graphics, x, y, w, h, 0x80000000);
		Ui.round(graphics, x, y, w, h, Math.min(11, h / 2), 0xF0050508);
		Ui.border(graphics, x, y, w, h, Math.min(11, h / 2), message == null ? 0x30FFFFFF : Ui.alpha(icon.color, 0xA0));
		graphics.enableScissor(x + 3, y, x + w - 3, y + h);
		if (message == null) {
			Ui.icon(graphics, icon, x + 7, y + 4, 7, event.start() - now < 60_000 ? Ui.ACCENT_TEXT : icon.color);
			Ui.text(graphics, Type.SMALL, title, x + 18, y + 4, Ui.TEXT);
			Ui.text(graphics, Type.SMALL, value, x + 18 + Ui.width(Type.SMALL, title) + 5, y + 4, event.running(now) ? Ui.GOOD : Ui.MUTED);
		} else {
			Ui.icon(graphics, icon, x + 10, y + 10, 11, icon.color);
			Ui.text(graphics, Type.BOLD, title, x + 28, y + 7, Ui.TEXT);
			Ui.text(graphics, Type.BODY, Ui.trim(Type.BODY, message.text, w - 36), x + 28, y + 18, Ui.MUTED);
		}
		graphics.disableScissor();
		Layout.end(graphics);
	}
}
