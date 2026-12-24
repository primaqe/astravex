package dev.astravex.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.astravex.extra.NameTags;
import dev.astravex.ui.SideBoard;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.PlayerTabOverlay;
import net.minecraft.network.chat.Component;
import net.minecraft.world.scores.Objective;
import net.minecraft.world.scores.Scoreboard;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(PlayerTabOverlay.class)
abstract class PlayerTabOverlayMixin {
	@Shadow
	private Component header;
	@Shadow
	private Component footer;

	@ModifyReturnValue(method = "getNameForDisplay", at = @At("RETURN"))
	private Component astravex$name(Component name) {
		return NameTags.list(name);
	}

	@Inject(method = "extractRenderState", at = @At("HEAD"), cancellable = true)
	private void astravex$list(GuiGraphicsExtractor graphics, int width, Scoreboard scoreboard, Objective objective, CallbackInfo info) {
		if (SideBoard.drawList(graphics, (PlayerTabOverlay) (Object) this, header, footer)) info.cancel();
	}
}
