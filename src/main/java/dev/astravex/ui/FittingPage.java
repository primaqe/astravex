package dev.astravex.ui;

import com.mojang.authlib.GameProfile;
import dev.astravex.Astravex;
import dev.astravex.PlayerSize;
import dev.astravex.game.Catalog;
import dev.astravex.game.Look;
import dev.astravex.game.Text;
import dev.astravex.ui.Ui.Icon;
import dev.astravex.ui.Ui.Type;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.player.RemotePlayer;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.core.component.DataComponents;
import net.minecraft.util.Util;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.DyedItemColor;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.stream.Stream;

/** Try things on before buying them: armor, dyes and helmet skins on a doll that turns. */
final class FittingPage extends Page {
	private static final List<String> TABS = List.of("Armor", "Dyes", "Skins");
	private static final List<String> KINDS = List.of("HELMET", "CHESTPLATE", "LEGGINGS", "BOOTS");
	private static final EquipmentSlot[] SLOTS = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
	private static final String[] LEATHER = {"minecraft:leather_helmet", "minecraft:leather_chestplate", "minecraft:leather_leggings", "minecraft:leather_boots"};

	/** What the doll has on; stays while the game runs. Null shows what the player wears. */
	private static final String[] ARMOR = new String[4];
	private static final String[] DYES = new String[4];
	private static String skin;
	private static int tab;
	/** The piece a dye goes on, or -1 for all. */
	private static int piece = -1;

	private record Row(String id, String name, String text, Look look, int color) {
	}

	private final Astravex mod;
	private final Area preview;
	private final Input search;
	private List<Row> found = List.of();
	private RemotePlayer doll;
	private double angle = 20;
	private double grabbed = Double.NaN;
	private double from;
	private boolean turning = true;
	private long last = Util.getMillis();

	FittingPage(Area area, Astravex mod) {
		super(new Area(area.x(), area.y(), area.width() - previewWidth(area), area.height()));
		this.mod = mod;
		int width = previewWidth(area);
		preview = new Area(area.right() - width, area.y() + 10, width - 10, area.height() - 20);
		search = new Input(new Area(this.area.x(), toolbarY() + 25, this.area.width(), LINE), "Search", Icon.SEARCH, this::search);
		inputs.add(search);
		focus(search);
		search();
	}

	private static int previewWidth(Area area) {
		return Math.min(190, area.width() * 2 / 5);
	}

	// ---- the lists

	private int slot(String id) {
		return mod.upgrades.items.containsKey(id) ? KINDS.indexOf(mod.upgrades.items.get(id).c()) : -1;
	}

	private void search() {
		String query = search.text.toLowerCase(Locale.ROOT).strip();
		String[] words = query.split("\\s+");
		found = switch (tab) {
			case 0 -> (query.isEmpty() ? mod.catalog.items().stream() : mod.catalog.search(query, 400).stream()).filter(item -> slot(item.id()) >= 0)
					.sorted(query.isEmpty() ? java.util.Comparator.comparingDouble((Catalog.Item item) -> worth(item.id())).reversed() : (a, b) -> 0).limit(120)
					.map(item -> new Row(item.id(), item.name(), price(item.id()), item.look(), item.color())).toList();
			case 1 -> mod.upgrades.dyes.keySet().stream().map(id -> new Row(id, dye(id), (mod.upgrades.dyes.get(id).length > 1 ? "Changes its color  ·  " : "") + price(id), null, dyeColor(id)))
					.filter(row -> Catalog.matches(row.name, words)).sorted(java.util.Comparator.comparing(Row::name)).toList();
			default -> mod.upgrades.skins.entrySet().stream().map(entry -> new Row(entry.getKey(), entry.getValue().get(0), entry.getValue().get(2) + "  ·  " + price(entry.getKey()), head(entry.getValue().get(1)), Ui.GOLD))
					.filter(row -> Catalog.matches(row.name + " " + row.text, words)).sorted(java.util.Comparator.comparing(Row::name)).toList();
		};
		toTop();
	}

	private String dye(String id) {
		return Text.title(id.replaceFirst("^DYE_", "")) + " Dye";
	}

	private static Look head(String texture) {
		return new Look("minecraft:player_head", null, texture, -1, false);
	}

	private double cost(String id) {
		return id == null ? 0 : mod.planner.price(id);
	}

	private double worth(String id) {
		double cost = cost(id);
		return Double.isNaN(cost) ? -1 : cost;
	}

	private String price(String id) {
		double cost = cost(id);
		return Double.isNaN(cost) ? "Not for sale right now" : Text.coins(cost) + " coins";
	}

	/** Dyes that change run through their colors. */
	private int dyeColor(String id) {
		int[] colors = mod.upgrades.dyes.get(id);
		if (colors == null || colors.length == 0) return 0xFFFFFF;
		double at = Util.getMillis() % (colors.length * 700L) / 700.0;
		return Ui.mix(0xFF000000 | colors[(int) at % colors.length], 0xFF000000 | colors[((int) at + 1) % colors.length], at % 1) & 0xFFFFFF;
	}

	// ---- the doll

	private ItemStack stack(LocalPlayer player, int slot) {
		if (slot == 0 && skin != null) return head(mod.upgrades.skins.get(skin).get(1)).stack();
		Catalog.Item item = ARMOR[slot] == null ? null : mod.catalog.byId(ARMOR[slot]);
		ItemStack stack = item == null ? player.getItemBySlot(SLOTS[slot]) : item.look().stack();
		if (DYES[slot] == null) return stack;
		ItemStack dyed = stack.has(DataComponents.DYED_COLOR) ? stack.copy() : new Look(LEATHER[slot], null, null, 0, false).stack().copy();
		dyed.set(DataComponents.DYED_COLOR, new DyedItemColor(dyeColor(DYES[slot])));
		return dyed;
	}

	/** Helmets that are heads keep their picture, so SkyBlock doesn't let them be dyed. */
	private boolean dyeable(int slot) {
		if (slot > 0) return true;
		LocalPlayer player = Minecraft.getInstance().player;
		Catalog.Item item = ARMOR[0] == null ? null : mod.catalog.byId(ARMOR[0]);
		return skin == null && !(item != null ? item.look().stack() : player == null ? ItemStack.EMPTY : player.getItemBySlot(EquipmentSlot.HEAD)).is(net.minecraft.world.item.Items.PLAYER_HEAD);
	}

	private void drawDoll(GuiGraphicsExtractor graphics, Area room) {
		Minecraft client = Minecraft.getInstance();
		LocalPlayer player = client.player;
		if (player == null || client.level == null) return;
		if (doll == null || doll.level() != client.level) {
			GameProfile profile = player.getGameProfile();
			doll = new RemotePlayer(client.level, profile);
			// With the same number the player's size, cape and hat are on the doll as well. It is never put into the world.
			doll.setId(player.getId());
		}
		for (int i = 0; i < 4; i++) doll.setItemSlot(SLOTS[i], stack(player, i));
		EntityRenderer<? super RemotePlayer, ?> renderer = client.getEntityRenderDispatcher().getRenderer(doll);
		EntityRenderState state = renderer.createRenderState(doll, 1);
		state.lightCoords = 0xF000F0;
		state.shadowPieces.clear();
		state.outlineColor = 0;
		state.nameTag = null;
		state.ageInTicks = Util.getMillis() / 50f % 100_000;
		if (state instanceof LivingEntityRenderState living) {
			living.bodyRot = (float) (180 + angle);
			living.yRot = 0;
			living.xRot = 0;
			living.scale = 1;
		}
		float height = 1.8f * PlayerSize.y();
		float wide = Math.max(PlayerSize.x(), PlayerSize.z());
		float size = Math.min(room.height() / (height * 1.25f), room.width() / Math.max(1.3f, wide * 1.3f));
		Quaternionf up = new Quaternionf().rotateZ((float) Math.PI).rotateX((float) Math.toRadians(-6));
		graphics.entity(state, size, new Vector3f(0, height / 2, 0), up, null, room.x(), room.y(), room.right(), room.bottom());
	}

	private Area chip(int index) {
		int gap = (preview.width() - 4 * 24) / 5;
		return new Area(preview.x() + gap + index * (24 + gap), preview.bottom() - 48, 24, 24);
	}

	private Area doll() {
		return new Area(preview.x() + 2, preview.y() + 4, preview.width() - 4, preview.height() - 56);
	}

	private boolean something() {
		return skin != null || Stream.concat(Arrays.stream(ARMOR), Arrays.stream(DYES)).anyMatch(java.util.Objects::nonNull);
	}

	private Area reset() {
		return new Area(area.right() - 50, area.y() - 2, 44, 17);
	}

	private Area tabs() {
		return new Area(area.x(), toolbarY(), area.width(), 20);
	}

	@Override
	String title() {
		return "Fitting room";
	}

	@Override
	String subtitle() {
		return tab == 1 ? piece < 0 ? "Click a dye for the whole armor, or first a piece under the picture" : (dyeable(piece) ? "Click a dye for the " + KINDS.get(piece).toLowerCase(Locale.ROOT) : "Helmets that are heads can't be dyed") : "Click something to try it on, drag the picture to turn it";
	}

	@Override
	int toolbar() {
		return 25 + LINE + 8;
	}

	@Override
	int rowHeight() {
		return 26;
	}

	@Override
	int rowCount() {
		return found.size();
	}

	@Override
	String emptyText() {
		return "Nothing with that name";
	}

	@Override
	void drawHeading(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
		if (something()) button(graphics, reset(), "Reset", false, mouseX, mouseY);
		tabs(graphics, tabs(), TABS, tab, mouseX, mouseY);
		Ui.surface(graphics, preview.x(), preview.y(), preview.width(), preview.height(), false);
		Ui.glow(graphics, preview.x() + preview.width() / 2, preview.y() + preview.height() / 2 - 20, Math.min(preview.width() / 2, 80), Ui.alpha(Ui.ACCENT, 0x40));
		long now = Util.getMillis();
		if (turning && Double.isNaN(grabbed)) angle = (angle + Math.min(100, now - last) * 0.025) % 360;
		last = now;
		drawDoll(graphics, doll());
		LocalPlayer player = Minecraft.getInstance().player;
		if (player == null) return;
		for (int i = 0; i < 4; i++) {
			Area chip = chip(i);
			if (tab == 1 && (piece == i || piece < 0)) Ui.tinted(graphics, chip.x(), chip.y(), 24, 24, Ui.ACCENT, chip.contains(mouseX, mouseY));
			else Ui.surface(graphics, chip.x(), chip.y(), 24, 24, chip.contains(mouseX, mouseY));
			graphics.fakeItem(stack(player, i), chip.x() + 4, chip.y() + 4);
		}
		double cost = cost(skin);
		boolean unknown = Double.isNaN(cost);
		cost = unknown ? 0 : cost;
		for (int i = 0; i < 4; i++) {
			for (String id : new String[]{ARMOR[i], DYES[i]}) {
				double one = cost(id);
				if (Double.isNaN(one)) unknown = true;
				else cost += one;
			}
		}
		String text = !something() ? "What you wear now" : (unknown ? "At least " : "Together ") + Text.coins(cost) + " coins";
		Ui.center(graphics, Type.SMALL, text, preview.x() + preview.width() / 2, preview.bottom() - 14, something() ? Ui.GOLD : Ui.MUTED);
	}

	@Override
	boolean clickHeading(double x, double y) {
		if (something() && reset().contains(x, y)) {
			Arrays.fill(ARMOR, null);
			Arrays.fill(DYES, null);
			skin = null;
			return true;
		}
		int clicked = tabAt(tabs(), TABS.size(), x, y);
		if (clicked >= 0) {
			tab = clicked;
			search.set("");
			focus(search);
			return true;
		}
		for (int i = 0; i < 4; i++) {
			if (!chip(i).contains(x, y)) continue;
			if (tab == 1) piece = piece == i ? -1 : i;
			else {
				// Takes off what was tried on.
				ARMOR[i] = null;
				DYES[i] = null;
				if (i == 0) skin = null;
			}
			return true;
		}
		if (!doll().contains(x, y)) return false;
		grabbed = x;
		from = angle;
		turning = false;
		return true;
	}

	@Override
	boolean drag(double x) {
		if (Double.isNaN(grabbed)) return false;
		angle = from + (x - grabbed) * 1.6;
		return true;
	}

	@Override
	void release() {
		grabbed = Double.NaN;
	}

	private static Area whole(Area row) {
		return new Area(row.right() - 64, row.y() + 4, 58, 18);
	}

	private boolean worn(String id) {
		return switch (tab) {
			case 0 -> Arrays.asList(ARMOR).contains(id);
			case 1 -> piece < 0 ? java.util.stream.IntStream.range(0, 4).filter(this::dyeable).allMatch(i -> id.equals(DYES[i])) : id.equals(DYES[piece]);
			default -> id.equals(skin);
		};
	}

	/** The pieces that belong to this one. */
	private List<String> set(String id) {
		String start = id.replaceFirst("_(HELMET|HAT|HOOD|CAP|MASK|CHESTPLATE|TUNIC|JACKET|SHIRT|LEGGINGS|TROUSERS|PANTS|BOOTS|SHOES|SANDALS|GALOSHES|SLIPPERS|OXFORDS)$", "");
		if (start.equals(id)) return List.of();
		List<String> set = new ArrayList<>();
		for (String other : mod.upgrades.items.keySet()) {
			if (other.startsWith(start + "_") && other.indexOf('_', start.length() + 1) < 0 && slot(other) >= 0 && mod.catalog.byId(other) != null) set.add(other);
		}
		return set.size() > 1 ? set : List.of();
	}

	private void wear(String id) {
		int slot = slot(id);
		ARMOR[slot] = id;
		DYES[slot] = null;
		if (slot == 0) skin = null;
	}

	@Override
	void drawRow(GuiGraphicsExtractor graphics, int index, Area row, boolean hovered, int mouseX, int mouseY) {
		Row data = found.get(index);
		boolean worn = worn(data.id);
		Ui.surface(graphics, row.x(), row.y(), row.width(), row.height(), hovered);
		if (worn) Ui.border(graphics, row.x(), row.y(), row.width(), row.height(), 5, Ui.alpha(Ui.ACCENT, 0xB0));
		boolean set = hovered && tab == 0 && !set(data.id).isEmpty();
		if (tab == 1) {
			Ui.round(graphics, row.x() + 5, row.y() + 5, 16, 16, 5, 0xFF000000 | dyeColor(data.id));
			Ui.border(graphics, row.x() + 5, row.y() + 5, 16, 16, 5, 0x50FFFFFF);
		} else {
			item(graphics, data.look, data.color, row.x() + 4, row.y() + 3);
		}
		words(graphics, row, row.x() + 31, set ? whole(row).x() - 5 : row.right() - (worn ? 22 : 8), data.name, data.text);
		if (set) button(graphics, whole(row), "Whole set", true, mouseX, mouseY);
		else if (worn) Ui.icon(graphics, Icon.CHECK, row.right() - 17, row.y() + 9, 8, Ui.ACCENT_TEXT);
	}

	@Override
	boolean clickRow(int index, Area row, double x, double y) {
		String id = found.get(index).id;
		boolean worn = worn(id);
		switch (tab) {
			case 0 -> {
				List<String> set = set(id);
				if (!set.isEmpty() && whole(row).contains(x, y)) set.forEach(this::wear);
				else if (worn) ARMOR[slot(id)] = null;
				else wear(id);
			}
			case 1 -> {
				for (int i = 0; i < 4; i++) {
					if ((piece < 0 || piece == i) && dyeable(i)) DYES[i] = worn ? null : id;
				}
			}
			default -> {
				skin = worn ? null : id;
				DYES[0] = null;
			}
		}
		return true;
	}

	@Override
	void enter() {
		if (!found.isEmpty()) clickRow(0, new Area(0, 0, 0, 0), -1, -1);
	}
}
