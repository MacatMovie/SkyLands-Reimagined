package net.deepcanion.skylands.client;

import java.lang.reflect.Method;
import java.util.Locale;
import net.deepcanion.skylands.SkyLands;
import net.deepcanion.skylands.config.CloudConfig;
import net.deepcanion.skylands.worldgen.VerticalProfiles;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.Level;
import net.deepcanion.skylands.compat.XaeroMixinPlugin;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;
import org.lwjgl.glfw.GLFW;

/** Client-only integration. Map writers may run on worker threads: publish an
 * immutable snapshot instead of reading player state/config from those threads. */
public final class XaeroLayerClient {
    public static final KeyMapping CYCLE = new KeyMapping("key.skylands.xaeroLayer", GLFW.GLFW_KEY_UNKNOWN, "key.categories.skylands");
    private record View(ClientLevel world, int cutoff, boolean minimap, boolean worldMap, XaeroLayerMode layer, XaeroLayerMath.Overlay overlay) { }
    private static volatile View view;
    private static XaeroLayerMode mode = XaeroLayerMode.AUTOMATIC;
    private static Object connection;
    private static Method minimapPermission, worldMapPermission;
    private static boolean loggedFailure;
    private static boolean minimapSupported, worldMapSupported, initialized;
    private XaeroLayerClient() { }

    public static boolean supported() {
        if (!initialized) {
            minimapSupported = XaeroMixinPlugin.minimapSupported();
            worldMapSupported = XaeroMixinPlugin.worldMapSupported();
            initialized = true;
        }
        return minimapSupported || worldMapSupported;
    }
    private static boolean allowed(boolean worldMap) {
        try {
            Method method = worldMap ? worldMapPermission : minimapPermission;
            if (method == null) {
                String name = worldMap ? "xaero.map.config.util.WorldMapClientConfigUtils" : "xaero.hud.minimap.config.util.MinimapConfigClientUtils";
                method = Class.forName(name).getMethod("getEffectiveCaveModeAllowed");
                if (worldMap) worldMapPermission = method; else minimapPermission = method;
            }
            return Boolean.TRUE.equals(method.invoke(null));
        } catch (ReflectiveOperationException | LinkageError | RuntimeException e) {
            if (!loggedFailure) {
                loggedFailure = true;
                SkyLands.LOGGER.warn("[SkyLands/Xaero] Cannot verify map permissions; leaving the native map unchanged.", e);
            }
            return false;
        }
    }
    public static void tick(ClientTickEvent.Post event) {
        if (!supported()) return;
        Minecraft mc = Minecraft.getInstance();
        if (connection != mc.getConnection()) {
            connection = mc.getConnection();
            mode = CloudConfig.SPEC.isLoaded() ? CloudConfig.XAERO_MAP_MODE.get() : XaeroLayerMode.AUTOMATIC;
            view = null;
        }
        refresh(mc);
        while (CYCLE.consumeClick()) if (view != null && mc.screen == null) cycle(mc);
    }
    private static void refresh(Minecraft mc) {
        ClientLevel world = mc.level;
        // First pass is local worlds only: no possibility of bypassing remote
        // server map restrictions or writing another server's map cache.
        if (!CloudConfig.SPEC.isLoaded() || !CloudConfig.XAERO_MAP_ENABLED.get() || world == null || mc.player == null || !mc.hasSingleplayerServer() || world.dimension() != Level.OVERWORLD) {
            view = null; return;
        }
        var registry = world.registryAccess().registry(VerticalProfiles.KEY).orElse(null);
        var profile = registry == null ? null : registry.get(VerticalProfiles.ACTIVE);
        if (profile == null) { view = null; return; }
        int cutoff = XaeroLayerMath.cutoff(profile.offset());
        if (cutoff >= world.getMaxBuildHeight() || cutoff <= world.getMinBuildHeight()) { view = null; return; }
        View old = view;
        boolean previous = old != null && old.world == world ? old.layer == XaeroLayerMode.SURFACE : mc.player.getY() <= cutoff;
        XaeroLayerMode layer = XaeroLayerMath.resolve(mode, previous, mc.player.getY(), cutoff);
        var overlay = XaeroLayerMath.Overlay.of(CloudConfig.XAERO_OVERLAY_ENABLED.get(),
                CloudConfig.XAERO_OVERLAY_OPACITY.get(), CloudConfig.XAERO_OVERLAY_DARK.get());
        view = new View(world, cutoff, minimapSupported && allowed(false), worldMapSupported && allowed(true), layer, overlay);
    }
    public static int caveCeiling(Level level, boolean worldMap, double y, int originalTop) {
        View current = view;
        if (current == null || current.world != level || !(worldMap ? current.worldMap : current.minimap)) return originalTop;
        return XaeroLayerMath.caveCeiling(originalTop, y, current.cutoff);
    }
    public static int selectedLayer(Level level, boolean worldMap) {
        View current = view;
        if (current == null || current.world != level
                || !(worldMap ? current.worldMap : current.minimap)) return XaeroLayerMath.NO_CUTOFF;
        return XaeroLayerMath.layer(current.cutoff, current.layer, current.overlay);
    }
    public static XaeroLayerMath.Sample minimapSample(Level level) {
        View current = view;
        if (current == null || current.world != level || !current.minimap) return null;
        return XaeroLayerMath.sample(current.layer, current.cutoff, level.getMinBuildHeight(), level.getMaxBuildHeight(), current.overlay);
    }
    public static boolean independentMinimap() {
        View current = view;
        // Native bridge assumes native cave-layer IDs. Sample independently.
        return current != null && current.minimap;
    }
    public static boolean worldMapDimensionMatches(Object processor, Level level) {
        try {
            Object mapWorld = processor.getClass().getMethod("getMapWorld").invoke(processor);
            return mapWorld != null && level.dimension().equals(mapWorld.getClass().getMethod("getCurrentDimensionId").invoke(mapWorld));
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) { return false; }
    }
    private static final ClassValue<Method> REGION = new ClassValue<>() {
        @Override protected Method computeValue(Class<?> type) {
            try { return type.getMethod("getInRegion"); } catch (ReflectiveOperationException e) { return null; }
        }
    };
    private static final ClassValue<Method> LAYER = new ClassValue<>() {
        @Override protected Method computeValue(Class<?> type) {
            try { return type.getMethod("getCaveLayer"); } catch (ReflectiveOperationException e) { return null; }
        }
    };
    public static int tileLayer(Object chunk) {
        try {
            Object region = REGION.get(chunk.getClass()).invoke(chunk);
            return (Integer) LAYER.get(region.getClass()).invoke(region);
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) { return XaeroLayerMath.NO_CUTOFF; }
    }
    private static void cycle(Minecraft mc) {
        if (view == null || (!view.minimap && !view.worldMap)) return;
        mode = mode.next();
        refresh(mc);
        mc.player.displayClientMessage(label(), true);
    }
    private static Component label() {
        return Component.translatable("skylands.xaero.mode." + mode.name().toLowerCase(Locale.ROOT));
    }
    private static boolean isMapScreen(ScreenEvent event) {
        return worldMapSupported && event.getScreen().getClass().getName().equals("xaero.map.gui.GuiMap");
    }
    public static void screenInit(ScreenEvent.Init.Post event) {
        if (!supported() || !isMapScreen(event) || view == null || !view.worldMap) return;
        if (event.getScreen().height < 170) return; // avoid overlapping top controls on tiny screens
        int y = event.getScreen().height - 140;
        event.addListener(new LayerButton(0, y));
    }
    private static final class LayerButton extends Button {
        private static final ResourceLocation SURFACE = SkyLands.id("textures/gui/xaero/surface.png");
        private static final ResourceLocation SKY = SkyLands.id("textures/gui/xaero/sky.png");
        private static final ResourceLocation AUTO = SkyLands.id("textures/gui/xaero/automatic.png");
        LayerButton(int x, int y) {
            super(x, y, 20, 20, label(), b -> { cycle(Minecraft.getInstance()); b.setMessage(label()); b.setTooltip(Tooltip.create(label())); }, DEFAULT_NARRATION);
            setTooltip(Tooltip.create(label()));
        }
        @Override protected void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
            active = view != null && view.worldMap;
            ResourceLocation icon = switch (mode) { case SURFACE -> SURFACE; case SKY -> SKY; case AUTOMATIC -> AUTO; };
            int x = getX() + 2, y = getY() + 2 - (isHovered ? 1 : 0);
            if (isFocused()) graphics.fill(x, y, x + 16, y + 16, 0x55FFFFFF);
            float tint = !active ? 0.25f : isHovered ? 0.9f : 1f;
            RenderSystem.setShaderColor(tint, tint, tint, 1f);
            graphics.blit(icon, x, y, 0, 0, 16, 16, 16, 16);
            RenderSystem.setShaderColor(1f, 1f, 1f, 1f);
        }
    }
}
