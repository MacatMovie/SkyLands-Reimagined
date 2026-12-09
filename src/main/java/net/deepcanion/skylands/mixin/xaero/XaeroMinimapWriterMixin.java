package net.deepcanion.skylands.mixin.xaero;

import net.deepcanion.skylands.client.XaeroLayerClient;
import net.deepcanion.skylands.client.XaeroLayerMath;
import net.deepcanion.skylands.client.XaeroMinimapLayerBridge;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.Heightmap;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import com.llamalad7.mixinextras.sugar.Local;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(targets = "xaero.common.minimap.write.MinimapWriter", remap = false)
public abstract class XaeroMinimapWriterMixin implements XaeroMinimapLayerBridge {
    @Shadow private int loadingCaving;
    @Shadow private boolean loadingLegibleCaveMode;
    @Shadow private boolean settingsChanged;
    @Shadow private boolean loadingIgnoreHeightmaps;
    @Unique private XaeroLayerMath.Sample skylands$loadedSample;
    @Shadow private int loadingCaveMapsDepth;
    @Unique private XaeroLayerMath.Sample skylands$selectedSample;
    @Unique private XaeroLayerMath.Sample skylands$loadingSample;
    @Unique private volatile boolean skylands$loadedFiltered;
    @Unique private boolean skylands$manualCave;
    @ModifyVariable(method = "getCaving", at = @At("STORE"), index = 9)
    private boolean skylands$rememberManual(boolean manual) {
        skylands$manualCave = manual;
        return manual;
    }
    @ModifyVariable(method = "getCaving", at = @At("STORE"), index = 13)
    private int skylands$automaticCeiling(int top, double x, double y, double z, Level level) {
        return skylands$manualCave ? top : XaeroLayerClient.caveCeiling(level, false, y, top);
    }

    @Inject(method = "getCaving", at = @At("RETURN"), cancellable = true)
    private void skylands$select(double x, double y, double z, Level level, CallbackInfoReturnable<Integer> cir) {
        skylands$selectedSample = null;
        if (cir.getReturnValueI() != Integer.MAX_VALUE) return; // native cave mode wins
        var sample = XaeroLayerClient.minimapSample(level);
        if (sample == null) return;
        skylands$selectedSample = sample;
        cir.setReturnValue(sample.top());
    }
    // Snapshot the settings at the beginning of each native write pass. A mode
    // switch during a partially completed tile must not change its scan depth.
    @Inject(method = "writeChunk", at = @At(value = "FIELD", target = "Lxaero/common/minimap/write/MinimapWriter;loadingCaving:I", opcode = Opcodes.PUTFIELD, shift = At.Shift.AFTER))
    private void skylands$rememberSampling(CallbackInfoReturnable<Boolean> cir) {
        var selected = skylands$selectedSample;
        skylands$loadingSample = selected != null && selected.top() == loadingCaving ? selected : null;
        if (!java.util.Objects.equals(skylands$loadedSample, skylands$loadingSample)) settingsChanged = true;
    }
    // Native writeChunk narrows the map rectangle for cave layers. Only the
    // first two reads of each field (the rectangle calculation) need outdoor
    // semantics; later reads must keep the actual finite sample/cache height.
    @ModifyExpressionValue(method = "writeChunk", at = {
            @At(value = "FIELD", target = "Lxaero/common/minimap/write/MinimapWriter;loadingCaving:I", opcode = Opcodes.GETFIELD, ordinal = 0),
            @At(value = "FIELD", target = "Lxaero/common/minimap/write/MinimapWriter;loadingCaving:I", opcode = Opcodes.GETFIELD, ordinal = 1)
    }, require = 2)
    private int skylands$outdoorLoadingRange(int nativeStart) {
        return XaeroLayerMath.rangeCaving(nativeStart, skylands$loadingSample != null);
    }
    @ModifyExpressionValue(method = "writeChunk", at = {
            @At(value = "FIELD", target = "Lxaero/common/minimap/write/MinimapWriter;loadedCaving:I", opcode = Opcodes.GETFIELD, ordinal = 0),
            @At(value = "FIELD", target = "Lxaero/common/minimap/write/MinimapWriter;loadedCaving:I", opcode = Opcodes.GETFIELD, ordinal = 1)
    }, require = 2)
    private int skylands$outdoorLoadedRange(int nativeStart) {
        return XaeroLayerMath.rangeCaving(nativeStart, skylands$loadedSample != null);
    }
    @Inject(method = "writeChunk", at = @At(value = "FIELD", target = "Lxaero/common/minimap/write/MinimapWriter;loadingLegibleCaveMode:Z", opcode = Opcodes.PUTFIELD, shift = At.Shift.AFTER))
    private void skylands$outdoorLighting(CallbackInfoReturnable<Boolean> cir) {
        if (skylands$loadingSample != null) loadingLegibleCaveMode = false;
    }
    @Inject(method = "writeChunk", at = @At(value = "FIELD", target = "Lxaero/common/minimap/write/MinimapWriter;loadingCaveMapsDepth:I", opcode = Opcodes.PUTFIELD, shift = At.Shift.AFTER))
    private void skylands$depth(CallbackInfoReturnable<Boolean> cir) {
        if (skylands$loadingSample != null) loadingCaveMapsDepth = skylands$loadingSample.depth();
    }
    @Inject(method = "writeChunk", at = @At(value = "FIELD", target = "Lxaero/common/minimap/write/MinimapWriter;loadedCaving:I", opcode = Opcodes.PUTFIELD, shift = At.Shift.AFTER))
    private void skylands$publishLayer(CallbackInfoReturnable<Boolean> cir) {
        skylands$loadedFiltered = skylands$loadingSample != null;
        skylands$loadedSample = skylands$loadingSample;
    }
    @Inject(method = "beforeWriting", at = @At(value = "FIELD", target = "Lxaero/common/minimap/write/MinimapWriter;loadedCaving:I", opcode = Opcodes.PUTFIELD, shift = At.Shift.AFTER))
    private void skylands$nativeBridge(CallbackInfoReturnable<Boolean> cir) {
        skylands$loadedFiltered = false;
        skylands$loadedSample = null;
    }
    @ModifyVariable(method = "loadBlockColor", at = @At("STORE"), index = 66)
    private int skylands$boundedHeightmap(int top, int playerY, Level world, int x, int z, LevelChunk chunk) {
        if (skylands$loadingSample == null || loadingIgnoreHeightmaps) return top;
        int height = chunk.getHeight(Heightmap.Types.WORLD_SURFACE, x, z);
        return height < world.getMinBuildHeight() ? top : Math.min(top, height);
    }
    // loadBlockColor has already resolved the finite top and bottom using the
    // custom caving/depth values. Only the subsequent search should use native
    // top-down semantics, so an opaque block at the cutoff is not skipped as
    // a cave ceiling. Preserve the caving value used for native cache refresh.
    @ModifyArg(method = "loadBlockColor", at = @At(value = "INVOKE", target = "Lxaero/common/minimap/write/MinimapWriter;findBlock(Lnet/minecraft/world/level/Level;Lnet/minecraft/world/level/chunk/LevelChunk;IIIIIZLnet/minecraft/core/BlockPos$MutableBlockPos;Lnet/minecraft/core/BlockPos$MutableBlockPos;IZLjava/util/List;Ljava/util/List;IZLjava/util/List;ZZLnet/minecraft/core/BlockPos$MutableBlockPos;Z)Lnet/minecraft/world/level/block/Block;"), index = 6)
    private int skylands$topDownSearch(int nativeCaving) {
        var sample = skylands$loadingSample;
        return sample != null && sample.top() == nativeCaving ? Integer.MAX_VALUE : nativeCaving;
    }
    // Native depth shading and legible-cave colour calculation still see the
    // finite sampling start. Normalize only the rendering branch after findBlock.
    @ModifyVariable(method = "loadBlockColor", at = @At(value = "FIELD", target = "Lxaero/common/minimap/write/MinimapWriter;sun:I", opcode = Opcodes.GETFIELD, ordinal = 0), argsOnly = true, index = 26)
    private int skylands$outdoorColorStart(int nativeStart) {
        return skylands$loadingSample != null ? Integer.MAX_VALUE : nativeStart;
    }
    // The RGB arrays are fresh only on the non-reuse path. Do not repeatedly fade cached pixels.
    @Inject(method = "loadBlockColor", at = @At(value = "INVOKE", target = "Lxaero/common/minimap/write/MinimapWriter;notEmptyColor([I[I[I)Z"))
    private void skylands$fadeGround(CallbackInfoReturnable<Object> cir,
            @Local(index = 80) int height, @Local(index = 96) boolean reused,
            @Local(argsOnly = true, index = 40) int[] red,
            @Local(argsOnly = true, index = 41) int[] green,
            @Local(argsOnly = true, index = 42) int[] blue,
            @Local(argsOnly = true, index = 27) int levels) {
        var sample = skylands$loadingSample;
        if (sample == null || !sample.faded() || reused || !XaeroLayerMath.fadePixel(height, sample.fadeCutoff())) return;
        for (int i = 0; i < levels; i++) {
            if ((red[i] | green[i] | blue[i]) == 0) continue;
            red[i] = sample.overlay().blend(red[i]); green[i] = sample.overlay().blend(green[i]); blue[i] = sample.overlay().blend(blue[i]);
        }
    }
    @Override public boolean skylands$loadedFilteredLayer() { return skylands$loadedFiltered; }
}
