package net.kinggregv.deathban;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.players.UserBanListEntry;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** A player who dies is banned. The ban is on the server's normal ban list, so /pardon undoes it. */
public final class DeathBan implements ModInitializer {
	public static final Logger LOG = LoggerFactory.getLogger("Death Ban");

	/** Who died this tick, and what to tell them. They're disconnected once the tick is over. */
	private static final Map<ServerPlayer, Component> KICK = new LinkedHashMap<>();

	@Override
	public void onInitialize() {
		ServerTickEvents.END_SERVER_TICK.register(DeathBan::kickTheDead);
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> KICK.clear());
	}

	/**
	 * The ban goes by the profile of whoever died, so a simulated player standing in for someone
	 * who logged off (same name and UUID) gets that person banned.
	 */
	public static void died(MinecraftServer server, ServerPlayer player, Component deathMessage) {
		String how = deathMessage.getString();
		server.getPlayerList().getBans().add(new UserBanListEntry(player.nameAndId(), null, "Death Ban", null, how));
		LOG.info("Banned {}: {}", player.getGameProfile().name(), how);
		KICK.put(player, Component.literal("You died, so you're banned from this server.\n\n").append(deathMessage));
	}

	private static void kickTheDead(MinecraftServer server) {
		if (KICK.isEmpty()) return;
		List<Map.Entry<ServerPlayer, Component>> dead = new ArrayList<>(KICK.entrySet());
		KICK.clear();
		for (Map.Entry<ServerPlayer, Component> e : dead) {
			ServerPlayer player = e.getKey();
			// already gone if it was a simulated player or they quit
			if (server.getPlayerList().getPlayer(player.getUUID()) == player) player.connection.disconnect(e.getValue());
		}
	}
}
