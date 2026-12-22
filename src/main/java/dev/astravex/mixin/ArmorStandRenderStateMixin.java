package dev.astravex.mixin;

import dev.astravex.extra.SizedStand;
import net.minecraft.client.renderer.entity.state.ArmorStandRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

@Mixin(ArmorStandRenderState.class)
abstract class ArmorStandRenderStateMixin implements SizedStand {
	@Unique
	private float astravex$size = 1;

	@Override
	public float astravex$size() {
		return astravex$size;
	}

	@Override
	public void astravex$size(float size) {
		astravex$size = size;
	}
}
