package io.github.storagehint.client.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import io.github.storagehint.client.StorageHintClient;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.inventory.tooltip.TooltipComponent;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

import java.util.List;
import java.util.Optional;

@Mixin(AbstractContainerScreen.class)
abstract class AbstractContainerScreenMixin {
    @Shadow
    protected @Nullable Slot hoveredSlot;

    @ModifyExpressionValue(
            method = "extractTooltip",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/screens/inventory/AbstractContainerScreen;getTooltipFromContainerItem(Lnet/minecraft/world/item/ItemStack;)Ljava/util/List;")
    )
    private List<Component> storagehint$addHint(List<Component> lines) {
        return StorageHintClient.addHint((AbstractContainerScreen<?>) (Object) this, hoveredSlot, lines);
    }

    @ModifyExpressionValue(
            method = "extractTooltip",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/ItemStack;getTooltipImage()Ljava/util/Optional;")
    )
    private Optional<TooltipComponent> storagehint$addPreview(Optional<TooltipComponent> image) {
        return StorageHintClient.addPreview((AbstractContainerScreen<?>) (Object) this, hoveredSlot, image);
    }
}
