package dev.astravex.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.astravex.extra.Extras;
import dev.astravex.extra.SizedStand;
import net.minecraft.client.renderer.entity.ArmorStandRenderer;
import net.minecraft.client.renderer.entity.state.ArmorStandRenderState;
import net.minecraft.world.entity.decoration.ArmorStand;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ArmorStandRenderer.class)
abstract class ArmorStandRendererMixin {
	@Inject(method = "extractRenderState(Lnet/minecraft/world/entity/decoration/ArmorStand;Lnet/minecraft/client/renderer/entity/state/ArmorStandRenderState;F)V", at = @At("TAIL"))
	private void astravex$pet(ArmorStand stand, ArmorStandRenderState state, float delta, CallbackInfo info) {
		((SizedStand) state).astravex$size(Extras.petSize(stand));
		int glow = Extras.petGlow(stand);
		if (glow != 0) state.outlineColor = glow;
	}

	/** Grows around the head, because that is all one sees of a pet. */
	@Inject(method = "setupRotations(Lnet/minecraft/client/renderer/entity/state/ArmorStandRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;FF)V", at = @At("TAIL"))
	private void astravex$size(ArmorStandRenderState state, PoseStack pose, float yaw, float scale, CallbackInfo info) {
		float size = ((SizedStand) state).astravex$size();
		if (size == 1) return;
		float head = state.isSmall ? 0.8f : 1.65f;
		pose.translate(0, head * (1 - size), 0);
		pose.scale(size, size, size);
	}
}
