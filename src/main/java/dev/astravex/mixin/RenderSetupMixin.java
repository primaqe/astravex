package dev.astravex.mixin;

import dev.astravex.extra.Glints;
import net.minecraft.client.renderer.rendertype.RenderSetup;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

@Mixin(RenderSetup.class)
abstract class RenderSetupMixin {
	@ModifyArg(method = "prepareTextures", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/texture/TextureManager;getTexture(Lnet/minecraft/resources/Identifier;)Lnet/minecraft/client/renderer/texture/AbstractTexture;"))
	private Identifier astravex$glint(Identifier texture) {
		return Glints.texture(texture);
	}
}
