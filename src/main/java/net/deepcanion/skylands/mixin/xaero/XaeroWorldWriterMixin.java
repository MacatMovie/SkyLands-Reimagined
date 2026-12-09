package net.deepcanion.skylands.mixin.xaero;

import net.deepcanion.skylands.client.XaeroLayerMath;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(targets = "xaero.map.MapWriter", remap = false)
public abstract class XaeroWorldWriterMixin {
    @Shadow private int writingLayer;
    // These primitive slots are verified against 1.47.0 writeChunk, so the
    // ordinary map pays no per-pixel allocation or additional heightmap read.
    @ModifyVariable(method = "writeChunk", at = @At("STORE"), index = 36)
    private boolean skylands$topDown(boolean cave) {
        return !XaeroLayerMath.isFilteredLayer(writingLayer) && cave;
    }
    @ModifyVariable(method = "writeChunk", at = @At("STORE"), index = 38)
    private int skylands$floor(int bottom) {
        return Math.max(bottom, XaeroLayerMath.skyFloor(writingLayer));
    }
    @ModifyVariable(method = "writeChunk", at = @At("STORE"), index = 55)
    private int skylands$ceiling(int top) {
        return Math.min(top, XaeroLayerMath.surfaceTop(writingLayer));
    }
}
