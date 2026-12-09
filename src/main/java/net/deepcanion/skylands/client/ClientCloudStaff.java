package net.deepcanion.skylands.client;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.HashMap;
import java.util.Map;
import java.util.PriorityQueue;
import org.joml.Matrix4f;
import org.joml.Vector4f;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.DeltaTracker;
import net.deepcanion.skylands.SkyLands;
import net.deepcanion.skylands.registry.ModBlocks;
import net.deepcanion.skylands.registry.ModItems;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;

/** Staff-only cloud markers, independent of the particle engine and particle settings. */
public final class ClientCloudStaff {
    private static final int HORIZONTAL_RADIUS = 24;
    private static final int VERTICAL_RADIUS = 12;
    private static final int SCAN_INTERVAL = 10;
    private static final int MAX_MARKERS = 512;
    private static final int MAX_RAY_TESTS_PER_TICK = MAX_MARKERS;
    private static int rayTestsThisTick;
    private static final float HALF_SIZE = 0.24F;
    private static final net.minecraft.resources.ResourceLocation MARKER = SkyLands.id("textures/item/cloud_icon.png");
    private record Marker(float x, float y, float halfX, float halfY) {}
    private static final List<Marker> projected = new ArrayList<>();
    private static final List<BlockPos> nearbySources = new ArrayList<>();
    // Cache ray tests for one client tick; particles never participate in these tests.
    private static final Map<BlockPos, Boolean> visibleCenters = new HashMap<>();
    private static Vec3 visibilityCamera;
    private static ClientLevel lastLevel;
    private static BlockPos lastOrigin;
    private static int ticks;

    private static boolean holdingStaff(Minecraft mc) {
        return mc.player != null && mc.player.getMainHandItem().is(ModItems.CLOUD_STAFF.get());
    }

    public static void tick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        if (level != lastLevel || level == null || !holdingStaff(mc)) {
            nearbySources.clear();
            projected.clear();
            visibleCenters.clear();
            visibilityCamera = null;
            lastOrigin = null;
            ticks = 0;
            lastLevel = level;
        }
        if (level == null || !holdingStaff(mc) || mc.isPaused()) return;
        visibleCenters.clear();
        visibilityCamera = null;
        rayTestsThisTick = 0;
        BlockPos origin = mc.player.blockPosition();
        if (lastOrigin != null && ++ticks < SCAN_INTERVAL && (ticks < 3 || lastOrigin.distSqr(origin) < 64)) return;
        ticks = 0;
        lastOrigin = origin.immutable();
        nearbySources.clear();
        // Keep only the nearest candidates while scanning; dense creative builds
        // must not allocate and sort a list of every cloud block in range.
        Comparator<BlockPos> nearestFirst = Comparator.comparingDouble(p -> p.distSqr(origin));
        PriorityQueue<BlockPos> nearest = new PriorityQueue<>(MAX_MARKERS, nearestFirst.reversed());
        NearbyBlockScanner.scan(level, origin, HORIZONTAL_RADIUS, VERTICAL_RADIUS,
                state -> state.is(ModBlocks.CLOUD_BLOCK.get()), pos -> {
                    if (nearest.size() < MAX_MARKERS) nearest.add(pos);
                    else if (nearestFirst.compare(pos, nearest.peek()) < 0) {
                        nearest.poll(); nearest.add(pos);
                    }
                });
        nearbySources.addAll(nearest);
        nearbySources.sort(nearestFirst);
    }

    public static void render(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_LEVEL) return;
        projected.clear();
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        if (level == null || level != lastLevel || !holdingStaff(mc) || nearbySources.isEmpty()) return;
        Matrix4f projection = event.getProjectionMatrix();
        Matrix4f view = event.getModelViewMatrix();
        Vec3 camera = event.getCamera().getPosition();
        if (visibilityCamera == null) visibilityCamera = camera;
        // Keep the cache for the entire tick, not once per rendered frame.
        // A large camera jump invalidates it, but never expands the tick budget.
        if (visibilityCamera.distanceToSqr(camera) > 1.0) {
            visibleCenters.clear();
            visibilityCamera = camera;
        }
        for (BlockPos pos : nearbySources) {
            if (!level.hasChunkAt(pos) || !level.getBlockState(pos).is(ModBlocks.CLOUD_BLOCK.get())) continue;
            if (event.getFrustum() != null && !event.getFrustum().isVisible(new AABB(pos))) continue;
            // Translucent cloud particles may have written depth. Draw the icon after
            // world composition, but require an unobstructed ray to its block center.
            // COLLIDER ignores the non-solid cloud block itself and ordinary particles.
            Boolean visible = visibleCenters.get(pos);
            if (visible == null) {
                if (rayTestsThisTick >= MAX_RAY_TESTS_PER_TICK) continue;
                rayTestsThisTick++;
                visible = level.clip(new ClipContext(visibilityCamera, Vec3.atCenterOf(pos),
                        ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, mc.player)).getType() == HitResult.Type.MISS;
                visibleCenters.put(pos, visible);
            }
            if (!visible) continue;
            Vector4f center = new Vector4f((float)(pos.getX() + .5 - camera.x),
                    (float)(pos.getY() + .5 - camera.y), (float)(pos.getZ() + .5 - camera.z), 1).mul(view);
            Vector4f corner = new Vector4f(center).add(HALF_SIZE, HALF_SIZE, 0, 0).mul(projection);
            center.mul(projection);
            if (center.w <= 0.01F || corner.w <= 0.01F) continue;
            float x = center.x / center.w, y = center.y / center.w;
            if (!Float.isFinite(x) || !Float.isFinite(y) || Math.abs(x) > 1.1F || Math.abs(y) > 1.1F || Math.abs(center.z / center.w) > 1.0F) continue;
            projected.add(new Marker(x, y, Math.abs(corner.x / corner.w - x), Math.abs(corner.y / corner.w - y)));
        }
    }

    public static void hud(GuiGraphics graphics, DeltaTracker delta) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.level != lastLevel || !holdingStaff(mc) || mc.options.hideGui || mc.screen != null) return;
        for (int i = projected.size() - 1; i >= 0; i--) {
            Marker marker = projected.get(i);
            int x = Math.round((marker.x() + 1) * graphics.guiWidth() / 2);
            int y = Math.round((1 - marker.y()) * graphics.guiHeight() / 2);
            int w = Math.clamp(Math.round(marker.halfX() * graphics.guiWidth()), 2, graphics.guiWidth());
            int h = Math.clamp(Math.round(marker.halfY() * graphics.guiHeight()), 2, graphics.guiHeight());
            graphics.blit(MARKER, x - w / 2, y - h / 2, w, h, 0, 0, 16, 16, 16, 16);
        }
    }

    private ClientCloudStaff() { }
}
