package dev.astravex.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.astravex.feature.TextPrivacy;
import net.minecraft.client.gui.font.TextFieldHelper;
import net.minecraft.client.gui.screens.inventory.AbstractSignEditScreen;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ServerboundSignUpdatePacket;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import net.minecraft.world.level.block.entity.SignText;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(AbstractSignEditScreen.class)
abstract class SignEditScreenMixin {
	@Shadow
	@Final
	protected SignBlockEntity sign;
	@Shadow
	@Final
	private boolean isFrontText;
	@Shadow
	@Final
	private String[] messages;
	@Shadow
	private SignText text;
	@Shadow
	private int line;
	@Shadow
	private TextFieldHelper signField;
	@Unique
	private Component[] astravex$before;
	@Unique
	private String[] astravex$shown;

	@Inject(method = "<init>(Lnet/minecraft/world/level/block/entity/SignBlockEntity;ZZLnet/minecraft/network/chat/Component;)V", at = @At("TAIL"))
	private void astravex$remember(SignBlockEntity sign, boolean front, boolean filtered, Component title, CallbackInfo info) {
		astravex$before = text.getMessages(filtered).clone();
		astravex$shown = messages.clone();
	}

	/** Selected text is replaced by the first letter typed, which otherwise would take the whole translation along. */
	@Unique
	private void astravex$select() {
		if (TextPrivacy.on() && !TextPrivacy.plain(astravex$before[line]) && messages[line].equals(astravex$shown[line])) signField.selectAll();
	}

	@Inject(method = "init", at = @At("TAIL"))
	private void astravex$firstLine(CallbackInfo info) {
		astravex$select();
	}

	@WrapOperation(method = "keyPressed", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/font/TextFieldHelper;setCursorToEnd()V"))
	private void astravex$otherLine(TextFieldHelper field, Operation<Void> original) {
		original.call(field);
		astravex$select();
	}

	@WrapOperation(method = "removed", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/multiplayer/ClientPacketListener;send(Lnet/minecraft/network/protocol/Packet;)V"))
	private void astravex$send(ClientPacketListener connection, Packet<?> packet, Operation<Void> original) {
		String[] lines = TextPrivacy.on() ? TextPrivacy.lines(astravex$before, astravex$shown, messages) : messages;
		if (lines == null) return;
		original.call(connection, lines == messages ? packet : new ServerboundSignUpdatePacket(sign.getBlockPos(), isFrontText, lines[0], lines[1], lines[2], lines[3]));
	}
}
