package dev.astravex.mixin;

import dev.astravex.extra.Skins;
import net.minecraft.client.renderer.entity.layers.EquipmentLayerRenderer;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(EquipmentLayerRenderer.class)
abstract class EquipmentLayerRendererMixin {
	@ModifyVariable(method = "renderLayers*", at = @At("HEAD"), argsOnly = true)
	private ItemStack astravex$look(ItemStack stack) {
		return Skins.look(stack);
	}
}
