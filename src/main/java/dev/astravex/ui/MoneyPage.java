package dev.astravex.ui;

import dev.astravex.Astravex;
import dev.astravex.feature.MoneyCoach.Rank;
import dev.astravex.game.Text;
import dev.astravex.ui.Ui.Icon;
import dev.astravex.ui.Ui.Line;
import dev.astravex.ui.Ui.Type;
import net.minecraft.client.gui.GuiGraphicsExtractor;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** What really makes money, measured on the player themselves. */
final class MoneyPage extends Page {
	private static final long WEEK_MS = 7L * 86_400_000;
	private final Astravex mod;
	private List<Rank> ranks = List.of();
	private boolean week = true;
	private boolean sure;

	MoneyPage(Area area, Astravex mod) {
		super(area);
		this.mod = mod;
	}

	@Override
	String title() {
		return "Money coach";
	}

	@Override
	String subtitle() {
		List<Rank> known = ranks.stream().filter(Rank::enough).toList();
		if (known.size() < 2) return "Compares your own coins per hour, costs included. An activity counts after 10 minutes";
		Rank best = known.getFirst();
		Rank last = known.getLast();
		String advice = "Your best is " + best.activity() + " with " + Text.coins(best.perHour()) + " an hour";
		return last.perHour() <= 0 ? advice : advice + String.format(Locale.ROOT, ", %.1fx as much as %s", best.perHour() / last.perHour(), last.activity());
	}

	@Override
	int rowHeight() {
		return 32;
	}

	@Override
	int rowCount() {
		ranks = mod.coach().ranking(week ? System.currentTimeMillis() - WEEK_MS : 0);
		return ranks.size();
	}

	@Override
	String emptyText() {
		return "Nothing measured yet\nJust play: mining, farming, fishing, foraging, slayers, dungeons and Kuudra are recognized by themselves";
	}

	private Area period() {
		return new Area(area.right() - 116, area.y() - 2, 116, 17);
	}

	private Area reset() {
		return new Area(area.right() - 178, area.y() - 2, 56, 17);
	}

	@Override
	void drawHeading(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
		tabs(graphics, period(), List.of("7 days", "All time"), week ? 0 : 1, mouseX, mouseY);
		if (!ranks.isEmpty()) button(graphics, reset(), sure ? "Sure?" : "Reset", false, mouseX, mouseY);
	}

	@Override
	boolean clickHeading(double x, double y) {
		int tab = tabAt(period(), 2, x, y);
		if (tab >= 0) {
			week = tab == 0;
			return true;
		}
		boolean clicked = reset().contains(x, y) && !ranks.isEmpty();
		if (clicked && sure) {
			mod.coach().reset();
			mod.changed();
		}
		sure = clicked && !sure;
		return clicked;
	}

	@Override
	void drawRow(GuiGraphicsExtractor graphics, int index, Area row, boolean hovered, int mouseX, int mouseY) {
		Rank rank = ranks.get(index);
		boolean first = index == 0 && rank.enough();
		if (first) Ui.tinted(graphics, row.x(), row.y(), row.width(), row.height(), Ui.ACCENT, hovered);
		else Ui.surface(graphics, row.x(), row.y(), row.width(), row.height(), hovered);
		Ui.text(graphics, Type.BOLD, rank.activity(), row.x() + 10, row.y() + 6, rank.enough() ? Ui.TEXT : Ui.MUTED);
		String details = Text.duration((long) rank.seconds()) + "  ·  earned " + Text.coins(rank.income()) + (rank.cost() > 0 ? "  ·  spent " + Text.coins(rank.cost()) : "");
		Ui.text(graphics, Type.SMALL, details, row.x() + 10, row.y() + 16, Ui.MUTED);
		if (rank.enough()) {
			Ui.right(graphics, Type.BOLD, Text.coins(rank.perHour()) + "/h", row.right() - 10, row.y() + 10, rank.perHour() < 0 ? Ui.BAD : Ui.GOLD);
			double best = ranks.getFirst().perHour();
			if (best > 0) Ui.bar(graphics, row.x() + 10, row.bottom() - 6, row.width() - 20, 2, Math.max(0, rank.perHour() / best));
		} else {
			Ui.right(graphics, Type.SMALL, "needs " + Text.duration((long) Math.max(1, 600 - rank.seconds())) + " more", row.right() - 10, row.y() + 11, Ui.FAINT);
		}
		if (!hovered) return;
		List<Line> lines = new ArrayList<>();
		lines.add(Line.of(Type.BOLD, "Where it comes from", Ui.TEXT));
		rank.sources().entrySet().stream().sorted(Map.Entry.<String, Double>comparingByValue().reversed()).limit(10)
				.forEach(source -> lines.add(new Line(Type.BODY, source.getKey(), Ui.MUTED, Text.signed(source.getValue()), source.getValue() < 0 ? Ui.BAD : Ui.GOLD)));
		tooltip = lines;
	}
}
