package dev.astravex.mixin;

import dev.astravex.extra.Extras;
import net.minecraft.client.Camera;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.SkyRenderer;
import net.minecraft.client.renderer.state.level.SkyRenderState;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(SkyRenderer.class)
abstract class SkyRendererMixin {
	@Inject(method = "extractRenderState", at = @At("TAIL"))
	private void astravex$color(ClientLevel level, float delta, Camera camera, SkyRenderState state, CallbackInfo info) {
		if (!Extras.ownSky()) return;
		int old = state.skyColor;
		Vec3 color = Extras.skyColor((old >> 16 & 0xFF) / 255.0, (old >> 8 & 0xFF) / 255.0, (old & 0xFF) / 255.0);
		state.skyColor = old & 0xFF000000 | (int) (color.x * 255) << 16 | (int) (color.y * 255) << 8 | (int) (color.z * 255);
	}
}
