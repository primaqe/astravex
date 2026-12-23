package dev.astravex.feature;

import dev.astravex.game.Tables;
import dev.astravex.game.Text;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Follows the player's skills and works out how long a chosen level will take. */
public final class Skills {
	private static final Pattern GAIN = Pattern.compile("\\+[\\d.,]+ ([A-Z][a-z]+) \\((?:([\\d.,]+)/([\\d.,]+[kKmMbB]?)|([\\d.,]+)%)\\)");
	private static final Pattern TAB = Pattern.compile("([A-Z][a-z]+) (\\d+): (?:([\\d.,]+[kKmMbB]?)/([\\d.,]+[kKmMbB]?)|([\\d.]+)%|MAX)");
	private static final Pattern NAME = Pattern.compile("([A-Z][a-z]+)(?: ([IVXLC]+|\\d+))?");
	private static final Pattern PROGRESS = Pattern.compile("(?:.* )?([\\d.,]+[kKmMbB]?)/([\\d.,]+[kKmMbB]?)");

	/** {@code xp} is what was gained since the last level. */
	public static final class Skill {
		public int level;
		public double xp;
	}

	/** @param goal the level it is about @param left XP until then @param seconds at this speed, or -1 */
	public record Goal(String name, int level, int goal, double left, double part, double perHour, long seconds) {
	}

	private final Tables tables;
	private final Map<String, Skill> skills;
	private final Map<String, Integer> goals;
	private final Map<String, Rate> rates = new HashMap<>();
	private String last;
	private long lastTime;

	public Skills(Tables tables, Map<String, Skill> skills, Map<String, Integer> goals) {
		this.tables = tables;
		this.skills = skills;
		this.goals = goals;
	}

	public int most(String name) {
		return tables.skills.get(name).length;
	}

	/** @return XP from nothing to this level */
	private double total(String name, int level) {
		return level <= 0 ? 0 : tables.skills.get(name)[Math.min(level, most(name)) - 1];
	}

	private double have(String name) {
		Skill skill = skills.get(name);
		return total(name, skill.level) + skill.xp;
	}

	private boolean set(String name, int level, double xp, long now, boolean exact) {
		Skill skill = skills.get(name);
		boolean known = skill != null;
		double before = known ? have(name) : 0;
		if (!known) skills.put(name, skill = new Skill());
		// Rounded numbers must not undo what was counted.
		else if (!exact && skill.level == level && Math.abs(skill.xp - xp) < Math.max(100, (total(name, level + 1) - total(name, level)) * 0.002)) return false;
		if (skill.level == level && skill.xp == xp) return false;
		skill.level = level;
		skill.xp = xp;
		if (known && have(name) > before) {
			rates.computeIfAbsent(name, key -> new Rate()).add(have(name) - before, now);
			last = name;
			lastTime = now;
		}
		return true;
	}

	/** The text above the hotbar tells how much of the next level is done, but not which level that is. */
	private int level(String name, double needed) {
		Skill skill = skills.get(name);
		if (needed <= 0) return most(name);
		int from = skill == null ? 0 : skill.level;
		for (int i = 0; i < most(name); i++) {
			// Start with the level that is known, as some neighbors need the same.
			int level = (from + i) % most(name);
			double step = total(name, level + 1) - total(name, level);
			if (Math.abs(step - needed) <= step * 0.006) return level;
		}
		return -1;
	}

	/** @return whether something changed */
	public boolean actionBar(String text, long now) {
		Matcher matcher = GAIN.matcher(text);
		boolean changed = false;
		while (matcher.find()) {
			String name = matcher.group(1);
			if (!tables.skills.containsKey(name)) continue;
			if (matcher.group(4) != null) {
				Skill skill = skills.get(name);
				if (skill != null) changed |= part(name, skill.level, Text.number(matcher.group(4)) / 100, now);
				continue;
			}
			int level = level(name, Text.number(matcher.group(3)));
			if (level >= 0) changed |= set(name, level, Text.number(matcher.group(2)), now, true);
		}
		return changed;
	}

	private boolean part(String name, int level, double part, long now) {
		return set(name, level, (total(name, level + 1) - total(name, level)) * part, now, false);
	}

	/** @return whether something changed */
	public boolean tab(List<String> lines, long now) {
		boolean changed = false;
		for (String line : lines) {
			Matcher matcher = TAB.matcher(line.strip());
			if (!matcher.matches() || !tables.skills.containsKey(matcher.group(1))) continue;
			String name = matcher.group(1);
			int level = Math.min(most(name), Integer.parseInt(matcher.group(2)));
			if (matcher.group(3) != null) changed |= set(name, level, Text.number(matcher.group(3)), now, !matcher.group(3).matches(".*[a-zA-Z]"));
			else if (matcher.group(5) != null) changed |= part(name, level, Double.parseDouble(matcher.group(5)) / 100, now);
			else if (!skills.containsKey(name) || skills.get(name).level != level) changed |= set(name, level, 0, now, true);
		}
		return changed;
	}

	/** Takes over one item of the menu "Your Skills". @return whether something changed */
	public boolean menu(String item, List<String> lore, long now) {
		Matcher matcher = NAME.matcher(item.strip());
		if (!matcher.matches() || !tables.skills.containsKey(matcher.group(1))) return false;
		String name = matcher.group(1);
		int level = matcher.group(2) == null ? 0 : Math.min(most(name), Bestiary.number(matcher.group(2)));
		for (String line : lore) {
			Matcher progress = PROGRESS.matcher(line.strip());
			if (progress.matches()) return set(name, level, Text.number(progress.group(1)), now, !progress.group(1).matches(".*[a-zA-Z]"));
		}
		return level == most(name) && !skills.containsKey(name) && set(name, level, 0, now, true);
	}

	public boolean known(String name) {
		return skills.containsKey(name);
	}

	/** @return the skill that got XP in the last minutes, or null */
	public String last(long now) {
		return last != null && now - lastTime < 2 * 60_000 ? last : null;
	}

	public boolean chosen(String name) {
		return goals.containsKey(name) && goals.get(name) > skills.get(name).level;
	}

	/** @param step how many levels the goal moves; back at the next level means there is none */
	public void move(String name, int step) {
		if (!known(name)) return;
		int next = skills.get(name).level + 1;
		int goal = Math.clamp(goal(name) + step, next, Math.max(next, most(name)));
		if (goal == next) goals.remove(name);
		else goals.put(name, goal);
	}

	private int goal(String name) {
		int next = Math.min(most(name), skills.get(name).level + 1);
		return Math.clamp(goals.getOrDefault(name, next), next, most(name));
	}

	/** @return null if this skill was never seen */
	public Goal of(String name, long now) {
		if (!known(name) || !tables.skills.containsKey(name)) return null;
		int level = skills.get(name).level;
		int goal = goal(name);
		double speed = rates.containsKey(name) ? rates.get(name).perHour(now) : -1;
		if (level >= most(name)) return new Goal(name, level, level, 0, 1, speed, -1);
		double from = total(name, level);
		double left = Math.max(0, total(name, goal) - have(name));
		return new Goal(name, level, goal, left, Math.clamp((have(name) - from) / (total(name, goal) - from), 0, 1), speed, speed > 0 ? (long) (left / speed * 3600) : -1);
	}
}
