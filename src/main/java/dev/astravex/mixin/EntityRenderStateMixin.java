package dev.astravex.mixin;

import dev.astravex.extra.SizedPet;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

@Mixin(EntityRenderState.class)
abstract class EntityRenderStateMixin implements SizedPet {
	@Unique
	private float astravex$size = 1;
	@Unique
	private boolean astravex$headOnly;

	@Override
	public float astravex$size() {
		return astravex$size;
	}

	@Override
	public void astravex$size(float size) {
		astravex$size = size;
	}

	@Override
	public boolean astravex$headOnly() {
		return astravex$headOnly;
	}

	@Override
	public void astravex$headOnly(boolean headOnly) {
		astravex$headOnly = headOnly;
	}
}
