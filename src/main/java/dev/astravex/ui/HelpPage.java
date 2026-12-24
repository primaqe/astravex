package dev.astravex.ui;

import dev.astravex.ui.Ui.Type;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.ChatScreen;

import java.util.List;

/** Every command with a few words about it. */
public final class HelpPage extends Page {
	/** @param name what follows "/avx " @param value what has to be written behind it, or an empty text */
	public record Entry(String group, String name, String value, String text) {
		String command() {
			return ("/avx " + name + " " + value).strip();
		}
	}

	private static Entry entry(String group, String name, String text) {
		return new Entry(group, name, "", text);
	}

	public static final List<Entry> COMMANDS = List.of(
			entry("General", "", "Opens the menu where you left it"),
			entry("General", "help", "Shows this list"),
			entry("General", "search", "Finds everything in Astravex"),
			entry("General", "settings", "Notices, sounds, prices and updates"),
			entry("General", "edit", "Moves and scales everything on your screen"),
			entry("General", "update", "Looks for a new version, in the settings"),
			entry("General", "wheel", "Quick wheel for your warps"),
			entry("Inventory", "items", "Everything you own, in all storages"),
			new Entry("Inventory", "find", "<item>", "Searches your storages for an item"),
			entry("Inventory", "history", "What came into your inventory and what left"),
			entry("Inventory", "loans", "What you lent and borrowed"),
			entry("Inventory", "tidy", "Stacks that could lie together"),
			entry("Inventory", "crafting", "What an item needs and costs"),
			entry("Inventory", "shopping", "Your shopping list, ticks itself off"),
			entry("Inventory", "upgrades", "What an item still lacks, cheapest first"),
			entry("Economy", "money", "Your coins per hour for each activity"),
			entry("Economy", "trades", "What you bought and sold, price alerts"),
			entry("Economy", "orders", "Bazaar orders and who outbid you"),
			entry("Economy", "sell", "The best way to sell your piles"),
			entry("Economy", "flips", "What sells for more than its parts cost"),
			entry("Progress", "goals", "The four pages below in one place"),
			entry("Progress", "collections", "Time to the next collection tier"),
			entry("Progress", "skills", "Time to the skill level you want"),
			entry("Progress", "accessories", "The cheapest missing magical power"),
			entry("Progress", "museum", "Most museum XP for your coins"),
			entry("Progress", "bestiary", "The tiers you are closest to"),
			entry("Fights and runs", "ready", "Checks your gear against your setup"),
			entry("Fights and runs", "lab", "Compares the damage of two setups"),
			entry("Fights and runs", "ghosts", "Race against your best run"),
			entry("Fights and runs", "finish", "Sets the finish of a new route here"),
			entry("Looks", "customize", "Looks and features, on or off"),
			entry("Looks", "overlay", "Boxes, names, health and lines around you"),
			entry("Looks", "boxes", "Tick single mobs and blocks to mark"),
			entry("Looks", "size", "Changes the size of your player model"),
			entry("Looks", "fitting", "Try on armor, dyes and helmet skins"),
			new Entry("Looks", "outfit", "<1-6>", "Puts on a saved outfit"),
			entry("Looks", "emotes", "Choose a dance"));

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
	String section(int index) {
		String group = COMMANDS.get(index).group;
		return index > 0 && COMMANDS.get(index - 1).group.equals(group) ? null : group;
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
		use(COMMANDS.get(index));
		return true;
	}

	static void use(Entry entry) {
		if (entry.value.isEmpty()) MainScreen.run(entry.command().substring(1));
		else Minecraft.getInstance().gui.setScreen(new ChatScreen("/avx " + entry.name + " ", false));
	}
}
