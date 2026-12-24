package dev.astravex.extra;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.astravex.Astravex;
import dev.astravex.PlayerSize;
import dev.astravex.Style;
import dev.astravex.feature.GearLab;
import dev.astravex.game.Text;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

import java.awt.Color;
import java.util.function.Consumer;

/** What the hooks into the game ask: how to draw hands, pets, sky and so on. */
public final class Extras {
	private static Astravex mod;
	private static Style style = new Style();
	private static Consumer<Component> actionBar = text -> {
	};

	private static boolean saving;
	private static int slowSeconds;
	private static int fastSeconds;
	private static int ticks;

	private Extras() {
	}

	public static void use(Astravex mod) {
		Extras.mod = mod;
		style = mod.settings().style;
	}

	public static void onActionBar(Consumer<Component> listener) {
		actionBar = listener;
	}

	/** Called for all text above the hotbar, however the server sent it. */
	public static void actionBar(Component text) {
		actionBar.accept(text);
	}

	public static Astravex mod() {
		return mod;
	}

	public static Style style() {
		return style;
	}

	public static void tick(Minecraft client) {
		ticks++;
		if (client.level == null || client.player == null) return;
		if (ticks % 5 == 0) Pets.tick(client, mod, style);
		if (ticks % 20 == 0) watchSpeed(client.getFps());
		if (ticks % 10 == 0 && mod != null && ArmorMatch.tick(client.player, style, dev.astravex.ui.MainScreen.ownTheme())) mod.changed();
		Emotes.tick(client, client.player);
		if (!client.isPaused()) Auras.tick(client.player, style.trail);
	}

	// ---- hand

	/** @return where this item is held; the weapon's own place wins */
	public static Style.HandPlace place(ItemStack stack) {
		String key = Skins.key(stack);
		Style.HandPlace own = key == null ? null : style.hand.own.get(key);
		return own == null ? style.hand.all : own;
	}

	public static void moveHand(InteractionHand hand, ItemStack stack, PoseStack pose) {
		if (hand != InteractionHand.MAIN_HAND) return;
		Inspect.frame(stack);
		if (stack.isEmpty()) return;
		Inspect.move(pose);
		if (!style.hand.on) return;
		Style.HandPlace place = place(stack);
		pose.translate(place.x, place.y, place.z);
	}

	public static void turnHand(InteractionHand hand, ItemStack stack, PoseStack pose) {
		if (hand != InteractionHand.MAIN_HAND) return;
		Inspect.turn(pose);
		if (!style.hand.on) return;
		Style.HandPlace place = place(stack);
		pose.mulPose(Axis.XP.rotationDegrees(place.turnX));
		pose.mulPose(Axis.YP.rotationDegrees(place.turnY));
		pose.mulPose(Axis.ZP.rotationDegrees(place.turnZ));
		pose.scale(place.size, place.size, place.size);
	}

	public static final int SWING_SMOOTH = 1;
	public static final int SWING_FLAT = 2;
	public static final int SWING_NONE = 3;

	public static float swing(float progress) {
		if (!style.swing.on) return progress;
		return switch (style.swing.kind) {
			case SWING_SMOOTH -> progress * progress * (3 - 2 * progress);
			case SWING_NONE -> 0;
			default -> progress;
		};
	}

	public static boolean flatSwing() {
		return style.swing.on && style.swing.kind == SWING_FLAT;
	}

	public static boolean steadyHand() {
		return style.swing.on && style.swing.steady;
	}

	public static int swingTicks(int normal) {
		return style.swing.on ? Math.max(1, Math.round(normal / style.swing.speed)) : normal;
	}

	// ---- camera

	public static float cameraDistance(float normal) {
		if (!style.view.on) return normal;
		return normal * style.view.distance * (style.view.follow ? Math.max(0.4f, PlayerSize.y()) : 1);
	}

	/** @return how much higher the camera looks from, so that it still sees the head of a giant */
	public static double cameraLift(double eyeHeight) {
		return style.view.on && style.view.follow ? eyeHeight * (PlayerSize.y() - 1) : 0;
	}

	// ---- colors

	public static int rainbow(double offset) {
		return Color.HSBtoRGB((float) (System.currentTimeMillis() % 4000 / 4000.0 + offset), 0.6f, 1) & 0xFFFFFF;
	}

	// ---- pet

	static int lastColor(Component text) {
		int[] color = {0xFFFFFF};
		text.visit((part, string) -> {
			if (part.getColor() != null && !string.isBlank()) color[0] = part.getColor().getValue();
			int code = string.lastIndexOf('§');
			if (code >= 0 && code + 1 < string.length()) {
				net.minecraft.ChatFormatting format = net.minecraft.ChatFormatting.getByCode(string.charAt(code + 1));
				if (format != null && net.minecraft.network.chat.TextColor.fromLegacyFormat(format) != null) color[0] = net.minecraft.network.chat.TextColor.fromLegacyFormat(format).getValue();
			}
			return java.util.Optional.empty();
		}, net.minecraft.network.chat.Style.EMPTY);
		return color[0];
	}

	/** Pictures of the player in menus go without it. */
	public static boolean ownName() {
		return NameTags.aboveHead() && !Minecraft.getInstance().options.getCameraType().isFirstPerson() && dev.astravex.ui.MainScreen.showsWorld();
	}

	// ---- damage numbers

	public static Component nameTag(Entity entity, Component name) {
		if (name != null && NameTags.aboveHead() && PlayerSize.isSelf(entity.getId())) return NameTags.head(name);
		if (!style.damage.on || name == null || !(entity instanceof ArmorStand) || mod == null || !mod.skyBlock.on()) return name;
		GearLab.Hit hit = GearLab.parse(Text.plain(name), 0);
		if (hit == null) return name;
		String number = style.damage.shorten ? Text.coins(hit.damage()) : Text.count((long) hit.damage());
		int color = hit.crit() ? style.damage.crit : style.damage.normal;
		return Component.literal(hit.crit() ? "✧" + number + "✧" : number).withStyle(text -> text.withColor(color).withBold(hit.crit()));
	}

	// ---- speed

	private static void watchSpeed(int fps) {
		slowSeconds = fps < style.saver.below ? slowSeconds + 1 : 0;
		// Only stop with some room, or it would switch on and off all the time.
		fastSeconds = fps > style.saver.below * 1.3 ? fastSeconds + 1 : 0;
		if (slowSeconds >= 3) saving = true;
		if (fastSeconds >= 8) saving = false;
	}

	public static boolean saving() {
		return style.saver.on && (style.saver.always || saving);
	}

	public static boolean hidden(Entity entity) {
		if (Pets.hidden(entity)) return true;
		if (!saving()) return false;
		Player self = Minecraft.getInstance().player;
		if (entity instanceof Player && entity != self && style.saver.players) {
			// Real players have random ids; those of NPCs and mobs are made up by the server.
			return self != null && entity.getUUID().version() == 4 && entity.distanceToSqr(self) > Mth.square(style.saver.playerDistance);
		}
		return style.saver.numbers && entity instanceof ArmorStand stand && stand.getCustomName() != null && GearLab.parse(Text.plain(stand.getCustomName()), 0) != null;
	}

	public static boolean hideParticles() {
		return style.saver.particles && saving();
	}

	// ---- sky

	/** @return ticks of the wanted time of day, or -1 */
	public static long time() {
		return style.sky.on && style.sky.ownTime ? (long) (style.sky.time * 1000 + 18000) % 24000 : -1;
	}

	/** Brightness follows the original, so that nights stay dark. */
	public static Vec3 skyColor(double red, double green, double blue) {
		double light = Math.clamp(Math.max(red, Math.max(green, blue)) * 1.1, 0.08, 1);
		int color = style.sky.color;
		return new Vec3((color >> 16 & 0xFF) / 255.0 * light, (color >> 8 & 0xFF) / 255.0 * light, (color & 0xFF) / 255.0 * light);
	}

	public static boolean ownSky() {
		return style.sky.on && style.sky.ownColor;
	}
}
