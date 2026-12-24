package dev.astravex.feature;

import dev.astravex.game.Catalog;
import dev.astravex.game.Look;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Remembers what came into the player's inventory and what left it, and how. */
public final class ItemHistory {
	public static final int MOST = 600;
	private static final long TOGETHER_MS = 10 * 60_000;
	private static final long TAKEN_BACK_MS = 5_000;

	/** Where an item came from or went to. */
	public enum Way { STORAGE, MENU, WORLD }

	/** @param name of the storage, menu or area */
	public record Where(Way way, String name) {
	}

	public static final class Event {
		public String id;
		public String name;
		/** Negative if they left. */
		public long count;
		public Way way;
		public String where;
		public long time;
		public int color;
		public Look look;
	}

	private final List<Event> events;

	public ItemHistory(List<Event> events) {
		this.events = events;
	}

	public void add(String id, String name, int color, Look look, long count, Where where, long now) {
		if (count == 0) return;
		for (int i = events.size() - 1; i >= Math.max(0, events.size() - 60); i--) {
			Event last = events.get(i);
			if (!last.id.equals(id) || last.way != where.way || !last.where.equals(where.name)) continue;
			// Someone who takes an item and puts it back has done nothing.
			if (now - last.time > (last.count > 0 != count > 0 ? TAKEN_BACK_MS : TOGETHER_MS)) continue;
			last.count += count;
			last.time = now;
			events.remove(i);
			if (last.count != 0) events.add(last);
			return;
		}
		Event event = new Event();
		event.id = id;
		event.name = name;
		event.color = color;
		event.look = look;
		event.count = count;
		event.way = where.way;
		event.where = where.name;
		event.time = now;
		events.add(event);
		if (events.size() > MOST) events.removeFirst();
	}

	/** @return in a few words what happened */
	public static String text(Event event) {
		boolean in = event.count > 0;
		return switch (event.way) {
			case STORAGE -> (in ? "Taken out of " : "Put into ") + event.where;
			case MENU -> (in ? "Got in " : "Gave away in ") + event.where;
			case WORLD -> (in ? "Picked up" : "Dropped, used or sent to a sack") + (event.where.isEmpty() ? "" : " in " + event.where);
		};
	}

	/** @param direction 1 for what came, -1 for what left, 0 for both @return the newest first */
	public List<Event> search(String query, int direction) {
		String[] words = query.toLowerCase(Locale.ROOT).strip().split("\\s+");
		List<Event> found = new ArrayList<>();
		for (Event event : events.reversed()) {
			if (direction != 0 && event.count > 0 != direction > 0) continue;
			if (Catalog.matches(event.name + " " + event.where, words)) found.add(event);
		}
		return found;
	}

	public int size() {
		return events.size();
	}

	public void clear() {
		events.clear();
	}
}
