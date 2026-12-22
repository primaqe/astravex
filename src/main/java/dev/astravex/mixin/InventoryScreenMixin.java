package dev.astravex.mixin;

import dev.astravex.PlayerSize;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(InventoryScreen.class)
abstract class InventoryScreenMixin {
	/** A giant would not fit into the small picture. */
	@ModifyVariable(method = "extractEntityInInventoryFollowsMouse", at = @At("HEAD"), argsOnly = true, ordinal = 4)
	private static int astravex$fit(int size, GuiGraphicsExtractor graphics, int x0, int y0, int x1, int y1, int sameSize, float offset, float mouseX, float mouseY, LivingEntity entity) {
		return PlayerSize.isSelf(entity.getId()) ? Math.max(1, Math.round(size / PlayerSize.largest())) : size;
	}
}
