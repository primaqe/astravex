package dev.astravex.mixin;

import dev.astravex.extra.Extras;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(EntityRenderer.class)
abstract class EntityRendererMixin {
	@Inject(method = "getNameTag", at = @At("RETURN"), cancellable = true)
	private void astravex$name(Entity entity, CallbackInfoReturnable<Component> info) {
		Component name = info.getReturnValue();
		Component better = Extras.nameTag(entity, name);
		if (better != name) info.setReturnValue(better);
	}
}
