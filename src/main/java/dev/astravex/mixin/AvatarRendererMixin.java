package dev.astravex.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.mojang.blaze3d.vertex.PoseStack;
import dev.astravex.PlayerSize;
import dev.astravex.extra.Capes;
import dev.astravex.extra.Extras;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.world.entity.Avatar;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(AvatarRenderer.class)
abstract class AvatarRendererMixin {
	/** The origin is at the feet here and the axes turn with the body, so the player keeps standing on the ground. */
	@Inject(method = "scale(Lnet/minecraft/client/renderer/entity/state/AvatarRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;)V", at = @At("TAIL"))
	private void astravex$size(AvatarRenderState state, PoseStack pose, CallbackInfo info) {
		if (PlayerSize.isSelf(state.id)) pose.scale(PlayerSize.x(), PlayerSize.y(), PlayerSize.z());
	}

	/** The game never shows the own name. */
	@ModifyReturnValue(method = "shouldShowName(Lnet/minecraft/world/entity/Avatar;D)Z", at = @At("RETURN"))
	private boolean astravex$ownName(boolean shown, Avatar player, double distance) {
		return shown || PlayerSize.isSelf(player.getId()) && Extras.ownName();
	}

	/** Name, flames and the middle of the inventory picture follow the new size. */
	@Inject(method = "extractRenderState(Lnet/minecraft/world/entity/Avatar;Lnet/minecraft/client/renderer/entity/state/AvatarRenderState;F)V", at = @At("TAIL"))
	private void astravex$bounds(Avatar player, AvatarRenderState state, float delta, CallbackInfo info) {
		if (!PlayerSize.isSelf(player.getId())) return;
		Capes.dress(state);
		state.boundingBoxHeight *= PlayerSize.y();
		state.boundingBoxWidth *= Math.max(PlayerSize.x(), PlayerSize.z());
		if (state.nameTagAttachment != null) state.nameTagAttachment = state.nameTagAttachment.multiply(1, PlayerSize.y(), 1);
	}
}
