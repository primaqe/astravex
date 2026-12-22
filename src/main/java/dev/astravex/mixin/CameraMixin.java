package dev.astravex.mixin;

import dev.astravex.extra.Extras;
import net.minecraft.client.Camera;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(Camera.class)
abstract class CameraMixin {
	@Shadow
	private Level level;
	@Shadow
	private Entity entity;
	@Shadow
	private Vec3 position;

	@Shadow
	protected abstract void setPosition(Vec3 position);

	/** Asked right before the camera moves away from the player in third person. */
	@ModifyVariable(method = "getMaxZoom", at = @At("HEAD"), argsOnly = true)
	private float astravex$distance(float distance) {
		double lift = Extras.cameraLift(entity.getEyeHeight());
		if (Math.abs(lift) > 0.01) {
			HitResult ceiling = level.clip(new ClipContext(position, position.add(0, lift, 0), ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, entity));
			if (ceiling.getType() != HitResult.Type.MISS) lift = Math.signum(lift) * Math.max(0, Math.abs(ceiling.getLocation().y - position.y) - 0.2);
			setPosition(position.add(0, lift, 0));
		}
		return Extras.cameraDistance(distance);
	}
}
