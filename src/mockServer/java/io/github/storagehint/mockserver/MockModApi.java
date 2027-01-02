package io.github.storagehint.mockserver;

import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import org.jspecify.annotations.NullMarked;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/**
 * Imitates the part of the Hypixel Mod API that names the current game. Players without that mod are not sent anything.
 */
@NullMarked
final class MockModApi {
    private static final Logger Log = LoggerFactory.getLogger("Mock Mod API");
    private static final int ProductionEnvironment = 0;
    private static final int LocationVersion = 1;

    private final Set<UUID> subscribers = new HashSet<>();
    private String game = "SKYBLOCK";

    private record Hello() implements CustomPacketPayload {
        private static final Type<Hello> Type = new Type<>(Identifier.parse("hypixel:hello"));
        private static final StreamCodec<FriendlyByteBuf, Hello> Codec = StreamCodec.of(Hello::write, _ -> new Hello());

        private static void write(FriendlyByteBuf buffer, Hello hello) {
            buffer.writeBoolean(true);
            buffer.writeVarInt(ProductionEnvironment);
        }

        @Override
        public Type<Hello> type() {
            return Type;
        }
    }

    private record Location(String game) implements CustomPacketPayload {
        private static final Type<Location> Type = new Type<>(Identifier.parse("hyevent:location"));
        private static final StreamCodec<FriendlyByteBuf, Location> Codec = StreamCodec.of(Location::write, _ -> new Location(""));

        private static void write(FriendlyByteBuf buffer, Location location) {
            buffer.writeBoolean(true);
            buffer.writeVarInt(LocationVersion);
            buffer.writeUtf("mock1A");
            buffer.writeBoolean(true);
            buffer.writeUtf(location.game);
            // No lobby name, mode or map.
            buffer.writeBoolean(false);
            buffer.writeBoolean(false);
            buffer.writeBoolean(false);
        }

        @Override
        public Type<Location> type() {
            return Type;
        }
    }

    private record Register() implements CustomPacketPayload {
        private static final Type<Register> Type = new Type<>(Identifier.parse("hypixel:register"));
        private static final StreamCodec<FriendlyByteBuf, Register> Codec = StreamCodec.of((_, _) -> {}, Register::read);

        private static Register read(FriendlyByteBuf buffer) {
            buffer.skipBytes(buffer.readableBytes());
            return new Register();
        }

        @Override
        public Type<Register> type() {
            return Type;
        }
    }

    void register() {
        PayloadTypeRegistry.clientboundPlay().register(Hello.Type, Hello.Codec);
        PayloadTypeRegistry.clientboundPlay().register(Location.Type, Location.Codec);
        PayloadTypeRegistry.serverboundPlay().register(Register.Type, Register.Codec);
        ServerPlayNetworking.registerGlobalReceiver(Register.Type, (_, context) -> subscribe(context.player()));
    }

    void join(ServerPlayer player) {
        subscribers.remove(player.getUUID());
        if (ServerPlayNetworking.canSend(player, Hello.Type)) ServerPlayNetworking.send(player, new Hello());
    }

    /**
     * A subscription outlasts a move to another server, which is followed by a new location but no new greeting.
     */
    void move(ServerPlayer player) {
        if (subscribers.contains(player.getUUID())) ServerPlayNetworking.send(player, new Location(game));
    }

    void game(ServerPlayer player, String changed) {
        game = changed;
        move(player);
    }

    private void subscribe(ServerPlayer player) {
        Log.info("Client registered for events");
        subscribers.add(player.getUUID());
        ServerPlayNetworking.send(player, new Location(game));
    }
}
