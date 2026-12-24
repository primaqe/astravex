package dev.astravex.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import dev.astravex.extra.ChatCleaner;
import dev.astravex.extra.ChatLines;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.ChatComponent;
import net.minecraft.client.multiplayer.chat.GuiMessage;
import net.minecraft.client.multiplayer.chat.GuiMessageSource;
import net.minecraft.client.multiplayer.chat.GuiMessageTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MessageSignature;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

import java.util.List;

@Mixin(ChatComponent.class)
abstract class ChatComponentMixin implements ChatLines {
	@Shadow
	@Final
	private List<GuiMessage> allMessages;
	@Shadow
	@Final
	private List<GuiMessage.Line> trimmedMessages;
	@Shadow
	private int chatScrollbarPos;

	@Shadow
	private double getScale() {
		throw new AssertionError();
	}

	@Shadow
	private int getWidth() {
		throw new AssertionError();
	}

	@Shadow
	private int getLineHeight() {
		throw new AssertionError();
	}

	@Shadow
	public abstract int getLinesPerPage();

	@WrapMethod(method = "addMessage")
	private void astravex$add(Component text, MessageSignature signature, GuiMessageSource source, GuiMessageTag tag, Operation<Void> original) {
		Component shown = ChatCleaner.add(text, allMessages, trimmedMessages);
		if (shown == null) return;
		original.call(shown, signature, source, tag);
		if (!allMessages.isEmpty()) ChatCleaner.added(allMessages.getFirst());
	}

	@Override
	public String astravex$message(double x, double y) {
		double scale = getScale();
		double bottom = Math.floor((Minecraft.getInstance().getWindow().getGuiScaledHeight() - 40) / scale);
		int line = (int) Math.floor((bottom - y / scale) / getLineHeight());
		if (x < 0 || x / scale > getWidth() / scale + 8 || line < 0 || line >= getLinesPerPage() || line + chatScrollbarPos >= trimmedMessages.size()) return null;
		return ChatCleaner.text(trimmedMessages.get(line + chatScrollbarPos).parent());
	}
}
