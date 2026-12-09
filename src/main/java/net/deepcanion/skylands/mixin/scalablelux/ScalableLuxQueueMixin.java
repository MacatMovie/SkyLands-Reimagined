package net.deepcanion.skylands.mixin.scalablelux;

import net.deepcanion.skylands.lighting.ScalableLuxSkyQueue;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.chunk.LightChunkGetter;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;

@Pseudo
@Mixin(targets = "ca.spottedleaf.starlight.common.light.StarLightEngine", remap = false)
public abstract class ScalableLuxQueueMixin implements ScalableLuxSkyQueue {
    @Shadow @Final protected Level world;
    @Shadow protected int increaseQueueInitialLength;
    @Shadow protected abstract void performLightIncrease(LightChunkGetter access);
    @Override public void skylands$flushSkyIncreases(LightChunkGetter access) {
        performLightIncrease(access);
    }
    @Override public int skylands$pendingSkyIncreases() { return increaseQueueInitialLength; }
    @Override public Level skylands$lightingWorld() { return world; }
}
