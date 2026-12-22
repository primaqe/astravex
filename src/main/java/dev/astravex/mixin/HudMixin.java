package dev.astravex.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import dev.astravex.extra.Extras;
import dev.astravex.extra.Skins;
import dev.astravex.ui.SideBoard;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.Hud;
import net.minecraft.network.chat.Component;
import net.minecraft.world.scores.Objective;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Hud.class)
abstract class HudMixin {
	@Shadow
	private net.minecraft.world.item.ItemStack lastToolHighlight;

	@Inject(method = "displayScoreboardSidebar", at = @At("HEAD"), cancellable = true)
	private void astravex$board(GuiGraphicsExtractor graphics, Objective objective, CallbackInfo info) {
		if (SideBoard.draw(graphics, objective)) info.cancel();
	}

	@Inject(method = "setOverlayMessage", at = @At("HEAD"))
	private void astravex$actionBar(Component text, boolean animate, CallbackInfo info) {
		Extras.actionBar(text);
	}

	@ModifyExpressionValue(method = "extractSelectedItemName", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/ItemStack;getHoverName()Lnet/minecraft/network/chat/Component;"))
	private Component astravex$name(Component name) {
		return Skins.name(lastToolHighlight, name);
	}
}
