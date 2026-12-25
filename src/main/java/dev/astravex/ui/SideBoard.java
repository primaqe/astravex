package dev.astravex.ui;

import dev.astravex.Style;
import dev.astravex.extra.Extras;
import dev.astravex.game.Text;
import dev.astravex.ui.Ui.Type;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.PlayerFaceExtractor;
import net.minecraft.client.gui.components.PlayerTabOverlay;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.network.chat.Component;
import net.minecraft.world.scores.Objective;
import net.minecraft.world.scores.PlayerScoreEntry;
import net.minecraft.world.scores.PlayerTeam;
import net.minecraft.world.scores.Scoreboard;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** The scoreboard and the player list in the mod's own look. */
public final class SideBoard {
	private static final int LINE = 10;
	private static final int ROWS = 20;
	private static long listTime;

	private SideBoard() {
	}

	private static boolean active() {
		return Extras.style().board.on && Extras.mod() != null && Extras.mod().skyBlock.on();
	}

	static boolean shown(String line, Style.Board board) {
		String text = line.strip();
		for (String word : board.hidden.split(",")) {
			if (!word.isBlank() && text.toLowerCase(java.util.Locale.ROOT).contains(word.strip().toLowerCase(java.util.Locale.ROOT))) return false;
		}
		if (text.matches("\\d\\d/\\d\\d/\\d\\d .*|(Early |Late )?(Spring|Summer|Autumn|Winter) \\d+\\w*.*")) return board.date;
		if (text.matches("\\d+:\\d\\d[ap]m.*")) return board.time;
		if (text.matches("[⏣ф].*")) return board.place;
		if (text.matches("(Purse|Piggy): .*")) return board.coins;
		if (text.startsWith("Bits: ")) return board.bits;
		if (text.contains("hypixel.net")) return board.website;
		return true;
	}

	/** @return whether the game's own scoreboard is not needed */
	public static boolean draw(GuiGraphicsExtractor graphics, Objective objective) {
		if (!active()) return false;
		if (Minecraft.getInstance().gui.screen() instanceof EditScreen) return true;
		if (!Layout.shown(Layout.Part.BOARD)) return false;
		Scoreboard scoreboard = objective.getScoreboard();
		List<Component> lines = new ArrayList<>();
		boolean gap = false;
		for (PlayerScoreEntry entry : scoreboard.listPlayerScores(objective).stream().filter(entry -> !entry.isHidden())
				.sorted(Comparator.comparingInt(PlayerScoreEntry::value).reversed().thenComparing(PlayerScoreEntry::owner, String.CASE_INSENSITIVE_ORDER)).limit(15).toList()) {
			Component line = entry.display() != null ? entry.display() : PlayerTeam.formatNameForTeam(scoreboard.getPlayersTeam(entry.owner()), entry.ownerName());
			String plain = Text.plain(line);
			if (plain.isBlank()) {
				gap = !lines.isEmpty();
				continue;
			}
			if (!shown(plain, Extras.style().board)) continue;
			// Hidden lines would otherwise leave holes.
			if (gap) lines.add(null);
			gap = false;
			lines.add(Ui.rich(Type.BODY, line, Ui.TEXT));
		}
		paint(graphics, Ui.rich(Type.BOLD, objective.getDisplayName(), Ui.TEXT), lines);
		return true;
	}

	/** For the editor. */
	static void example(GuiGraphicsExtractor graphics) {
		List<Component> lines = new ArrayList<>();
		for (String line : List.of("Late Winter 24th", "§b⏣ §fMuseum", "", "Purse: §612,345,678", "Bits: §b4,200", "", "Slayer Quest", "§5Voidgloom Seraph IV")) {
			lines.add(line.isEmpty() ? null : Ui.rich(Type.BODY, Component.literal(line), Ui.TEXT));
		}
		paint(graphics, Ui.rich(Type.BOLD, Component.literal("§eSKYBLOCK"), Ui.TEXT), lines);
	}

	private static void paint(GuiGraphicsExtractor graphics, Component title, List<Component> lines) {
		int width = Ui.width(title) + 24;
		int height = 25;
		for (Component line : lines) {
			width = Math.max(width, line == null ? 0 : Ui.width(line) + 18);
			height += line == null ? 5 : LINE;
		}
		int x = graphics.guiWidth() - width - 5;
		int y = Math.max(4, (graphics.guiHeight() - height) / 2);
		Layout.begin(graphics, Layout.Part.BOARD, new Area(x, y, width, height));
		card(graphics, x, y, width, height);
		Ui.text(graphics, title, x + (width - Ui.width(title)) / 2, y + 7);
		Ui.gradient(graphics, x + 8, y + 18, width / 2 - 8, 1, Ui.alpha(Ui.ACCENT, 0), Ui.ACCENT);
		Ui.gradient(graphics, x + width / 2, y + 18, width / 2 - 8, 1, Ui.ACCENT, Ui.alpha(Ui.ACCENT, 0));
		int at = y + 23;
		for (Component line : lines) {
			if (line != null) Ui.text(graphics, line, x + 9, at);
			at += line == null ? 5 : LINE;
		}
		Layout.end(graphics);
	}

	private static void card(GuiGraphicsExtractor graphics, int x, int y, int width, int height) {
		Ui.shadow(graphics, x, y, width, height, 0x80000000);
		Ui.round(graphics, x, y, width, height, 7, Ui.PANEL);
		Ui.border(graphics, x, y, width, height, 7, 0x2CFFFFFF);
	}

	private static List<Component> lines(Component text) {
		List<Component> result = new ArrayList<>();
		if (text == null) return result;
		Component[] line = {Component.empty()};
		text.visit((style, string) -> {
			String[] parts = string.split("\n", -1);
			for (int i = 0; i < parts.length; i++) {
				if (i > 0) {
					result.add(line[0]);
					line[0] = Component.empty();
				}
				((net.minecraft.network.chat.MutableComponent) line[0]).append(Component.literal(parts[i]).withStyle(style));
			}
			return java.util.Optional.empty();
		}, net.minecraft.network.chat.Style.EMPTY);
		result.add(line[0]);
		result.removeIf(part -> Text.plain(part).isBlank());
		return result.stream().map(part -> Ui.rich(Type.BODY, part, Ui.TEXT)).toList();
	}

	private static int widest(List<Component> lines) {
		return lines.stream().mapToInt(Ui::width).max().orElse(0);
	}

	/** @return whether the player list covers the middle of the screen */
	static boolean listShown() {
		return System.currentTimeMillis() - listTime < 100;
	}

	/** @return whether the game's own list is not needed */
	public static boolean drawList(GuiGraphicsExtractor graphics, PlayerTabOverlay list, Component header, Component footer) {
		if (!active() || !Extras.style().board.tab) return false;
		listTime = System.currentTimeMillis();
		int above = Island.bottom();
		Minecraft client = Minecraft.getInstance();
		List<PlayerInfo> players = client.player.connection.getListedOnlinePlayers().stream()
				.sorted(Comparator.comparingInt((PlayerInfo info) -> -info.getTabListOrder()).thenComparing(info -> info.getTeam() == null ? "" : info.getTeam().getName())
						.thenComparing(info -> info.getProfile().name(), String.CASE_INSENSITIVE_ORDER)).limit(80).toList();
		List<Component> top = lines(header);
		List<Component> bottom = lines(footer);
		List<Component> names = new ArrayList<>();
		List<Boolean> faces = new ArrayList<>();
		for (PlayerInfo info : players) {
			Component name = list.getNameForDisplay(info);
			names.add(Ui.rich(Type.BODY, name, Ui.TEXT));
			// Hypixel fills the list with made-up players to show text; real ones carry their level.
			faces.add(Text.plain(name).matches("\\[\\d+] .+"));
		}
		int columns = Math.max(1, Math.ceilDiv(names.size(), ROWS));
		int[] widths = new int[columns];
		int content = (columns - 1) * 10;
		for (int column = 0; column < columns; column++) {
			for (int i = column * ROWS; i < Math.min(names.size(), (column + 1) * ROWS); i++) widths[column] = Math.max(widths[column], Ui.width(names.get(i)) + (faces.get(i) ? 11 : 0));
			widths[column] = Math.max(widths[column], 60);
			content += widths[column];
		}
		int width = Math.max(content, Math.max(widest(top), widest(bottom))) + 24;
		int height = 18 + Math.min(ROWS, names.size()) * LINE + (top.isEmpty() ? 0 : top.size() * LINE + 6) + (bottom.isEmpty() ? 0 : bottom.size() * LINE + 6);
		float scale = Math.min(1, Math.min((graphics.guiWidth() - 12f) / width, (graphics.guiHeight() - above - 10f) / height));
		graphics.pose().pushMatrix();
		graphics.pose().translate((graphics.guiWidth() - width * scale) / 2, above);
		graphics.pose().scale(scale, scale);
		Ui.round(graphics, 0, 0, width, height, 7, 0x900A0A10);
		card(graphics, 0, 0, width, height);
		int y = 10;
		for (Component line : top) {
			Ui.text(graphics, line, (width - Ui.width(line)) / 2, y);
			y += LINE;
		}
		if (!top.isEmpty()) y += 6;
		int x = (width - content) / 2;
		for (int i = 0; i < names.size(); i++) {
			if (i > 0 && i % ROWS == 0) x += widths[i / ROWS - 1] + 10;
			int at = y + i % ROWS * LINE;
			if (i % 2 == 0) Ui.round(graphics, x - 3, at - 1, widths[i / ROWS] + 6, LINE, 3, 0x08FFFFFF);
			if (faces.get(i)) PlayerFaceExtractor.extractRenderState(graphics, players.get(i).getSkin(), x, at, 8);
			Ui.text(graphics, names.get(i), x + (faces.get(i) ? 11 : 0), at + 1);
		}
		y += Math.min(ROWS, names.size()) * LINE + 6;
		for (Component line : bottom) {
			Ui.text(graphics, line, (width - Ui.width(line)) / 2, y);
			y += LINE;
		}
		graphics.pose().popMatrix();
		return true;
	}
}
