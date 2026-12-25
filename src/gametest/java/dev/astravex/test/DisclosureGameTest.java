package dev.astravex.test;

import io.netty.channel.Channel;
import io.netty.channel.ChannelDuplexHandler;
import io.netty.channel.ChannelHandlerContext;
import io.netty.channel.ChannelPromise;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestDedicatedServerConnection;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestDedicatedServerContext;
import net.fabricmc.fabric.api.client.networking.v1.ClientConfigurationConnectionEvents;
import net.minecraft.client.multiplayer.ClientCommonPacketListenerImpl;
import net.minecraft.client.multiplayer.KnownPacksManager;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.common.ServerboundCustomPayloadPacket;
import net.minecraft.server.packs.repository.KnownPack;

import java.lang.reflect.Field;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;

/** Records everything the client sends from the first moment on and looks for the mod's name in it. */
@SuppressWarnings("UnstableApiUsage")
public class DisclosureGameTest implements FabricClientGameTest {
	private static final List<String> SENT = new CopyOnWriteArrayList<>();
	/** The mod's own names. The short command is one of them. */
	private static final List<String> NAMES = List.of("astravex", "avx");

	private static Object field(Class<?> type, Object owner, String name) {
		try {
			Field field = type.getDeclaredField(name);
			field.setAccessible(true);
			return field.get(owner);
		} catch (ReflectiveOperationException e) {
			throw new AssertionError(e);
		}
	}

	private static String text(Object message) {
		if (message instanceof io.netty.buffer.ByteBuf buffer) return "bytes " + buffer.toString(StandardCharsets.UTF_8);
		return message instanceof ServerboundCustomPayloadPacket custom ? "payload " + custom.payload().type().id() + " " + custom.payload() : message.getClass().getSimpleName() + " " + deep(message);
	}

	/** Not every packet can describe itself. */
	private static String deep(Object packet) {
		StringBuilder text = new StringBuilder(packet.toString());
		for (Field field : packet.getClass().getDeclaredFields()) {
			if (java.lang.reflect.Modifier.isStatic(field.getModifiers())) continue;
			Object value = field(packet.getClass(), packet, field.getName());
			text.append(' ').append(value instanceof Object[] array ? List.of(array) : value);
		}
		return text.toString();
	}

	private static void record(Connection connection) {
		Channel channel = (Channel) field(Connection.class, connection, "channel");
		channel.pipeline().addLast("disclosure", new ChannelDuplexHandler() {
			@Override
			public void write(ChannelHandlerContext context, Object message, ChannelPromise promise) throws Exception {
				if (message instanceof Packet<?>) SENT.add(text(message));
				super.write(context, message, promise);
			}
		});
	}

	private static void check(com.mojang.brigadier.tree.CommandNode<?> node, String path) {
		if (node.getCommand() == null) throw new AssertionError("/" + path + " would go to the server");
		for (com.mojang.brigadier.tree.CommandNode<?> child : node.getChildren()) check(child, path + " " + child.getName());
	}

	private static List<String> named() {
		return SENT.stream().filter(line -> NAMES.stream().anyMatch(line.toLowerCase(Locale.ROOT)::contains)).toList();
	}

	private static void send(ClientGameTestContext context, String typed) {
		context.setScreen(() -> new net.minecraft.client.gui.screens.ChatScreen("", false));
		context.getInput().typeChars(typed);
		context.waitTicks(3);
		context.getInput().pressKey(org.lwjgl.glfw.GLFW.GLFW_KEY_ENTER);
		context.waitTicks(5);
		context.setScreen(() -> null);
		context.waitTicks(2);
	}

	@Override
	public void runTest(ClientGameTestContext context) {
		ClientConfigurationConnectionEvents.INIT.register((handler, client) -> record((Connection) field(ClientCommonPacketListenerImpl.class, handler, "connection")));
		// What the client would answer if a server asked for packs by name.
		Map<?, ?> packs = context.computeOnClient(client -> (Map<?, ?>) field(KnownPacksManager.class, new KnownPacksManager(), "knownPackToId"));
		System.out.println("DISCLOSURE packs " + packs.keySet().stream().map(pack -> ((KnownPack) pack).namespace() + ":" + ((KnownPack) pack).id()).sorted().toList());
		if (packs.keySet().stream().anyMatch(pack -> pack.toString().contains("astravex"))) throw new AssertionError("Servers can ask for the mod's own pack");

		try (TestDedicatedServerContext game = context.worldBuilder().createServer(); TestDedicatedServerConnection connection = game.connect()) {
			connection.waitForChunksDownload();
			context.waitTicks(20);
			SENT.stream().filter(line -> line.startsWith("payload") || line.contains("KnownPacks") || line.contains("ClientInformation")).forEach(line -> System.out.println("DISCLOSURE login " + line));
			if (SENT.isEmpty()) throw new AssertionError("Nothing was recorded");
			if (!named().isEmpty()) throw new AssertionError("Joining names the mod: " + named());

			// Every word of the commands must do something by itself.
			context.runOnClient(client -> {
				for (String root : List.of("avx", "astravex")) check(net.fabricmc.fabric.api.client.command.v2.ClientCommands.getActiveDispatcher().getRoot().getChild(root), root);
			});
			// The recorder works: an unknown command goes to the server.
			send(context, "/notacommand");
			if (SENT.stream().noneMatch(line -> line.contains("notacommand"))) throw new AssertionError("The recorder misses commands: " + SENT);
			for (String typed : List.of("/avx", "/astravex help", "/avx find", "/avx find ", "/avx search", "/avx outfit", "/avx outfit x", "/avx nonsense", "/avx finish", "/avx find stone", "/astravex find")) {
				int before = named().size();
				send(context, typed);
				if (named().size() > before) System.out.println("DISCLOSURE command '" + typed + "' reached the server");
			}
			if (!named().isEmpty()) throw new AssertionError("Commands of the mod reach the server: " + named());
		}
	}
}
