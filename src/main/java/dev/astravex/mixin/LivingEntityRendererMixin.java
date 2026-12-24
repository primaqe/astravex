package dev.astravex.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.astravex.extra.SizedPet;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(LivingEntityRenderer.class)
abstract class LivingEntityRendererMixin {
	/** The game outlines the invisible stand below a pet's head as well. */
	@ModifyReturnValue(method = "getRenderType", at = @At("RETURN"))
	private RenderType astravex$noStand(RenderType type, LivingEntityRenderState state, boolean visible, boolean transparent, boolean glowing) {
		return !visible && ((SizedPet) state).astravex$headOnly() ? null : type;
	}
}
