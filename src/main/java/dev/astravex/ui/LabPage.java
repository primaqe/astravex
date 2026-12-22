package dev.astravex.ui;

import dev.astravex.Astravex;
import dev.astravex.Watcher;
import dev.astravex.feature.GearLab;
import dev.astravex.game.Text;
import dev.astravex.ui.Ui.Icon;
import dev.astravex.ui.Ui.Type;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;

import java.util.Locale;

/** Which setup really deals more damage? */
final class LabPage extends Page {
	private final Astravex mod;
	private final Watcher watcher;

	LabPage(Area area, Astravex mod, Watcher watcher) {
		super(area);
		this.mod = mod;
		this.watcher = watcher;
	}

	@Override
	String title() {
		return "Gear lab";
	}

	@Override
	String subtitle() {
		return "Hit the same kind of mob with both setups, best where nobody else is around";
	}

	@Override
	int rowHeight() {
		return 62;
	}

	@Override
	int rowCount() {
		return 3;
	}

	@Override
	String emptyText() {
		return "";
	}

	private static Area record(Area row) {
		return new Area(row.right() - 74, row.y() + 9, 64, 17);
	}

	@Override
	void drawRow(GuiGraphicsExtractor graphics, int index, Area row, boolean hovered, int mouseX, int mouseY) {
		GearLab.Stats a = GearLab.stats(mod.shared.labA.hits);
		GearLab.Stats b = GearLab.stats(mod.shared.labB.hits);
		GearLab.Verdict verdict = GearLab.compare(a, b);
		if (index == 2) {
			if (verdict.clear()) Ui.tinted(graphics, row.x(), row.y(), row.width(), row.height(), Ui.ACCENT, false);
			else Ui.surface(graphics, row.x(), row.y(), row.width(), row.height(), false);
			Ui.icon(graphics, verdict.clear() ? Icon.CHECK : Icon.LAB, row.x() + 11, row.y() + 13, 11, verdict.clear() ? Ui.ACCENT_TEXT : Icon.LAB.color);
			Ui.text(graphics, Type.BOLD, Ui.trim(Type.BOLD, GearLab.describe(verdict), row.width() - 40), row.x() + 30, row.y() + 14, Ui.TEXT);
			String text = !verdict.enough() ? "A short test mostly measures luck, so there is no answer before that"
					: String.format(Locale.ROOT, "%.1f%% sure  ·  the difference lies between %+.1f%% and %+.1f%% for B", verdict.certainty() * 100,
					(verdict.change() - verdict.margin()) * 100, (verdict.change() + verdict.margin()) * 100);
			Ui.text(graphics, Type.SMALL, Ui.trim(Type.SMALL, text, row.width() - 40), row.x() + 30, row.y() + 27, Ui.MUTED);
			if (verdict.enough() && !verdict.clear()) Ui.text(graphics, Type.SMALL, "Record both for longer to narrow it down", row.x() + 30, row.y() + 38, Ui.MUTED);
			return;
		}
		GearLab.Trial trial = index == 0 ? mod.shared.labA : mod.shared.labB;
		GearLab.Stats stats = index == 0 ? a : b;
		boolean recording = watcher.recording() == trial;
		Ui.surface(graphics, row.x(), row.y(), row.width(), row.height(), false);
		if (recording) Ui.border(graphics, row.x(), row.y(), row.width(), row.height(), 5, Ui.alpha(Icon.LAB.color, 0xA0));
		Ui.round(graphics, row.x() + 9, row.y() + 9, 17, 17, 5, Ui.alpha(index == 0 ? Ui.ACCENT : Ui.ACCENT_2, 0x50));
		Ui.center(graphics, Type.BOLD, index == 0 ? "A" : "B", row.x() + 18, row.y() + 14, Ui.TEXT);
		String label = trial.label.isEmpty() ? "Put the " + (index == 0 ? "first" : "second") + " setup on and record it" : trial.label;
		Ui.text(graphics, Type.BODY, Ui.trim(Type.BODY, label, row.width() - 118), row.x() + 34, row.y() + 14, trial.label.isEmpty() ? Ui.MUTED : Ui.TEXT);
		button(graphics, record(row), recording ? "Stop" : trial.hits.isEmpty() ? "Record" : "Redo", !recording, mouseX, mouseY);
		String[] names = {"Damage per second", "Average hit", "Critical hits", "Fighting time"};
		String[] values = {Text.coins(stats.perSecond()), Text.coins(stats.average()), Math.round(stats.critShare() * 100) + "%", Math.round(stats.seconds()) + "s"};
		int column = (row.width() - 20) / 4;
		for (int i = 0; i < 4; i++) {
			Ui.text(graphics, Type.SMALL, Ui.trim(Type.SMALL, names[i], column - 4), row.x() + 10 + i * column, row.y() + 34, Ui.FAINT);
			Ui.text(graphics, Type.BOLD, stats.hits() == 0 ? "-" : values[i], row.x() + 10 + i * column, row.y() + 45, i == 0 ? Ui.ACCENT_TEXT : Ui.TEXT);
		}
	}

	@Override
	boolean clickRow(int index, Area row, double x, double y) {
		if (index == 2 || !record(row).contains(x, y) || !mod.skyBlock.on()) return false;
		watcher.record(index == 0);
		if (watcher.recording() != null) Minecraft.getInstance().gui.setScreen(null);
		return true;
	}
}
