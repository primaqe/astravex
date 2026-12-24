package dev.astravex.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.astravex.extra.ChatCleaner;
import dev.astravex.extra.ChatLines;
import dev.astravex.ui.Hud;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.input.MouseButtonEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(ChatScreen.class)
abstract class ChatScreenMixin {
	/** Links and buttons in messages come first; only clicks that did nothing copy. */
	@ModifyReturnValue(method = "mouseClicked", at = @At("RETURN"))
	private boolean astravex$copy(boolean used, MouseButtonEvent event, boolean doubleClick) {
		if (used || event.button() != 0 || !ChatCleaner.copies()) return used;
		Minecraft client = Minecraft.getInstance();
		String message = ((ChatLines) client.gui.hud.getChat()).astravex$message(event.x(), event.y());
		if (message == null || message.isBlank()) return false;
		client.keyboardHandler.setClipboard(message);
		Hud.copied(event.x(), event.y());
		return true;
	}
}
