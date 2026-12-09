package net.deepcanion.skylands.mixin.xaero;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.deepcanion.skylands.client.XaeroMinimapLayerBridge;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;

/** Only presentation: do not classify a loaded custom outdoor map as a cave. */
@Mixin(targets = "xaero.common.minimap.MinimapProcessor", remap = false)
public abstract class XaeroMinimapProcessorMixin {
    @WrapOperation(method = "isCaveModeDisplayed", at = @At(value = "INVOKE", target = "Lxaero/common/minimap/write/MinimapWriter;getLoadedCaving()I"))
    private int skylands$outdoorPresentation(@Coerce Object writer, Operation<Integer> original) {
        int nativeStart = original.call(writer);
        return writer instanceof XaeroMinimapLayerBridge bridge && bridge.skylands$loadedFilteredLayer()
                ? Integer.MAX_VALUE : nativeStart;
    }
}
