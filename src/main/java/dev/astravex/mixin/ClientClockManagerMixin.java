package dev.astravex.mixin;

import dev.astravex.extra.Extras;
import net.minecraft.client.ClientClockManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ClientClockManager.class)
abstract class ClientClockManagerMixin {
	@Inject(method = "getTotalTicks", at = @At("RETURN"), cancellable = true)
	private void astravex$time(CallbackInfoReturnable<Long> info) {
		long time = Extras.time();
		if (time >= 0) info.setReturnValue(time);
	}
}
