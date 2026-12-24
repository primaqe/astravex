package dev.astravex.ui;

import dev.astravex.Astravex;
import dev.astravex.Style;
import dev.astravex.extra.ArmorMatch;
import dev.astravex.extra.Auras;
import dev.astravex.extra.Buddy;
import dev.astravex.extra.Boxes;
import dev.astravex.extra.Capes;
import dev.astravex.extra.Extras;
import dev.astravex.extra.Hats;
import dev.astravex.extra.Inspect;
import dev.astravex.extra.NameTags;
import dev.astravex.extra.Outfits;
import dev.astravex.extra.Pets;
import dev.astravex.extra.Skins;
import dev.astravex.game.Catalog;
import dev.astravex.game.Items;
import dev.astravex.ui.Ui.Icon;
import dev.astravex.ui.Ui.Type;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Util;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;

import java.awt.Color;
import java.io.IOException;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.DoubleFunction;
import java.util.function.DoubleSupplier;
import java.util.function.IntConsumer;
import java.util.function.IntSupplier;
import java.util.function.Supplier;

/** How things look and feel: every feature has a switch, and a click on it shows its options. */
final class CustomizePage extends Page {
	private static final List<String> TABS = List.of("Looks", "Interface", "Progress", "Fights", "World");
	private static final List<String> OVERLAY_TABS = List.of("Players", "Mobs", "Items", "Blocks", "Settings");
	private static final List<String> SLOTS = List.of("Held", "Head", "Chest", "Legs", "Feet");

	private sealed interface Option {
	}

	private record Slider(String name, double min, double max, double step, DoubleSupplier get, Consumer<Float> set, DoubleFunction<String> show) implements Option {
	}

	private record Choice(String name, List<String> names, IntSupplier get, IntConsumer set) implements Option {
	}

	private record Toggle(String name, BooleanSupplier get, Consumer<Boolean> set) implements Option {
	}

	private record Hue(String name, IntSupplier get, IntConsumer set) implements Option {
	}

	/** Red, green and blue each with a bar of their own. */
	private record Rgb(String name, IntSupplier get, IntConsumer set) implements Option {
	}

	private record Words(String name, String hint, Supplier<String> get, Consumer<String> set) implements Option {
	}

	private record Outfit(int index) implements Option {
	}

	private record Button(Supplier<String> name, String label, Runnable run) implements Option {
	}

	private record Hotkey(KeyMapping key) implements Option {
	}

	private record Feature(String name, String text, BooleanSupplier get, Consumer<Boolean> set, List<Option> options) {
	}

	/** @param group set for the first row of a group @param option null for the feature's own row */
	private record Row(String group, Feature feature, Option option) {
	}

	private static int tab;
	private static int overlayTab;
	private static String opened = "";
	/** The option a search led to, empty for the feature itself, or null. */
	private static String wanted;
	private static String wantedIn = "";
	private static int skinSlot;
	/** Shows the game next to the page instead of the backdrop. */
	private static boolean live;

	private final Astravex mod;
	private final Style style;
	/** The page of the overlay, made of the same pieces. */
	private final boolean overlay;
	/** One map for each tab, from the title of a group to its features. */
	private List<Map<String, List<Feature>>> features;
	/** The filled outfit a click on Save would replace, or -1. */
	private int sure = -1;
	private final List<Row> rows = new ArrayList<>();
	private final Map<Option, Input> fields = new IdentityHashMap<>();
	private final Map<Object, Double> knobs = new HashMap<>();
	private Option dragged;
	private Area draggedRow;
	private boolean draggedShade;
	/** Which of red, green and blue is dragged. */
	private int draggedPart;
	private long lastFrame = Util.getMillis();
	private double seconds;

	CustomizePage(Area area, Astravex mod, boolean overlay) {
		super(area);
		this.overlay = overlay;
		this.mod = mod;
		style = mod.settings().style;
		build();
		for (int i = 0; wanted != null && i < rows.size(); i++) {
			Row row = rows.get(i);
			if (row.feature.name.equals(wantedIn) && (row.option == null ? wanted.isEmpty() : name(row.option).equals(wanted))) {
				wanted = null;
				mark(i);
			}
		}
	}

	/** Putting on an outfit exchanges parts of the style, so the options have to look at the new ones. */
	private void build() {
		features = overlay ? overlays() : List.of(looks(), interfaces(), progress(), fights(), world());
		refresh();
	}

	private List<String> names() {
		return overlay ? OVERLAY_TABS : TABS;
	}

	private int shownTab() {
		return overlay ? overlayTab : tab;
	}

	private static void choose(boolean overlay, int chosen) {
		if (overlay) overlayTab = chosen;
		else tab = chosen;
	}

	static boolean live() {
		return live;
	}

	// ---- the features

	private static Slider slider(String name, double min, double max, double step, DoubleSupplier get, Consumer<Float> set, String format) {
		return new Slider(name, min, max, step, get, set, value -> String.format(Locale.ROOT, format, value));
	}

	private static ItemStack held() {
		LocalPlayer player = Minecraft.getInstance().player;
		return player == null ? ItemStack.EMPTY : player.getMainHandItem();
	}

	private Style.HandPlace place() {
		return Extras.place(held());
	}

	private Map<String, List<Feature>> looks() {
		Style.Hand hand = style.hand;
		Style.Swing swing = style.swing;
		Style.Trail trail = style.trail;
		Style.Pet pet = style.pet;
		Style.View view = style.view;
		Style.Cape cape = style.cape;
		Style.Hat hat = style.hat;
		Style.Glint glint = style.glint;
		Style.Buddy buddy = style.buddy;
		Style.NameTag tag = style.nameTag;
		Style.Match match = style.match;
		List<String> capes = Capes.capes();
		List<String> wings = Capes.wings();
		List<Option> outfits = new ArrayList<>();
		for (int i = 0; i < Outfits.COUNT; i++) outfits.add(new Outfit(i));
		Map<String, List<Feature>> groups = new LinkedHashMap<>();
		groups.put("Items", List.of(
				new Feature("Item in hand", "Move, turn and scale what you hold", () -> hand.on, on -> hand.on = on, List.of(
						new Choice("Change it for", List.of("All items", "This item"), () -> hand.own.containsKey(Skins.key(held())) ? 1 : 0, this::ownPlace),
						slider("Size", 0.2, 2.5, 0.05, () -> place().size, value -> place().size = value, "%.2fx"),
						slider("Left / right", -1, 1, 0.02, () -> place().x, value -> place().x = value, "%+.2f"),
						slider("Down / up", -1, 1, 0.02, () -> place().y, value -> place().y = value, "%+.2f"),
						slider("Far / near", -1, 1, 0.02, () -> place().z, value -> place().z = value, "%+.2f"),
						slider("Tilt", -180, 180, 5, () -> place().turnX, value -> place().turnX = value, "%.0f°"),
						slider("Turn", -180, 180, 5, () -> place().turnY, value -> place().turnY = value, "%.0f°"),
						slider("Roll", -180, 180, 5, () -> place().turnZ, value -> place().turnZ = value, "%.0f°"),
						new Button(() -> "Back to normal", "Reset", this::resetPlace))),
				new Feature("Item looks", "Other names, colors and textures for your items", () -> style.skins.on, on -> style.skins.on = on, List.of(
						new Choice("Item", SLOTS, () -> skinSlot, this::chooseSkin),
						new Words("Name", "New name, &6 for colors", () -> text(skin(false).name), value -> editSkin(skin -> skin.name = value.isBlank() ? null : value)),
						new Words("Looks like", "Any item's name", () -> skin(false).item == null ? "" : mod.catalog.name(skin(false).item), this::skinItem),
						new Toggle("Dye it", () -> skin(false).color >= 0, on -> editSkin(skin -> skin.color = on ? 0xB06CFF : -1)),
						new Hue("Dye color", () -> Math.max(0, skin(false).color), value -> editSkin(skin -> skin.color = value)),
						new Button(() -> skinTarget().isEmpty() ? "No item there" : "Now: " + Items.name(skinTarget()), "Reset", this::resetSkin))),
				new Feature("Enchantment glint", "The shine of enchanted items in your color", () -> glint.on, on -> glint.on = on, List.of(
						new Hue("Color", () -> glint.color, value -> glint.color = value),
						new Toggle("Rainbow", () -> glint.rainbow, on -> glint.rainbow = on),
						slider("Speed", 0, 4, 0.1, () -> glint.speed, value -> glint.speed = value, "%.1fx"))),
				new Feature("Swing style", "How your hand moves when you hit, not how fast you hit", () -> swing.on, on -> swing.on = on, List.of(
						new Choice("Style", List.of("Normal", "Smooth", "1.8", "None"), () -> swing.kind, value -> swing.kind = value),
						slider("Speed", 0.2, 2, 0.05, () -> swing.speed, value -> swing.speed = value, "%.2fx"),
						new Toggle("Keep the hand still when items update", () -> swing.steady, on -> swing.steady = on),
						new Button(() -> "See it in the live view", "Swing", CustomizePage::showSwing))),
				new Feature("Item inspect", Hotkeys.text("inspect", "Press %s to flip and spin your weapon like a knife"), () -> style.inspect.on, on -> style.inspect.on = on, List.of(
						new Hotkey(Hotkeys.get("inspect")),
						new Choice("Movement", Inspect.KINDS, () -> style.inspect.kind, value -> style.inspect.kind = value),
						new Toggle("Sounds", () -> style.inspect.sounds, on -> style.inspect.sounds = on),
						slider("Speed", 0.2, 4, 0.1, () -> style.inspect.speed, value -> style.inspect.speed = value, "%.1fx"),
						slider("Size", 0.5, 2, 0.05, () -> style.inspect.size, value -> style.inspect.size = value, "%.2fx")))));
		groups.put("You", List.of(
				new Feature("Cape and wings", "Still or moving designs, your own pictures and GIFs", () -> cape.on, on -> cape.on = on, List.of(
						new Choice("Cape", capes, () -> Math.max(0, capes.indexOf(cape.cape)), value -> cape.cape = capes.get(value)),
						new Hue("Color of the plain cape", () -> cape.capeColor, value -> cape.capeColor = value),
						slider("Speed of moving capes", 0, 3, 0.1, () -> cape.speed, value -> cape.speed = value, "%.1fx"),
						new Choice("Wings", wings, () -> Math.max(0, wings.indexOf(cape.wings)), value -> cape.wings = wings.get(value)),
						new Hue("Color of the wings", () -> cape.wingColor, value -> cape.wingColor = value),
						slider("Size of the wings", 0.4, 2.5, 0.05, () -> cape.wingSize, value -> cape.wingSize = value, "%.2fx"),
						slider("Flapping", 0, 2, 0.1, () -> cape.flap, value -> cape.flap = value, "%.1fx"),
						new Button(() -> "Your pictures (PNG, JPG, GIF)", "Folder", CustomizePage::openPictures),
						new Button(() -> "Added a picture?", "Reload", () -> {
							Capes.reload();
							build();
						}))),
				new Feature("Hats and halos", "Something on your head", () -> hat.on, on -> hat.on = on, List.of(
						new Choice("Shape", Hats.KINDS, () -> hat.kind, value -> hat.kind = value),
						new Hue("Color", () -> hat.color, value -> hat.color = value),
						new Hue("Gems and bands", () -> hat.second, value -> hat.second = value),
						new Toggle("Rainbow", () -> hat.rainbow, on -> hat.rainbow = on),
						slider("Size", 0.4, 2.5, 0.05, () -> hat.size, value -> hat.size = value, "%.2fx"),
						slider("Height", -0.2, 0.8, 0.02, () -> hat.height, value -> hat.height = value, "%+.2f"))),
				new Feature("Trails and auras", "Lights around you that only you see, with any particle setting", () -> trail.on, on -> trail.on = on, List.of(
						new Choice("Shape", Auras.KINDS, () -> trail.kind, value -> trail.kind = value),
						new Toggle("Rainbow", () -> trail.rainbow, on -> trail.rainbow = on),
						new Hue("Color", () -> trail.color, value -> trail.color = value),
						slider("Size", 0.3, 2, 0.05, () -> trail.size, value -> trail.size = value, "%.2f"))),
				new Feature("Emotes", Hotkeys.text("emotes", "Hold %s, choose one and see yourself dance"), () -> style.emotes.on, on -> style.emotes.on = on, List.of(
						new Hotkey(Hotkeys.get("emotes")),
						new Toggle("Turn the camera to see me", () -> style.emotes.camera, on -> style.emotes.camera = on))),
				new Feature("Giant camera", "The F5 view moves back with your player size", () -> view.on, on -> view.on = on, List.of(
						new Toggle("Follow my player size", () -> view.follow, on -> view.follow = on),
						slider("Distance", 0.3, 4, 0.1, () -> view.distance, value -> view.distance = value, "%.1fx"))),
				new Feature("Name style", "Your own name in your colors, only for you", () -> tag.on, on -> tag.on = on, List.of(
						new Choice("Colors", List.of("One", "Two", "Rainbow"), () -> tag.kind, value -> tag.kind = value),
						new Hue("First color", () -> tag.first, value -> tag.first = value),
						new Hue("Second color", () -> tag.second, value -> tag.second = value),
						new Choice("Icon", NameTags.ICONS, () -> tag.icon, value -> tag.icon = value),
						new Toggle("The colors move (not in the chat)", () -> tag.moving, on -> tag.moving = on),
						new Toggle("Bold", () -> tag.bold, on -> tag.bold = on),
						new Toggle("Glow behind the letters", () -> tag.glow, on -> tag.glow = on),
						new Toggle("In the chat", () -> tag.chat, on -> tag.chat = on),
						new Toggle("In the player list", () -> tag.list, on -> tag.list = on),
						new Toggle("Above my head in F5", () -> tag.head, on -> tag.head = on))),
				new Feature("Fitting room", "Try on armor, dyes and helmet skins, see /avx fitting", () -> style.fitting, on -> style.fitting = on, List.of())));
		groups.put("Pets", List.of(
				new Feature("Pet style", "Scale your pet, hide it or let it glow", () -> pet.on, on -> pet.on = on, List.of(
						slider("Size", 0.3, 5, 0.1, () -> pet.size, value -> pet.size = value, "%.1fx"),
						new Toggle("Glow in its rarity color", () -> pet.glow, on -> pet.glow = on),
						new Toggle("Hide it", () -> pet.hide, on -> pet.hide = on),
						new Button(() -> Pets.found() ? "Your pet was found" : "No pet of yours is near", "Pets", () -> MainScreen.run("pets")))),
				new Feature("Shoulder buddy", "A small copy of your pet sits on your shoulder", () -> buddy.on, on -> buddy.on = on, List.of(
						new Choice("Shoulder", List.of("Left", "Right"), () -> buddy.side, value -> buddy.side = value),
						slider("Size", 0.4, 2.5, 0.05, () -> buddy.size, value -> buddy.size = value, "%.2fx"),
						new Button(() -> Buddy.there() ? "Your pet is there" : "Summon a pet and open /pets once", "Hide pet", () -> pet.on = pet.hide = true)))));
		groups.put("Whole looks", List.of(
				new Feature("Match my armor", "Everything you have switched on gets the colors of your armor", () -> match.on, on -> match.on = on, List.of(
						new Button(() -> "Changed a color since?", "Match", ArmorMatch::again),
						new Toggle("Cape", () -> match.cape, on -> match.cape = on),
						new Toggle("Wings", () -> match.wings, on -> match.wings = on),
						new Toggle("Hat", () -> match.hat, on -> match.hat = on),
						new Toggle("Trail and aura", () -> match.trail, on -> match.trail = on),
						new Toggle("Enchantment glint", () -> match.glint, on -> match.glint = on),
						new Toggle("Menu theme", () -> match.menu, on -> match.menu = on),
						new Toggle("Theme of Astravex", () -> match.theme, on -> match.theme = on))),
				new Feature("Outfit saver", "Everything on this tab and your player size, saved as a look", () -> style.outfits.on, on -> style.outfits.on = on, outfits)));
		return groups;
	}

	private Map<String, List<Feature>> interfaces() {
		Style.Theme theme = style.theme;
		Style.Board board = style.board;
		Style.Tooltips tooltips = style.tooltips;
		Style.Island island = style.island;
		Style.Menu menu = style.menu;
		Style.Locks locks = style.locks;
		List<String> menus = Capes.menus();
		Style.Chat chat = style.chat;
		Style.Callouts callouts = style.callouts;
		List<Option> calls = new ArrayList<>(List.of(
				new Choice("Size", List.of("Small", "Large", "Huge"), () -> callouts.size, value -> callouts.size = value),
				slider("Seconds", 0.5, 8, 0.1, () -> callouts.seconds, value -> callouts.seconds = value, "%.1f"),
				new Hue("Color", () -> callouts.color, value -> callouts.color = value),
				new Toggle("Sound", () -> callouts.sound, on -> callouts.sound = on),
				new Button(() -> "See it in the live view", "Test", () -> Hud.callout("§eAll blood mobs are out"))));
		for (int i = 0; i < callouts.rules.size(); i++) {
			int index = i;
			calls.add(new Words("Message " + (i + 1), "part of it = &ewhat to show", () -> callouts.rules.get(index), value -> callouts.rules.set(index, value)));
		}
		List<Option> wheel = new ArrayList<>();
		wheel.add(new Hotkey(Hotkeys.get("wheel")));
		while (style.wheel.entries.size() < 8) style.wheel.entries.add(new Style.Shortcut("", ""));
		for (int i = 0; i < 8; i++) {
			int index = i;
			wheel.add(new Words("Place " + (i + 1), "Name = command", () -> {
				Style.Shortcut entry = style.wheel.entries.get(index);
				return entry.command().isEmpty() ? entry.name() : entry.name() + " = " + entry.command();
			}, value -> {
				String[] parts = value.split("=", 2);
				style.wheel.entries.set(index, new Style.Shortcut(parts[0].strip(), parts.length > 1 ? parts[1].strip() : ""));
			}));
		}
		Map<String, List<Feature>> groups = new LinkedHashMap<>();
		groups.put("Menus", List.of(
				new Feature("Theme", "Colors and background of Astravex", () -> theme.on, on -> theme.on = on, List.of(
						new Choice("Accent", Ui.THEMES, () -> theme.preset, value -> theme.preset = value),
						new Hue("Own color", () -> theme.color, value -> {
							theme.color = value;
							theme.preset = Ui.THEMES.size() - 1;
						}),
						new Choice("Background", List.of("Galaxy", "Dark", "Blur", "Clear"), () -> theme.background, value -> theme.background = value),
						slider("Panel darkness", 0.2, 1, 0.05, () -> theme.panels, value -> theme.panels = value, "%.2f"))),
				new Feature("Menu themes", "Your colors and a picture behind chests", () -> menu.on, on -> menu.on = on, List.of(
						new Choice("Picture", menus, () -> Math.max(0, menus.indexOf(menu.picture)), value -> menu.picture = menus.get(value)),
						new Hue("Color without a picture", () -> menu.color, value -> menu.color = value),
						slider("Darkness", 0, 0.9, 0.05, () -> menu.dark, value -> menu.dark = value, "%.2f"),
						slider("Slots", 0, 0.4, 0.02, () -> menu.cells, value -> menu.cells = value, "%.2f"),
						new Toggle("My inventory too", () -> menu.inventory, on -> menu.inventory = on),
						new Button(() -> "Your pictures (PNG or JPG)", "Folder", CustomizePage::openPictures),
						new Button(() -> "Added a picture?", "Reload", () -> {
							Capes.reload();
							build();
						}))),
				new Feature("Better tooltips", "Worth, craft cost and scrolling for long descriptions", () -> tooltips.on, on -> tooltips.on = on, List.of(
						new Toggle("Price", () -> tooltips.price, on -> tooltips.price = on),
						new Toggle("Craft cost", () -> tooltips.craft, on -> tooltips.craft = on),
						new Toggle("What the upgrades are worth", () -> tooltips.upgrades, on -> tooltips.upgrades = on),
						new Toggle("Scroll with the mouse wheel", () -> tooltips.scroll, on -> tooltips.scroll = on))),
				new Feature("Slot lock", Hotkeys.text("lock", "In your inventory: %s locks, hold %s to bind"), () -> locks.on, on -> locks.on = on, List.of(
						new Hotkey(Hotkeys.get("lock")),
						new Toggle("Slot binding", () -> locks.binding, on -> locks.binding = on),
						new Toggle("Bound slots can't be emptied either", () -> locks.boundToo, on -> locks.boundToo = on),
						new Toggle("Also in trades", () -> locks.trade, on -> locks.trade = on),
						new Toggle("Also in storages", () -> locks.storage, on -> locks.storage = on),
						slider("Protect after switching", 0, 500, 25, () -> locks.swapDelay, value -> locks.swapDelay = value, "%.0f ms"),
						slider("Volume", 0, 1, 0.05, () -> locks.sound, value -> locks.sound = value, "%.2f"),
						new Button(() -> mod.locks().count() + " slots locked or bound", "Reset", () -> mod.locks().reset()))),
				new Feature("Quick wheel", Hotkeys.text("wheel", "Hold %s, point at a place and let go"), () -> style.wheel.on, on -> style.wheel.on = on, wheel)));
		groups.put("On your screen", List.of(
				new Feature("Scoreboard and player list", "A cleaner look with only the lines you want", () -> board.on, on -> board.on = on, List.of(
						new Toggle("Player list (Tab) too", () -> board.tab, on -> board.tab = on),
						new Toggle("Date and server", () -> board.date, on -> board.date = on),
						new Toggle("Time", () -> board.time, on -> board.time = on),
						new Toggle("Location", () -> board.place, on -> board.place = on),
						new Toggle("Purse", () -> board.coins, on -> board.coins = on),
						new Toggle("Bits", () -> board.bits, on -> board.bits = on),
						new Toggle("Website", () -> board.website, on -> board.website = on),
						new Words("Hide lines with", "words, separated by commas", () -> board.hidden, value -> board.hidden = value))),
				new Feature("Event island", "A pill at the top for events, forge and party invites", () -> island.on, on -> island.on = on, List.of(
						new Toggle("Farming contests", () -> island.contests, on -> island.contests = on),
						new Toggle("Dark auctions", () -> island.auction, on -> island.auction = on),
						new Toggle("Festivals and other big events", () -> island.big, on -> island.big = on),
						new Toggle("Finished forge items", () -> island.forge, on -> island.forge = on),
						new Toggle("Party invites", () -> island.invites, on -> island.invites = on))),
				new Feature("Big callouts", "Important messages in a few large words", () -> callouts.on, on -> callouts.on = on, calls)));
		groups.put("Chat", List.of(
				new Feature("Clean chat", "Stacks repeated messages and hides the spam you choose", () -> chat.on, on -> chat.on = on, List.of(
						new Toggle("Stack repeated messages", () -> chat.stack, on -> chat.stack = on),
						slider("If they come within", 5, 600, 5, () -> chat.within, value -> chat.within = value, "%.0f s"),
						new Toggle("Show the time", () -> chat.time, on -> chat.time = on),
						new Toggle("Copy a message with a click", () -> chat.copy, on -> chat.copy = on),
						new Toggle("Hide lobby joins", () -> chat.lobby, on -> chat.lobby = on),
						new Toggle("Hide warping and server names", () -> chat.travel, on -> chat.travel = on),
						new Toggle("Hide bazaar and auction progress", () -> chat.bazaar, on -> chat.bazaar = on),
						new Toggle("Hide ability damage and cooldowns", () -> chat.abilities, on -> chat.abilities = on),
						new Toggle("Hide kill combo", () -> chat.combo, on -> chat.combo = on),
						new Toggle("Hide sales and announcements", () -> chat.ads, on -> chat.ads = on),
						new Words("Hide messages with", "words, separated by commas", () -> chat.words, value -> chat.words = value)))));
		return groups;
	}

	private Map<String, List<Feature>> progress() {
		Style.Goals goals = style.goals;
		Style.Belongings own = style.belongings;
		Map<String, List<Feature>> groups = new LinkedHashMap<>();
		groups.put("Goals", List.of(
				new Feature("Collection tracker", "Time to the next tier, see /avx collections", () -> goals.collections, on -> goals.collections = on, List.of(
						new Toggle("Card on the screen", () -> goals.collectionCard, on -> goals.collectionCard = on))),
				new Feature("Skill goals", "Time to the level you want, see /avx skills", () -> goals.skills, on -> goals.skills = on, List.of(
						new Toggle("Card on the screen", () -> goals.skillCard, on -> goals.skillCard = on))),
				new Feature("Bestiary tracker", "Counts your kills to the next tier, see /avx bestiary", () -> style.bestiary.on, on -> style.bestiary.on = on, List.of(
						new Toggle("Card on the screen", () -> style.bestiary.card, on -> style.bestiary.card = on))),
				new Feature("Pet XP card", "Time and candy to the next level. Needs the pet in Hypixel's player list", () -> style.petCard.on, on -> style.petCard.on = on, List.of())));
		Style.Helpers helpers = style.helpers;
		groups.put("Helpers", List.of(
				new Feature("Helpers where you need them", "Each opens by itself beside its menu or at its place", () -> helpers.on, on -> helpers.on = on, List.of(
						new Toggle("Accessory helper in the accessory bag", () -> helpers.accessories, on -> helpers.accessories = on),
						new Toggle("Museum helper in the museum", () -> helpers.museum, on -> helpers.museum = on),
						new Toggle("Closest tiers in the bestiary", () -> helpers.bestiary, on -> helpers.bestiary = on),
						new Toggle("Closest tiers in the collections", () -> helpers.collections, on -> helpers.collections = on),
						new Toggle("Skill goals in the skill menu", () -> helpers.skills, on -> helpers.skills = on),
						new Toggle("Your orders in the bazaar", () -> helpers.orders, on -> helpers.orders = on),
						new Toggle("Shopping list where you buy and craft", () -> helpers.shopping, on -> helpers.shopping = on),
						new Toggle("Tidy-up in your storages", () -> helpers.storage, on -> helpers.storage = on),
						new Toggle("Best crafts in the forge", () -> helpers.forge, on -> helpers.forge = on),
						new Toggle("Also a card when I am at the place", () -> helpers.world, on -> helpers.world = on),
						slider("Lines beside menus", 3, 15, 1, () -> helpers.lines, value -> helpers.lines = value, "%.0f"),
						new Button(() -> "Place and size", "Edit", () -> Minecraft.getInstance().gui.setScreen(new EditScreen(mod, Minecraft.getInstance().gui.screen()))))),
				new Feature("Accessory helper", "The cheapest magical power, see /avx accessories", () -> goals.accessories, on -> goals.accessories = on, List.of()),
				new Feature("Museum helper", "Most XP for your coins, see /avx museum", () -> goals.museum, on -> goals.museum = on, List.of()),
				new Feature("Craft flips", "What sells for more than its parts cost, see /avx flips", () -> goals.flips, on -> goals.flips = on, List.of())));
		groups.put("Your items", List.of(
				new Feature("Item history", "What came and went, see /avx history", () -> own.history, on -> own.history = on, List.of(
						new Button(() -> mod.history().size() + " entries", "Clear", () -> mod.history().clear()))),
				new Feature("Loan book", "What you lent and borrowed, see /avx loans", () -> own.loans, on -> own.loans = on, List.of(
						new Toggle("Remind me when the player is online", () -> own.reminder, on -> own.reminder = on))),
				new Feature("Item story", "Since when you have an item, its price and kills", () -> own.story, on -> own.story = on, List.of(
						new Toggle("Kills with it", () -> own.kills, on -> own.kills = on))),
				new Feature("Missing upgrades", "Hold Shift over an item to see all of them with their prices", () -> style.tooltips.missing, on -> style.tooltips.missing = on, List.of(
						new Toggle("Remind me of the key in the tooltip", () -> style.tooltips.hint, on -> style.tooltips.hint = on))),
				new Feature("Finish this item", "What an item still lacks, see /avx upgrades", () -> own.finish, on -> own.finish = on, List.of()),
				new Feature("Shopping list", "Ticks itself off, see /avx shopping", () -> style.shopping.on, on -> style.shopping.on = on, List.of(
						new Toggle("Card on the screen", () -> style.shopping.card, on -> style.shopping.card = on),
						slider("Lines on the card", 1, 12, 1, () -> style.shopping.lines, value -> style.shopping.lines = value, "%.0f"))),
				new Feature("Storage tidy-up", "Stacks that could lie together, see /avx tidy", () -> own.tidy, on -> own.tidy = on, List.of())));
		groups.put("Money", List.of(
				new Feature("Order watch", "Knows when a bazaar order was outbid, see /avx orders", () -> style.orders.on, on -> style.orders.on = on, List.of(
						new Toggle("Tell me at once", () -> style.orders.notice, on -> style.orders.notice = on))),
				new Feature("Sell planner", "The best way to sell your piles, see /avx sell", () -> style.seller, on -> style.seller = on, List.of()),
				new Feature("Price jump alert", "When something you own suddenly rises or falls", () -> style.jumps.on, on -> style.jumps.on = on, List.of(
						slider("From a change of", 5, 200, 5, () -> style.jumps.percent, value -> style.jumps.percent = value, "%.0f%%"),
						slider("If all of it is worth", 0.1, 50, 0.1, () -> style.jumps.worth, value -> style.jumps.worth = value, "%.1fM"))),
				new Feature("Chest value", "Profit of dungeon and Kuudra reward chests", () -> style.chests.on, on -> style.chests.on = on, List.of(
						new Toggle("Light up the best one", () -> style.chests.best, on -> style.chests.best = on)))));
		return groups;
	}

	private Map<String, List<Feature>> fights() {
		Style.Damage damage = style.damage;
		Style.Ring ring = style.ring;
		Style.Hits hits = style.hits;
		Style.Vignette vignette = style.vignette;
		Style.Buffs buffs = style.buffs;
		Style.Mana mana = style.mana;
		Map<String, List<Feature>> groups = new LinkedHashMap<>();
		groups.put("Damage and kills", List.of(
				new Feature("Damage numbers", "Short numbers in your colors, and your record hit", () -> damage.on, on -> damage.on = on, List.of(
						new Toggle("Shorten them", () -> damage.shorten, on -> damage.shorten = on),
						new Hue("Normal hits", () -> damage.normal, value -> damage.normal = value),
						new Hue("Critical hits", () -> damage.crit, value -> damage.crit = value),
						new Toggle("Celebrate record hits", () -> damage.records, on -> damage.records = on),
						new Button(() -> mod.shared.bestHit == 0 ? "No record yet" : "Your record: " + dev.astravex.game.Text.coins(mod.shared.bestHit), "Reset", () -> mod.shared.bestHit = 0))),
				new Feature("Hit feedback", "Sounds, a crosshair flash and a kill streak", () -> hits.on, on -> hits.on = on, List.of(
						new Choice("Sound", Crosshair.SOUNDS, () -> hits.sound, value -> {
							hits.sound = value;
							Crosshair.play(1);
						}),
						slider("Volume", 0.05, 1, 0.05, () -> hits.volume, value -> hits.volume = value, "%.2f"),
						new Toggle("Crosshair flash", () -> hits.marker, on -> hits.marker = on),
						new Toggle("Kill streak", () -> hits.streak, on -> hits.streak = on))),
				new Feature("Combo meter", "A rank from D to S for killing quickly", () -> style.combo.on, on -> style.combo.on = on, List.of(
						slider("Size", 0.5, 2, 0.05, () -> style.combo.size, value -> style.combo.size = value, "%.2fx"))),
				new Feature("Slayer card", "Boss time, bosses to the next level and cost per boss", () -> style.slayer.on, on -> style.slayer.on = on, List.of())));
		groups.put("Health, mana and buffs", List.of(
				new Feature("Health warning", "The edge of the screen glows when your health is low", () -> vignette.on, on -> vignette.on = on, List.of(
						slider("Start below", 10, 90, 5, () -> vignette.below, value -> vignette.below = value, "%.0f%%"),
						new Hue("Color", () -> vignette.color, value -> vignette.color = value),
						new Toggle("Heartbeat", () -> vignette.pulse, on -> vignette.pulse = on))),
				new Feature("Mana forecast", "How many casts your mana is good for", () -> mana.on, on -> mana.on = on, List.of(
						slider("Show at or below", 1, 100, 1, () -> mana.below, value -> mana.below = value, "%.0f casts"),
						new Toggle("Seconds until you run dry", () -> mana.dry, on -> mana.dry = on))),
				new Feature("Buff timers", "Potions, orbs and flares next to the hotbar", () -> buffs.on, on -> buffs.on = on, List.of(
						new Toggle("Potions", () -> buffs.potions, on -> buffs.potions = on),
						slider("Potions with less than", 1, 240, 1, () -> buffs.below, value -> buffs.below = value, "%.0f min"),
						new Toggle("Orbs, lanterns and totems", () -> buffs.orbs, on -> buffs.orbs = on),
						new Toggle("Flares", () -> buffs.flares, on -> buffs.flares = on),
						new Choice("Side of the hotbar", List.of("Left", "Right"), () -> buffs.side, value -> buffs.side = value))),
				new Feature("Cooldown ring", "The held item's ability around your crosshair", () -> ring.on, on -> ring.on = on, List.of(
						slider("Size", 6, 30, 1, () -> ring.size, value -> ring.size = value, "%.0f"),
						new Toggle("Flash when it is ready", () -> ring.ready, on -> ring.ready = on)))));
		return groups;
	}

	private Map<String, List<Feature>> world() {
		Style.Sky sky = style.sky;
		Style.Saver saver = style.saver;
		Map<String, List<Feature>> groups = new LinkedHashMap<>();
		groups.put("Scenery", List.of(
				new Feature("Beautiful SkyBlock", "Your own sky, time of day, fog and block outline", () -> sky.on, on -> sky.on = on, List.of(
						new Toggle("Own sky color", () -> sky.ownColor, on -> sky.ownColor = on),
						new Hue("Sky", () -> sky.color, value -> sky.color = value),
						new Toggle("Own time of day", () -> sky.ownTime, on -> sky.ownTime = on),
						new Slider("Time", 0, 24, 0.25, () -> sky.time, value -> sky.time = value, value -> String.format(Locale.ROOT, "%d:%02d", (int) value, Math.round(value % 1 * 60))),
						new Choice("Fog", List.of("Normal", "None", "Hazy", "Thick"), () -> sky.fog, value -> sky.fog = value),
						new Toggle("Own block outline", () -> sky.outline, on -> sky.outline = on),
						new Hue("Outline", () -> sky.outlineColor, value -> sky.outlineColor = value),
						slider("Outline width", 1, 10, 0.5, () -> sky.outlineWidth, value -> sky.outlineWidth = value, "%.1f")))));
		groups.put("Performance", List.of(
				new Feature("Performance mode", "Hides things while your game runs slowly", () -> saver.on, on -> saver.on = on, List.of(
						slider("Start below", 20, 240, 5, () -> saver.below, value -> saver.below = value, "%.0f FPS"),
						new Toggle("Always, not only when it is slow", () -> saver.always, on -> saver.always = on),
						new Toggle("Hide distant players", () -> saver.players, on -> saver.players = on),
						slider("Players farther than", 4, 64, 2, () -> saver.playerDistance, value -> saver.playerDistance = value, "%.0f blocks"),
						new Toggle("Hide particles", () -> saver.particles, on -> saver.particles = on),
						new Toggle("Hide damage numbers", () -> saver.numbers, on -> saver.numbers = on)))));
		return groups;
	}

	// ---- the overlay

	private List<Map<String, List<Feature>>> overlays() {
		Style.Boxes boxes = style.boxes;
		Map<String, List<Feature>> players = new LinkedHashMap<>();
		players.put("Players", List.of(
				group("Players", "Everyone around you", boxes.players, "players", true, false, List.of(new Toggle("Also SkyBlock's characters", () -> boxes.npcs, on -> boxes.npcs = on)))));
		Map<String, List<Feature>> mobs = new LinkedHashMap<>();
		mobs.put("Mobs", List.of(
				group("Hostile mobs", "Zombies, endermen and all others that attack", boxes.hostile, "hostile", true, false, List.of()),
				group("Passive mobs", "Animals, villagers and other peaceful ones", boxes.passive, "passive", true, false, List.of())));
		mobs.put("Only certain ones", List.of(picked("Chosen mobs", "Single kinds or names, each in its own color", 0)));
		Map<String, List<Feature>> items = new LinkedHashMap<>();
		items.put("Items", List.of(group("Dropped items", "What lies on the ground", boxes.items, "items", false, false, List.of())));
		Map<String, List<Feature>> blocks = new LinkedHashMap<>();
		blocks.put("Blocks", List.of(group("Ores and valuable blocks", "Those switched on below", boxes.blocks, "blocks", false, true, List.of()), picked("Chosen blocks", "Any other block, each in its own color", 1)));
		blocks.put("Which ones", Boxes.ORES.stream().map(ore -> {
			Style.Ore set = Boxes.ore(boxes, ore);
			return new Feature(ore.name(), ore.ids().size() == 1 ? "One block" : ore.ids().size() + " blocks", () -> set.on, on -> set.on = on, List.of(new Rgb("Color", () -> set.color, value -> set.color = value)));
		}).toList());
		Map<String, List<Feature>> settings = new LinkedHashMap<>();
		settings.put("Overlay", List.of(
				new Feature("Overlay", "Everything on these pages at once", () -> boxes.on, on -> boxes.on = on, List.of(new Hotkey(Hotkeys.get("overlay")))),
				new Feature("Through blocks", "Works in your own singleplayer world", () -> boxes.through, on -> boxes.through = on, List.of(new Hotkey(Hotkeys.get("through"))))));
		return List.of(players, mobs, items, blocks, settings);
	}

	private Feature picked(String name, String text, int list) {
		Style.Boxes boxes = style.boxes;
		return new Feature(name, text, () -> list == 0 ? boxes.chosenMobs : boxes.chosenBlocks, on -> {
			if (list == 0) boxes.chosenMobs = on;
			else boxes.chosenBlocks = on;
		}, List.of(
				new Button(() -> (list == 0 ? boxes.entities.size() + boxes.names.size() : boxes.picked.size()) + " ticked", "Choose", () -> BoxesPage.show(list)),
				new Hotkey(Hotkeys.get("box"))));
	}

	/** @param key the hotkey for it @param living whether it has health @param block whether it is no entity */
	private static Feature group(String name, String text, Style.Group group, String key, boolean living, boolean block, List<Option> more) {
		List<Option> options = new ArrayList<>();
		options.add(new Choice("Box", block ? List.of("None", "3D") : List.of("None", "3D", "2D"), () -> group.shape, value -> group.shape = value));
		if (!block) options.add(new Rgb("Color", () -> group.color, value -> group.color = value));
		options.add(slider("Opacity", 0.1, 1, 0.05, () -> group.opacity, value -> group.opacity = value, "%.2f"));
		options.add(slider("Filling", 0, 0.8, 0.02, () -> group.fill, value -> group.fill = value, "%.2f"));
		options.add(slider("Thickness", 1, 8, 0.5, () -> group.width, value -> group.width = value, "%.1f"));
		options.add(slider("Distance", 8, block ? 64 : 128, 4, () -> group.range, value -> group.range = value, "%.0fm"));
		options.add(new Toggle("Name", () -> group.names, on -> group.names = on));
		if (living) options.add(new Toggle("Health", () -> group.health, on -> group.health = on));
		options.add(new Toggle("How far away", () -> group.distance, on -> group.distance = on));
		options.add(new Toggle("Lines to them", () -> group.tracers, on -> group.tracers = on));
		options.addAll(more);
		options.add(new Hotkey(Hotkeys.get(key)));
		return new Feature(name, text, () -> group.on, on -> group.on = on, options);
	}

	// ---- hand and item looks

	private void ownPlace(int choice) {
		String key = Skins.key(held());
		if (key == null) return;
		if (choice == 1) style.hand.own.computeIfAbsent(key, k -> style.hand.all.copy());
		else style.hand.own.remove(key);
	}

	private void resetPlace() {
		String key = Skins.key(held());
		if (key != null && style.hand.own.containsKey(key)) style.hand.own.put(key, new Style.HandPlace());
		else style.hand.all = new Style.HandPlace();
	}

	/** Only moves the picture; the server is not told about a hit. */
	private static void showSwing() {
		LocalPlayer player = Minecraft.getInstance().player;
		if (player == null) return;
		player.swinging = true;
		player.swingTime = -1;
		player.swingingArm = net.minecraft.world.InteractionHand.MAIN_HAND;
	}

	private static void openPictures() {
		try {
			Files.createDirectories(Capes.folder());
			Util.getPlatform().openPath(Capes.folder());
		} catch (IOException e) {
			Astravex.LOGGER.warn("Could not open the folder for pictures", e);
		}
	}

	private static Area wear(Area row) {
		return new Area(row.right() - 114, row.y() + 5, 50, 18);
	}

	private static Area save(Area row) {
		return new Area(row.right() - 60, row.y() + 5, 50, 18);
	}

	private boolean clickOutfit(int index, Area row, double x, double y) {
		if (wear(row).contains(x, y)) {
			sure = -1;
			if (!Outfits.wear(mod.settings(), index)) return false;
			build();
			return true;
		}
		if (!save(row).contains(x, y)) return false;
		if (!Outfits.empty(style, index) && sure != index) {
			sure = index;
			return true;
		}
		sure = -1;
		Outfits.save(mod.settings(), index);
		return true;
	}

	/** A text field that writes through with every letter. */
	private void field(GuiGraphicsExtractor graphics, Option option, Area place, String hint, String text, Consumer<String> set, int mouseX, int mouseY) {
		Input input = fields.computeIfAbsent(option, key -> {
			Input field = new Input(place, hint, null, () -> {
			});
			field.text = text;
			field.inRow = true;
			field.changed = () -> {
				set.accept(field.text);
				changed();
			};
			inputs.add(field);
			return field;
		});
		input.area = place;
		input.draw(graphics, mouseX, mouseY);
	}

	private static String text(String text) {
		return text == null ? "" : text;
	}

	private static ItemStack skinTarget() {
		LocalPlayer player = Minecraft.getInstance().player;
		if (player == null) return ItemStack.EMPTY;
		return player.getItemBySlot(switch (skinSlot) {
			case 1 -> EquipmentSlot.HEAD;
			case 2 -> EquipmentSlot.CHEST;
			case 3 -> EquipmentSlot.LEGS;
			case 4 -> EquipmentSlot.FEET;
			default -> EquipmentSlot.MAINHAND;
		});
	}

	private Style.Skin skin(boolean create) {
		String key = Skins.key(skinTarget());
		if (key == null) return new Style.Skin();
		return create ? style.skins.items.computeIfAbsent(key, k -> new Style.Skin()) : style.skins.items.getOrDefault(key, new Style.Skin());
	}

	private void editSkin(Consumer<Style.Skin> change) {
		change.accept(skin(true));
	}

	private void chooseSkin(int slot) {
		skinSlot = slot;
		clearFields();
	}

	private void skinItem(String text) {
		Catalog.Item item = text.strip().length() < 3 ? null : mod.catalog.byName(text.strip());
		if (item == null && text.strip().length() >= 3) item = mod.catalog.search(text.strip(), 1).stream().findFirst().orElse(null);
		String id = item == null ? null : item.id();
		editSkin(skin -> skin.item = id);
	}

	private void resetSkin() {
		String key = Skins.key(skinTarget());
		if (key != null) style.skins.items.remove(key);
		clearFields();
	}

	// ---- the page

	private void clearFields() {
		fields.clear();
		inputs.clear();
	}

	private void refresh() {
		rows.clear();
		clearFields();
		features.get(shownTab()).forEach((group, list) -> {
			for (Feature feature : list) {
				rows.add(new Row(feature == list.getFirst() ? group : null, feature, null));
				if (feature.name.equals(opened)) feature.options.forEach(option -> rows.add(new Row(null, feature, option)));
			}
		});
	}

	@Override
	String section(int index) {
		return rows.get(index).group;
	}

	/** The texts name the keys. */
	@Override
	void rebound() {
		build();
	}

	private void changed() {
		Ui.theme(style.theme);
		mod.changed();
	}

	@Override
	String title() {
		return overlay ? "Overlay" : "Customize";
	}

	@Override
	String subtitle() {
		if (!overlay) return "Click a feature for its options. Only you see any of this";
		if (!style.boxes.on) return "Switched off right now, see Settings";
		return Boxes.through() ? "Marks what is around you, also through blocks" : "Marks what you can see around you";
	}

	@Override
	int rowHeight() {
		return 28;
	}

	@Override
	int rowCount() {
		return rows.size();
	}

	@Override
	String emptyText() {
		return "";
	}

	@Override
	int toolbar() {
		return 26;
	}

	private Area tabs() {
		return new Area(area.x(), toolbarY(), area.width() - 6, 20);
	}

	private Area editButton() {
		return new Area(area.right() - 152, area.y() - 2, 70, 17);
	}

	private Area liveButton() {
		return new Area(area.right() - 76, area.y() - 2, 70, 17);
	}

	@Override
	void drawHeading(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
		long now = Util.getMillis();
		seconds = Math.min(0.1, (now - lastFrame) / 1000.0);
		lastFrame = now;
		tabs(graphics, tabs(), names(), shownTab(), mouseX, mouseY);
		if (!overlay) button(graphics, editButton(), "Edit screen", false, mouseX, mouseY);
		button(graphics, liveButton(), live ? "Full view" : "Live view", !live, mouseX, mouseY);
		// Fields that are scrolled away can't be clicked.
		for (Input input : fields.values()) input.area = new Area(-1, -1, 0, 0);
	}

	@Override
	boolean clickHeading(double x, double y) {
		if (!overlay && editButton().contains(x, y)) {
			Minecraft client = Minecraft.getInstance();
			client.gui.setScreen(new EditScreen(mod, client.gui.screen()));
			return true;
		}
		if (liveButton().contains(x, y)) {
			live = !live;
			Minecraft client = Minecraft.getInstance();
			if (client.gui.screen() instanceof MainScreen screen) screen.layout();
			return true;
		}
		int chosen = tabAt(tabs(), names().size(), x, y);
		if (chosen < 0) return false;
		choose(overlay, chosen);
		toTop();
		refresh();
		return true;
	}

	private double knob(Object owner, boolean on) {
		double value = Ui.approach(knobs.getOrDefault(owner, on ? 1.0 : 0.0), on ? 1 : 0, seconds, 16);
		knobs.put(owner, value);
		return value;
	}

	private static String name(Option any) {
		return switch (any) {
			case Slider option -> option.name;
			case Choice option -> option.name;
			case Toggle option -> option.name;
			case Hue option -> option.name;
			case Rgb option -> option.name;
			case Words option -> option.name;
			case Button option -> option.name.get();
			case Outfit ignored -> "";
			case Hotkey ignored -> "";
		};
	}

	/** Words people may type that are in none of the texts. */
	private static String more(String feature) {
		return switch (feature) {
			case "Performance mode" -> "fps lag boost";
			case "Slot lock" -> "favorite protect";
			case "Beautiful SkyBlock" -> "weather night day";
			case "Item in hand" -> "viewmodel";
			case "Item inspect" -> "valorant knife xenohunter animation";
			case "Enchantment glint" -> "shiny";
			case "Quick wheel" -> "warps shortcuts";
			case "Item history" -> "lost log";
			case "Loan book" -> "lend borrow";
			case "Order watch" -> "undercut undercuts";
			case "Clean chat" -> "compact filter spam timestamps copy";
			case "Big callouts" -> "title boss alerts";
			case "Name style" -> "gradient nametag";
			case "Fitting room" -> "preview wardrobe";
			case "Chest value" -> "croesus dungeon";
			default -> "";
		};
	}

	/** All features and options for the search. */
	List<SearchPage.Found> find() {
		List<SearchPage.Found> found = new ArrayList<>();
		for (int i = 0; i < features.size(); i++) {
			int in = i;
			features.get(i).forEach((group, list) -> list.forEach(feature -> {
				found.add(new SearchPage.Found("Features", overlay ? Icon.OVERLAY : Icon.CUSTOMIZE, feature.name, feature.text, names().get(in) + " " + group + " " + (overlay ? "esp highlight boxes tracers " : "") + more(feature.name), feature.get, () -> {
					feature.set.accept(!feature.get.getAsBoolean());
					changed();
				}, () -> open(in, feature, ""), null, 0));
				for (Option option : feature.options) {
					// Keys are in the settings; outfits and buttons only have names that change.
					if (option instanceof Hotkey || option instanceof Outfit || option instanceof Button) continue;
					found.add(SearchPage.Found.of("Options", overlay ? Icon.OVERLAY : Icon.CUSTOMIZE, name(option), feature.name + "  ·  " + names().get(in), "", () -> open(in, feature, name(option))));
				}
			}));
		}
		return found;
	}

	private void open(int tab, Feature feature, String option) {
		choose(overlay, tab);
		opened = feature.options.isEmpty() ? "" : feature.name;
		wanted = option;
		wantedIn = feature.name;
		SearchPage.go(overlay ? MainScreen.Part.OVERLAY : MainScreen.Part.CUSTOMIZE, "");
	}

	private static Area control(Area row) {
		int width = Math.min(210, row.width() * 11 / 20);
		return new Area(row.right() - 10 - width, row.y() + 5, width, 18);
	}

	private static Area bar(Area row) {
		Area control = control(row);
		return new Area(control.x(), control.y(), control.width() - 44, control.height());
	}

	private static Area strip(Area row) {
		Area control = control(row);
		return new Area(control.x() + 24, control.y(), control.width() - 24, control.height());
	}

	/** One of the three bars of a color. */
	private static Area part(Area row, int part) {
		Area strip = strip(row);
		int width = (strip.width() - 12) / 3;
		return new Area(strip.x() + part * (width + 6), strip.y(), width, strip.height());
	}

	@Override
	void drawRow(GuiGraphicsExtractor graphics, int index, Area row, boolean hovered, int mouseX, int mouseY) {
		Row data = rows.get(index);
		if (data.option == null) {
			Feature feature = data.feature;
			boolean open = feature.name.equals(opened);
			Ui.surface(graphics, row.x(), row.y(), row.width(), row.height(), hovered);
			if (open) Ui.border(graphics, row.x(), row.y(), row.width(), row.height(), 5, Ui.alpha(Ui.ACCENT, 0x90));
			words(graphics, row, row.x() + 10, row.right() - 54, feature.name, feature.text);
			if (!feature.options.isEmpty()) {
				graphics.pose().pushMatrix();
				graphics.pose().translate(row.right() - 41, row.y() + 14);
				graphics.pose().rotate((float) (knob(feature.name + ">", open) * Math.PI));
				Ui.icon(graphics, Icon.CHEVRON, -4, -4, 8, hovered ? Ui.TEXT : Ui.FAINT);
				graphics.pose().popMatrix();
			}
			Ui.toggle(graphics, row.right() - 26, row.y() + 10, knob(feature.name, feature.get.getAsBoolean()));
			return;
		}
		Area inner = new Area(row.x() + 12, row.y(), row.width() - 12, row.height());
		// A line ties the options to their feature.
		graphics.fill(row.x() + 4, row.y() - 4, row.x() + 5, row.bottom(), Ui.alpha(Ui.ACCENT, 0x70));
		Area control = control(inner);
		int middle = inner.y() + 11;
		String name = name(data.option);
		int right = data.option instanceof Toggle ? inner.right() - 36 : data.option instanceof Button ? inner.right() - 70 : control.x() - 6;
		Ui.text(graphics, Type.BODY, Ui.trim(Type.BODY, name, right - inner.x()), inner.x(), middle, data.feature.get.getAsBoolean() ? Ui.TEXT : Ui.FAINT);
		switch (data.option) {
			case Slider option -> {
				Area bar = bar(inner);
				double value = option.get.getAsDouble();
				double position = Math.clamp((value - option.min) / (option.max - option.min), 0, 1);
				int y = bar.y() + bar.height() / 2;
				int knob = bar.x() + (int) Math.round(position * bar.width());
				Ui.bar(graphics, bar.x(), y - 1, bar.width(), 3, position);
				Ui.round(graphics, knob - 4, y - 4, 8, 8, 4, dragged == option || bar.contains(mouseX, mouseY) ? 0xFFFFFFFF : 0xFFD9E6E4);
				Ui.right(graphics, Type.SMALL, option.show.apply(value), control.right(), middle, Ui.ACCENT_TEXT);
			}
			case Choice option -> {
				if (fits(option, control)) {
					tabs(graphics, control, option.names, option.get.getAsInt(), mouseX, mouseY);
				} else {
					button(graphics, new Area(control.x(), control.y(), 18, 18), "<", false, mouseX, mouseY);
					button(graphics, new Area(control.right() - 18, control.y(), 18, 18), ">", false, mouseX, mouseY);
					Ui.center(graphics, Type.BODY, option.names.get(option.get.getAsInt()), control.x() + control.width() / 2, middle, Ui.ACCENT_TEXT);
				}
			}
			case Toggle option -> Ui.toggle(graphics, inner.right() - 26, inner.y() + 10, knob(data.feature.name + "/" + option.name, option.get.getAsBoolean()));
			case Hue option -> {
				int color = option.get.getAsInt();
				float[] hsb = Color.RGBtoHSB(color >> 16 & 0xFF, color >> 8 & 0xFF, color & 0xFF, null);
				Ui.round(graphics, control.x(), control.y(), 18, 18, 5, 0xFF000000 | color);
				Ui.border(graphics, control.x(), control.y(), 18, 18, 5, 0x50FFFFFF);
				Area strip = strip(inner);
				for (int i = 0; i < 6; i++) {
					int from = strip.x() + strip.width() * i / 6;
					int to = strip.x() + strip.width() * (i + 1) / 6;
					Ui.gradient(graphics, from, strip.y() + 1, to - from, 6, 0xFF000000 | Color.HSBtoRGB(i / 6f, 0.85f, 1), 0xFF000000 | Color.HSBtoRGB((i + 1) / 6f, 0.85f, 1));
				}
				int half = strip.width() / 2;
				int full = 0xFF000000 | Color.HSBtoRGB(hsb[0], 1, 1);
				Ui.gradient(graphics, strip.x(), strip.y() + 11, half, 6, 0xFF000000, full);
				Ui.gradient(graphics, strip.x() + half, strip.y() + 11, strip.width() - half, 6, full, 0xFFFFFFFF);
				mark(graphics, strip.x() + Math.round(hsb[0] * strip.width()), strip.y() - 1);
				mark(graphics, strip.x() + (int) Math.round(shade(hsb) * strip.width()), strip.y() + 9);
			}
			case Rgb option -> {
				int color = option.get.getAsInt();
				boolean over = new Area(control.x(), control.y(), 18, 18).contains(mouseX, mouseY);
				Ui.round(graphics, control.x(), control.y(), 18, 18, 5, 0xFF000000 | color);
				Ui.border(graphics, control.x(), control.y(), 18, 18, 5, over ? 0xFFFFFFFF : 0x50FFFFFF);
				if (over) tooltip = List.of(Ui.Line.of(Type.BODY, String.format("#%06X", color), Ui.TEXT), Ui.Line.of(Type.SMALL, "Click for the next color", Ui.MUTED));
				for (int i = 0; i < 3; i++) {
					Area part = part(inner, i);
					int shift = 16 - i * 8;
					int value = color >> shift & 0xFF;
					Ui.text(graphics, Type.SMALL, List.of("R", "G", "B").get(i), part.x(), part.y() + 1, Ui.MUTED);
					Ui.right(graphics, Type.SMALL, String.valueOf(value), part.right(), part.y() + 1, Ui.TEXT);
					// From none to all of this part, together with the others as they are.
					Ui.gradient(graphics, part.x(), part.y() + 11, part.width(), 6, 0xFF000000 | color & ~(0xFF << shift), 0xFF000000 | color | 0xFF << shift);
					mark(graphics, part.x() + Math.round(value / 255f * part.width()), part.y() + 9);
				}
			}
			case Words option -> field(graphics, option, control, option.hint, option.get.get(), option.set, mouseX, mouseY);
			case Outfit option -> {
				Style.Outfit outfit = Outfits.get(style, option.index);
				field(graphics, option, new Area(inner.x(), inner.y() + 5, wear(inner).x() - inner.x() - 6, 18), "Outfit " + (option.index + 1), outfit.name, value -> outfit.name = value, mouseX, mouseY);
				boolean empty = Outfits.empty(style, option.index);
				if (!empty) button(graphics, wear(inner), "Wear", true, mouseX, mouseY);
				button(graphics, save(inner), sure == option.index ? "Replace?" : "Save", false, mouseX, mouseY);
			}
			case Hotkey option -> hotkey(graphics, inner, "Hotkey", option.key, mouseX, mouseY);
			case Button option -> button(graphics, new Area(inner.right() - 60, control.y(), 50, 18), option.label, false, mouseX, mouseY);
		}
	}

	/** Small screens have no room for all words next to each other. */
	private static boolean fits(Choice option, Area control) {
		int room = control.width() / option.names.size() - 4;
		return option.names.stream().allMatch(name -> Ui.width(Type.BODY, name) <= room);
	}

	private static void mark(GuiGraphicsExtractor graphics, int x, int y) {
		Ui.round(graphics, x - 2, y, 4, 10, 2, 0xFF101014);
		Ui.round(graphics, x - 1, y + 1, 2, 8, 1, 0xFFFFFFFF);
	}

	/** 0 is black, a half the pure color, 1 white. */
	private static double shade(float[] hsb) {
		return hsb[2] < 0.995f ? hsb[2] / 2 : 1 - hsb[1] / 2;
	}

	static int shaded(float hue, double shade) {
		return (shade <= 0.5 ? Color.HSBtoRGB(hue, 1, (float) (shade * 2)) : Color.HSBtoRGB(hue, (float) (2 - shade * 2), 1)) & 0xFFFFFF;
	}

	@Override
	boolean clickRow(int index, Area row, double x, double y) {
		Row data = rows.get(index);
		if (data.option == null) {
			Feature feature = data.feature;
			if (x > row.right() - 32 || feature.options.isEmpty()) {
				feature.set.accept(!feature.get.getAsBoolean());
				changed();
			} else {
				opened = feature.name.equals(opened) ? "" : feature.name;
				refresh();
			}
			return true;
		}
		Area inner = new Area(row.x() + 12, row.y(), row.width() - 12, row.height());
		switch (data.option) {
			case Slider option -> {
				Area bar = bar(inner);
				if (x < bar.x() - 5 || x > bar.right() + 5) return false;
				start(option, inner, x);
			}
			case Hue option -> {
				Area strip = strip(inner);
				if (x < strip.x() - 3 || x > strip.right() + 3) return false;
				draggedShade = y > strip.y() + 9;
				start(option, inner, x);
			}
			case Rgb option -> {
				Area control = control(inner);
				if (new Area(control.x(), control.y(), 18, 18).contains(x, y)) {
					option.set.accept(Boxes.COLORS.get((Boxes.COLORS.indexOf(option.get.getAsInt()) + 1) % Boxes.COLORS.size()));
				} else {
					int found = -1;
					for (int i = 0; i < 3; i++) if (x >= part(inner, i).x() - 3 && x <= part(inner, i).right() + 3) found = i;
					if (found < 0) return false;
					draggedPart = found;
					start(option, inner, x);
				}
			}
			case Choice option -> {
				Area control = control(inner);
				int count = option.names.size();
				int chosen = fits(option, control) ? tabAt(control, count, x, y) : !control.contains(x, y) ? -1
						: Math.floorMod(option.get.getAsInt() + (x < control.x() + control.width() / 2 ? -1 : 1), count);
				if (chosen < 0) return false;
				option.set.accept(chosen);
			}
			case Toggle option -> option.set.accept(!option.get.getAsBoolean());
			case Button option -> {
				if (x < inner.right() - 60) return false;
				option.run.run();
			}
			case Outfit option -> {
				if (!clickOutfit(option.index, inner, x, y)) return false;
			}
			case Hotkey option -> {
				return clickHotkey(inner, option.key, x, y);
			}
			case Words ignored -> {
				return false;
			}
		}
		changed();
		return true;
	}

	private void start(Option option, Area row, double x) {
		dragged = option;
		draggedRow = row;
		drag(x);
	}

	@Override
	boolean drag(double x) {
		if (dragged instanceof Slider option) {
			Area bar = bar(draggedRow);
			double value = option.min + Math.clamp((x - bar.x()) / bar.width(), 0, 1) * (option.max - option.min);
			option.set.accept((float) Math.clamp(Math.round(value / option.step) * option.step, option.min, option.max));
		} else if (dragged instanceof Hue option) {
			Area strip = strip(draggedRow);
			double position = Math.clamp((x - strip.x()) / strip.width(), 0, 1);
			int color = option.get.getAsInt();
			float[] hsb = Color.RGBtoHSB(color >> 16 & 0xFF, color >> 8 & 0xFF, color & 0xFF, null);
			if (draggedShade) {
				// At the very ends the color itself would be forgotten.
				option.set.accept(shaded(hsb[0], Math.clamp(position, 0.03, 0.98)));
			} else {
				float hue = (float) Math.min(position, 0.999);
				boolean gray = hsb[1] < 0.1f || hsb[2] < 0.05f;
				option.set.accept((gray ? Color.HSBtoRGB(hue, 0.8f, 1) : Color.HSBtoRGB(hue, hsb[1], hsb[2])) & 0xFFFFFF);
			}
		} else if (dragged instanceof Rgb option) {
			Area part = part(draggedRow, draggedPart);
			int value = (int) Math.round(Math.clamp((x - part.x()) / (double) part.width(), 0, 1) * 255);
			int shift = 16 - draggedPart * 8;
			option.set.accept(option.get.getAsInt() & ~(0xFF << shift) | value << shift);
		} else {
			return false;
		}
		changed();
		return true;
	}

	@Override
	void release() {
		dragged = null;
	}
}
