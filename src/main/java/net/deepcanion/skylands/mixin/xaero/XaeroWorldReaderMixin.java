package net.deepcanion.skylands.mixin.xaero;

import net.deepcanion.skylands.client.XaeroLayerClient;
import net.deepcanion.skylands.client.XaeroLayerMath;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import net.minecraft.server.level.ServerLevel;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArgs;
import org.spongepowered.asm.mixin.injection.invoke.arg.Args;

/** Singleplayer World Map reads saved chunk NBT through a second mapping path.
 * Extend scan depth only inside the reader; leave its byte-sized tile metadata
 * and native cache format untouched. */
@Mixin(targets = "xaero.map.file.worldsave.WorldDataReader", remap = false)
public abstract class XaeroWorldReaderMixin {
    // The inspected reader calls buildTile synchronously from one call site.
    // Keep the sample local to that invocation's thread, not a global map mode.
    @Unique private static final ThreadLocal<XaeroLayerMath.Sample> skylands$sample = new ThreadLocal<>();
    @ModifyArgs(method = "buildTileChunk", at = @At(value = "INVOKE", target = "Lxaero/map/file/worldsave/WorldDataReader;buildTile(Lnet/minecraft/nbt/CompoundTag;Lxaero/map/region/MapTile;Lxaero/map/region/MapTileChunk;IIIIIIZZLnet/minecraft/server/level/ServerLevel;Lnet/minecraft/core/HolderLookup;Lnet/minecraft/core/Registry;Lnet/minecraft/core/Registry;Lnet/minecraft/core/Registry;ZII)Z"))
    private void skylands$expandSurfaceScan(Args args) {
        var current = skylands$sample;
        current.remove();
        int layer = XaeroLayerClient.tileLayer(args.get(2));
        if (!XaeroLayerMath.isFilteredLayer(layer)) return;
        int cutoff = XaeroLayerMath.cutoffForLayer(layer);
        int min = args.get(17);
        ServerLevel world = args.get(11);
        boolean surface = XaeroLayerMath.isSurfaceLayer(layer);
        int top = surface ? cutoff : world.getMaxBuildHeight() - 1;
        int bottom = XaeroLayerMath.isRetiredSkyLayer(layer) ? cutoff + 1 : min;
        current.set(new XaeroLayerMath.Sample(top, bottom));
        args.set(7, top);
        args.set(8, XaeroLayerMath.scanDepth(top, bottom));
    }
    // Exact 1.47.0 bytecode slots: 29 = cave flag, 36 = lower scan
    // boundary, 57 = inclusive per-column top before the native +1.
    // Keep normal top-down color/visibility logic, but restore our bounds
    // explicitly because native surface mode otherwise ignores cave depth.
    @ModifyVariable(method = "buildTile", at = @At("STORE"), index = 29)
    private boolean skylands$topDown(boolean cave) {
        return skylands$sample.get() == null && cave;
    }
    @ModifyVariable(method = "buildTile", at = @At("STORE"), index = 36)
    private int skylands$floor(int bottom) {
        var sample = skylands$sample.get();
        return sample == null ? bottom : Math.max(bottom, sample.bottom());
    }
    @ModifyVariable(method = "buildTile", at = @At("STORE"), index = 57)
    private int skylands$ceiling(int top) {
        var sample = skylands$sample.get();
        return sample == null ? top : Math.min(top, sample.top());
    }
    @Inject(method = "buildTile", at = @At("RETURN"))
    private void skylands$clearSample(CallbackInfoReturnable<Boolean> cir) {
        skylands$sample.remove();
    }
}
