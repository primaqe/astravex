package dev.astravex.mixin;

import dev.astravex.ui.SlotLocker;
import net.minecraft.client.player.LocalPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(LocalPlayer.class)
abstract class LocalPlayerMixin {
	@Inject(method = "drop(Z)Z", at = @At("HEAD"), cancellable = true)
	private void astravex$keep(boolean all, CallbackInfoReturnable<Boolean> info) {
		if (SlotLocker.keepsHeld((LocalPlayer) (Object) this)) info.setReturnValue(false);
	}
}
