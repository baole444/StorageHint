package io.github.storagehint.client.command;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import io.github.storagehint.client.StorageHintClient;
import io.github.storagehint.client.config.ConfigScreen;
import io.github.storagehint.client.config.PreviewStyle;
import io.github.storagehint.client.config.StorageHintConfig;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.loader.api.metadata.ModMetadata;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

import java.net.URI;
import java.util.function.BiFunction;
import java.util.function.Consumer;
import java.util.function.Predicate;
import java.util.function.Supplier;

import static net.fabricmc.fabric.api.client.command.v2.ClientCommands.literal;

/**
 * The {@code /storagehint} command, which shows and changes the player's settings. It runs on the client only.
 * @implNote Every word of the command must do something when it comes last. The game sends an incomplete client command to the server.
 */
public final class StorageHintCommand {
    private static final String Name = "storagehint";
    private static final String CompactView = "compact-view";

    private final Supplier<StorageHintConfig> config;
    private final Consumer<StorageHintConfig> change;

    /**
     * Creates the command.
     * @param config gives the settings in use
     * @param change applies and saves changed settings
     */
    public StorageHintCommand(Supplier<StorageHintConfig> config, Consumer<StorageHintConfig> change) {
        this.config = config;
        this.change = change;
    }

    /**
     * Adds the command to the game.
     * @param dispatcher the client's commands
     */
    public void register(CommandDispatcher<FabricClientCommandSource> dispatcher) {
        dispatcher.register(literal(Name)
                .executes(run(StorageHintCommand::showInfo))
                .then(literal("help").executes(run(StorageHintCommand::showHelp)))
                .then(literal("config").executes(run(StorageHintCommand::openConfig)))
                .then(literal("cfg").executes(run(StorageHintCommand::openConfig)))
                .then(style())
                .then(compactView()));
    }

    private LiteralArgumentBuilder<FabricClientCommandSource> style() {
        LiteralArgumentBuilder<FabricClientCommandSource> command = literal("style").executes(run(this::showStyle));
        for (PreviewStyle style : PreviewStyle.values()) {
            command.then(literal(style.id).executes(run(source -> useStyle(source, style))));
        }
        return command;
    }

    private LiteralArgumentBuilder<FabricClientCommandSource> compactView() {
        LiteralArgumentBuilder<FabricClientCommandSource> command = literal(CompactView).executes(run(this::showOptions));
        for (CompactOption option : CompactOption.values()) {
            command.then(literal(option.id)
                    .executes(run(source -> showOption(source, option)))
                    .then(literal("on").executes(run(source -> setOption(source, option, true))))
                    .then(literal("off").executes(run(source -> setOption(source, option, false)))));
        }
        return command;
    }

    private static void showInfo(FabricClientCommandSource source) {
        ModMetadata mod = FabricLoader.getInstance().getModContainer(StorageHintClient.ModId).orElseThrow().getMetadata();
        source.sendFeedback(ChatMessages.message(
                "storagehint.command.info",
                ChatMessages.value(Component.literal(mod.getVersion().getFriendlyString()))
        ));
        mod.getContact().get("sources").ifPresent(address -> source.sendFeedback(ChatMessages.line(
                "storagehint.command.info.source",
                ChatMessages.link(Component.literal(address), new ClickEvent.OpenUrl(URI.create(address)), text("info.source.hint"))
        )));
        source.sendFeedback(ChatMessages.line("storagehint.command.info.help", runLink("help", text("info.help.hint"))));
    }

    private static void showHelp(FabricClientCommandSource source) {
        source.sendFeedback(ChatMessages.message("storagehint.command.help"));
        showUsage(source, "", "", "info");
        showUsage(source, " help", "", "help");
        showUsage(source, " config", "", "config");
        showUsage(source, " style", " [grid/compact]", "style");
        showUsage(source, " " + CompactView + " " + CompactOption.Name.id, " [on/off]", "name");
        showUsage(source, " " + CompactView + " " + CompactOption.ViewAll.id, " [on/off]", "view_all");
    }

    private static void showUsage(FabricClientCommandSource source, String words, String choices, String description) {
        String command = "/" + Name + words;
        String typed = choices.isEmpty() ? command : command + " ";
        source.sendFeedback(ChatMessages.line(
                "storagehint.command.help.entry",
                ChatMessages.clickable(Component.literal(command + choices), new ClickEvent.SuggestCommand(typed), text("help.hint")),
                text("help." + description)
        ));
    }

    /**
     * The chat screen closes itself after the command, so the config screen has to wait for that.
     */
    private static void openConfig(FabricClientCommandSource source) {
        Minecraft client = source.getClient();
        client.schedule(() -> client.gui.setScreen(new ConfigScreen(null)));
    }

    private void showStyle(FabricClientCommandSource source) {
        source.sendFeedback(ChatMessages.message("storagehint.command.style", styleName(config.get().previewStyle())));
    }

    private void useStyle(FabricClientCommandSource source, PreviewStyle style) {
        change.accept(config.get().withPreviewStyle(style));
        source.sendFeedback(ChatMessages.message("storagehint.command.style.changed", styleName(style)));
    }

    private void showOptions(FabricClientCommandSource source) {
        source.sendFeedback(optionState(CompactOption.Name));
        source.sendFeedback(withStyleNote(optionState(CompactOption.ViewAll)));
    }

    private void showOption(FabricClientCommandSource source, CompactOption option) {
        source.sendFeedback(withStyleNote(optionState(option)));
    }

    private MutableComponent optionState(CompactOption option) {
        return ChatMessages.message("storagehint.command.option", option.label(), ChatMessages.state(option.value.test(config.get())));
    }

    private void setOption(FabricClientCommandSource source, CompactOption option, boolean on) {
        change.accept(option.change.apply(config.get(), on));
        source.sendFeedback(withStyleNote(ChatMessages.message("storagehint.command.option.changed", option.label(), ChatMessages.state(on))));
    }

    /**
     * Tells the player if an option of the compact style has no effect yet, and offers to switch to that style.
     */
    private Component withStyleNote(MutableComponent message) {
        if (config.get().previewStyle() == PreviewStyle.Compact) return message;
        return message.append(CommonComponents.SPACE).append(ChatMessages.link(
                text("compact_unused"),
                new ClickEvent.RunCommand("/" + Name + " style " + PreviewStyle.Compact.id),
                text("compact_unused.hint")
        ));
    }

    private static Component runLink(String words, Component hint) {
        String command = "/" + Name + " " + words;
        return ChatMessages.link(Component.literal(command), new ClickEvent.RunCommand(command), hint);
    }

    private static Component styleName(PreviewStyle style) {
        return ChatMessages.value(text("style." + style.id));
    }

    private static Component text(String key) {
        return Component.translatable("storagehint.command." + key);
    }

    private static Command<FabricClientCommandSource> run(Consumer<FabricClientCommandSource> action) {
        return context -> {
            action.accept(context.getSource());
            return Command.SINGLE_SUCCESS;
        };
    }

    /**
     * A setting that only affects the compact style.
     */
    private enum CompactOption {
        Name("name", "item_names", StorageHintConfig::itemNames, StorageHintConfig::withItemNames),
        ViewAll("view-all", "view_all", StorageHintConfig::viewAll, StorageHintConfig::withViewAll);

        private final String id;
        private final String label;
        private final Predicate<StorageHintConfig> value;
        private final BiFunction<StorageHintConfig, Boolean, StorageHintConfig> change;

        CompactOption(String id, String label, Predicate<StorageHintConfig> value, BiFunction<StorageHintConfig, Boolean, StorageHintConfig> change) {
            this.id = id;
            this.label = label;
            this.value = value;
            this.change = change;
        }

        private Component label() {
            return ChatMessages.setting("storagehint.config." + label);
        }
    }
}
