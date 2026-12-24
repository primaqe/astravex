package dev.astravex.game;

import dev.astravex.mixin.TabListAccessor;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.network.chat.Component;
import net.minecraft.world.scores.DisplaySlot;
import net.minecraft.world.scores.Objective;
import net.minecraft.world.scores.PlayerScoreEntry;
import net.minecraft.world.scores.PlayerTeam;
import net.minecraft.world.scores.Scoreboard;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** What the sidebar and the player list tell: where the player is, their purse, profile, pet and potion. */
public final class SkyBlock {
	private static final Pattern PURSE = Pattern.compile("(?:Purse|Piggy): ([\\d,.]+).*");
	private static final Pattern AREA = Pattern.compile("(?:Area|Dungeon): (.+)");
	private static final Pattern PROFILE = Pattern.compile("Profile: (\\w+).*");
	private static final Pattern PET = Pattern.compile("\\[Lvl \\d+] (?:\\[.*?] )?(.+)");

	private boolean on;
	private List<String> sidebar = List.of();
	private String area = "";
	private String profile = "";
	private String pet;
	private Boolean potion;
	private double purse = -1;
	private List<String> forges = List.of();
	private List<String> petLines = List.of();
	private List<String> list = List.of();
	private List<String> listEffects = List.of();
	private List<String> footerEffects = List.of();
	private int ticks;

	/** Call every tick. */
	public void tick(Minecraft client) {
		if (client.level == null || client.player == null) {
			on = false;
			area = "";
			return;
		}
		Scoreboard scoreboard = client.level.getScoreboard();
		Objective objective = scoreboard.getDisplayObjective(DisplaySlot.SIDEBAR);
		on = objective != null && Text.plain(objective.getDisplayName()).toUpperCase(Locale.ROOT).contains("SKYBLOCK");
		if (!on) return;
		if (ticks++ % 5 != 0) return;
		List<String> lines = new ArrayList<>();
		scoreboard.listPlayerScores(objective).stream().sorted(java.util.Comparator.comparingInt(PlayerScoreEntry::value).reversed()).forEach(entry -> {
			Component line = entry.display() != null ? entry.display()
					: PlayerTeam.formatNameForTeam(scoreboard.getPlayersTeam(entry.owner()), entry.ownerName());
			lines.add(Text.plain(line).replaceAll("[^\\x20-\\x7E⏣✯]", ""));
		});
		sidebar = lines;
		for (String line : lines) {
			Matcher matcher = PURSE.matcher(line);
			if (matcher.matches()) purse = Text.number(matcher.group(1));
		}
		if (ticks % 20 == 1) readTabList(client);
	}

	private void readTabList(Minecraft client) {
		List<String> lines = new ArrayList<>();
		// The list is sorted by hidden names, which keeps a heading in front of its lines.
		client.player.connection.getListedOnlinePlayers().stream()
				.sorted(java.util.Comparator.comparing((PlayerInfo info) -> info.getTeam() == null ? "" : info.getTeam().getName()).thenComparing(info -> info.getProfile().name()))
				.forEach(info -> {
					if (info.getTabListDisplayName() != null) lines.add(Text.plain(info.getTabListDisplayName()));
				});
		readTabList(lines);
		Component footer = ((TabListAccessor) client.gui.hud.getTabList()).astravex$footer();
		if (footer != null) readFooter(Text.plain(footer));
	}

	void readTabList(List<String> lines) {
		list = List.copyOf(lines);
		listEffects = List.of();
		for (int i = 0; i < lines.size(); i++) {
			String line = lines.get(i);
			Matcher matcher = AREA.matcher(line);
			if (matcher.matches()) area = matcher.group(1);
			matcher = PROFILE.matcher(line);
			if (matcher.matches()) profile = matcher.group(1);
			if (line.startsWith("Active Effects:")) {
				int end = i + 1;
				while (end < lines.size() && !lines.get(end).isBlank() && !lines.get(end).endsWith(":")) end++;
				listEffects = List.copyOf(lines.subList(i + 1, end));
			}
			if (line.equals("Forges:")) {
				int end = i + 1;
				while (end < lines.size() && lines.get(end).matches("\\d\\) .+")) end++;
				forges = List.copyOf(lines.subList(i + 1, end));
			}
			if (line.equals("Pet:") && i + 1 < lines.size()) {
				petLines = List.copyOf(lines.subList(i + 1, Math.min(lines.size(), i + 3)));
				matcher = PET.matcher(lines.get(i + 1));
				pet = matcher.matches() ? petName(matcher.group(1)) : lines.get(i + 1).contains("No pet") ? "" : pet;
			}
		}
	}

	void readFooter(String footer) {
		footerEffects = List.of(footer.split("\n"));
		if (footer.contains("God Potion active")) {
			potion = true;
		} else if (footer.contains("No effects active") || footer.contains("Active Effects")) {
			potion = false;
		}
	}

	/** Chat knows about pets first. */
	public void onMessage(String text) {
		Matcher matcher = Pattern.compile("You summoned your (.+)!").matcher(text);
		if (matcher.matches()) pet = petName(matcher.group(1));
		matcher = Pattern.compile("Autopet equipped your (.+)! VIEW RULE").matcher(text);
		if (matcher.matches()) {
			Matcher name = PET.matcher(matcher.group(1));
			pet = petName(name.matches() ? name.group(1) : matcher.group(1));
		}
		if (text.matches("You despawned your .+!")) pet = "";
		matcher = Pattern.compile("(?:You are playing on profile|Your profile was changed to): (\\w+).*").matcher(text);
		if (matcher.matches()) profile = matcher.group(1);
	}

	/** The Pets menu marks the one that is out. */
	public void onPetMenu(String name) {
		Matcher matcher = PET.matcher(name);
		if (matcher.matches()) pet = petName(matcher.group(1));
	}

	private static String petName(String text) {
		return text.replaceAll("[^\\p{ASCII}]", "").strip();
	}

	public boolean on() {
		return on;
	}

	public List<String> sidebar() {
		return sidebar;
	}

	/** The island, like "Crimson Isle"; empty if unknown. */
	public String area() {
		return area;
	}

	/** The part of the island the scoreboard names, like "Museum"; empty if unknown. */
	public String place() {
		for (String line : sidebar) {
			if (line.strip().startsWith("⏣")) return line.strip().substring(1).strip();
		}
		return "";
	}

	/** The profile's fruit name; empty if unknown. */
	public String profile() {
		return profile;
	}

	/** null if unknown, empty if none is out. */
	public String pet() {
		return pet;
	}

	/** Name and experience of the pet as the player list shows them. */
	public List<String> petLines() {
		return petLines;
	}

	/** Everything the player list says, from top to bottom. */
	public List<String> list() {
		return list;
	}

	/** All lines that may be about running effects. */
	public List<String> effects() {
		List<String> lines = new ArrayList<>(listEffects);
		lines.addAll(footerEffects);
		return lines;
	}

	/** Whether a God Potion is active; null if unknown. */
	public Boolean potion() {
		return potion;
	}

	/** The lines about the forge that were seen last. */
	public List<String> forges() {
		return forges;
	}

	/** -1 if unknown. */
	public double purse() {
		return purse;
	}

	public boolean onOwnIsland() {
		return area.equals("Private Island") || sidebar.stream().anyMatch(line -> line.contains("Your Island"));
	}
}
