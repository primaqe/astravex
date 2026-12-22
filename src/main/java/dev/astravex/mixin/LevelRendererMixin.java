package dev.astravex.mixin;

import dev.astravex.Style;
import dev.astravex.extra.Extras;
import net.minecraft.client.renderer.LevelRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(LevelRenderer.class)
abstract class LevelRendererMixin {
	@ModifyVariable(method = "submitHitOutline", at = @At("HEAD"), argsOnly = true)
	private int astravex$color(int color) {
		Style.Sky sky = Extras.style().sky;
		return sky.on && sky.outline ? 0xFF000000 | sky.outlineColor : color;
	}

	@ModifyVariable(method = "submitHitOutline", at = @At("HEAD"), argsOnly = true)
	private float astravex$width(float width) {
		Style.Sky sky = Extras.style().sky;
		return sky.on && sky.outline ? sky.outlineWidth : width;
	}
}
