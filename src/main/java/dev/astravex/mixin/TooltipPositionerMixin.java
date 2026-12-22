package dev.astravex.mixin;

import dev.astravex.ui.Tooltips;
import net.minecraft.client.gui.screens.inventory.tooltip.DefaultTooltipPositioner;
import org.joml.Vector2ic;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(DefaultTooltipPositioner.class)
abstract class TooltipPositionerMixin {
	@Inject(method = "positionTooltip(IIIIII)Lorg/joml/Vector2ic;", at = @At("RETURN"), cancellable = true)
	private void astravex$scroll(int screenWidth, int screenHeight, int mouseX, int mouseY, int width, int height, CallbackInfoReturnable<Vector2ic> info) {
		info.setReturnValue(Tooltips.place(info.getReturnValue(), screenHeight, height));
	}
}
