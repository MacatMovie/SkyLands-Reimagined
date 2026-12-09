package net.deepcanion.skylands.mixin.xaero;

import net.deepcanion.skylands.client.XaeroLayerClient;
import net.deepcanion.skylands.client.XaeroLayerMath;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import com.llamalad7.mixinextras.sugar.Local;

@Mixin(targets = "xaero.map.region.MapTileChunk", remap = false)
public abstract class XaeroWorldTileMixin {
    @Unique private int skylands$renderLayer;
    @Unique private XaeroLayerMath.Overlay skylands$renderOverlay;
    @Unique private int skylands$fadeCutoff;
    @Unique private static final String skylands$COLOR = "Lxaero/map/region/MapBlock;getPixelColour([ILxaero/lib/client/level/block/BlockTextureColorUtils;Lnet/minecraft/world/level/Level;Lxaero/map/world/MapDimension;Lnet/minecraft/core/Registry;Lxaero/map/region/MapTileChunk;Lxaero/map/region/MapTileChunk;Lxaero/map/region/MapTileChunk;Lxaero/map/region/MapTileChunk;Lxaero/map/region/MapTile;IIIILnet/minecraft/core/BlockPos$MutableBlockPos;Lnet/minecraft/core/Registry;Lnet/minecraft/core/Registry;FFFLxaero/map/biome/BlockTintProvider;Lxaero/map/MapProcessor;Lxaero/map/region/OverlayManager;IILxaero/map/cache/BlockStateShortShapeCache;Lxaero/map/region/MapUpdateFastConfig;)V";
    @Inject(method = "updateBuffers", at = @At("HEAD"))
    private void skylands$rememberLayer(CallbackInfo ci) {
        skylands$renderLayer = XaeroLayerClient.tileLayer(this);
        skylands$renderOverlay = XaeroLayerMath.overlayForLayer(skylands$renderLayer);
        skylands$fadeCutoff = XaeroLayerMath.cutoffForLayer(skylands$renderLayer);
    }
    @ModifyArg(method = "updateBuffers", at = @At(value = "INVOKE", target = skylands$COLOR), index = 12)
    private int skylands$outdoorColors(int start) {
        return XaeroLayerMath.isFilteredLayer(skylands$renderLayer) ? Integer.MAX_VALUE : start;
    }
    @Inject(method = "updateBuffers", at = @At(value = "INVOKE", target = skylands$COLOR, shift = At.Shift.AFTER))
    private void skylands$fadeGround(CallbackInfo ci, @Local(index = 12) int[] result,
            @Local(index = 35) int height, @Local(index = 36) int topHeight) {
        if (skylands$renderOverlay.opacity() == 0) return;
        XaeroLayerMath.fadeWorldPixel(result, height, topHeight, skylands$fadeCutoff, skylands$renderOverlay);
    }
}
