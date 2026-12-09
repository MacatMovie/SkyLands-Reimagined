package net.deepcanion.skylands.lighting;

import net.deepcanion.skylands.SkyLands;
import net.deepcanion.skylands.config.GameplayConfig;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.deepcanion.skylands.worldgen.VerticalLayout;
import net.neoforged.fml.ModList;

/**
 * Split sky-light source policy. The marker tag identifies high island terrain
 * in a chunk; it never changes a block's opacity, skylight propagation,
 * map color, collision or light-blocking behavior.
 */
public final class SkyLandsSkyLight {
    public static final TagKey<Block> HIGH_ISLAND_MARKERS = TagKey.create(
            Registries.BLOCK, SkyLands.id("split_skylight_island_markers"));

    private SkyLandsSkyLight() { }

    /** One restart-required toggle; when disabled the installed engine runs without split skylight. */
    public static boolean splitMode() {
        return GameplayConfig.SPEC.isLoaded() && GameplayConfig.EXPERIMENTAL_SKYLIGHT.get();
    }
    private static class Installed {
        static final boolean SCALABLE_LUX = ModList.get().isLoaded("scalablelux");
        static final boolean SUPPORTED_SCALABLE_LUX = ModList.get().getModContainerById("scalablelux")
                .map(mod -> net.deepcanion.skylands.compat.ScalableLuxVersions.supported(mod.getModInfo().getVersion().toString())).orElse(false);
    }

    public static boolean vanillaSplitMode() {
        return splitMode() && !Installed.SCALABLE_LUX;
    }

    /** Native adapter is selected automatically. Historical name retained for the existing mixin. */
    public static boolean scalableLuxTrial() {
        return Installed.SUPPORTED_SCALABLE_LUX && splitMode();
    }

    public static boolean eligibleScalableLux(Level level, ChunkAccess chunk) {
        return "eligible".equals(scalableLuxEligibility(level, chunk));
    }

    /** Keep diagnostic reasons identical to the actual adapter gate. */
    public static String scalableLuxEligibility(Level level, ChunkAccess chunk) {
        if (!Installed.SCALABLE_LUX) return "not_installed";
        if (!Installed.SUPPORTED_SCALABLE_LUX) return "unsupported_version";
        if (!GameplayConfig.SPEC.isLoaded()) return "config_not_loaded";
        if (!splitMode()) return "split_disabled";
        if (level == null) return "null_world";
        if (level.dimension() != Level.OVERWORLD) return "not_overworld";
        if (!level.dimensionType().hasSkyLight()) return "no_skylight";
        if (chunk == null) return "null_chunk";
        if (VerticalLayout.splitY() <= chunk.getMinBuildHeight()
                || VerticalLayout.splitY() >= chunk.getMaxBuildHeight()) return "split_out_of_bounds";
        int start = Math.max(0, chunk.getSectionIndex(VerticalLayout.minIslandY()));
        for (int section = start; section < chunk.getSectionsCount(); section++) {
            var data = chunk.getSection(section);
            if (data != null && data.maybeHas(s -> s.is(HIGH_ISLAND_MARKERS))) return "eligible";
        }
        return "no_marker";
    }
}
