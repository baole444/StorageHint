package io.github.storagehint.mockserver;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import net.fabricmc.api.DedicatedServerModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.scores.DisplaySlot;
import net.minecraft.world.scores.Objective;
import net.minecraft.world.scores.Scoreboard;
import net.minecraft.world.scores.criteria.ObjectiveCriteria;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.BiConsumer;

/**
 * Imitates what SkyBlock sends about a player's profile and storage, so the mod can be tried without the real server.
 * <p>
 * Players can use {@code /storage}, {@code /enderchest <page>} and {@code /backpack <page>}. {@code /skyblockmenu} opens the
 * menu that leads to Rift Storage, and {@code /riftstorage [page]} opens Rift Storage, which has a single page if no page is
 * given. {@code /switch} imitates a move to another Hypixel server. The system property {@code mockserver.script} lists steps to run for each player who connects, for
 * example {@code enderchest 1,close,switch,storage}.
 * The step {@code sidebar <title>} changes the title of the sidebar, as if the player had moved to another game, and
 * {@code game <type>} changes the game that the Hypixel Mod API names, for example {@code game HOUSING}.
 */
public final class MockServer implements DedicatedServerModInitializer {
    private static final Logger Log = LoggerFactory.getLogger("Mock Server");
    private static final String Profile = "00000000-0000-4000-8000-00000000000a";
    private static final String SidebarName = "mock_sidebar";
    private static final String SkyBlockTitle = "§f§lSKYBLOCK§B§L CO-OP";
    private static final int FirstStepTicks = 100;
    private static final int StepTicks = 40;

    private final List<Step> steps = new ArrayList<>();
    private final MockModApi modApi = new MockModApi();
    private final MockSwitch moves = new MockSwitch();
    private int tick;

    private record Step(int tick, UUID player, String action) {}

    @Override
    public void onInitializeServer() {
        modApi.register();
        ServerLifecycleEvents.SERVER_STARTED.register(server -> showSidebar(server, SkyBlockTitle));
        ServerPlayConnectionEvents.JOIN.register((listener, _, _) -> join(listener.player));
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            runSteps(server);
            moves.tick(server);
        });
        CommandRegistrationCallback.EVENT.register((dispatcher, _, _) -> {
            dispatcher.register(Commands.literal("storage").executes(context -> {
                MockMenus.openStorage(context.getSource().getPlayerOrException());
                return 1;
            }));
            dispatcher.register(Commands.literal("skyblockmenu").executes(context -> {
                MockMenus.openSkyBlockMenu(context.getSource().getPlayerOrException());
                return 1;
            }));
            dispatcher.register(Commands.literal("patchnotes").executes(context -> {
                MockMenus.openPatchNotes(context.getSource().getPlayerOrException());
                return 1;
            }));
            dispatcher.register(Commands.literal("switch").executes(context -> {
                moves.start(context.getSource().getPlayerOrException());
                return 1;
            }));
            dispatcher.register(pageCommand("enderchest", MockMenus::openEnderChest));
            dispatcher.register(pageCommand("backpack", MockMenus::openBackpack));
            dispatcher.register(pageCommand("riftstorage", MockMenus::openRiftStorage).executes(context -> {
                MockMenus.openRiftStorage(context.getSource().getPlayerOrException());
                return 1;
            }));
        });
    }

    private static LiteralArgumentBuilder<CommandSourceStack> pageCommand(String name, BiConsumer<ServerPlayer, Integer> open) {
        return Commands.literal(name).then(Commands.argument("page", IntegerArgumentType.integer(1, 18)).executes(context -> {
            open.accept(context.getSource().getPlayerOrException(), IntegerArgumentType.getInteger(context, "page"));
            return 1;
        }));
    }

    private void join(ServerPlayer player) {
        boolean moved = moves.finish(player);
        if (moved) modApi.move(player);
        else modApi.join(player);

        player.sendSystemMessage(Component.literal("You are playing on profile: ").withStyle(ChatFormatting.GREEN)
                .append(Component.literal("Papaya").withStyle(ChatFormatting.YELLOW)));
        player.sendSystemMessage(Component.literal("Profile ID: " + Profile).withStyle(ChatFormatting.DARK_GRAY));

        if (!moved) scheduleScript(player.getUUID());
    }

    private void scheduleScript(UUID player) {
        steps.removeIf(step -> step.player.equals(player));
        int due = tick + FirstStepTicks;
        for (String action : System.getProperty("mockserver.script", "").split(",")) {
            if (action.isBlank()) continue;
            steps.add(new Step(due, player, action.strip()));
            due += StepTicks;
        }
    }

    private static void showSidebar(MinecraftServer server, String title) {
        Scoreboard scoreboard = server.getScoreboard();
        Objective sidebar = scoreboard.getObjective(SidebarName);
        if (sidebar == null) {
            sidebar = scoreboard.addObjective(SidebarName, ObjectiveCriteria.DUMMY, Component.empty(), ObjectiveCriteria.RenderType.INTEGER, false, null);
        }

        sidebar.setDisplayName(Component.literal(title));
        scoreboard.setDisplayObjective(DisplaySlot.SIDEBAR, sidebar);
    }

    private void runSteps(MinecraftServer server) {
        tick++;
        List<Step> due = steps.stream().filter(step -> step.tick <= tick).toList();
        steps.removeAll(due);
        for (Step step : due) {
            ServerPlayer player = server.getPlayerList().getPlayer(step.player);
            if (player != null) run(player, step.action);
        }
    }

    private void run(ServerPlayer player, String action) {
        String[] words = action.split(" ");
        String argument = action.substring(words[0].length()).strip();
        Log.info("Step: {}", action);

        switch (words[0]) {
            case "storage" -> MockMenus.openStorage(player);
            case "enderchest" -> MockMenus.openEnderChest(player, Integer.parseInt(words[1]));
            case "backpack" -> MockMenus.openBackpack(player, Integer.parseInt(words[1]));
            case "skyblockmenu" -> MockMenus.openSkyBlockMenu(player);
            case "riftstorage" -> {
                if (argument.isEmpty()) MockMenus.openRiftStorage(player);
                else MockMenus.openRiftStorage(player, Integer.parseInt(argument));
            }
            case "sidebar" -> showSidebar(player.level().getServer(), argument);
            case "game" -> modApi.game(player, argument);
            case "close" -> player.closeContainer();
            case "switch" -> moves.start(player);
            default -> Log.warn("Unknown step: {}", action);
        }
    }
}
