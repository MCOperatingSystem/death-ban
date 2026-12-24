package net.kinggregv.deathban.smoketest;

import com.mojang.authlib.GameProfile;
import io.netty.channel.ChannelHandler;
import io.netty.channel.embedded.EmbeddedChannel;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.Connection;
import net.minecraft.network.chat.ChatType;
import net.minecraft.network.chat.PlayerChatMessage;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.game.ClientboundDisguisedChatPacket;
import net.minecraft.network.protocol.game.ClientboundPlayerChatPacket;
import net.minecraft.network.protocol.game.ClientboundPlayerCombatKillPacket;
import net.minecraft.network.protocol.game.ClientboundSystemChatPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.List;

/** Players without a real client (their packets are kept for checking) and a list of timed steps. */
final class TestKit {
	private static final Logger LOG = LoggerFactory.getLogger("smoketest");

	interface Step {
		void run(MinecraftServer server) throws Exception;
	}

	private record Timed(int ticksAfterPrevious, Step step) {
	}

	/** A player on the server whose outgoing packets are kept. */
	static final class Fake {
		final ServerPlayer player;
		private final EmbeddedChannel channel;

		private Fake(ServerPlayer player, EmbeddedChannel channel) {
			this.player = player;
			this.channel = channel;
		}

		/** Everything shown to this player in chat since the last call; the death screen's text as "SCREEN:...". */
		String seen() {
			StringBuilder out = new StringBuilder();
			for (Object p; (p = channel.readOutbound()) != null; ) {
				if (p instanceof ClientboundSystemChatPacket c) out.append(c.content().getString()).append('\n');
				else if (p instanceof ClientboundPlayerChatPacket c) out.append(c.body().content()).append('\n');
				else if (p instanceof ClientboundDisguisedChatPacket c) out.append(c.message().getString()).append('\n');
				else if (p instanceof ClientboundPlayerCombatKillPacket c) out.append("SCREEN:").append(c.message().getString()).append('\n');
			}
			return out.toString();
		}

		boolean connected() {
			return channel.isOpen();
		}
	}

	private final List<Timed> steps = new ArrayList<>();
	private final List<Connection> connections = new ArrayList<>();
	private MinecraftServer server;
	private int next;
	private int waited;
	private int checks;

	void step(int ticksAfterPrevious, Step step) {
		steps.add(new Timed(ticksAfterPrevious, step));
	}

	void start() {
		ServerLifecycleEvents.SERVER_STARTED.register(s -> server = s);
		ServerTickEvents.END_SERVER_TICK.register(s -> {
			// what the server does each tick for connections that came in over the network
			for (Connection c : List.copyOf(connections)) {
				if (c.isConnected()) continue;
				connections.remove(c);
				c.handleDisconnection();
			}
			if (server == null || next >= steps.size()) return;
			if (waited++ < steps.get(next).ticksAfterPrevious()) return;
			waited = 0;
			try {
				steps.get(next++).step().run(s);
				if (next < steps.size()) return;
				LOG.info("[smoke test] OK ({} checks)", checks);
			} catch (Throwable t) {
				next = steps.size();
				LOG.error("[smoke test] FAILED at step {}: {}", next, t.toString(), t);
			}
			s.halt(false);
		});
	}

	Fake join(String name, double x, double y, double z) {
		CommonListenerCookie cookie = CommonListenerCookie.createInitial(
				new GameProfile(UUIDUtil.createOfflinePlayerUUID(name), name), false);
		ServerPlayer player = new ServerPlayer(server, server.overworld(), cookie.gameProfile(), cookie.clientInformation());
		player.setPos(x, y, z);
		Connection connection = new Connection(PacketFlow.SERVERBOUND);
		EmbeddedChannel channel = new EmbeddedChannel(new ChannelHandler[]{connection});
		connections.add(connection);
		server.getPlayerList().placeNewPlayer(connection, player, cookie);
		player.setNoGravity(true);
		player.teleportTo(x, y, z);
		return new Fake(player, channel);
	}

	void say(Fake who, String text) {
		server.getPlayerList().broadcastChatMessage(PlayerChatMessage.unsigned(who.player.getUUID(), text), who.player,
				ChatType.bind(ChatType.CHAT, who.player));
	}

	void command(Fake who, String command) {
		server.getCommands().performPrefixedCommand(
				who == null ? server.createCommandSourceStack() : who.player.createCommandSourceStack(), command);
	}

	void check(boolean ok, String what) {
		checks++;
		if (!ok) throw new AssertionError(what);
	}

	void sees(String seen, String text, String who) {
		check(seen.contains(text), who + " should see \"" + text + "\" but saw: " + seen);
	}

	void doesntSee(String seen, String text, String who) {
		check(!seen.contains(text), who + " shouldn't see \"" + text + "\" but saw: " + seen);
	}
}
