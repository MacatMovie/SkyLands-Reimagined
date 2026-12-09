package net.deepcanion.skylands.client;

public final class XaeroLayerMath {
    public static final int NO_CUTOFF = Integer.MAX_VALUE;
    private static final int FIRST_SURFACE_LAYER = 10300;
    private static final int RETIRED_SURFACE_LAYER = 10000;
    // Retire the sky-only cache; new composite never reuses or overwrites it.
    private static final int FIRST_SKY_LAYER = 10200;
    private static final int RETIRED_SKY_LAYER = 10100;
    private static final int PROFILE_COUNT = 79;
    // Distinct World Map caches for each saved overlay appearance. The original
    // default cache ID remains unchanged; every alternative stays below 32767.
    private static final int FIRST_STYLED_SKY_LAYER = 11000;
    private static final int STYLE_COUNT = 201;
    public record Overlay(int opacity, boolean dark) {
        public static final Overlay OFF = new Overlay(0, false);
        public static final Overlay DEFAULT = new Overlay(60, false);
        public Overlay {
            if (opacity < 0 || opacity > 100) throw new IllegalArgumentException("Invalid overlay opacity");
            if (opacity == 0) dark = false;
        }
        public static Overlay of(boolean enabled, int opacity, boolean dark) {
            return enabled ? new Overlay(Math.clamp(opacity, 1, 100), dark) : OFF;
        }
        public int style() { return opacity == 0 ? 0 : opacity + (dark ? 100 : 0); }
        public static Overlay fromStyle(int style) {
            if (style == 0) return OFF;
            if (style == 60) return DEFAULT;
            return new Overlay(style > 100 ? style - 100 : style, style > 100);
        }
        public int blend(int channel) {
            if (opacity == 0) return channel;
            return (Math.clamp(channel, 0, 255) * (100 - opacity) + (dark ? 48 : 224) * opacity + 50) / 100;
        }
    }
    private XaeroLayerMath() { }
    public static int cutoff(int offset) { return 239 + offset; }
    public static int layer(int cutoff) { return layer(cutoff, XaeroLayerMode.SURFACE); }
    public static int layer(int cutoff, XaeroLayerMode mode) {
        return layer(cutoff, mode, Overlay.DEFAULT);
    }
    public static int layer(int cutoff, XaeroLayerMode mode, Overlay overlay) {
        if (cutoff < 239 || cutoff > 1487 || (cutoff - 239) % 16 != 0)
            throw new IllegalArgumentException("Invalid Sky Lands map cutoff " + cutoff);
        if (mode == XaeroLayerMode.SKY && !Overlay.DEFAULT.equals(overlay)) {
            return FIRST_STYLED_SKY_LAYER + overlay.style() * PROFILE_COUNT + (cutoff - 239) / 16;
        }
        int base = switch (mode) {
            case SURFACE -> FIRST_SURFACE_LAYER;
            case SKY -> FIRST_SKY_LAYER;
            default -> throw new IllegalArgumentException("Not a filtered layer: " + mode);
        };
        return base + (cutoff - 239) / 16;
    }
    public static boolean isSurfaceLayer(int layer) {
        return (layer >= FIRST_SURFACE_LAYER && layer < FIRST_SURFACE_LAYER + PROFILE_COUNT) || (layer >= RETIRED_SURFACE_LAYER && layer < RETIRED_SURFACE_LAYER + PROFILE_COUNT);
    }
    public static boolean isSkyLayer(int layer) {
        return (layer >= FIRST_SKY_LAYER && layer < FIRST_SKY_LAYER + PROFILE_COUNT) || isStyledSkyLayer(layer);
    }
    private static boolean isStyledSkyLayer(int layer) {
        return layer >= FIRST_STYLED_SKY_LAYER && layer < FIRST_STYLED_SKY_LAYER + PROFILE_COUNT * STYLE_COUNT;
    }
    public static Overlay overlayForLayer(int layer) {
        if (isStyledSkyLayer(layer)) return Overlay.fromStyle((layer - FIRST_STYLED_SKY_LAYER) / PROFILE_COUNT);
        return isSkyLayer(layer) ? Overlay.DEFAULT : Overlay.OFF;
    }
    public static boolean isRetiredSkyLayer(int layer) { return layer >= RETIRED_SKY_LAYER && layer < RETIRED_SKY_LAYER + PROFILE_COUNT; }
    public static boolean isFilteredLayer(int layer) { return isSurfaceLayer(layer) || isSkyLayer(layer) || isRetiredSkyLayer(layer); }
    public static int cutoffForLayer(int layer) {
        if (isSurfaceLayer(layer)) return 239 + (layer - (layer >= FIRST_SURFACE_LAYER ? FIRST_SURFACE_LAYER : RETIRED_SURFACE_LAYER)) * 16;
        if (isStyledSkyLayer(layer)) return 239 + ((layer - FIRST_STYLED_SKY_LAYER) % PROFILE_COUNT) * 16;
        if (isSkyLayer(layer)) return 239 + (layer - FIRST_SKY_LAYER) * 16;
        if (isRetiredSkyLayer(layer)) return 239 + (layer - RETIRED_SKY_LAYER) * 16;
        return NO_CUTOFF;
    }
    public static int surfaceTop(int layer) { return isSurfaceLayer(layer) ? cutoffForLayer(layer) : NO_CUTOFF; }
    public static int skyFloor(int layer) { return isRetiredSkyLayer(layer) ? cutoffForLayer(layer) + 1 : Integer.MIN_VALUE; }
    public static int scanDepth(int top, int minY) { return Math.max(1, top - minY + 1); }
    public static boolean surface(XaeroLayerMode mode, boolean previouslySurface, double playerY, int cutoff) {
        return switch (mode) {
            case SKY -> false;
            case SURFACE -> true;
            case AUTOMATIC -> previouslySurface ? playerY <= cutoff + 8 : playerY < cutoff - 8;
        };
    }
    public static XaeroLayerMode resolve(XaeroLayerMode mode, boolean previouslySurface, double y, int cutoff) {
        return mode == XaeroLayerMode.AUTOMATIC
                ? (surface(mode, previouslySurface, y, cutoff) ? XaeroLayerMode.SURFACE : XaeroLayerMode.SKY) : mode;
    }
    /** For presentation/range decisions only; do not change the stored sampling height. */
    public static int rangeCaving(int nativeStart, boolean customOutdoor) {
        return customOutdoor ? NO_CUTOFF : nativeStart;
    }
    public static int caveCeiling(int nativeTop, double playerY, int cutoff) {
        return playerY < cutoff + 1 ? Math.min(nativeTop, cutoff) : nativeTop;
    }
    public static int fade(int channel) { return Overlay.DEFAULT.blend(channel); }
    /** World Map channel 3 is block light, not alpha. Unlit terrain must fade too. */
    public static void fadeWorldPixel(int[] color, int height, int topHeight, int cutoff) {
        fadeWorldPixel(color, height, topHeight, cutoff, Overlay.DEFAULT);
    }
    public static void fadeWorldPixel(int[] color, int height, int topHeight, int cutoff, Overlay overlay) {
        if (overlay.opacity() == 0 || !fadePixel(knownTop(height, topHeight), cutoff)) return;
        for (int i = 0; i < 3; i++) color[i] = overlay.blend(color[i]);
    }
    public static boolean fadePixel(int height, int cutoff) { return height <= cutoff && height >= -2032; }
    // Xaero's texture buffers use 32767 for missing height samples. A missing
    // top must not override a known ground height (and vice versa).
    public static int knownTop(int height, int topHeight) {
        if (height < -2032 || height > 2031) height = Integer.MIN_VALUE;
        if (topHeight < -2032 || topHeight > 2031) topHeight = Integer.MIN_VALUE;
        return Math.max(height, topHeight);
    }
    public record Sample(int top, int bottom, int fadeCutoff, Overlay overlay) {
        public Sample(int top, int bottom) { this(top, bottom, Integer.MIN_VALUE, Overlay.OFF); }
        public Sample(int top, int bottom, int fadeCutoff) { this(top, bottom, fadeCutoff, Overlay.DEFAULT); }
        public boolean faded() { return fadeCutoff != Integer.MIN_VALUE && overlay.opacity() != 0; }
        public int depth() { return scanDepth(top, bottom); }
    }
    public static Sample sample(XaeroLayerMode mode, int cutoff, int minY, int maxYExclusive) {
        return sample(mode, cutoff, minY, maxYExclusive, Overlay.DEFAULT);
    }
    public static Sample sample(XaeroLayerMode mode, int cutoff, int minY, int maxYExclusive, Overlay overlay) {
        if (cutoff < minY || cutoff >= maxYExclusive - 1) return null;
        return switch (mode) {
            case SURFACE -> new Sample(cutoff, minY);
            case SKY -> new Sample(maxYExclusive - 1, minY, cutoff, overlay);
            default -> null;
        };
    }
}
