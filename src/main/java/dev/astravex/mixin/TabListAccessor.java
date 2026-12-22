package dev.astravex.mixin;

import net.minecraft.client.gui.components.PlayerTabOverlay;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** The text below the player list tells which effects are active. */
@Mixin(PlayerTabOverlay.class)
public interface TabListAccessor {
	@Accessor("footer")
	Component astravex$footer();
}
