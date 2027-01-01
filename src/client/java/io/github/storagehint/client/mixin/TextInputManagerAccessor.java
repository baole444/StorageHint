package io.github.storagehint.client.mixin;

import com.mojang.blaze3d.platform.TextInputManager;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/**
 * Reads which text field receives typed text.
 */
@Mixin(TextInputManager.class)
public interface TextInputManagerAccessor {
    @Accessor("owner")
    @Nullable Object storagehint$owner();
}
