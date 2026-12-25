package dev.astravex.ui;

import dev.astravex.Astravex;
import dev.astravex.Style;
import dev.astravex.extra.Extras;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;

import java.util.EnumMap;
import java.util.Map;
import java.util.Set;

/** Where the parts on the screen are and how large. Each has a natural place until the player moves it. */
final class Layout {
	enum Part {
		CARDS("Cards"), ISLAND("Event island"), NOTICES("Notices"), CALLOUT("Big callouts"), BOARD("Scoreboard"), BUFFS("Buff timers"), MANA("Mana forecast"), COMBO("Combo meter"), PANEL("Panel beside menus"), CHEST("Chest profit");

		final String title;

		Part(String title) {
			this.title = title;
		}

		/** @return whether it belongs to a menu and not to the normal screen */
		boolean menu() {
			return this == PANEL || this == CHEST;
		}

		/** The main switch, for all places. */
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
				case CHEST -> style.chests.on;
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
				case CHEST -> style.chests.on = on;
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
	private static Situation situation = Situation.EVERYWHERE;
	private static long situationTime;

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

	/** Where the player is, or the place chosen in the editor. */
	private static Situation now() {
		if (Minecraft.getInstance().gui.screen() instanceof EditScreen) return EditScreen.situation();
		long now = System.currentTimeMillis();
		if (now - situationTime > 250) {
			situationTime = now;
			Astravex mod = Extras.mod();
			situation = mod == null || !mod.skyBlock.on() ? Situation.EVERYWHERE : Situation.of(mod.skyBlock.area(), mod.skyBlock.place());
		}
		return situation;
	}

	/** The name under which it is remembered for the place the player is at. */
	private static String key(Part part) {
		return now().place() && !part.menu() ? now().name() + ":" + part.name() : part.name();
	}

	private static Style.Spot spot(Part part) {
		Style.Spot own = Extras.style().places.get(key(part));
		return own == null ? Extras.style().places.get(part.name()) : own;
	}

	/** To change it: the one for this place, which starts out like the one for everywhere. */
	private static Style.Spot own(Part part) {
		Style.Spot now = spot(part);
		return Extras.style().places.computeIfAbsent(key(part), key -> {
			Style.Spot spot = new Style.Spot();
			if (now != null) {
				spot.x = now.x;
				spot.y = now.y;
				spot.size = now.size;
			}
			return spot;
		});
	}

	/** @return whether to draw it where the player is */
	static boolean shown(Part part) {
		return part.on() && !Extras.style().hiddenAt.contains(key(part));
	}

	/** In the editor for everywhere this is the main switch, else only that of the chosen place. */
	static void show(Part part, boolean shown) {
		Set<String> hidden = Extras.style().hiddenAt;
		if (!now().place() || part.menu()) {
			// It may have been on in single places only.
			if (hidden.remove(part.name()) && shown) hidden.removeIf(key -> key.endsWith(":" + part.name()));
			part.turn(shown);
		} else if (!shown) {
			hidden.add(key(part));
		} else {
			if (!part.on()) {
				// Off everywhere until now, so it only comes back here.
				part.turn(true);
				hidden.add(part.name());
				for (Situation other : Situation.values()) {
					if (other.place()) hidden.add(other.name() + ":" + part.name());
				}
			}
			hidden.remove(key(part));
		}
	}

	static boolean moved(Part part) {
		Style.Spot spot = spot(part);
		return spot != null && spot.x >= 0;
	}

	static boolean changed(Part part) {
		return Extras.style().places.containsKey(key(part)) || Extras.style().hiddenAt.contains(key(part));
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
		open(graphics, part, natural, new Area(x, y, w, h), size);
	}

	/** Like {@link #begin}, but as long as the player hasn't placed it, it gets smaller where it would cover the menu. */
	static void beginBeside(GuiGraphicsExtractor graphics, Part part, Area natural, Area menu) {
		int room = Math.max(menu.x(), graphics.guiWidth() - menu.right()) - 8;
		int steps = fitting(gui(), natural.width(), room);
		if (spot(part) != null || steps == gui()) {
			begin(graphics, part, natural);
			return;
		}
		float size = steps / (float) gui();
		int w = (int) Math.ceil(natural.width() * size);
		int h = (int) Math.ceil(natural.height() * size);
		int x = menu.right() + 6 + w <= graphics.guiWidth() - 2 ? menu.right() + 6 : Math.max(2, menu.x() - w - 6);
		open(graphics, part, natural, new Area(x, Math.clamp(menu.y(), 2, Math.max(2, graphics.guiHeight() - h - 2)), w, h), size);
	}

	/** @return the largest size in screen pixels per unit that fits, but at least half of the usual one */
	static int fitting(int gui, int width, int room) {
		int steps = gui;
		while ((steps - 1) * 2 >= gui && Math.ceilDiv(width * steps, gui) > room) steps--;
		return steps;
	}

	private static void open(GuiGraphicsExtractor graphics, Part part, Area natural, Area area, float size) {
		AREAS.put(part, area);
		factor = size;
		graphics.pose().pushMatrix();
		graphics.pose().translate(area.x(), area.y());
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
		Style.Spot spot = own(part);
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
		Style.Spot spot = own(part);
		spot.size = wanted / (float) gui();
		spot.x = share(area.x() + (area.width() - width) / 2, screenWidth - width);
		spot.y = share(area.y() + (area.height() - height) / 2, screenHeight - height);
	}

	static void reset(Part part) {
		Extras.style().places.remove(key(part));
		Extras.style().hiddenAt.remove(key(part));
	}
}
