package net.deepcanion.skylands.mixin.scalablelux;

import java.util.Set;
import java.util.BitSet;
import net.deepcanion.skylands.lighting.ScalableLuxColumns;
import net.deepcanion.skylands.lighting.ScalableLuxDiagnostics;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.deepcanion.skylands.lighting.ScalableLuxSkyQueue;
import net.deepcanion.skylands.lighting.SkyLandsSkyLight;
import net.deepcanion.skylands.worldgen.VerticalLayout;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.LightChunkGetter;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Adds a second source using ScalableLux's own downward propagation.
 * Runs within the engine's existing cache ownership and before its caller
 * publishes light. Never allocates light storage or touches block light. */
@Pseudo
@Mixin(targets = "ca.spottedleaf.starlight.common.light.SkyStarLightEngine", remap = false)
public abstract class ScalableLuxSkyEngineMixin {
    @Shadow protected abstract int tryPropagateSkylight(BlockGetter world, int x, int startY,
                                                       int z, boolean extrude, boolean delay);
    @Shadow protected abstract int getLightLevelExtruded(int x, int y, int z);
    @Unique private boolean skylands$virtualSourceCall;
    @Unique private boolean skylands$diagActive;
    @Unique private int skylands$forcedChecks;

    // Only the artificial invocation may bypass the initial source check.
    // Native downward opacity and sided-occlusion checks still run normally.
    @ModifyExpressionValue(method = "tryPropagateSkylight", at = @At(value = "INVOKE",
            target = "Lca/spottedleaf/starlight/common/light/SkyStarLightEngine;getLightLevelExtruded(III)I", ordinal = 0))
    private int skylands$virtualSkyEntry(int original) {
        if (skylands$virtualSourceCall && skylands$diagActive) skylands$forcedChecks++;
        return skylands$virtualSourceCall ? 15 : original;
    }

    @Inject(method = "lightChunk", at = @At("RETURN"))
    private void skylands$seedGeneratedChunk(LightChunkGetter access, ChunkAccess chunk,
                                              boolean needsEdgeChecks, CallbackInfo ci) {
        ScalableLuxSkyQueue queue = (ScalableLuxSkyQueue) this;
        String reason = SkyLandsSkyLight.scalableLuxEligibility(queue.skylands$lightingWorld(), chunk);
        ScalableLuxDiagnostics.gate("generate", reason, queue.skylands$lightingWorld(), chunk);
        if (!"eligible".equals(reason)) return;
        int x0 = chunk.getPos().getMinBlockX(), z0 = chunk.getPos().getMinBlockZ();
        boolean trace = ScalableLuxDiagnostics.sample("generatePropagation");
        String before = trace ? skylands$snapshot(chunk) : "";
        int firstStop = 0, highestStop = Integer.MIN_VALUE, lowestStop = Integer.MAX_VALUE;
        skylands$forcedChecks = 0;
        skylands$diagActive = trace;
        try {
            for (int z = 0; z < 16; z++) {
                for (int x = 0; x < 16; x++) {
                    int stop = skylands$seed(access, x0 + x, z0 + z, false);
                    if (trace) {
                        if (x == 0 && z == 0) firstStop = stop;
                        highestStop = Math.max(highestStop, stop);
                        lowestStop = Math.min(lowestStop, stop);
                    }
                }
            }
            int pending = trace ? queue.skylands$pendingSkyIncreases() : 0;
            queue.skylands$flushSkyIncreases(access);
            if (trace) ScalableLuxDiagnostics.propagation("generate", chunk, 256, pending, before,
                    skylands$snapshot(chunk), firstStop, highestStop, lowestStop, skylands$forcedChecks);
        } finally { skylands$diagActive = false; }
    }

    @Inject(method = "propagateBlockChanges", at = @At("RETURN"))
    private void skylands$refreshChangedColumns(LightChunkGetter access, ChunkAccess chunk,
                                                  Set<BlockPos> positions, CallbackInfo ci) {
        ScalableLuxSkyQueue queue = (ScalableLuxSkyQueue) this;
        String reason = SkyLandsSkyLight.scalableLuxEligibility(queue.skylands$lightingWorld(), chunk);
        ScalableLuxDiagnostics.gate("edit", reason, queue.skylands$lightingWorld(), chunk);
        if (!"eligible".equals(reason)) return;
        // The native decrease pass has already run. Re-establish virtual
        // sources in columns affected by that pass, including changes above
        // the split. Work is bounded to the 256 columns of this chunk.
        if (positions.isEmpty()) return;
        BitSet affected = new BitSet(256);
        BitSet edited = new BitSet(256);
        for (BlockPos pos : positions) {
            int x = pos.getX(), z = pos.getZ();
            if ((x >> 4) != chunk.getPos().x || (z >> 4) != chunk.getPos().z) continue;
            edited.set((x & 15) | ((z & 15) << 4));
            if (affected.cardinality() < 256) ScalableLuxColumns.addAffected(affected, x & 15, z & 15);
        }
        int x0 = chunk.getPos().getMinBlockX(), z0 = chunk.getPos().getMinBlockZ();
        int sourceY = VerticalLayout.splitY() - 1;
        boolean trace = ScalableLuxDiagnostics.sample("editPropagation");
        String before = trace ? skylands$snapshot(chunk) : "";
        int count = 0, firstStop = 0, highestStop = Integer.MIN_VALUE, lowestStop = Integer.MAX_VALUE;
        skylands$forcedChecks = 0;
        skylands$diagActive = trace;
        try {
            for (int index = affected.nextSetBit(0); index >= 0; index = affected.nextSetBit(index + 1)) {
                int x = x0 + (index & 15), z = z0 + (index >> 4);
                if (!edited.get(index) && getLightLevelExtruded(x, sourceY, z) >= 15) continue;
                int stop = skylands$seed(access, x, z, true);
                if (trace) {
                    if (count == 0) firstStop = stop;
                    highestStop = Math.max(highestStop, stop);
                    lowestStop = Math.min(lowestStop, stop);
                }
                count++;
            }
            int pending = trace ? queue.skylands$pendingSkyIncreases() : 0;
            if (count > 0) queue.skylands$flushSkyIncreases(access);
            if (trace && count > 0) ScalableLuxDiagnostics.propagation("edit", chunk, count, pending, before,
                    skylands$snapshot(chunk), firstStop, highestStop, lowestStop, skylands$forcedChecks);
        } finally { skylands$diagActive = false; }
    }

    /** Read only native cache-owned, in-bounds light; never fetch other chunks. */
    @Unique private String skylands$snapshot(ChunkAccess chunk) {
        int x0 = chunk.getPos().getMinBlockX(), z0 = chunk.getPos().getMinBlockZ();
        int split = VerticalLayout.splitY();
        StringBuilder text = new StringBuilder();
        for (int y : new int[]{split, split - 1, split - 16, split - 32, Math.max(chunk.getMinBuildHeight(), 100)}) {
            if (y < chunk.getMinBuildHeight() || y >= chunk.getMaxBuildHeight()) continue;
            if (!text.isEmpty()) text.append(' ');
            text.append(y).append(':').append(getLightLevelExtruded(x0, y, z0)).append('/')
                    .append(getLightLevelExtruded(x0 + 8, y, z0 + 8)).append('/')
                    .append(getLightLevelExtruded(x0 + 15, y, z0 + 15));
        }
        return text.toString();
    }

    @Unique private int skylands$seed(LightChunkGetter access, int x, int z, boolean extrude) {
        skylands$virtualSourceCall = true;
        try {
            return tryPropagateSkylight(access.getLevel(), x, VerticalLayout.splitY() - 1, z, extrude, false);
        } finally {
            skylands$virtualSourceCall = false;
        }
    }
}
