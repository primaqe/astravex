package dev.astravex.mixin;

import dev.astravex.feature.TextPrivacy;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.AnvilScreen;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(AnvilScreen.class)
abstract class AnvilScreenMixin {
	/** An empty name is what the game itself sends for items without a name of their own as long as nothing was typed. */
	@ModifyVariable(method = "onNameChanged", at = @At("HEAD"), argsOnly = true)
	private String astravex$untyped(String name) {
		if (!TextPrivacy.on()) return name;
		ItemStack item = ((AbstractContainerScreen<?>) (Object) this).getMenu().getSlot(0).getItem();
		return !item.isEmpty() && TextPrivacy.untouched(item.getHoverName(), name) ? "" : name;
	}
}
