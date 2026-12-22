package dev.astravex.feature;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Compares two setups by the damage the player really dealt with them. */
public final class GearLab {
	private static final Pattern SPLASH = Pattern.compile("([✧✯]?)([\\d,]+)[⚔+✧❤♞☄✷ﬗ✯]*");
	/** A pause this long between two hits doesn't count as fighting. */
	static final long PAUSE_MS = 3000;
	static final int MIN_BLOCKS = 10;
	private static final long BLOCK_MS = 2000;

	public record Hit(long time, double damage, boolean crit) {
	}

	/** One recorded setup. */
	public static final class Trial {
		public String label = "";
		public List<Hit> hits = new ArrayList<>();
	}

	public record Stats(int hits, double average, double critShare, double perSecond, double seconds, List<Double> blocks) {
	}

	/** @param change how much more damage per second B deals than A, 0.08 for 8%
	 * @param margin how far the true value may lie from that (95%)
	 * @param certainty that the better one really is better, 0.5 to 1 */
	public record Verdict(double change, double margin, double certainty, boolean enough) {
		public boolean clear() {
			return enough && certainty >= 0.95;
		}
	}

	private GearLab() {
	}

	/** @return null if the text above an armor stand is no damage number */
	public static Hit parse(String text, long time) {
		Matcher matcher = SPLASH.matcher(text.strip());
		if (!matcher.matches()) return null;
		return new Hit(time, Double.parseDouble(matcher.group(2).replace(",", "")), !matcher.group(1).isEmpty());
	}

	public static Stats stats(List<Hit> hits) {
		if (hits.isEmpty()) return new Stats(0, 0, 0, 0, 0, List.of());
		double total = 0;
		int crits = 0;
		long active = 0;
		long previous = hits.getFirst().time;
		List<Double> blocks = new ArrayList<>();
		double block = 0;
		for (Hit hit : hits) {
			long gap = hit.time - previous;
			if (gap <= PAUSE_MS) active += gap;
			previous = hit.time;
			// Short blocks of fighting time: their spread tells how much of a difference is luck.
			while (active >= (blocks.size() + 1) * BLOCK_MS) {
				blocks.add(block / (BLOCK_MS / 1000.0));
				block = 0;
			}
			block += hit.damage;
			total += hit.damage;
			if (hit.crit) crits++;
		}
		double seconds = active / 1000.0;
		return new Stats(hits.size(), total / hits.size(), (double) crits / hits.size(), seconds < 1 ? 0 : total / seconds, seconds, blocks);
	}

	/** Welch's t-test on damage per second. */
	public static Verdict compare(Stats a, Stats b) {
		if (a.blocks.size() < MIN_BLOCKS || b.blocks.size() < MIN_BLOCKS) return new Verdict(0, 0, 0.5, false);
		double meanA = mean(a.blocks);
		double meanB = mean(b.blocks);
		if (meanA <= 0) return new Verdict(0, 0, 0.5, false);
		double error = Math.sqrt(variance(a.blocks, meanA) / a.blocks.size() + variance(b.blocks, meanB) / b.blocks.size());
		double certainty = error == 0 ? meanA == meanB ? 0.5 : 1 : normal(Math.abs(meanB - meanA) / error);
		return new Verdict(meanB / meanA - 1, 1.96 * error / meanA, certainty, true);
	}

	private static double mean(List<Double> values) {
		return values.stream().mapToDouble(Double::doubleValue).average().orElse(0);
	}

	private static double variance(List<Double> values, double mean) {
		return values.stream().mapToDouble(v -> (v - mean) * (v - mean)).sum() / (values.size() - 1);
	}

	/** Share of a normal distribution below z (Abramowitz and Stegun 26.2.17). */
	static double normal(double z) {
		double t = 1 / (1 + 0.2316419 * z);
		double tail = Math.exp(-z * z / 2) / Math.sqrt(2 * Math.PI)
				* t * (0.319381530 + t * (-0.356563782 + t * (1.781477937 + t * (-1.821255978 + t * 1.330274429))));
		return 1 - tail;
	}

	public static String describe(Verdict verdict) {
		if (!verdict.enough) return "Keep hitting: both setups need about 20 seconds of fighting";
		String better = verdict.change >= 0 ? "B" : "A";
		// Seen from the weaker setup, so that both directions read the same.
		double lead = verdict.change >= 0 ? verdict.change : 1 / (1 + verdict.change) - 1;
		if (!verdict.clear()) return String.format(Locale.ROOT, "Too close to call: %s is ahead by %.1f%%, but that can be luck", better, lead * 100);
		return String.format(Locale.ROOT, "%s deals %.1f%% more damage per second", better, lead * 100);
	}
}
