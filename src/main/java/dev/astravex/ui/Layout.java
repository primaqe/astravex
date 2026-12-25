package dev.astravex.ui;

import dev.astravex.Style;
import dev.astravex.extra.Extras;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;

import java.util.EnumMap;
import java.util.Map;

/** Where the parts on the screen are and how large. Each has a natural place until the player moves it. */
final class Layout {
	enum Part {
		CARDS("Cards"), ISLAND("Event island"), NOTICES("Notices"), CALLOUT("Big callouts"), BOARD("Scoreboard"), BUFFS("Buff timers"), MANA("Mana forecast"), COMBO("Combo meter"), PANEL("Panel beside menus");

		final String title;

		Part(String title) {
			this.title = title;
		}

		boolean on() {
			Style style = Extras.style();
			return switch (this) {
				case ISLAND -> style.island.on;
				case CALLOUT -> style.callouts.on;
				case BOARD -> style.board.on;
				case BUFFS -> style.buffs.on;
				case MANA -> style.mana.on;
				case COMBO -> style.combo.on;
				case PANEL -> style.helpers.on;
				case CARDS -> style.cards;
				case NOTICES -> style.notices;
			};
		}

		void turn(boolean on) {
			Style style = Extras.style();
			switch (this) {
				case ISLAND -> style.island.on = on;
				case CALLOUT -> style.callouts.on = on;
				case BOARD -> style.board.on = on;
				case BUFFS -> style.buffs.on = on;
				case MANA -> style.mana.on = on;
				case COMBO -> style.combo.on = on;
				case PANEL -> style.helpers.on = on;
				case CARDS -> style.cards = on;
				case NOTICES -> style.notices = on;
			}
		}
	}

	private static final float MOST = 3;
	/** Where each part was drawn last. */
	private static final Map<Part, Area> AREAS = new EnumMap<>(Part.class);
	/** How much larger everything is drawn right now. */
	private static float factor = 1;

	private Layout() {
	}

	static float factor() {
		return factor;
	}

	static Area area(Part part) {
		return AREAS.get(part);
	}

	static void forget(Part part) {
		AREAS.remove(part);
	}

	private static Style.Spot spot(Part part) {
		return Extras.style().places.get(part.name());
	}

	static boolean moved(Part part) {
		Style.Spot spot = spot(part);
		return spot != null && spot.x >= 0;
	}

	static boolean changed(Part part) {
		return spot(part) != null;
	}

	/** Text and shapes are only clean in whole screen pixels, so sizes come in such steps. */
	private static int steps(Part part) {
		Style.Spot spot = spot(part);
		int gui = gui();
		return spot == null ? gui : Math.clamp(Math.round(spot.size * gui), 1, Math.round(MOST * gui));
	}

	private static int gui() {
		return Math.max(1, (int) Minecraft.getInstance().getWindow().getGuiScale());
	}

	static float size(Part part) {
		return steps(part) / (float) gui();
	}

	/** Everything drawn until {@link #end} in its natural place appears where the player wants it. */
	static void begin(GuiGraphicsExtractor graphics, Part part, Area natural) {
		int width = graphics.guiWidth();
		int height = graphics.guiHeight();
		int steps = steps(part);
		while (steps > gui() && natural.width() * steps > width * gui()) steps--;
		float size = steps / (float) gui();
		int w = (int) Math.ceil(natural.width() * size);
		int h = (int) Math.ceil(natural.height() * size);
		Style.Spot spot = spot(part);
		boolean moved = moved(part);
		int x = place(moved ? spot.x : share(natural.x(), width - natural.width()), width - w);
		int y = place(moved ? spot.y : share(natural.y(), height - natural.height()), height - h);
		AREAS.put(part, new Area(x, y, w, h));
		factor = size;
		graphics.pose().pushMatrix();
		graphics.pose().translate(x, y);
		graphics.pose().scale(size, size);
		graphics.pose().translate(-natural.x(), -natural.y());
	}

	static void end(GuiGraphicsExtractor graphics) {
		factor = 1;
		graphics.pose().popMatrix();
	}

	private static int place(double share, int room) {
		return (int) Math.round(share * room);
	}

	private static double share(int at, int room) {
		return room <= 0 ? 0 : Math.clamp(at / (double) room, 0, 1);
	}

	/** @param x the left edge on the screen */
	static void move(Part part, int x, int y, int screenWidth, int screenHeight) {
		Area area = AREAS.get(part);
		if (area == null) return;
		Style.Spot spot = Extras.style().places.computeIfAbsent(part.name(), key -> new Style.Spot());
		spot.x = share(x, screenWidth - area.width());
		spot.y = share(y, screenHeight - area.height());
	}

	/** Its middle stays where it is. */
	static void resize(Part part, int by, int screenWidth, int screenHeight) {
		Area area = AREAS.get(part);
		int steps = steps(part);
		int wanted = Math.clamp(steps + by, 1, Math.round(MOST * gui()));
		if (area == null || wanted == steps) return;
		int width = area.width() * wanted / steps;
		int height = area.height() * wanted / steps;
		if (by > 0 && (width > screenWidth || height > screenHeight)) return;
		Style.Spot spot = Extras.style().places.computeIfAbsent(part.name(), key -> new Style.Spot());
		spot.size = wanted / (float) gui();
		spot.x = share(area.x() + (area.width() - width) / 2, screenWidth - width);
		spot.y = share(area.y() + (area.height() - height) / 2, screenHeight - height);
	}

	static void reset(Part part) {
		Extras.style().places.remove(part.name());
	}
}
