package io.github.storagehint.client;

import net.hypixel.data.type.GameType;
import net.hypixel.modapi.HypixelModAPI;
import net.hypixel.modapi.packet.impl.clientbound.event.ClientboundLocationPacket;

/**
 * Learns the current game from the Hypixel Mod API. This class can only be used while that mod is installed.
 */
final class HypixelLocation {
    static final String ModId = "hypixel-mod-api";

    private HypixelLocation() {}

    /**
     * Asks Hypixel to name the game after every move to another server.
     * @param check receives the answers
     */
    static void reportTo(SkyBlockCheck check) {
        HypixelModAPI api = HypixelModAPI.getInstance();
        api.createHandler(ClientboundLocationPacket.class, location -> check.reported = isSkyBlock(location));
        api.subscribeToEventPacket(ClientboundLocationPacket.class);
    }

    private static boolean isSkyBlock(ClientboundLocationPacket location) {
        return location.getServerType().filter(type -> type == GameType.SKYBLOCK).isPresent();
    }
}
