package io.github.storagehint.mockserver;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import net.fabricmc.api.DedicatedServerModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BiConsumer;

/**
 * Imitates what SkyBlock sends about a player's profile and storage, so the mod can be tried without the real server.
 * <p>
 * Players can use {@code /storage}, {@code /enderchest <page>} and {@code /backpack <page>}. The system property
 * {@code mockserver.script} lists steps to run for each player who joins, for example {@code enderchest 1,close,backpack 2}.
 */
public final class MockServer implements DedicatedServerModInitializer {
    private static final Logger Log = LoggerFactory.getLogger("Mock Server");
    private static final String Profile = "00000000-0000-4000-8000-00000000000a";
    private static final int FirstStepTicks = 100;
    private static final int StepTicks = 40;

    private final List<Step> steps = new ArrayList<>();
    private int tick;

    private record Step(int tick, ServerPlayer player, String action) {}

    @Override
    public void onInitializeServer() {
        ServerPlayConnectionEvents.JOIN.register((listener, _, _) -> join(listener.player));
        ServerTickEvents.END_SERVER_TICK.register(_ -> runSteps());
        CommandRegistrationCallback.EVENT.register((dispatcher, _, _) -> {
            dispatcher.register(Commands.literal("storage").executes(context -> {
                MockMenus.openStorage(context.getSource().getPlayerOrException());
                return 1;
            }));
            dispatcher.register(pageCommand("enderchest", MockMenus::openEnderChest));
            dispatcher.register(pageCommand("backpack", MockMenus::openBackpack));
        });
    }

    private static LiteralArgumentBuilder<CommandSourceStack> pageCommand(String name, BiConsumer<ServerPlayer, Integer> open) {
        return Commands.literal(name).then(Commands.argument("page", IntegerArgumentType.integer(1, 18)).executes(context -> {
            open.accept(context.getSource().getPlayerOrException(), IntegerArgumentType.getInteger(context, "page"));
            return 1;
        }));
    }

    private void join(ServerPlayer player) {
        player.sendSystemMessage(Component.literal("You are playing on profile: ").withStyle(ChatFormatting.GREEN)
                .append(Component.literal("Papaya").withStyle(ChatFormatting.YELLOW)));
        player.sendSystemMessage(Component.literal("Profile ID: " + Profile).withStyle(ChatFormatting.DARK_GRAY));

        int due = tick + FirstStepTicks;
        for (String action : System.getProperty("mockserver.script", "").split(",")) {
            if (action.isBlank()) continue;
            steps.add(new Step(due, player, action.strip()));
            due += StepTicks;
        }
    }

    private void runSteps() {
        tick++;
        List<Step> due = steps.stream().filter(step -> step.tick <= tick).toList();
        steps.removeAll(due);
        due.stream().filter(step -> !step.player.hasDisconnected()).forEach(MockServer::run);
    }

    private static void run(Step step) {
        String[] words = step.action.split(" ");
        Log.info("Step: {}", step.action);

        switch (words[0]) {
            case "storage" -> MockMenus.openStorage(step.player);
            case "enderchest" -> MockMenus.openEnderChest(step.player, Integer.parseInt(words[1]));
            case "backpack" -> MockMenus.openBackpack(step.player, Integer.parseInt(words[1]));
            case "close" -> step.player.closeContainer();
            default -> Log.warn("Unknown step: {}", step.action);
        }
    }
}
