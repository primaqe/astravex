package dev.astravex.feature;

import dev.astravex.game.Text;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;
import java.util.function.ToDoubleFunction;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Follows the active pet's experience in the player list: what is missing, how fast it comes and what candy would cost. */
public final class PetXp {
	private static final Pattern NAME = Pattern.compile("\\[Lvl ([\\d,]+)] (?:\\[.*?] )?(.+)");
	private static final Pattern XP = Pattern.compile("([\\d,.]+[kKmM]?)/([\\d,.]+[kKmM]?) XP.*");
	private static final long WINDOW_MS = 10 * 60_000;
	private static final long PAUSE_MS = 90_000;
	private static final int MOST_CANDY = 10;

	/** @param xp what one gives */
	private record Candy(String id, double xp) {
	}

	private static final List<Candy> CANDY = List.of(new Candy("GREAT_CARROT_CANDY", 200_000), new Candy("SUPERB_CARROT_CANDY", 750_000), new Candy("ULTIMATE_CARROT_CANDY", 1_500_000));

	/** @param id the item @param count how many @param price of all together */
	public record Offer(String id, int count, double price) {
	}

	private record Gain(long time, double xp) {
	}

	private String name = "";
	private int level;
	private double have;
	private double need;
	private final Deque<Gain> gains = new ArrayDeque<>();
	private long since;

	/** @param lines what stands below "Pet:" */
	public void read(List<String> lines, long now) {
		Matcher matcher = lines.isEmpty() ? null : NAME.matcher(lines.getFirst());
		if (matcher == null || !matcher.matches()) {
			name = "";
			return;
		}
		String newName = matcher.group(2).replaceAll("[^\\p{ASCII}]", "").strip();
		int newLevel = (int) Text.number(matcher.group(1));
		Matcher xp = XP.matcher(lines.size() > 1 ? lines.get(1) : "");
		double newHave = xp.matches() ? Text.number(xp.group(1)) : 0;
		double newNeed = xp.matches() ? Text.number(xp.group(2)) : 0;
		boolean same = newName.equals(name) && newLevel >= level && newLevel - level < 3;
		if (!same) {
			gains.clear();
			since = now;
		} else {
			double gain = newLevel == level ? newHave - have : Math.max(0, need - have) + newHave;
			// After a break the old speed says nothing.
			if (gain > 0 && !gains.isEmpty() && now - gains.getLast().time > PAUSE_MS) {
				gains.clear();
				since = now;
			}
			if (gain > 0) {
				if (gains.isEmpty()) since = Math.max(since, now - 30_000);
				gains.add(new Gain(now, gain));
			}
		}
		while (!gains.isEmpty() && now - gains.getFirst().time > WINDOW_MS) since = gains.removeFirst().time;
		name = newName;
		level = newLevel;
		have = newHave;
		need = newNeed;
	}

	/** @return whether a pet is out that still gains levels */
	public boolean active() {
		return !name.isEmpty() && need > 0;
	}

	public String name() {
		return name;
	}

	public int level() {
		return level;
	}

	public double left() {
		return Math.max(0, need - have);
	}

	public double part() {
		return need <= 0 ? 0 : Math.clamp(have / need, 0, 1);
	}

	/** @return -1 while there is too little to go by */
	public double perHour(long now) {
		if (gains.size() < 2 || now - since < 20_000 || now - gains.getLast().time > PAUSE_MS) return -1;
		return gains.stream().mapToDouble(Gain::xp).sum() / (now - since) * 3_600_000;
	}

	/** @param price of one item, 0 or less if unknown @return the cheapest candy that is enough, or null */
	public Offer candy(ToDoubleFunction<String> price) {
		Offer best = null;
		for (Candy candy : CANDY) {
			double each = price.applyAsDouble(candy.id);
			int count = (int) Math.ceil(left() / candy.xp);
			if (!(each > 0) || count < 1 || count > MOST_CANDY) continue;
			if (best == null || each * count < best.price) best = new Offer(candy.id, count, each * count);
		}
		return best;
	}
}
