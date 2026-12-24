package dev.astravex.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.vertex.PoseStack;
import dev.astravex.extra.Boxes;
import dev.astravex.extra.Extras;
import dev.astravex.extra.Pets;
import dev.astravex.extra.SizedPet;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(EntityRenderDispatcher.class)
abstract class EntityRenderDispatcherMixin {
	@Inject(method = "shouldRender", at = @At("HEAD"), cancellable = true)
	private void astravex$hide(Entity entity, Frustum frustum, double x, double y, double z, CallbackInfoReturnable<Boolean> info) {
		if (Extras.hidden(entity)) info.setReturnValue(false);
	}

	@ModifyReturnValue(method = "extractEntity", at = @At("RETURN"))
	private EntityRenderState astravex$pet(EntityRenderState state, Entity entity, float delta) {
		Pets.dress(entity, state);
		if (Boxes.named(entity.getId())) state.nameTag = null;
		return state;
	}

	@WrapOperation(method = "submit", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/entity/EntityRenderer;submit(Lnet/minecraft/client/renderer/entity/state/EntityRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;Lnet/minecraft/client/renderer/state/level/CameraRenderState;)V"))
	private void astravex$size(EntityRenderer<?, ?> renderer, EntityRenderState state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera, Operation<Void> original) {
		float size = ((SizedPet) state).astravex$size();
		if (size == 1) {
			original.call(renderer, state, pose, collector, camera);
			return;
		}
		pose.pushPose();
		pose.translate(0, Pets.middle(state) * (1 - size), 0);
		pose.scale(size, size, size);
		original.call(renderer, state, pose, collector, camera);
		pose.popPose();
	}
}
