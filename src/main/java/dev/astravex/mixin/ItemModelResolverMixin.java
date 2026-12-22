package dev.astravex.mixin;

import dev.astravex.extra.Skins;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(ItemModelResolver.class)
abstract class ItemModelResolverMixin {
	@ModifyVariable(method = "appendItemLayers", at = @At("HEAD"), argsOnly = true)
	private ItemStack astravex$look(ItemStack stack) {
		return Skins.look(stack);
	}
}
