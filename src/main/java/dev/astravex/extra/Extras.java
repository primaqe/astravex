package dev.astravex.extra;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.astravex.Astravex;
import dev.astravex.PlayerSize;
import dev.astravex.Style;
import dev.astravex.feature.GearLab;
import dev.astravex.game.Text;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

import java.awt.Color;
import java.util.function.Consumer;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** What the hooks into the game ask: how to draw hands, pets, sky and so on. */
public final class Extras {
	private static final Pattern PET = Pattern.compile("\\[Lvl? ?\\d+].*?(\\w{2,16})'s .+");
	private static Astravex mod;
	private static Style style = new Style();
	private static Consumer<Component> actionBar = text -> {
	};

	private static int petName = -1;
	private static int petBody = -1;
	private static int petColor = 0xFFFFFF;

	private static boolean inspecting;
	private static double inspected;
	private static double inspectAngle;
	private static long inspectTime;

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
		if (ticks % 5 == 0) findPet(client);
		if (ticks % 20 == 0) watchSpeed(client.getFps());
		if (ticks % 10 == 0 && mod != null && ArmorMatch.tick(client.player, style, dev.astravex.ui.MainScreen.ownTheme())) mod.changed();
		Emotes.tick(client, client.player);
		if (style.trail.on && !client.isPaused()) trail(client.level, client.player);
	}

	// ---- hand

	/** @return where this item is held; the weapon's own place wins */
	public static Style.HandPlace place(ItemStack stack) {
		String key = Skins.key(stack);
		Style.HandPlace own = key == null ? null : style.hand.own.get(key);
		return own == null ? style.hand.all : own;
	}

	/** The held item comes to the middle and turns for as long as the key is held. */
	public static void inspecting(boolean wanted) {
		wanted &= style.inspect.on;
		if (wanted && !inspecting && inspected < 0.05) inspectAngle = 0;
		inspecting = wanted;
	}

	/** Moves on once per frame. */
	private static void inspectFrame() {
		long now = System.nanoTime();
		double seconds = Math.min(0.1, (now - inspectTime) / 1e9);
		inspectTime = now;
		inspected += ((inspecting ? 1 : 0) - inspected) * (1 - Math.exp(-seconds * 11));
		if (inspecting) inspectAngle = (inspectAngle + seconds * 70 * style.inspect.speed) % 360;
	}

	public static void moveHand(InteractionHand hand, ItemStack stack, PoseStack pose) {
		if (hand == InteractionHand.MAIN_HAND) {
			inspectFrame();
			if (inspected > 0.002 && !stack.isEmpty()) pose.translate(-0.42 * inspected, 0.2 * inspected, -0.25 * inspected);
		}
		if (!style.hand.on || hand != InteractionHand.MAIN_HAND || stack.isEmpty()) return;
		Style.HandPlace place = place(stack);
		pose.translate(place.x, place.y, place.z);
	}

	public static void turnHand(InteractionHand hand, ItemStack stack, PoseStack pose) {
		if (hand == InteractionHand.MAIN_HAND && inspected > 0.002) {
			// Letting go turns it back the short way.
			double angle = inspectAngle > 180 && !inspecting ? inspectAngle - 360 : inspectAngle;
			pose.mulPose(Axis.YP.rotationDegrees((float) (angle * inspected)));
			float size = (float) (1 + (style.inspect.size - 1) * inspected);
			pose.scale(size, size, size);
		}
		if (!style.hand.on || hand != InteractionHand.MAIN_HAND) return;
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

	// ---- trail

	public static int rainbow(double offset) {
		return Color.HSBtoRGB((float) (System.currentTimeMillis() % 4000 / 4000.0 + offset), 0.6f, 1) & 0xFFFFFF;
	}

	private static void trail(ClientLevel level, LocalPlayer player) {
		Style.Trail trail = style.trail;
		double height = player.getBbHeight() * PlayerSize.y();
		double wide = Math.max(0.35, Math.max(PlayerSize.x(), PlayerSize.z()) * 0.55);
		boolean first = Minecraft.getInstance().options.getCameraType().isFirstPerson();
		double turn = ticks * 0.28;
		switch (trail.kind) {
			case 0 -> {
				if (player.position().distanceToSqr(player.xo, player.yo, player.zo) < 0.001) return;
				for (int i = 0; i < 3; i++) dust(level, trail, player.getX() + spread(player, wide), player.getY() + 0.1 + player.getRandom().nextDouble() * height * 0.5, player.getZ() + spread(player, wide), i / 3.0);
			}
			case 1 -> {
				// A halo above the own eyes would only be in the way.
				if (first) return;
				for (int i = 0; i < 5; i++) circle(level, trail, player, wide, height + 0.35, turn + i * Math.PI * 2 / 5, i / 5.0);
			}
			case 2 -> {
				if (first) return;
				for (int i = 0; i < 2; i++) circle(level, trail, player, wide + 0.25, height * (0.5 + 0.45 * Math.sin(ticks * 0.07)), turn + i * Math.PI, i / 2.0);
			}
			default -> {
				for (int i = 0; i < 4; i++) circle(level, trail, player, wide + 0.35, 0.08, turn * 0.6 + i * Math.PI / 2, i / 4.0);
			}
		}
	}

	private static double spread(LocalPlayer player, double wide) {
		return (player.getRandom().nextDouble() - 0.5) * wide;
	}

	private static void circle(ClientLevel level, Style.Trail trail, LocalPlayer player, double radius, double y, double angle, double hue) {
		dust(level, trail, player.getX() + Math.cos(angle) * radius, player.getY() + y, player.getZ() + Math.sin(angle) * radius, hue);
	}

	private static void dust(ClientLevel level, Style.Trail trail, double x, double y, double z, double hue) {
		level.addParticle(new DustParticleOptions(trail.rainbow ? rainbow(hue) : trail.color, trail.size), x, y, z, 0, 0, 0);
	}

	// ---- pet

	/** The pet is an invisible armor stand with a head on, next to another one that carries the name. */
	private static void findPet(Minecraft client) {
		petName = -1;
		petBody = -1;
		if (!style.pet.on && !style.buddy.on || mod == null || !mod.skyBlock.on()) return;
		if ("".equals(mod.skyBlock.pet())) Buddy.gone();
		ArmorStand name = null;
		for (Entity entity : client.level.entitiesForRendering()) {
			if (!(entity instanceof ArmorStand stand) || stand.getCustomName() == null) continue;
			Matcher matcher = PET.matcher(Text.plain(stand.getCustomName()));
			if (matcher.matches() && matcher.group(1).equals(client.player.getGameProfile().name())) name = stand;
		}
		if (name == null) return;
		petName = name.getId();
		petColor = lastColor(name.getCustomName());
		double nearest = 4;
		for (Entity entity : client.level.entitiesForRendering()) {
			if (!(entity instanceof ArmorStand stand) || stand.getCustomName() != null || stand.getItemBySlot(EquipmentSlot.HEAD).isEmpty()) continue;
			double distance = stand.distanceToSqr(name);
			if (distance >= nearest) continue;
			nearest = distance;
			petBody = stand.getId();
			Buddy.seen(stand.getItemBySlot(EquipmentSlot.HEAD));
		}
	}

	private static int lastColor(Component text) {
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

	public static float petSize(Entity entity) {
		return style.pet.on && entity.getId() == petBody ? style.pet.size : 1;
	}

	/** @return an outline color, 0 for none */
	public static int petGlow(Entity entity) {
		return style.pet.on && style.pet.glow && entity.getId() == petBody ? 0xFF000000 | petColor : 0;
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
		if (style.pet.on && style.pet.hide && (entity.getId() == petBody || entity.getId() == petName)) return true;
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
