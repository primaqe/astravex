package dev.astravex.mixin;

import dev.astravex.extra.Emotes;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(HumanoidModel.class)
abstract class HumanoidModelMixin {
	/** Armor and cape have models of their own that come through here too, so they follow the body. */
	@Inject(method = "setupAnim(Lnet/minecraft/client/renderer/entity/state/HumanoidRenderState;)V", at = @At("TAIL"))
	private void astravex$emote(HumanoidRenderState state, CallbackInfo info) {
		if (state instanceof AvatarRenderState player) Emotes.pose((HumanoidModel<?>) (Object) this, player);
	}
}
