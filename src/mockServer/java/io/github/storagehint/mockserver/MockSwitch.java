package io.github.storagehint.mockserver;

import net.minecraft.network.Connection;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerConfigurationPacketListenerImpl;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * Imitates a move to another Hypixel server: the player leaves the world and joins again on the same connection.
 */
final class MockSwitch {
    private final Set<UUID> leaving = new HashSet<>();
    private final Set<UUID> arriving = new HashSet<>();

    void start(ServerPlayer player) {
        leaving.add(player.getUUID());
        player.connection.switchToConfig();
    }

    /**
     * Sends players back to the world once their client has confirmed that it left.
     */
    void tick(MinecraftServer server) {
        if (leaving.isEmpty()) return;
        for (Connection connection : List.copyOf(server.getConnection().getConnections())) {
            if (!(connection.getPacketListener() instanceof ServerConfigurationPacketListenerImpl listener)) continue;
            UUID player = listener.getOwner().id();
            if (!leaving.remove(player)) continue;
            arriving.add(player);
            listener.startConfiguration();
        }
    }

    /**
     * Tells whether a player who joins comes from another server, and completes the move.
     */
    boolean finish(ServerPlayer player) {
        leaving.remove(player.getUUID());
        return arriving.remove(player.getUUID());
    }
}
