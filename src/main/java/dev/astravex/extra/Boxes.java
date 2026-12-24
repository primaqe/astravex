package dev.astravex.extra;

import dev.astravex.Astravex;
import dev.astravex.Style;
import dev.astravex.game.Text;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gizmos.GizmoProperties;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.gizmos.TextGizmo;
import net.minecraft.world.entity.Avatar;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Finds what the overlay marks and draws what belongs into the world: boxes and lines. Frames and words are drawn on the
 * screen by OverlayHud. On a server only what the player can see is marked; in the player's own world also what is behind blocks.
 */
public final class Boxes {
	public static final List<Integer> COLORS = List.of(0x5EEAD4, 0xFF6B6B, 0xFFC46B, 0xFFF06B, 0x7DFF8A, 0x6BB5FF, 0xC48BFF, 0xFFFFFF);
	/** More would only slow the game down. */
	private static final int MOST = 800;
	private static final long SCAN_NANOS = 1_200_000;

	/** Blocks that belong together. */
	public record Ore(String name, int color, List<String> ids) {
	}

	public static final List<Ore> ORES = List.of(
			new Ore("Diamond", 0x5EEAD4, List.of("diamond_ore", "deepslate_diamond_ore")),
			new Ore("Emerald", 0x3CE87A, List.of("emerald_ore", "deepslate_emerald_ore")),
			new Ore("Gold", 0xFFD84A, List.of("gold_ore", "deepslate_gold_ore", "nether_gold_ore")),
			new Ore("Iron", 0xE0B79A, List.of("iron_ore", "deepslate_iron_ore")),
			new Ore("Coal", 0x8A8A96, List.of("coal_ore", "deepslate_coal_ore")),
			new Ore("Redstone", 0xFF4A4A, List.of("redstone_ore", "deepslate_redstone_ore")),
			new Ore("Lapis", 0x4A78FF, List.of("lapis_ore", "deepslate_lapis_ore")),
			new Ore("Ancient debris", 0xC07A5A, List.of("ancient_debris")),
			new Ore("Valuable blocks", 0xFFFFFF, List.of("diamond_block", "emerald_block", "gold_block", "iron_block", "coal_block", "redstone_block", "lapis_block", "netherite_block",
					"raw_gold_block", "raw_iron_block")));

	/** @param name what stands above it @param seen whether the player can see it */
	public record Target(Entity entity, Style.Group group, int color, String name, boolean seen) {
	}

	/** Only so many entities at once, the closest ones. */
	private static final int MOST_ENTITIES = 250;
	/** Lines and words of blocks, the closest ones. */
	private static final int MOST_LABELS = 40;
	private static List<Target> targets = List.of();
	/** Whose own name tag is replaced by the overlay's. */
	private static final Set<Integer> NAMED = new HashSet<>();
	private static final Map<Integer, Boolean> SEEN = new HashMap<>();
	/** Set after an error, so that it can't come back every frame. */
	private static boolean broken;
	private static long nanos;

	private record Mark(BlockPos at, Block block, int color) {
	}

	/** Which of the ticked blocks are in each part of the world, 16 blocks wide. */
	private static final Map<BlockPos, long[]> FOUND = new HashMap<>();
	private static Map<Block, Integer> blocks = Map.of();
	private static Map<EntityType<?>, Integer> types = Map.of();
	private static List<Mark> marks = List.of();
	/** The parts of the world around the player, the closest first. */
	private static List<BlockPos> around = List.of();
	private static int aroundRadius = -1;
	private static int next;
	private static int ticks;
	private static ClientLevel level;
	private static boolean scannedThrough;

	private Boxes() {
	}

	/** @param own whether the world runs on the player's computer @param shared whether others can join it */
	static boolean through(boolean wanted, boolean own, boolean shared) {
		return wanted && own && !shared;
	}

	/** Whether walls don't hide the boxes. */
	public static boolean through() {
		Minecraft client = Minecraft.getInstance();
		boolean own = client.hasSingleplayerServer();
		return through(Extras.style().boxes.through, own, own && client.getSingleplayerServer().isPublished());
	}

	// ---- the ticks

	/** @return whether it is ticked now */
	public static boolean toggle(Map<String, Integer> ticked, String key) {
		if (ticked.remove(key) != null) return false;
		ticked.put(key, COLORS.get(ticked.size() % COLORS.size()));
		return true;
	}

	/** One of the hotkeys. @return what to tell the player */
	public static String press(String key) {
		Style.Boxes style = Extras.style().boxes;
		if (key.equals("overlay")) return "Overlay: " + word(style.on = !style.on);
		if (key.equals("through")) {
			style.through = !style.through;
			return "Through blocks: " + word(style.through) + (style.through && !through() ? " (only works in your own world)" : "");
		}
		Style.Group group = switch (key) {
			case "players" -> style.players;
			case "hostile" -> style.hostile;
			case "passive" -> style.passive;
			case "items" -> style.items;
			default -> style.blocks;
		};
		group.on = !group.on;
		String name = switch (key) {
			case "hostile", "passive" -> key + " mobs";
			case "items" -> "dropped items";
			case "blocks" -> "ores and blocks";
			default -> key;
		};
		return "Overlay, " + name + ": " + word(group.on) + (style.on ? "" : " (the overlay itself is off)");
	}

	private static String word(boolean on) {
		return on ? "on" : "off";
	}

	public static void nextColor(Map<String, Integer> ticked, String key) {
		ticked.computeIfPresent(key, (id, color) -> COLORS.get((COLORS.indexOf(color) + 1) % COLORS.size()));
	}

	/** Ticks what the player looks at, or takes its tick away. @return what happened, or null if there is nothing */
	public static String look() {
		Minecraft client = Minecraft.getInstance();
		LocalPlayer player = client.player;
		Style.Boxes style = Extras.style().boxes;
		if (player == null || client.level == null) return null;
		double reach = 32;
		Vec3 eye = player.getEyePosition();
		HitResult hit = player.pick(reach, 1, false);
		Vec3 end = hit.getType() == HitResult.Type.MISS ? eye.add(player.getLookAngle().scale(reach)) : hit.getLocation();
		Entity closest = null;
		double best = Double.MAX_VALUE;
		for (Entity entity : client.level.entitiesForRendering()) {
			if (entity == player || entity.isInvisibleTo(player)) continue;
			Vec3 at = entity.getBoundingBox().inflate(0.1).clip(eye, end).orElse(null);
			if (at == null || at.distanceToSqr(eye) >= best) continue;
			best = at.distanceToSqr(eye);
			closest = entity;
		}
		if (closest != null) {
			boolean on = toggle(style.entities, id(closest.getType()));
			return closest.getType().getDescription().getString() + (on ? ": boxes on" : ": boxes off");
		}
		if (hit.getType() != HitResult.Type.BLOCK) return null;
		Block block = client.level.getBlockState(((BlockHitResult) hit).getBlockPos()).getBlock();
		boolean on = toggle(style.picked, id(block));
		return block.getName().getString() + (on ? ": boxes on" : ": boxes off");
	}

	public static String id(EntityType<?> type) {
		return BuiltInRegistries.ENTITY_TYPE.getKey(type).toString();
	}

	public static String id(Block block) {
		return BuiltInRegistries.BLOCK.getKey(block).toString();
	}

	// ---- looking for them

	/** The settings of an ore, made when they are first needed. */
	public static Style.Ore ore(Style.Boxes style, Ore ore) {
		return style.ores.computeIfAbsent(ore.name, name -> {
			Style.Ore fresh = new Style.Ore();
			fresh.color = ore.color;
			return fresh;
		});
	}

	private static void clear() {
		FOUND.clear();
		SEEN.clear();
		NAMED.clear();
		marks = List.of();
		targets = List.of();
	}

	/** One mistake in here must not end the game. */
	private static void failed(RuntimeException error) {
		broken = true;
		clear();
		Astravex.LOGGER.error("The overlay stops until the next start", error);
	}

	public static void tick(Minecraft client) {
		if (broken) return;
		long start = System.nanoTime();
		try {
			find(client);
		} catch (RuntimeException error) {
			failed(error);
		}
		nanos += System.nanoTime() - start;
	}

	private static void find(Minecraft client) {
		Style.Boxes style = Extras.style().boxes;
		if (client.level != level) {
			level = client.level;
			clear();
		}
		if (!style.on || level == null || client.player == null) {
			clear();
			return;
		}
		ticks++;
		findEntities(client.player, style);
		if (ticks % 5 == 0) readBlocks(style);
		if (blocks.isEmpty()) {
			FOUND.clear();
			marks = List.of();
			return;
		}
		BlockPos middle = new BlockPos(client.player.getBlockX() >> 4, client.player.getBlockY() >> 4, client.player.getBlockZ() >> 4);
		int radius = (int) Math.ceil(style.blocks.range / 16);
		if (radius != aroundRadius) around(radius);
		boolean through = through();
		long start = System.nanoTime();
		for (int i = 0; i < around.size() && System.nanoTime() - start < SCAN_NANOS; i++) {
			next = (next + 1) % around.size();
			scan(middle.offset(around.get(next)), through);
		}
		if (ticks % 5 == 0) collect(client.player, middle, style.blocks.range);
	}

	/** What the player has ticked goes before the ores. */
	static Map<String, Integer> colors(Style.Boxes style) {
		Map<String, Integer> wanted = new HashMap<>();
		if (style.blocks.on) {
			for (Ore ore : ORES) {
				Style.Ore set = ore(style, ore);
				if (set.on) ore.ids.forEach(id -> wanted.put("minecraft:" + id, set.color));
			}
		}
		if (style.chosenBlocks) wanted.putAll(style.picked);
		return wanted;
	}

	// ---- entities

	private static void findEntities(LocalPlayer player, Style.Boxes style) {
		Set<EntityType<?>> known = new HashSet<>();
		types = new HashMap<>();
		boolean through = through();
		Vec3 eye = player.getEyePosition();
		List<Target> found = new ArrayList<>();
		Set<Entity> taken = new HashSet<>();
		boolean groups = style.players.on || style.hostile.on || style.passive.on || style.items.on;
		if (groups || style.chosenMobs && !(style.entities.isEmpty() && style.names.isEmpty())) {
			for (Entity entity : level.entitiesForRendering()) {
				if (entity == player || entity.isRemoved()) continue;
				if (style.chosenMobs && !style.entities.isEmpty() && known.add(entity.getType())) {
					Integer color = style.entities.get(id(entity.getType()));
					if (color != null) types.put(entity.getType(), color);
				}
				Target target = target(entity, style);
				if (target == null || target.entity == player || target.entity.distanceToSqr(eye) > target.group.range * target.group.range || !through && hidden(target.entity, player)) continue;
				// A name on a stand above a mob says more than the mob itself.
				if (taken.add(target.entity)) found.add(target);
				else if (target.entity != entity) found.replaceAll(one -> one.entity == target.entity ? target : one);
			}
		}
		found.sort(Comparator.comparingDouble(target -> target.entity.distanceToSqr(eye)));
		if (found.size() > MOST_ENTITIES) found.subList(MOST_ENTITIES, found.size()).clear();
		NAMED.clear();
		Map<Integer, Boolean> before = new HashMap<>(SEEN);
		SEEN.clear();
		List<Target> result = new ArrayList<>(found.size());
		for (Target target : found) {
			int id = target.entity.getId();
			boolean seen = through;
			if (!through) {
				Boolean last = before.get(id);
				// Looking takes a little time, so everyone is only looked for every third tick.
				seen = last == null || (id + ticks) % 3 == 0 ? sees(player, eye, target.entity) : last;
				SEEN.put(id, seen);
			}
			if (seen && target.group.names) NAMED.add(id);
			result.add(new Target(target.entity, target.group, target.color, target.name, seen));
		}
		targets = result;
	}

	/** @return the settings for this kind of entity, or null if it belongs to none */
	private static Style.Group group(Entity entity, Style.Boxes style) {
		if (entity instanceof Player player) return style.npcs || player.getUUID().version() != 2 ? style.players : null;
		if (entity instanceof Avatar) return style.npcs ? style.players : null;
		if (entity instanceof ItemEntity) return style.items;
		if (entity instanceof Enemy) return style.hostile;
		return entity instanceof Mob ? style.passive : null;
	}

	private static Target target(Entity entity, Style.Boxes style) {
		if (style.chosenMobs && !style.names.isEmpty()) {
			Integer color = named(style.names, Text.plain(entity.getName()));
			if (color != null) {
				// SkyBlock writes the names of its mobs on a stand above them.
				Entity body = entity instanceof ArmorStand ? below(entity) : entity;
				if (body == null) return null;
				Style.Group group = group(body, style);
				return new Target(body, group == null ? style.passive : group, color, Text.plain(entity.getName()), false);
			}
		}
		Style.Group group = group(entity, style);
		Integer color = types.get(entity.getType());
		if (color == null && (group == null || !group.on)) return null;
		return new Target(entity, group == null ? style.passive : group, color == null ? group.color : color, name(entity), false);
	}

	private static String name(Entity entity) {
		if (!(entity instanceof ItemEntity item)) return Text.plain(entity.getDisplayName());
		int count = item.getItem().getCount();
		return (count > 1 ? count + "x " : "") + Text.plain(item.getItem().getHoverName());
	}

	/** Whether nothing stands between the eye and at least one part of it. */
	private static boolean sees(LocalPlayer player, Vec3 eye, Entity entity) {
		double height = entity.getBbHeight();
		for (double part : new double[]{0.85, 0.5, 0.1}) {
			Vec3 at = entity.position().add(0, height * part, 0);
			if (level.clip(new ClipContext(eye, at, ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, player)).getType() == HitResult.Type.MISS) return true;
		}
		return false;
	}

	/** What the overlay marks right now. */
	public static List<Target> targets() {
		return broken ? List.of() : targets;
	}

	/** Whether the overlay writes this name, so the game doesn't have to. */
	public static boolean named(int id) {
		return NAMED.contains(id);
	}

	/** For the tests: the time it has taken so far. */
	public static long nanos() {
		return nanos;
	}

	private static void readBlocks(Style.Boxes style) {
		Map<Block, Integer> now = new HashMap<>();
		Map<String, Integer> wanted = colors(style);
		if (!wanted.isEmpty()) {
			for (Block block : BuiltInRegistries.BLOCK) {
				Integer color = wanted.get(id(block));
				if (color != null) now.put(block, color);
			}
		}
		boolean through = through();
		if (!now.keySet().equals(blocks.keySet()) || through != scannedThrough) {
			FOUND.clear();
			marks = List.of();
			next = -1;
		}
		scannedThrough = through;
		blocks = now;
	}

	private static void around(int radius) {
		aroundRadius = radius;
		List<BlockPos> all = new ArrayList<>();
		for (int x = -radius; x <= radius; x++) {
			for (int y = -radius; y <= radius; y++) {
				for (int z = -radius; z <= radius; z++) all.add(new BlockPos(x, y, z));
			}
		}
		all.sort(Comparator.comparingDouble(at -> at.distSqr(BlockPos.ZERO)));
		around = all;
		next = -1;
	}

	private static void scan(BlockPos part, boolean through) {
		LevelChunkSection section = section(part);
		if (section == null || section.hasOnlyAir() || !section.maybeHas(state -> blocks.containsKey(state.getBlock()))) {
			FOUND.remove(part);
			return;
		}
		long[] found = new long[4096];
		int count = 0;
		for (int i = 0; i < 4096; i++) {
			int x = i & 15;
			int y = i >> 8;
			int z = i >> 4 & 15;
			if (!blocks.containsKey(section.getBlockState(x, y, z).getBlock())) continue;
			BlockPos at = new BlockPos((part.getX() << 4) + x, (part.getY() << 4) + y, (part.getZ() << 4) + z);
			if (through || open(at)) found[count++] = at.asLong();
		}
		if (count == 0) FOUND.remove(part);
		else FOUND.put(part, Arrays.copyOf(found, count));
	}

	private static LevelChunkSection section(BlockPos part) {
		if (part.getY() < level.getMinSectionY() || part.getY() > level.getMaxSectionY()) return null;
		ChunkAccess chunk = level.getChunkSource().getChunk(part.getX(), part.getZ(), ChunkStatus.FULL, false);
		return chunk == null ? null : chunk.getSection(level.getSectionIndexFromSectionY(part.getY()));
	}

	/** Whether at least one side is not covered. */
	private static boolean open(BlockPos at) {
		for (Direction side : Direction.values()) {
			if (!level.getBlockState(at.relative(side)).isSolidRender()) return true;
		}
		return false;
	}

	/** Chooses the closest ones. */
	private static void collect(LocalPlayer player, BlockPos middle, float range) {
		int radius = aroundRadius + 1;
		FOUND.keySet().removeIf(part -> Math.abs(part.getX() - middle.getX()) > radius || Math.abs(part.getY() - middle.getY()) > radius || Math.abs(part.getZ() - middle.getZ()) > radius);
		Vec3 eye = player.getEyePosition();
		List<BlockPos> close = new ArrayList<>();
		for (BlockPos offset : around) {
			long[] found = FOUND.get(middle.offset(offset));
			if (found == null) continue;
			for (long one : found) {
				BlockPos at = BlockPos.of(one);
				if (at.distToCenterSqr(eye) <= range * range) close.add(at);
			}
			if (close.size() > MOST * 6) break;
		}
		close.sort(Comparator.comparingDouble(at -> at.distToCenterSqr(eye)));
		List<Mark> result = new ArrayList<>();
		for (BlockPos at : close.subList(0, Math.min(MOST, close.size()))) {
			Block block = level.getBlockState(at).getBlock();
			Integer color = blocks.get(block);
			if (color != null) result.add(new Mark(at, block, color));
		}
		marks = result;
	}

	/** For the tests: how many blocks have a box. */
	public static int count() {
		return marks.size();
	}

	// ---- drawing

	/** Call once per frame while the world is prepared for drawing. */
	public static void draw(Camera camera) {
		Minecraft client = Minecraft.getInstance();
		Style.Boxes style = Extras.style().boxes;
		if (broken || !style.on || level == null || client.level != level || client.player == null) return;
		long start = System.nanoTime();
		try {
			boolean through = through();
			Vec3 eye = camera.position();
			// The lines begin at the crosshair.
			Vec3 crosshair = eye.add(new Vec3(camera.forwardVector()));
			drawBlocks(style.blocks, through, eye, crosshair);
			float part = client.getDeltaTracker().getGameTimeDeltaPartialTick(true);
			for (Target target : targets) {
				if (!target.seen || target.entity.isRemoved()) continue;
				AABB box = box(target.entity, part);
				Style.Group group = target.group;
				if (group.shape == 1) onTop(Gizmos.cuboid(box, look(group, target.color)), through);
				// On a server a line must not point at what is behind the player.
				if (group.tracers && (through || ahead(camera, box.getCenter()))) onTop(Gizmos.line(crosshair, box.getCenter(), line(group, target.color), group.width), through);
			}
		} catch (RuntimeException error) {
			failed(error);
		}
		nanos += System.nanoTime() - start;
	}

	private static void drawBlocks(Style.Group group, boolean through, Vec3 eye, Vec3 crosshair) {
		int index = 0;
		for (Mark mark : marks) {
			BlockState state = level.getBlockState(mark.at);
			// It may have been broken a moment ago.
			if (state.getBlock() != mark.block) continue;
			VoxelShape shape = state.getShape(level, mark.at);
			AABB box = (shape.isEmpty() ? new AABB(0, 0, 0, 1, 1, 1) : shape.bounds()).move(mark.at).inflate(0.004);
			if (group.shape != 0) onTop(Gizmos.cuboid(box, look(group, mark.color)), through);
			if (index++ >= MOST_LABELS) continue;
			// Without looking through walls a line would give away where covered blocks are, so covered ones get none.
			if (group.tracers && (through || clear(eye, box))) onTop(Gizmos.line(crosshair, box.getCenter(), line(group, mark.color), group.width), through);
			if (!group.names && !group.distance) continue;
			String text = ((group.names ? mark.block.getName().getString() + "  " : "") + (group.distance ? Math.round(eye.distanceTo(box.getCenter())) + "m" : "")).strip();
			Vec3 above = new Vec3(box.getCenter().x, box.maxY + 0.3, box.getCenter().z);
			float scale = (float) Math.clamp(eye.distanceTo(above) * 0.04, 0.3, 2);
			onTop(Gizmos.billboardText(text, above, TextGizmo.Style.forColorAndCentered(line(group, mark.color)).withScale(scale)), through);
		}
	}

	/** Whether the block itself is the first thing between the eye and its middle. */
	private static boolean clear(Vec3 eye, AABB box) {
		BlockHitResult hit = level.clip(new ClipContext(eye, box.getCenter(), ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, Minecraft.getInstance().player));
		return hit.getType() == HitResult.Type.MISS || hit.getBlockPos().equals(BlockPos.containing(box.getCenter()));
	}

	private static boolean ahead(Camera camera, Vec3 at) {
		return at.subtract(camera.position()).normalize().dot(new Vec3(camera.forwardVector())) > 0.5;
	}

	/** Where the entity is between two ticks. */
	public static AABB box(Entity entity, float part) {
		AABB box = entity.getBoundingBox().move(entity.getPosition(part).subtract(entity.position())).inflate(0.05);
		// Items float a little above the ground.
		return entity instanceof ItemEntity ? box.expandTowards(0, 0.3, 0) : box;
	}

	private static int alpha(int color, float opacity) {
		return Math.clamp(Math.round(opacity * 255), 0, 255) << 24 | color & 0xFFFFFF;
	}

	public static int line(Style.Group group, int color) {
		return alpha(color, group.opacity);
	}

	public static int fill(Style.Group group, int color) {
		return alpha(color, group.fill);
	}

	private static GizmoStyle look(Style.Group group, int color) {
		return group.fill > 0 ? GizmoStyle.strokeAndFill(line(group, color), group.width, fill(group, color)) : GizmoStyle.stroke(line(group, color), group.width);
	}

	private static void onTop(GizmoProperties drawn, boolean through) {
		if (through) drawn.setAlwaysOnTop();
	}

	/** @return the color of the first ticked text the name contains, or null */
	static Integer named(Map<String, Integer> names, String name) {
		String lower = name.toLowerCase(Locale.ROOT);
		return names.entrySet().stream().filter(entry -> lower.contains(entry.getKey().toLowerCase(Locale.ROOT))).map(Map.Entry::getValue).findFirst().orElse(null);
	}

	private static Entity below(Entity tag) {
		AABB room = new AABB(tag.position(), tag.position()).inflate(0.8, 0, 0.8).expandTowards(0, -4, 0);
		return level.getEntities(tag, room, other -> other instanceof LivingEntity && !(other instanceof ArmorStand)).stream()
				.min(Comparator.comparingDouble(other -> other.position().subtract(tag.position()).horizontalDistanceSqr())).orElse(null);
	}

	/** What the game itself doesn't show stays hidden. */
	private static boolean hidden(Entity entity, LocalPlayer player) {
		return entity.isInvisibleTo(player) && !(entity instanceof ArmorStand stand && !stand.getItemBySlot(EquipmentSlot.HEAD).isEmpty());
	}
}
