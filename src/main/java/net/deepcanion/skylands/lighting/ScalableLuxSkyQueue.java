package net.deepcanion.skylands.lighting;

import net.minecraft.world.level.chunk.LightChunkGetter;
import net.minecraft.world.level.Level;

/** Bridge to native engine methods; no optional dependency in signatures. */
public interface ScalableLuxSkyQueue {
    void skylands$flushSkyIncreases(LightChunkGetter access);
    Level skylands$lightingWorld();
    int skylands$pendingSkyIncreases();
}
