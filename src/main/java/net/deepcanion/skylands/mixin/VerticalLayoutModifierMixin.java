package net.deepcanion.skylands.mixin;

import net.deepcanion.skylands.SkyLands;
import net.deepcanion.skylands.worldgen.VerticalLayout;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.dimension.LevelStem;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Verified target descriptor in the supplied Lithostitched 1.8.1 JAR.
 * Only active for a raised world profile; terrain noise is not mutated. */
@Mixin(targets = "dev.worldgen.lithostitched.impl.worldgen.modifier.ModifierManager", remap = false)
public abstract class VerticalLayoutModifierMixin {
    @Inject(method = "applyModifiers", at = @At("RETURN"))
    private static void skylands$extendBuildSpace(RegistryAccess access, Registry<LevelStem> stems, CallbackInfo ci) {
        if (!VerticalLayout.trial()) return;
        LevelStem stem = stems.get(LevelStem.OVERWORLD);
        if (stem == null || !(stem.generator() instanceof NoiseBasedChunkGenerator noise))
            throw new IllegalStateException("Sky Lands raised layout requires a noise-based Overworld generator.");
        var noiseSettings = noise.generatorSettings().value().noiseSettings();
        int terrainTop = noiseSettings.minY() + noiseSettings.height();
        if (terrainTop > VerticalLayout.fullLightY() - 16)
            throw new IllegalStateException("Sky Lands raised layout: terrain top " + terrainTop
                    + " is too high for offset " + VerticalLayout.offset() + ". Select a larger profile when creating a new world.");
        var holder = stem.type();
        var type = holder.value();
        int oldTop = type.minY() + type.height();
        int newTop = Math.max(oldTop, VerticalLayout.buildTop());
        int newHeight = newTop - type.minY();
        if (newTop > 2032 || newHeight > 4064 || newHeight % 16 != 0 || type.minY() > noiseSettings.minY())
            throw new IllegalStateException("Sky Lands raised layout: unsupported dimension bounds.");
        {
            // Validate that the exact Lithostitched synchronization hook is available
            // before changing the registry object, then notify its registration metadata.
            try {
                var method = Class.forName("dev.worldgen.lithostitched.api.worldgen.modifier.WorldgenModifier")
                        .getMethod("resetRegistrationInfo", Registry.class, Holder.class);
                var registry = access.registryOrThrow(Registries.DIMENSION_TYPE);
                var mutable = (VerticalDimensionAccessor) (Object) type;
                if (newTop != oldTop) {
                    mutable.skylands$setHeight(newHeight);
                    mutable.skylands$setLogicalHeight(Math.max(type.logicalHeight(), newHeight - 32));
                }
                method.invoke(null, registry, holder);
            } catch (ReflectiveOperationException e) {
                throw new IllegalStateException("Sky Lands raised layout cannot synchronize dimension height", e);
            }
        }
        SkyLands.LOGGER.info("[SkyLands/Height] Offset={}, noise top={}, dimension top={}, split={}, island bounds={}..{}",
                VerticalLayout.offset(), terrainTop, newTop, VerticalLayout.splitY(), VerticalLayout.minIslandY(), VerticalLayout.maxIslandY());
    }
}
