package dev.astravex.ui;

import dev.astravex.Astravex;
import dev.astravex.PlayerSize;
import dev.astravex.Settings;
import dev.astravex.ui.Ui.Type;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.player.LocalPlayer;

import java.util.List;
import java.util.Locale;

/** Makes the own player wider, taller or deeper. */
final class SizePage extends Page {
	private static final List<String> NAMES = List.of("Width (X)", "Height (Y)", "Depth (Z)");
	private static final List<String> PRESETS = List.of("Tiny", "Tall", "Wide", "Paper", "Giant");
	private static final float[][] PRESET_SIZES = {{0.4f, 0.4f, 0.4f}, {0.7f, 2, 0.7f}, {2, 0.8f, 2}, {1, 1, 0.1f}, {3, 3, 3}};
	private static final int KEEP = 3;
	private static final int PRESET = 4;

	private final Astravex mod;
	private final Area preview;
	private boolean together;
	private int dragged = -1;
	private Area draggedRow;
	private float[] before;

	SizePage(Area area, Astravex mod) {
		super(new Area(area.x(), area.y(), area.width() - previewWidth(area), area.height()));
		this.mod = mod;
		int width = previewWidth(area);
		preview = new Area(area.right() - width, area.y() + 10, width - 10, area.height() - 20);
	}

	private static int previewWidth(Area area) {
		return Math.min(190, area.width() * 2 / 5);
	}

	private float[] sizes() {
		return new float[]{PlayerSize.x(), PlayerSize.y(), PlayerSize.z()};
	}

	private void set(float x, float y, float z) {
		Settings settings = mod.settings();
		settings.sizeX = PlayerSize.limit(x);
		settings.sizeY = PlayerSize.limit(y);
		settings.sizeZ = PlayerSize.limit(z);
		mod.changed();
	}

	/** @param from the sizes before the change, so that proportions survive a long drag */
	private void change(int axis, float value, float[] from) {
		value = PlayerSize.limit(Math.round(value * 20) / 20f);
		float[] sizes = from.clone();
		if (together) {
			float factor = value / from[axis];
			for (float size : from) factor = Math.clamp(factor, PlayerSize.MIN / size, PlayerSize.MAX / size);
			for (int i = 0; i < 3; i++) sizes[i] *= factor;
		} else {
			sizes[axis] = value;
		}
		set(sizes[0], sizes[1], sizes[2]);
	}

	@Override
	String title() {
		return "Player size";
	}

	@Override
	String subtitle() {
		return "Only you see it, and it changes nothing but your looks";
	}

	@Override
	int rowHeight() {
		return 32;
	}

	@Override
	int rowCount() {
		return 5;
	}

	@Override
	String emptyText() {
		return "";
	}

	private Area reset() {
		return new Area(area.right() - 50, area.y() - 2, 44, 17);
	}

	@Override
	void drawHeading(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
		button(graphics, reset(), "Reset", false, mouseX, mouseY);
		Ui.surface(graphics, preview.x(), preview.y(), preview.width(), preview.height(), false);
		LocalPlayer player = Minecraft.getInstance().player;
		if (player == null) return;
		int room = preview.height() - 34;
		// Normal size fills half of the picture, so that a change is visible until it is full.
		float wide = Math.max(PlayerSize.x(), PlayerSize.z());
		float scale = Math.min(room / Math.max(3.6f, PlayerSize.y() * 2), (preview.width() - 8) / Math.max(1.1f, wide * 1.15f));
		InventoryScreen.extractEntityInInventoryFollowsMouse(graphics, preview.x() + 1, preview.y() + 6, preview.right() - 1, preview.y() + 6 + room,
				Math.max(1, Math.round(scale * PlayerSize.largest())), 0, mouseX, mouseY, player);
		Ui.center(graphics, Type.SMALL, String.format(Locale.ROOT, "%.2f blocks tall", 1.8 * PlayerSize.y()), preview.x() + preview.width() / 2, preview.bottom() - 16, Ui.MUTED);
	}

	@Override
	boolean clickHeading(double x, double y) {
		if (!reset().contains(x, y)) return false;
		set(1, 1, 1);
		return true;
	}

	private static Area slider(Area row) {
		return new Area(row.x() + 28, row.y() + 17, row.width() - 56, 12);
	}

	private static Area less(Area row) {
		return new Area(row.x() + 8, row.y() + 16, 13, 13);
	}

	private static Area more(Area row) {
		return new Area(row.right() - 21, row.y() + 16, 13, 13);
	}

	/** Every step on the slider multiplies, so small sizes get as much room as large ones. */
	private static double position(float size) {
		return Math.log(size / PlayerSize.MIN) / Math.log(PlayerSize.MAX / PlayerSize.MIN);
	}

	private static float sizeAt(Area slider, double x) {
		double position = Math.clamp((x - slider.x()) / slider.width(), 0, 1);
		return (float) (PlayerSize.MIN * Math.pow(PlayerSize.MAX / PlayerSize.MIN, position));
	}

	@Override
	void drawRow(GuiGraphicsExtractor graphics, int index, Area row, boolean hovered, int mouseX, int mouseY) {
		if (index == PRESET) {
			tabs(graphics, new Area(row.x(), row.y() + 4, row.width(), 20), PRESETS, -1, mouseX, mouseY);
			return;
		}
		Ui.surface(graphics, row.x(), row.y(), row.width(), row.height(), hovered);
		if (index == KEEP) {
			words(graphics, row, row.x() + 10, row.right() - 36, "Keep proportions", "Changes all three together");
			Ui.toggle(graphics, row.right() - 26, row.y() + 12, together ? 1 : 0);
			return;
		}
		float size = sizes()[index];
		Ui.text(graphics, Type.BODY, NAMES.get(index), row.x() + 10, row.y() + 6, Ui.TEXT);
		Ui.right(graphics, Type.BOLD, String.format(Locale.ROOT, "%.2fx", size), row.right() - 10, row.y() + 6, Ui.ACCENT_TEXT);
		button(graphics, less(row), "-", false, mouseX, mouseY);
		button(graphics, more(row), "+", false, mouseX, mouseY);
		Area slider = slider(row);
		int middle = slider.y() + slider.height() / 2;
		int knob = slider.x() + (int) Math.round(position(size) * slider.width());
		Ui.bar(graphics, slider.x(), middle - 1, slider.width(), 3, position(size));
		Ui.round(graphics, knob - 4, middle - 4, 8, 8, 4, dragged == index || slider.contains(mouseX, mouseY) ? 0xFFFFFFFF : 0xFFD9E6E4);
	}

	@Override
	boolean clickRow(int index, Area row, double x, double y) {
		if (index == KEEP) {
			together = !together;
			return true;
		}
		if (index == PRESET) {
			int preset = tabAt(new Area(row.x(), row.y() + 4, row.width(), 20), PRESETS.size(), x, y);
			if (preset < 0) return false;
			set(PRESET_SIZES[preset][0], PRESET_SIZES[preset][1], PRESET_SIZES[preset][2]);
			return true;
		}
		float[] sizes = sizes();
		if (less(row).contains(x, y)) change(index, sizes[index] - 0.05f, sizes);
		else if (more(row).contains(x, y)) change(index, sizes[index] + 0.05f, sizes);
		else if (slider(row).contains(x, y)) {
			dragged = index;
			draggedRow = row;
			before = sizes;
			drag(x);
		} else return false;
		return true;
	}

	@Override
	boolean drag(double x) {
		if (dragged < 0) return false;
		change(dragged, sizeAt(slider(draggedRow), x), before);
		return true;
	}

	@Override
	void release() {
		dragged = -1;
	}
}
