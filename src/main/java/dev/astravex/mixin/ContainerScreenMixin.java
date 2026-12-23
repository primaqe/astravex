package dev.astravex.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import dev.astravex.ui.MenuLook;
import dev.astravex.ui.SlotLocker;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.Slot;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Locked slots and the look of menus. */
@Mixin(AbstractContainerScreen.class)
abstract class ContainerScreenMixin {
	@Inject(method = "slotClicked", at = @At("HEAD"), cancellable = true)
	private void astravex$locks(Slot slot, int id, int button, ContainerInput input, CallbackInfo info) {
		if (SlotLocker.click((AbstractContainerScreen<?>) (Object) this, slot, button, input)) info.cancel();
	}

	@Inject(method = "keyPressed", at = @At("HEAD"), cancellable = true)
	private void astravex$lock(KeyEvent event, CallbackInfoReturnable<Boolean> info) {
		if (SlotLocker.key().matches(event) && SlotLocker.press((AbstractContainerScreen<?>) (Object) this)) info.setReturnValue(true);
	}

	@Inject(method = "extractSlots", at = @At("TAIL"))
	private void astravex$drawLocks(GuiGraphicsExtractor graphics, int mouseX, int mouseY, CallbackInfo info) {
		SlotLocker.draw(graphics, (AbstractContainerScreen<?>) (Object) this, mouseX, mouseY);
	}

	@WrapMethod(method = "extractTooltip")
	private void astravex$quiet(GuiGraphicsExtractor graphics, int mouseX, int mouseY, Operation<Void> original) {
		if (!SlotLocker.busy()) original.call(graphics, mouseX, mouseY);
	}

	@ModifyExpressionValue(method = "extractLabels", at = @At(value = "CONSTANT", args = "intValue=-12566464"))
	private int astravex$label(int color) {
		return MenuLook.label((AbstractContainerScreen<?>) (Object) this, color);
	}
}
