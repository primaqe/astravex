package dev.astravex.feature;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Works out what the player is doing and what it earns, from their own income and time. */
public final class MoneyCoach {
	/** Without income or movement for this long the clock stands still. */
	static final long IDLE_MS = 90_000;
	private static final long NEW_SESSION_MS = 15 * 60_000;
	/** Less time than this says nothing about an hourly rate. */
	static final long ENOUGH_SECONDS = 10 * 60;
	private static final int MAX_SESSIONS = 400;

	public static final class Session {
		public String activity;
		public long start;
		public long end;
		public double seconds;
		public double income;
		public double cost;
		/** Where the money came from. */
		public Map<String, Double> sources = new HashMap<>();
	}

	public record Rank(String activity, double seconds, double income, double cost, Map<String, Double> sources) {
		public double perHour() {
			return seconds < 1 ? 0 : (income - cost) / seconds * 3600;
		}

		public boolean enough() {
			return seconds >= ENOUGH_SECONDS;
		}
	}

	private static final Map<String, String> AREAS = Map.ofEntries(
			Map.entry("Dwarven Mines", "Mining"), Map.entry("Crystal Hollows", "Mining"), Map.entry("Mineshaft", "Mining"),
			Map.entry("Gold Mine", "Mining"), Map.entry("Deep Caverns", "Mining"),
			Map.entry("Garden", "Farming"), Map.entry("The Farming Islands", "Farming"),
			Map.entry("The Park", "Foraging"), Map.entry("Galatea", "Foraging"),
			Map.entry("Spider's Den", "Combat"), Map.entry("The End", "Combat"), Map.entry("Crimson Isle", "Combat"),
			Map.entry("Jerry's Workshop", "Event"));

	private final List<Session> sessions;
	private Session current;
	private long lastSign;
	private long lastTick;
	private boolean paused = true;

	public MoneyCoach(List<Session> sessions) {
		this.sessions = sessions;
	}

	/** @return null where nothing is earned, like the Hub */
	public static String activity(List<String> sidebar, String area, boolean fishing) {
		for (String line : sidebar) {
			int dungeon = line.indexOf("The Catacombs (");
			if (dungeon >= 0) return "Dungeons " + line.substring(dungeon + 15).replaceAll("\\).*", "");
			int kuudra = line.indexOf("Kuudra's Hollow (");
			if (kuudra >= 0) return "Kuudra " + line.substring(kuudra + 17).replaceAll("\\).*", "");
		}
		String slayer = ReadyCheck.slayer(sidebar);
		if (slayer != null) return "Slayer: " + slayer;
		if (fishing) return area.isEmpty() ? "Fishing" : "Fishing: " + area;
		String type = AREAS.get(area);
		return type == null ? null : type + ": " + area;
	}

	/** Call every second. @param busy whether the player moved, looked around or fought since the last call */
	public void tick(String activity, boolean busy, long now) {
		if (busy) lastSign = now;
		double seconds = Math.min(2, (now - lastTick) / 1000.0);
		lastTick = now;
		if (activity == null) {
			current = null;
			paused = true;
			return;
		}
		if (current == null || !current.activity.equals(activity)) current = session(activity, now);
		paused = now - lastSign > IDLE_MS;
		if (paused) return;
		current.seconds += seconds;
		current.end = now;
	}

	/** Coins or goods gained (or, if negative, spent) while doing something. */
	public void earned(String activity, String source, double coins, long now) {
		if (activity == null || coins == 0) return;
		Session session = current != null && current.activity.equals(activity) ? current : session(activity, now);
		if (coins > 0) {
			session.income += coins;
		} else {
			session.cost -= coins;
		}
		session.sources.merge(source, coins, Double::sum);
		if (session == current) lastSign = now;
	}

	private Session session(String activity, long now) {
		for (int i = sessions.size() - 1; i >= 0; i--) {
			Session session = sessions.get(i);
			if (session.activity.equals(activity) && now - session.end < NEW_SESSION_MS) return session;
		}
		Session session = new Session();
		session.activity = activity;
		session.start = now;
		session.end = now;
		sessions.add(session);
		if (sessions.size() > MAX_SESSIONS) sessions.removeFirst();
		return session;
	}

	public Session current() {
		return current;
	}

	public boolean paused() {
		return paused;
	}

	public void reset() {
		sessions.clear();
		current = null;
	}

	/** Everything the player did since a time: well-known activities by profit per hour, then those that need more time. */
	public List<Rank> ranking(long since) {
		Map<String, List<Session>> byActivity = new LinkedHashMap<>();
		for (Session session : sessions) {
			if (session.end >= since) byActivity.computeIfAbsent(session.activity, k -> new ArrayList<>()).add(session);
		}
		List<Rank> ranks = new ArrayList<>();
		byActivity.forEach((activity, all) -> {
			Map<String, Double> sources = new HashMap<>();
			all.forEach(session -> session.sources.forEach((source, coins) -> sources.merge(source, coins, Double::sum)));
			ranks.add(new Rank(activity, all.stream().mapToDouble(s -> s.seconds).sum(), all.stream().mapToDouble(s -> s.income).sum(),
					all.stream().mapToDouble(s -> s.cost).sum(), sources));
		});
		ranks.sort(Comparator.comparing((Rank rank) -> !rank.enough()).thenComparing(rank -> -rank.perHour()));
		return ranks;
	}
}
