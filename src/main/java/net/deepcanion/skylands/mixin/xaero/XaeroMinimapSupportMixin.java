package net.deepcanion.skylands.mixin.xaero;

import net.deepcanion.skylands.client.XaeroLayerClient;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(targets = "xaero.common.mods.SupportMods", remap = false)
public abstract class XaeroMinimapSupportMixin {
    @Inject(method = "shouldUseWorldMapChunks", at = @At("RETURN"), cancellable = true)
    private void skylands$independentSurface(CallbackInfoReturnable<Boolean> cir) {
        if (XaeroLayerClient.independentMinimap()) cir.setReturnValue(false);
    }
}
