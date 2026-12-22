package dev.astravex.mixin;

import dev.astravex.extra.Extras;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(LivingEntity.class)
abstract class LivingEntityMixin {
	/** Length of the animation only; how often the player hits is up to them and the server. */
	@Inject(method = "getCurrentSwingDuration", at = @At("RETURN"), cancellable = true)
	private void astravex$swing(CallbackInfoReturnable<Integer> info) {
		if ((Object) this instanceof LocalPlayer) info.setReturnValue(Extras.swingTicks(info.getReturnValueI()));
	}
}
