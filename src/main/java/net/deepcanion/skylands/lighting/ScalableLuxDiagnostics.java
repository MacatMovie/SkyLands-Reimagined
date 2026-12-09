package net.deepcanion.skylands.lighting;

import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;
import net.deepcanion.skylands.SkyLands;
import net.deepcanion.skylands.config.GameplayConfig;
import net.deepcanion.skylands.worldgen.VerticalLayout;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

/** Dev-only, bounded sampling. No relighting, forced chunk loads or per-tick scans. */
public final class ScalableLuxDiagnostics {
    private static final String PREFIX = "[SkyLands/LuxDiag]";
    private static final ConcurrentHashMap<String, AtomicLong> COUNTS = new ConcurrentHashMap<>();
    private ScalableLuxDiagnostics() { }

    public static boolean enabled() {
        return GameplayConfig.SPEC.isLoaded() && GameplayConfig.LUX_DIAGNOSTICS.get();
    }

    public static boolean sample(String key) {
        if (!enabled()) return false;
        long n = COUNTS.computeIfAbsent(key, k -> new AtomicLong()).incrementAndGet();
        return n <= 6 || (n <= 65536 && (n & (n - 1)) == 0);
    }

    public static void gate(String stage, String reason, Level level, ChunkAccess chunk) {
        if (!enabled() || !sample(stage + "/" + reason)) return;
        SkyLands.LOGGER.info("{} {} gate={} dimension={} chunk={} chunkY=[{}, {}) offset={} split={} minIsland={} thread={}",
                PREFIX, stage, reason, level == null ? "null" : level.dimension().location(),
                chunk == null ? "null" : chunk.getPos(), chunk == null ? 0 : chunk.getMinBuildHeight(),
                chunk == null ? 0 : chunk.getMaxBuildHeight(), VerticalLayout.offset(), VerticalLayout.splitY(),
                VerticalLayout.minIslandY(), Thread.currentThread().getName());
    }

    public static void propagation(String stage, ChunkAccess chunk, int columns, int pending, String before, String after,
                                   int firstStop, int highestStop, int lowestStop, int forcedChecks) {
        SkyLands.LOGGER.info("{} {} chunk={} offset={} sourceY={} columns={} queuedBeforeFlush={} forcedEntryChecks={} firstStopY={} stopRange={}..{} before={} after={} thread={}",
                PREFIX, stage, chunk.getPos(), VerticalLayout.offset(), VerticalLayout.splitY()-1, columns, pending,
                forcedChecks, firstStop, lowestStop, highestStop, before, after, Thread.currentThread().getName());
    }

    public static void readFallback(BlockPos pos, int original, int restored) {
        if (sample("readFallback")) SkyLands.LOGGER.info("{} empty-section read pos={} original={} restored={}", PREFIX, pos, original, restored);
    }

    public static void register(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("skylands_luxdiag")
                .requires(source -> source.hasPermission(2) && enabled())
                .executes(ctx -> {
                    var source = ctx.getSource();
                    ServerLevel level = source.getLevel();
                    BlockPos pos = BlockPos.containing(source.getPosition());
                    var chunk = level.getChunkSource().getChunkNow(pos.getX() >> 4, pos.getZ() >> 4);
                    if (chunk == null) {
                        source.sendFailure(Component.literal("LuxDiag: stand in a loaded chunk."));
                        return 0;
                    }
                    SkyLands.LOGGER.info("{} PROBE dimension={} pos={} chunk={} offset={} split={} bounds=[{}, {}) configLoaded={} splitEnabled={} adapterActive={} eligibility={} lightEngine={} skyListener={}",
                            PREFIX, level.dimension().location(), pos, chunk.getPos(), VerticalLayout.offset(), VerticalLayout.splitY(),
                            chunk.getMinBuildHeight(), chunk.getMaxBuildHeight(), GameplayConfig.SPEC.isLoaded(),
                            SkyLandsSkyLight.splitMode(),
                            SkyLandsSkyLight.scalableLuxTrial(), SkyLandsSkyLight.scalableLuxEligibility(level, chunk),
                            level.getLightEngine().getClass().getName(), level.getLightEngine().getLayerListener(LightLayer.SKY).getClass().getName());
                    StringBuilder markers = new StringBuilder();
                    int start = Math.max(0, chunk.getSectionIndex(VerticalLayout.minIslandY()));
                    for (int i = start; i < chunk.getSectionsCount(); i++) {
                        var section = chunk.getSection(i);
                        if (section != null && section.maybeHas(s -> s.is(SkyLandsSkyLight.HIGH_ISLAND_MARKERS))) {
                            if (!markers.isEmpty()) markers.append(',');
                            markers.append(chunk.getMinBuildHeight() + i * 16);
                        }
                    }
                    SkyLands.LOGGER.info("{} PROBE markerSectionBottomYs={} (palette candidates)", PREFIX, markers);
                    java.util.TreeSet<Integer> ys = new java.util.TreeSet<>();
                    for (int y : new int[]{pos.getY()-1,pos.getY(),pos.getY()+1,VerticalLayout.fullLightY(),VerticalLayout.splitY()-32,
                            VerticalLayout.splitY()-16,VerticalLayout.splitY()-1,VerticalLayout.splitY(),VerticalLayout.splitY()+1,
                            VerticalLayout.minIslandY(),VerticalLayout.maxIslandY()+1}) ys.add(y);
                    for (int y : ys) {
                        if (y < chunk.getMinBuildHeight() || y >= chunk.getMaxBuildHeight()) continue;
                        BlockPos p = new BlockPos(pos.getX(), y, pos.getZ());
                        SkyLands.LOGGER.info("{} PROBE block={} state={} sky={} blockLight={}", PREFIX,p,
                                BuiltInRegistries.BLOCK.getKey(chunk.getBlockState(p).getBlock()),
                                level.getBrightness(LightLayer.SKY,p),level.getBrightness(LightLayer.BLOCK,p));
                    }
                    SkyLands.LOGGER.info("{} PROBE counters={}", PREFIX, COUNTS);
                    source.sendSuccess(() -> Component.literal("Sky Lands lighting probe recorded in latest.log at " + pos.toShortString()), false);
                    return 1;
                }));
    }
}
