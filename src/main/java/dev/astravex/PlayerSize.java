package dev.astravex;

import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;

/** How large the own player is drawn. Only the picture changes: camera, reach and hitbox stay as they are. */
public final class PlayerSize {
	public static final float MIN = 0.1f;
	public static final float MAX = 5;
	private static Settings settings = new Settings();

	private PlayerSize() {
	}

	static void use(Settings settings) {
		PlayerSize.settings = settings;
	}

	public static float x() {
		return limit(settings.sizeX);
	}

	public static float y() {
		return limit(settings.sizeY);
	}

	public static float z() {
		return limit(settings.sizeZ);
	}

	public static float limit(float size) {
		return Float.isFinite(size) ? Math.clamp(size, MIN, MAX) : 1;
	}

	public static boolean isSelf(int entityId) {
		Entity player = Minecraft.getInstance().player;
		return player != null && player.getId() == entityId;
	}

	/** @return how many times larger than normal the player is in small pictures like the inventory */
	public static float largest() {
		return Math.max(1, Math.max(y(), Math.max(x(), z()) * 0.75f));
	}
}
