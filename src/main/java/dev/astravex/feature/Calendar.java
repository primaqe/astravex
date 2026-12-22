package dev.astravex.feature;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** Works out SkyBlock's own calendar: a day lasts 20 minutes, a month 31 days and a year 12 months. */
public final class Calendar {
	private static final long EPOCH = 1_559_829_300_000L;
	static final long DAY = 20 * 60_000L;
	static final long YEAR = DAY * 31 * 12;

	public enum Kind { CONTEST, AUCTION, BIG }

	public record Event(String name, Kind kind, long start, long end) {
		public boolean running(long now) {
			return now >= start && now < end;
		}
	}

	private Calendar() {
	}

	/** @return events that run or come next, one of each, soonest first */
	public static List<Event> next(long now) {
		List<Event> events = new ArrayList<>();
		long day = Math.floorDiv(now - EPOCH, DAY);
		// Contests are on every third day, starting with the second one.
		long contest = day - Math.floorMod(day - 1, 3);
		if (now >= EPOCH + (contest + 1) * DAY) contest += 3;
		events.add(new Event("Farming Contest", Kind.CONTEST, EPOCH + contest * DAY, EPOCH + (contest + 1) * DAY));
		long auction = EPOCH + (day - Math.floorMod(day, 3)) * DAY;
		if (now >= auction + 5 * 60_000) auction += 3 * DAY;
		events.add(new Event("Dark Auction", Kind.AUCTION, auction, auction + 5 * 60_000));
		big(events, "Traveling Zoo", now, 4, 1, 3);
		big(events, "Spooky Festival", now, 8, 29, 31);
		big(events, "Traveling Zoo", now, 10, 1, 3);
		big(events, "Season of Jerry", now, 12, 24, 26);
		big(events, "New Year Celebration", now, 12, 29, 31);
		events.sort(Comparator.comparingLong(Event::start));
		return events;
	}

	private static void big(List<Event> events, String name, long now, int month, int first, int last) {
		long year = Math.floorDiv(now - EPOCH, YEAR);
		long start = EPOCH + year * YEAR + ((month - 1) * 31L + first - 1) * DAY;
		long end = start + (last - first + 1) * DAY;
		if (now >= end) {
			start += YEAR;
			end += YEAR;
		}
		events.add(new Event(name, Kind.BIG, start, end));
	}
}
