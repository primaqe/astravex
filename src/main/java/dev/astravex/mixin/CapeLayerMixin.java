package dev.astravex.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.astravex.PlayerSize;
import dev.astravex.extra.Buddy;
import dev.astravex.extra.Capes;
import dev.astravex.extra.Hats;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.CapeLayer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(CapeLayer.class)
abstract class CapeLayerMixin extends RenderLayer<AvatarRenderState, PlayerModel> {
	private CapeLayerMixin(RenderLayerParent<AvatarRenderState, PlayerModel> parent) {
		super(parent);
	}

	@Inject(method = "submit(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;ILnet/minecraft/client/renderer/entity/state/AvatarRenderState;FF)V", at = @At("HEAD"))
	private void astravex$wings(PoseStack pose, SubmitNodeCollector collector, int light, AvatarRenderState state, float yaw, float pitch, CallbackInfo info) {
		if (!PlayerSize.isSelf(state.id)) return;
		Capes.drawWings(pose, collector, light, state, getParentModel().body);
		Hats.draw(pose, collector, light, state, getParentModel().head);
		Buddy.draw(pose, collector, light, state, getParentModel().body);
	}
}
