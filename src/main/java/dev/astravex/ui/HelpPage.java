package dev.astravex.ui;

import dev.astravex.ui.Ui.Type;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.ChatScreen;

import java.util.List;

/** Every command with a few words about it. */
public final class HelpPage extends Page {
	/** @param name what follows "/avx " @param value what has to be written behind it, or an empty text */
	public record Entry(String name, String value, String text) {
		private String command() {
			return ("/avx " + name + " " + value).strip();
		}
	}

	private static Entry entry(String name, String text) {
		return new Entry(name, "", text);
	}

	public static final List<Entry> COMMANDS = List.of(
			entry("", "Opens the menu where you left it"),
			entry("help", "Shows this list"),
			entry("items", "Everything you own, in all storages"),
			new Entry("find", "<item>", "Searches your storages for an item"),
			entry("crafting", "What an item needs and costs"),
			entry("money", "Your coins per hour for each activity"),
			entry("trades", "What you bought and sold, price alerts"),
			entry("flips", "What sells for more than its parts cost"),
			entry("goals", "The four pages below in one place"),
			entry("collections", "Time to the next collection tier"),
			entry("skills", "Time to the skill level you want"),
			entry("accessories", "The cheapest missing magical power"),
			entry("museum", "Most museum XP for your coins"),
			entry("ready", "Compares your gear with your saved setup"),
			entry("ghosts", "Race against your best run"),
			entry("finish", "Sets the finish of a new route here"),
			entry("lab", "Compares the damage of two setups"),
			entry("bestiary", "The tiers you are closest to"),
			entry("size", "Changes the size of your player model"),
			entry("customize", "Looks and features, on or off"),
			new Entry("outfit", "<1-6>", "Puts on a saved outfit"),
			entry("wheel", "Quick wheel for your warps"),
			entry("emotes", "Choose a dance"),
			entry("settings", "Notices, sounds, prices and updates"),
			entry("update", "Looks for a new version, in the settings"));

	HelpPage(Area area) {
		super(area);
	}

	@Override
	String title() {
		return "Commands";
	}

	@Override
	String subtitle() {
		return "Click one to use it. /astravex works like /avx";
	}

	@Override
	int rowHeight() {
		return 14;
	}

	@Override
	int rowCount() {
		return COMMANDS.size();
	}

	@Override
	String emptyText() {
		return "";
	}

	@Override
	void drawRow(GuiGraphicsExtractor graphics, int index, Area row, boolean hovered, int mouseX, int mouseY) {
		Entry entry = COMMANDS.get(index);
		Ui.surface(graphics, row.x(), row.y(), row.width(), row.height(), hovered);
		int text = row.x() + 92;
		Ui.text(graphics, Type.BOLD, entry.command(), row.x() + 7, row.y() + 4, Ui.ACCENT_TEXT);
		Ui.text(graphics, Type.SMALL, Ui.trim(Type.SMALL, entry.text, row.right() - 6 - text), text, row.y() + 4, hovered ? Ui.TEXT : Ui.MUTED);
	}

	@Override
	boolean clickRow(int index, Area row, double x, double y) {
		Entry entry = COMMANDS.get(index);
		if (entry.value.isEmpty()) MainScreen.run(entry.command().substring(1));
		else Minecraft.getInstance().gui.setScreen(new ChatScreen("/avx " + entry.name + " ", false));
		return true;
	}
}
