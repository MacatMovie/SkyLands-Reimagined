package net.deepcanion.skylands.mixin.scalablelux;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.deepcanion.skylands.lighting.SkyLandsSkyLight;
import net.deepcanion.skylands.worldgen.VerticalLayout;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.chunk.ChunkAccess;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

/** A conservative fallback for omitted all-air light sections. The first
 * getVisible call is stored light; only the second (extruded light) is changed.
 * Do not brighten an occupied section or look through a lower roof. */
@Pseudo
@Mixin(targets = "ca.spottedleaf.starlight.common.light.StarLightInterface", remap = false)
public abstract class ScalableLuxSkyReadMixin {
    @Shadow @Final protected Level world;

    @ModifyExpressionValue(method = "getSkyLightValue", at = @At(value = "INVOKE", ordinal = 1,
            target = "Lca/spottedleaf/starlight/common/light/SWMRNibbleArray;getVisible(III)I"))
    private int skylands$lightEmptyGap(int original, BlockPos pos, ChunkAccess chunk) {
        if (original >= 15 || !SkyLandsSkyLight.scalableLuxTrial() || chunk == null
                || world == null || world.dimension() != Level.OVERWORLD || !world.dimensionType().hasSkyLight()) return original;
        int y = pos.getY(), split = VerticalLayout.splitY();
        if (y < chunk.getMinBuildHeight() || y >= split || split >= chunk.getMaxBuildHeight()) return original;
        int fade = Math.min(15, split - y - 1);
        if (fade <= original) return original;
        // Deliberately conservative: require completely empty sections all
        // the way up to the split. Native lighting handles occupied sections.
        int first = chunk.getSectionIndex(y), last = chunk.getSectionIndex(split - 1);
        for (int section = first; section <= last; section++) {
            var data = chunk.getSection(section);
            if (data == null || !data.hasOnlyAir()) return original;
        }
        if (!SkyLandsSkyLight.eligibleScalableLux(world, chunk)) return original;
        net.deepcanion.skylands.lighting.ScalableLuxDiagnostics.readFallback(pos, original, fade);
        return fade;
    }
}
