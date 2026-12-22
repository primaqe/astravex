package dev.astravex.feature;

import java.util.List;

/** A style rank for killing quickly: every kill adds points, and they run out faster the higher the rank is. */
public final class Combo {
	public static final List<String> RANKS = List.of("D", "C", "B", "A", "S");
	private static final double[] FROM = {0, 26, 48, 70, 92, 120};
	private static final double GRACE = 2.5;

	private double points;
	private int kills;
	private int best;
	private long lastKill;
	private long lastTime;

	private void settle(long now) {
		double from = Math.max(lastTime, lastKill + GRACE * 1000);
		if (now > from && points > 0) {
			points -= (now - from) / 1000 * (4 + points * 0.09);
			if (points <= 0) {
				points = 0;
				kills = 0;
			}
		}
		lastTime = now;
	}

	/** @return whether this kill reached a higher rank */
	public boolean kill(long now) {
		settle(now);
		int before = kills == 0 ? -1 : rank(now);
		// Several at once count for more than the same number one after another.
		double pace = now - lastKill < 1200 && kills > 0 ? 1.5 : 1;
		points = Math.min(FROM[FROM.length - 1], points + 12 * pace);
		lastKill = now;
		kills++;
		best = Math.max(best, kills);
		return rank(now) > before;
	}

	public boolean active(long now) {
		settle(now);
		return kills > 0;
	}

	/** @return place in {@link #RANKS} */
	public int rank(long now) {
		settle(now);
		int rank = 0;
		while (rank < RANKS.size() - 1 && points >= FROM[rank + 1]) rank++;
		return rank;
	}

	/** @return how far it is to the next rank, 0 to 1 */
	public double progress(long now) {
		int rank = rank(now);
		return Math.clamp((points - FROM[rank]) / (FROM[rank + 1] - FROM[rank]), 0, 1);
	}

	public int kills() {
		return kills;
	}

	public int best() {
		return best;
	}

	public long lastKill() {
		return lastKill;
	}
}
