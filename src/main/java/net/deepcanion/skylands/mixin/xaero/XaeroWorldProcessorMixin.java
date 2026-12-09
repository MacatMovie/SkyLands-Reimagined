package net.deepcanion.skylands.mixin.xaero;

import net.deepcanion.skylands.client.XaeroLayerClient;
import net.deepcanion.skylands.client.XaeroLayerMath;
import net.minecraft.client.multiplayer.ClientLevel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(targets = "xaero.map.MapProcessor", remap = false)
public abstract class XaeroWorldProcessorMixin {
    @Shadow private ClientLevel world;
    @Unique private ThreadLocal<Integer> skylands$sampleStart;
    @Unique private synchronized ThreadLocal<Integer> skylands$sampleStart() {
        if (skylands$sampleStart == null) skylands$sampleStart = new ThreadLocal<>();
        return skylands$sampleStart;
    }

    // Both synthetic layers are outdoor maps, not native underground maps.
    // Xaero 1.47.0 selects cave ambient brightness for any non-MAX layer
    // in a dimension with skylight. Change only this method's argument;
    // its actual selected layer, cache, settings and real cave mode stay intact.
    @ModifyVariable(method = "getBrightness(ILnet/minecraft/client/multiplayer/ClientLevel;Z)F",
            at = @At("HEAD"), argsOnly = true, ordinal = 0)
    private int skylands$outdoorBrightness(int layer) {
        return XaeroLayerMath.isFilteredLayer(layer) ? Integer.MAX_VALUE : layer;
    }

    // Native cave mode retains priority. The synthetic input maps to a dedicated
    // native cache ID, but never becomes the actual terrain sampling altitude.
    @ModifyArg(method = "updateCaveStart", at = @At(value = "INVOKE", target = "Lxaero/map/MapProcessor;getCaveLayer(I)I"), index = 0)
    private int skylands$selectLayer(int nativeStart) {
        var sampleStart = skylands$sampleStart();
        sampleStart.remove();
        if (nativeStart != Integer.MAX_VALUE || world == null) return nativeStart;
        int layer = XaeroLayerClient.selectedLayer(world, true);
        if (!XaeroLayerMath.isFilteredLayer(layer) || !XaeroLayerClient.worldMapDimensionMatches(this, world)) return nativeStart;
        sampleStart.set(XaeroLayerMath.isSkyLayer(layer) ? world.getMaxBuildHeight() - 1 : XaeroLayerMath.cutoffForLayer(layer));
        return layer << 4;
    }
    @ModifyArg(method = "updateCaveStart", at = @At(value = "INVOKE", target = "Lxaero/map/region/MapLayer;setCaveStart(I)V"), index = 0)
    private int skylands$actualCutoff(int nativeStart) {
        var sampleStart = skylands$sampleStart();
        Integer cutoff = sampleStart.get();
        sampleStart.remove();
        return cutoff == null ? nativeStart : cutoff;
    }
}
