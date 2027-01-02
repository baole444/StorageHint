package io.github.storagehint.client.command;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.*;

/**
 * Builds the mod's chat messages, ensure consistency.
 * <p>
 * The text is grey and follows a yellow prefix.
 */
public final class ChatMessages {
    private static final String Prefix = "[StorageHint]";

    private ChatMessages() {}

    /**
     * Creates a message that starts with the mod's prefix.
     * @param key the translation key of the text
     * @param arguments the values to insert into the text
     * @return the message
     */
    public static MutableComponent message(String key, Object... arguments) {
        return message(line(key, arguments));
    }

    /**
     * Creates a message that starts with the mod's prefix.
     * @param text the text, which is grey where it has no colour of its own
     * @return the message
     */
    public static MutableComponent message(Component text) {
        return Component.empty()
                .append(Component.literal(Prefix).withStyle(ChatFormatting.YELLOW))
                .append(CommonComponents.SPACE)
                .append(Component.empty().withStyle(ChatFormatting.GRAY).append(text));
    }

    /**
     * Creates a further line of a message, without the prefix.
     * @param key the translation key of the text
     * @param arguments the values to insert into the text
     * @return the line
     */
    public static MutableComponent line(String key, Object... arguments) {
        return Component.translatable(key, arguments).withStyle(ChatFormatting.GRAY);
    }

    /**
     * Colours the name of a setting.
     * @param key the translation key of the name
     * @return the orange name
     */
    public static Component setting(String key) {
        return Component.translatable(key).withStyle(ChatFormatting.GOLD);
    }

    /**
     * Names the state of a setting that is on or off.
     * @param on whether the setting is on
     * @return a green {@code ON} or a light red {@code OFF}
     */
    public static Component state(boolean on) {
        return CommonComponents.optionStatus(on).copy().withStyle(on ? ChatFormatting.GREEN : ChatFormatting.RED);
    }

    /**
     * Colours a value other than on or off.
     * @param value the value
     * @return the aqua value
     */
    public static Component value(Component value) {
        return value.copy().withStyle(ChatFormatting.AQUA);
    }

    /**
     * Makes text clickable and underlines it, allows it to stand out from the surrounding text.
     * @param text the text
     * @param action what a click does
     * @param hint the text to show while the pointer is on it
     * @return the underlined aqua text
     */
    public static Component link(Component text, ClickEvent action, Component hint) {
        return clickable(text, action, hint).withStyle(ChatFormatting.UNDERLINE);
    }

    /**
     * Makes text clickable without underlining it, for lists where every entry is clickable.
     * @param text the text
     * @param action what a click does
     * @param hint the text to show while the pointer is on it
     * @return the aqua text
     */
    public static MutableComponent clickable(Component text, ClickEvent action, Component hint) {
        return text.copy().withStyle(style -> style
                .withColor(ChatFormatting.AQUA)
                .withClickEvent(action)
                .withHoverEvent(new HoverEvent.ShowText(hint)));
    }
}
