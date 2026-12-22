package dev.astravex.mixin;

import dev.astravex.extra.Extras;
import net.minecraft.client.Camera;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.fog.FogData;
import net.minecraft.client.renderer.fog.FogRenderer;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.material.FogType;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(FogRenderer.class)
abstract class FogRendererMixin {
	/** Water, lava and blindness are part of the game and stay as they are. */
	@Inject(method = "setupFog", at = @At("RETURN"))
	private void astravex$fog(Camera camera, int distance, DeltaTracker delta, float darken, ClientLevel level, CallbackInfoReturnable<FogData> info) {
		if (!Extras.style().sky.on || camera.getFluidInCamera() != FogType.NONE) return;
		if (camera.entity() instanceof LivingEntity living && (living.hasEffect(MobEffects.BLINDNESS) || living.hasEffect(MobEffects.DARKNESS))) return;
		FogData fog = info.getReturnValue();
		if (Extras.ownSky()) {
			Vec3 color = Extras.skyColor(fog.color.x, fog.color.y, fog.color.z);
			// A little lighter than the sky, so that the horizon stays visible.
			fog.color.set((float) (color.x * 0.75 + 0.2 * fog.color.x), (float) (color.y * 0.75 + 0.2 * fog.color.y), (float) (color.z * 0.75 + 0.2 * fog.color.z), fog.color.w);
		}
		switch (Extras.style().sky.fog) {
			case 1 -> {
				fog.environmentalStart = 1e6f;
				fog.environmentalEnd = 2e6f;
			}
			case 2 -> astravex$near(fog, 20, 110);
			case 3 -> astravex$near(fog, 4, 48);
			default -> {
			}
		}
	}

	@org.spongepowered.asm.mixin.Unique
	private static void astravex$near(FogData fog, float start, float end) {
		fog.environmentalStart = start;
		fog.environmentalEnd = end;
		fog.skyEnd = Math.min(fog.skyEnd, end);
		fog.cloudEnd = Math.min(fog.cloudEnd, end);
	}
}
