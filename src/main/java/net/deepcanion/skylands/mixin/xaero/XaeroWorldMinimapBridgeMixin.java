package net.deepcanion.skylands.mixin.xaero;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.deepcanion.skylands.client.XaeroMinimapLayerBridge;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;

@Mixin(targets = "xaero.map.mods.SupportXaeroMinimap", remap = false)
public abstract class XaeroWorldMinimapBridgeMixin {
    @WrapOperation(method = "getUsedCaving", at = @At(value = "INVOKE", target = "Lxaero/common/minimap/write/MinimapWriter;getLoadedCaving()I"))
    private int skylands$nativeCaveOnly(@Coerce Object writer, Operation<Integer> original) {
        int nativeStart = original.call(writer);
        return writer instanceof XaeroMinimapLayerBridge bridge && bridge.skylands$loadedFilteredLayer()
                ? Integer.MAX_VALUE : nativeStart;
    }
}
