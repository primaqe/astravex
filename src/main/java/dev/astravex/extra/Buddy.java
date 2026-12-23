package dev.astravex.extra;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.astravex.Style;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

/** A small copy of the player's pet that sits on their shoulder. */
public final class Buddy {
	private static final ItemStackRenderState MODEL = new ItemStackRenderState();
	/** The head of the pet that was seen last. */
	private static ItemStack pet = ItemStack.EMPTY;

	private Buddy() {
	}

	static void seen(ItemStack head) {
		if (!ItemStack.isSameItemSameComponents(head, pet)) pet = head.copy();
	}

	static void gone() {
		pet = ItemStack.EMPTY;
	}

	public static boolean there() {
		return !pet.isEmpty();
	}

	public static void draw(PoseStack pose, SubmitNodeCollector collector, int light, AvatarRenderState state, ModelPart body) {
		Style.Buddy buddy = Extras.style().buddy;
		Minecraft client = Minecraft.getInstance();
		if (!buddy.on || state.isInvisible || pet.isEmpty() || client.level == null) return;
		client.getItemModelResolver().updateForTopItem(MODEL, pet, ItemDisplayContext.HEAD, client.level, null, 0);
		if (MODEL.isEmpty()) return;
		double time = System.currentTimeMillis() % 1_000_000 / 1000.0;
		int side = buddy.side == 0 ? 1 : -1;
		float size = 0.44f * buddy.size;
		// Now and then it hops and looks around.
		double hop = Math.max(0, Math.sin(time * 1.3) - 0.8) * Math.abs(Math.sin(time * 9)) * 0.5;
		double look = Math.sin(time * 0.5) * 16 + Math.sin(time * 0.23) * 10;
		pose.pushPose();
		body.translateAndRotate(pose);
		pose.translate(side * 0.41f, (state.chestEquipment.isEmpty() ? 0 : -0.06f) - hop - size * 0.72f + Math.sin(time * 2.2) * 0.006, 0);
		pose.mulPose(Axis.YP.rotationDegrees((float) look));
		pose.scale(size, -size, -size);
		MODEL.submit(pose, collector, light, OverlayTexture.NO_OVERLAY, 0);
		pose.popPose();
	}
}
