package dev.astravex.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import dev.astravex.extra.Glints;
import net.minecraft.client.renderer.rendertype.TextureTransform;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(TextureTransform.class)
abstract class TextureTransformMixin {
	@ModifyExpressionValue(method = "setupGlintTexturing", at = @At(value = "INVOKE", target = "Lnet/minecraft/util/Util;getMillis()J"))
	private static long astravex$speed(long millis) {
		return Glints.time(millis);
	}
}
