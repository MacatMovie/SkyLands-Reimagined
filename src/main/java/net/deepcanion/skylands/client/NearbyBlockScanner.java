package net.deepcanion.skylands.client;

import java.util.function.Consumer;
import java.util.function.Predicate;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunkSection;

/** Scans only loaded sections whose palette contains a requested block. */
final class NearbyBlockScanner {
    private NearbyBlockScanner() { }

    static void scan(ClientLevel level, BlockPos origin, int radius, int verticalRadius,
                     Predicate<BlockState> matches, Consumer<BlockPos> found) {
        int minX = origin.getX() - radius, maxX = origin.getX() + radius;
        int minZ = origin.getZ() - radius, maxZ = origin.getZ() + radius;
        int minY = Math.max(level.getMinBuildHeight(), origin.getY() - verticalRadius);
        int maxY = Math.min(level.getMaxBuildHeight() - 1, origin.getY() + verticalRadius);
        if (minY > maxY) return;
        int radiusSq = radius * radius;
        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
        for (int cx = minX >> 4; cx <= maxX >> 4; cx++) {
            for (int cz = minZ >> 4; cz <= maxZ >> 4; cz++) {
                if (!level.hasChunk(cx, cz)) continue;
                var chunk = level.getChunk(cx, cz);
                for (int sy = minY >> 4; sy <= maxY >> 4; sy++) {
                    LevelChunkSection section = chunk.getSection(level.getSectionIndex(sy << 4));
                    if (section.hasOnlyAir() || !section.maybeHas(matches)) continue;
                    for (int x = Math.max(minX, cx << 4); x <= Math.min(maxX, (cx << 4) + 15); x++) {
                        for (int z = Math.max(minZ, cz << 4); z <= Math.min(maxZ, (cz << 4) + 15); z++) {
                            int dx = x - origin.getX(), dz = z - origin.getZ();
                            if (dx * dx + dz * dz > radiusSq) continue;
                            for (int y = Math.max(minY, sy << 4); y <= Math.min(maxY, (sy << 4) + 15); y++) {
                                if (matches.test(section.getBlockState(x & 15, y & 15, z & 15))) {
                                    cursor.set(x, y, z);
                                    found.accept(cursor.immutable());
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
