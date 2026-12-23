package dev.astravex.feature;

import java.util.ArrayDeque;
import java.util.Deque;

/** How fast something grows. Breaks don't count, and after a long one it starts anew. */
public final class Rate {
	private static final long WINDOW_MS = 10 * 60_000;
	private static final long PAUSE_MS = 90_000;

	private record Gain(long time, double amount) {
	}

	private final Deque<Gain> gains = new ArrayDeque<>();
	private long since;

	public void reset(long now) {
		gains.clear();
		since = now;
	}

	public void add(double amount, long now) {
		if (amount <= 0) return;
		// After a break the old speed says nothing.
		if (!gains.isEmpty() && now - gains.getLast().time > PAUSE_MS) reset(now);
		if (gains.isEmpty()) since = Math.max(since, now - 30_000);
		gains.add(new Gain(now, amount));
		while (!gains.isEmpty() && now - gains.getFirst().time > WINDOW_MS) since = gains.removeFirst().time;
	}

	public boolean running(long now) {
		return !gains.isEmpty() && now - gains.getLast().time <= PAUSE_MS;
	}

	/** @return -1 while there is too little to go by */
	public double perHour(long now) {
		if (gains.size() < 2 || now - since < 20_000 || !running(now)) return -1;
		return gains.stream().mapToDouble(Gain::amount).sum() / (now - since) * 3_600_000;
	}
}
