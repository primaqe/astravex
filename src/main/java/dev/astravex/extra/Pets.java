package dev.astravex.extra;

import dev.astravex.Astravex;
import dev.astravex.Style;
import dev.astravex.feature.ItemIndex;
import dev.astravex.game.Text;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.entity.state.ArmorStandRenderState;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Finds the player's own pet. It is a head on an invisible armor stand, or a real animal for a few of them, with a name tag close by.
 * The tag only says "[Lv100] Golden Dragon", so whose pet it is shows by its name and by who it stays with.
 */
public final class Pets {
	private static final Pattern TAG = Pattern.compile("\\[Lvl? ?\\d+]\\s*(?:(\\w{2,16})'s )?(.+)");
	/** Mobs have a level too, but also health. */
	private static final Pattern HEALTH = Pattern.compile(".*(?:❤|\\d[\\d.,]*[kKmMbB]?/\\d).*");
	private static final Set<String> ANIMALS = Set.of("horse", "skeleton horse", "armadillo", "pig");
	private static final double FAR = 16;

	/** How far away each tag has been on average: the own pet always comes back. */
	private static final Map<Integer, Double> DISTANCES = new HashMap<>();
	private static int name = -1;
	private static int body = -1;
	private static int color = 0xFFFFFF;
	private static String storedName = "";
	private static int storedTime;
	private static int checks;

	private Pets() {
	}

	/** @param self the player's name @return the pet a name tag belongs to, or null if it is a mob or somebody else's */
	static String pet(String tag, String self) {
		Matcher matcher = TAG.matcher(tag.strip());
		if (!matcher.matches() || HEALTH.matcher(tag).matches()) return null;
		if (matcher.group(1) != null && !matcher.group(1).equals(self)) return null;
		String pet = plain(matcher.group(2));
		return pet.isEmpty() ? null : pet;
	}

	private static String plain(String text) {
		return text.replaceAll("[^\\p{ASCII}]", "").strip();
	}

	/** @param known what the player list or the chat say is out, null if they don't */
	static boolean same(String pet, String known) {
		return known == null || known.isEmpty() || pet.equalsIgnoreCase(plain(known));
	}

	public static boolean found() {
		return body != -1;
	}

	static void tick(Minecraft client, Astravex mod, Style style) {
		name = -1;
		body = -1;
		if (!style.pet.on && !style.buddy.on || mod == null || !mod.skyBlock.on()) {
			DISTANCES.clear();
			return;
		}
		checks++;
		String known = mod.skyBlock.pet();
		if ("".equals(known)) Buddy.gone();
		Entity tag = tag(client, known);
		if (tag != null) {
			name = tag.getId();
			color = Extras.lastColor(tag.getCustomName());
			Entity found = body(client, tag);
			if (found != null) body = found.getId();
			ItemStack head = found == null ? ItemStack.EMPTY : picture(found);
			if (!head.isEmpty()) {
				Buddy.seen(head);
				return;
			}
		}
		// Hidden pets and animals have no head to show, but the Pets menu has a picture of them.
		if (known != null && !known.isEmpty()) stored(mod, known);
	}

	private static Entity tag(Minecraft client, String known) {
		String self = client.player.getGameProfile().name();
		Entity best = null;
		double nearest = Double.POSITIVE_INFINITY;
		Map<Integer, Double> now = new HashMap<>();
		for (Entity entity : client.level.entitiesForRendering()) {
			Component text = entity instanceof Player ? null : entity.getCustomName();
			if (text == null) continue;
			double distance = entity.distanceTo(client.player);
			String pet = distance > FAR ? null : pet(Text.plain(text), self);
			if (pet == null || !same(pet, known)) continue;
			double average = DISTANCES.getOrDefault(entity.getId(), distance) * 0.9 + distance * 0.1;
			now.put(entity.getId(), average);
			if (average >= nearest) continue;
			nearest = average;
			best = entity;
		}
		DISTANCES.clear();
		DISTANCES.putAll(now);
		return best;
	}

	private static ItemStack picture(Entity entity) {
		if (entity instanceof Display.ItemDisplay display) return display.getItemStack();
		if (!(entity instanceof ArmorStand stand)) return ItemStack.EMPTY;
		ItemStack head = stand.getItemBySlot(EquipmentSlot.HEAD);
		return head.isEmpty() ? stand.getMainHandItem() : head;
	}

	private static Entity body(Minecraft client, Entity tag) {
		if (!picture(tag).isEmpty() || !(tag instanceof ArmorStand) && tag instanceof LivingEntity) return tag;
		boolean animal = ANIMALS.contains(plain(Text.plain(tag.getCustomName())).replaceFirst("^\\[.*?]\\s*", "").toLowerCase(Locale.ROOT));
		Entity best = null;
		double nearest = 4;
		for (Entity entity : client.level.entitiesForRendering()) {
			if (entity == tag || entity instanceof Player) continue;
			boolean fits = animal && entity instanceof LivingEntity && !(entity instanceof ArmorStand) || entity.getCustomName() == null && !picture(entity).isEmpty();
			if (!fits) continue;
			double distance = entity.distanceToSqr(tag);
			if (distance >= nearest) continue;
			nearest = distance;
			best = entity;
		}
		return best;
	}

	private static void stored(Astravex mod, String known) {
		// The menu may have been opened since.
		if (known.equals(storedName) && checks - storedTime < 8) return;
		storedName = known;
		storedTime = checks;
		String wanted = plain(known);
		for (Map.Entry<String, ItemIndex.Place> place : mod.profile().places.entrySet()) {
			if (!place.getKey().startsWith("pets:")) continue;
			for (ItemIndex.Entry entry : place.getValue().entries) {
				if (entry.look() == null || !plain(entry.name()).replaceFirst("^\\[Lvl \\d+] (?:\\[.*?] )?", "").equalsIgnoreCase(wanted)) continue;
				Buddy.seen(entry.look().stack());
				return;
			}
		}
	}

	static boolean hidden(Entity entity) {
		Style.Pet pet = Extras.style().pet;
		return pet.on && pet.hide && (entity.getId() == body || entity.getId() == name);
	}

	/** Called for everything that is about to be drawn. */
	public static void dress(Entity entity, EntityRenderState state) {
		Style.Pet pet = Extras.style().pet;
		boolean own = pet.on && entity.getId() == body;
		((SizedPet) state).astravex$size(own ? pet.size : 1);
		((SizedPet) state).astravex$headOnly(own && state instanceof ArmorStandRenderState);
		if (own && pet.glow) state.outlineColor = 0xFF000000 | color;
	}

	/** @return the height a pet grows around: of a head that is all one sees */
	public static float middle(EntityRenderState state) {
		return state instanceof ArmorStandRenderState stand ? stand.isSmall ? 0.8f : 1.65f : 0;
	}
}
