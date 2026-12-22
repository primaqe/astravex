package dev.astravex.ui;

import dev.astravex.Astravex;
import dev.astravex.Watcher;
import dev.astravex.feature.ReadyCheck;
import dev.astravex.ui.Ui.Icon;
import dev.astravex.ui.Ui.Line;
import dev.astravex.ui.Ui.Type;
import net.minecraft.client.gui.GuiGraphicsExtractor;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/** The right setup for every fight. */
final class ReadyPage extends Page {
	private final Astravex mod;
	private final Watcher watcher;

	ReadyPage(Area area, Astravex mod, Watcher watcher) {
		super(area);
		this.mod = mod;
		this.watcher = watcher;
	}

	@Override
	String title() {
		return "Ready check";
	}

	@Override
	String subtitle() {
		return "Put your gear on and press Save. You get warned when something is missing as a fight begins";
	}

	@Override
	int rowHeight() {
		return 28;
	}

	@Override
	int rowCount() {
		return ReadyCheck.ACTIVITIES.size();
	}

	@Override
	String emptyText() {
		return "";
	}

	private static Area save(Area row) {
		return new Area(row.right() - 76, row.y() + 6, 46, 16);
	}

	private static Area clear(Area row) {
		return new Area(row.right() - 22, row.y() + 7, 14, 14);
	}

	@Override
	void drawRow(GuiGraphicsExtractor graphics, int index, Area row, boolean hovered, int mouseX, int mouseY) {
		String fight = ReadyCheck.ACTIVITIES.get(index);
		ReadyCheck.Setup setup = mod.profile().setups.get(fight);
		Ui.surface(graphics, row.x(), row.y(), row.width(), row.height(), hovered);
		String text = "No setup saved. Only the basics are checked";
		if (setup != null) {
			List<String> parts = new ArrayList<>();
			if (setup.armor().get(1) != null) parts.add(setup.armor().get(1).name());
			if (setup.pet() != null && !setup.pet().isEmpty()) parts.add(setup.pet());
			parts.add(setup.items().size() + (setup.items().size() == 1 ? " item" : " items"));
			if (setup.potion()) parts.add("God Potion");
			text = String.join("  ·  ", parts);
		}
		List<String> problems = setup == null || !mod.skyBlock.on() ? List.of() : ReadyCheck.problems(setup, watcher.state());
		int color = setup == null ? Ui.FAINT : problems.isEmpty() ? Ui.GOOD : Ui.BAD;
		Ui.icon(graphics, setup == null ? Icon.READY : problems.isEmpty() ? Icon.CHECK : Icon.ALERT, row.x() + 9, row.y() + 9, 10, color);
		words(graphics, row, row.x() + 27, row.right() - 84, fight, text);
		button(graphics, save(row), setup == null ? "Save" : "Update", setup == null, mouseX, mouseY);
		if (setup != null) Ui.icon(graphics, Icon.CLOSE, clear(row).x() + 3, clear(row).y() + 3, 8, clear(row).contains(mouseX, mouseY) ? Ui.BAD : Ui.FAINT);
		if (!hovered || setup == null) return;
		List<Line> lines = new ArrayList<>();
		if (!problems.isEmpty()) {
			lines.add(Line.of(Type.BOLD, "Not right at the moment", Ui.BAD));
			for (String problem : problems) lines.add(Line.of(Type.BODY, problem, Ui.TEXT));
		} else {
			lines.add(Line.of(Type.BOLD, "This setup needs", Ui.TEXT));
			setup.armor().stream().filter(Objects::nonNull).forEach(gear -> lines.add(Line.of(Type.BODY, gear.name(), Ui.MUTED)));
			setup.items().forEach(gear -> lines.add(Line.of(Type.BODY, gear.name(), Ui.MUTED)));
		}
		tooltip = lines;
	}

	@Override
	boolean clickRow(int index, Area row, double x, double y) {
		String fight = ReadyCheck.ACTIVITIES.get(index);
		if (save(row).contains(x, y) && mod.skyBlock.on()) {
			watcher.saveSetup(fight);
			return true;
		}
		if (!clear(row).contains(x, y) || mod.profile().setups.remove(fight) == null) return false;
		mod.changed();
		return true;
	}
}
