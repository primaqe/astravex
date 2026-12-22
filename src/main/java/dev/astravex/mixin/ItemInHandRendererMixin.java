package dev.astravex.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.mojang.blaze3d.vertex.PoseStack;
import dev.astravex.extra.Extras;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.ItemInHandRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ItemInHandRenderer.class)
abstract class ItemInHandRendererMixin {
	@Shadow
	private ItemStack mainHandItem;

	@Shadow
	private void applyItemArmAttackTransform(PoseStack pose, HumanoidArm arm, float progress) {
	}

	@Inject(method = "submitArmWithItem", at = @At("HEAD"))
	private void astravex$move(AbstractClientPlayer player, float delta, float pitch, InteractionHand hand, float swing, ItemStack stack, float height, PoseStack pose, SubmitNodeCollector collector, int light, CallbackInfo info) {
		pose.pushPose();
		Extras.moveHand(hand, stack, pose);
	}

	@Inject(method = "submitArmWithItem", at = @At("RETURN"))
	private void astravex$done(AbstractClientPlayer player, float delta, float pitch, InteractionHand hand, float swing, ItemStack stack, float height, PoseStack pose, SubmitNodeCollector collector, int light, CallbackInfo info) {
		pose.popPose();
	}

	@Inject(method = "submitArmWithItem", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/ItemInHandRenderer;renderItem(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/item/ItemDisplayContext;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;I)V"))
	private void astravex$turn(AbstractClientPlayer player, float delta, float pitch, InteractionHand hand, float swing, ItemStack stack, float height, PoseStack pose, SubmitNodeCollector collector, int light, CallbackInfo info) {
		Extras.turnHand(hand, stack, pose);
	}

	@ModifyExpressionValue(method = "submitHandsWithItems", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/player/LocalPlayer;getAttackAnim(F)F"))
	private float astravex$swing(float progress) {
		return Extras.swing(progress);
	}

	@Inject(method = "swingArm", at = @At("HEAD"), cancellable = true)
	private void astravex$flat(float progress, PoseStack pose, int side, HumanoidArm arm, CallbackInfo info) {
		if (!Extras.flatSwing()) return;
		applyItemArmAttackTransform(pose, arm, progress);
		info.cancel();
	}

	/** SkyBlock keeps changing the data of items, and each time the hand would go down and up again. */
	@Inject(method = "tick", at = @At("HEAD"))
	private void astravex$steady(CallbackInfo info) {
		if (!Extras.steadyHand() || Minecraft.getInstance().player == null) return;
		ItemStack held = Minecraft.getInstance().player.getMainHandItem();
		if (!held.isEmpty() && held.getItem() == mainHandItem.getItem() && held.getHoverName().equals(mainHandItem.getHoverName())) mainHandItem = held;
	}

	@ModifyExpressionValue(method = "tick", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/player/LocalPlayer;getItemSwapScale(F)F"))
	private float astravex$noDip(float scale) {
		return Extras.steadyHand() ? 1 : scale;
	}
}
