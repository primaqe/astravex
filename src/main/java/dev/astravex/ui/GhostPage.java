package dev.astravex.ui;

import dev.astravex.Astravex;
import dev.astravex.feature.GhostRuns;
import dev.astravex.game.Text;
import dev.astravex.ui.Ui.Icon;
import dev.astravex.ui.Ui.Type;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.player.LocalPlayer;

import java.util.List;

/** Routes to race against the own best run. */
final class GhostPage extends Page {
	private final Astravex mod;
	private final Input name;
	private GhostRuns.Course sure;

	GhostPage(Area area, Astravex mod) {
		super(area);
		this.mod = mod;
		name = new Input(new Area(this.area.x(), toolbarY(), this.area.width() - 84, LINE), "Name of a new route", null, () -> {
		});
		inputs.add(name);
		focus(name);
	}

	@Override
	int toolbar() {
		return LINE + 8;
	}

	@Override
	String title() {
		return "Ghost runs";
	}

	@Override
	String subtitle() {
		return "Set the start where you stand, run the route, then set its finish. From then on you race your best run";
	}

	@Override
	int rowHeight() {
		return 28;
	}

	@Override
	int rowCount() {
		return mod.shared.courses.size();
	}

	@Override
	String emptyText() {
		return "No routes yet\nGood for races, boss fights, Kuudra and anything else that goes the same way every time";
	}

	private Area start() {
		return new Area(area.right() - 78, toolbarY(), 78, LINE);
	}

	@Override
	void drawHeading(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
		button(graphics, start(), "Start here", true, mouseX, mouseY);
	}

	@Override
	boolean clickHeading(double x, double y) {
		if (!start().contains(x, y)) return false;
		enter();
		return true;
	}

	private static double[] feet() {
		LocalPlayer player = Minecraft.getInstance().player;
		return new double[]{player.getX(), player.getY(), player.getZ()};
	}

	@Override
	void enter() {
		if (!mod.skyBlock.on()) return;
		GhostRuns.Course course = new GhostRuns.Course();
		course.name = name.text.isBlank() ? "Route " + (mod.shared.courses.size() + 1) : name.text.strip();
		course.area = mod.skyBlock.area();
		course.start = feet();
		mod.shared.courses.addFirst(course);
		mod.changed();
		name.text = "";
		Minecraft.getInstance().gui.setScreen(null);
		Hud.notice(course.name, List.of("The start is here. Go to the finish and type /avx finish"), true, false);
	}

	/** Also reachable as a command, to set the finish without opening the menu. @return whether there was a route without one */
	static boolean finish(Astravex mod) {
		for (GhostRuns.Course course : mod.shared.courses) {
			if (course.finish != null || !course.area.equals(mod.skyBlock.area())) continue;
			course.finish = feet();
			mod.changed();
			Hud.notice(course.name, List.of("Route complete. Go back to the start for your first run"), true, false);
			return true;
		}
		return false;
	}

	private static Area finishButton(Area row) {
		return new Area(row.right() - 100, row.y() + 6, 70, 16);
	}

	private static Area remove(Area row) {
		return new Area(row.right() - 22, row.y() + 7, 14, 14);
	}

	@Override
	void drawRow(GuiGraphicsExtractor graphics, int index, Area row, boolean hovered, int mouseX, int mouseY) {
		GhostRuns.Course course = mod.shared.courses.get(index);
		Ui.surface(graphics, row.x(), row.y(), row.width(), row.height(), hovered);
		Ui.icon(graphics, Icon.GHOST, row.x() + 9, row.y() + 9, 10, course.finish == null ? Ui.FAINT : Icon.GHOST.color);
		String text = course == sure ? "Click the cross again to delete this route" : (course.area.isEmpty() ? "Unknown island" : course.area) + "  ·  "
				+ (course.finish == null ? "no finish yet" : course.runs == 0 ? "not run yet" : course.runs + (course.runs == 1 ? " run" : " runs"));
		words(graphics, row, row.x() + 27, row.right() - 104, course.name, text);
		if (course.finish == null) button(graphics, finishButton(row), "Finish here", true, mouseX, mouseY);
		else if (course.bestTime() >= 0) Ui.right(graphics, Type.BOLD, Text.clock(course.bestTime()), row.right() - 30, row.y() + 10, Ui.ACCENT_TEXT);
		Ui.icon(graphics, Icon.CLOSE, remove(row).x() + 3, remove(row).y() + 3, 8, course == sure || remove(row).contains(mouseX, mouseY) ? Ui.BAD : Ui.FAINT);
	}

	@Override
	boolean clickRow(int index, Area row, double x, double y) {
		GhostRuns.Course course = mod.shared.courses.get(index);
		if (remove(row).contains(x, y)) {
			if (course == sure) {
				mod.shared.courses.remove(course);
				mod.changed();
				sure = null;
			} else {
				sure = course;
			}
			return true;
		}
		sure = null;
		if (course.finish != null || !finishButton(row).contains(x, y) || !course.area.equals(mod.skyBlock.area())) return false;
		course.finish = feet();
		mod.changed();
		return true;
	}
}
