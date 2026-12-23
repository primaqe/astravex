package dev.astravex.mixin;

import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Where a menu's slots are on the screen, to mark some of them. */
@Mixin(AbstractContainerScreen.class)
public interface ContainerScreenAccessor {
	@Accessor("leftPos")
	int astravex$left();

	@Accessor("topPos")
	int astravex$top();

	@Accessor("imageWidth")
	int astravex$width();

	@Accessor("imageHeight")
	int astravex$height();

	@Accessor("hoveredSlot")
	net.minecraft.world.inventory.Slot astravex$hovered();
}
