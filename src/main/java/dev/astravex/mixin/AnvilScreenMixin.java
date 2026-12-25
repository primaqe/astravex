package dev.astravex.mixin;

import dev.astravex.feature.TextPrivacy;
import dev.astravex.ui.AnvilNote;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.AnvilScreen;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(AnvilScreen.class)
abstract class AnvilScreenMixin {
	@Shadow
	private EditBox name;

	@Unique
	private ItemStack astravex$item() {
		return ((AbstractContainerScreen<?>) (Object) this).getMenu().getSlot(0).getItem();
	}

	@Unique
	private boolean astravex$kept(String text) {
		ItemStack item = astravex$item();
		return TextPrivacy.on() && !item.isEmpty() && TextPrivacy.untouched(item.getHoverName(), text);
	}

	/** An empty name is what the game itself sends for items without a name of their own as long as nothing was typed. */
	@ModifyVariable(method = "onNameChanged", at = @At("HEAD"), argsOnly = true)
	private String astravex$untyped(String text) {
		return astravex$kept(text) ? "" : text;
	}

	/** Selected text is replaced by the first letter typed, which otherwise would take the whole translation along. */
	@Inject(method = {"slotChanged", "resize"}, at = @At("TAIL"))
	private void astravex$select(CallbackInfo info) {
		if (!astravex$kept(name.getValue())) return;
		name.moveCursorToEnd(false);
		name.setHighlightPos(0);
	}

	@Inject(method = "extractLabels", at = @At("TAIL"))
	private void astravex$note(GuiGraphicsExtractor graphics, int mouseX, int mouseY, CallbackInfo info) {
		if (astravex$item().has(DataComponents.CUSTOM_NAME) && astravex$kept(name.getValue())) AnvilNote.draw(graphics, 176);
	}
}
