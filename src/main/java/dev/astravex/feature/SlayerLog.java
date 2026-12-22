package dev.astravex.feature;

import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Times slayer bosses and counts what is left to the next level. */
public final class SlayerLog {
	private static final Pattern NEXT = Pattern.compile(".*Slayer LVL (\\d+) - Next LVL in ([\\d,]+) XP!.*");
	private static final Pattern BOSS = Pattern.compile("(.+?) (I|II|III|IV|V)");
	private static final List<String> TIERS = List.of("I", "II", "III", "IV", "V");
	private static final int[] XP = {5, 25, 100, 500, 1500};
	private static final int[] VAMPIRE_XP = {10, 25, 60, 120, 150};

	private String boss = "";
	private int tier;
	private boolean fighting;
	private long spawned;
	private long lastTime = -1;
	private int kills;
	private long total;
	private int level = -1;
	private long xpLeft;
	private boolean maxed;
	private boolean active;
	private double spent;
	private int quests;

	public void sidebar(List<String> lines, long now) {
		boolean alive = false;
		active = false;
		for (int i = 0; i < lines.size(); i++) {
			String line = lines.get(i).strip();
			if (line.equals("Slayer Quest") && i + 1 < lines.size()) {
				Matcher matcher = BOSS.matcher(lines.get(i + 1).strip());
				if (matcher.matches()) {
					active = true;
					if (!matcher.group(1).equals(boss)) reset(matcher.group(1));
					tier = TIERS.indexOf(matcher.group(2));
				}
			}
			alive |= line.equals("Slay the boss!");
		}
		if (alive && !fighting) spawned = now;
		if (!alive && fighting && lines.stream().anyMatch(line -> line.strip().equals("Boss slain!"))) {
			lastTime = now - spawned;
			kills++;
			total += lastTime;
		}
		fighting = alive;
	}

	private void reset(String name) {
		boss = name;
		kills = 0;
		total = 0;
		lastTime = -1;
		level = -1;
		maxed = false;
		spent = 0;
		quests = 0;
	}

	public void chat(String text) {
		if (text.contains("Slayer LVL ") && text.contains("LVL MAXED OUT!")) maxed = true;
		Matcher matcher = NEXT.matcher(text);
		if (!matcher.matches()) return;
		level = Integer.parseInt(matcher.group(1)) + 1;
		xpLeft = Long.parseLong(matcher.group(2).replace(",", ""));
	}

	public void paid(double coins) {
		spent += coins;
		quests++;
	}

	public String title() {
		return tier < 0 ? boss : boss + " " + TIERS.get(tier);
	}

	/** @return time of the running fight, or -1 */
	public long fight(long now) {
		return fighting ? now - spawned : -1;
	}

	public long last() {
		return lastTime;
	}

	public long average() {
		return kills == 0 ? -1 : total / kills;
	}

	public int kills() {
		return kills;
	}

	public int nextLevel() {
		return level;
	}

	public long xpLeft() {
		return xpLeft;
	}

	public boolean maxed() {
		return maxed;
	}

	/** @return whether a quest is running */
	public boolean active() {
		return active;
	}

	/** @return bosses of this tier until the next level, or -1 if unknown */
	public long bossesLeft() {
		if (maxed) return 0;
		if (level < 0 || tier < 0) return -1;
		int each = (boss.equals("Riftstalker Bloodfiend") ? VAMPIRE_XP : XP)[tier];
		return Math.ceilDiv(xpLeft, (long) each);
	}

	/** @return coins per quest, or -1 */
	public double cost() {
		return quests == 0 ? -1 : spent / quests;
	}
}
