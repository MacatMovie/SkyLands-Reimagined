package net.deepcanion.skylands.config;

import net.neoforged.neoforge.common.ModConfigSpec;

/** Client preferences only; contains no client classes so servers can load the mod. */
public final class CloudConfig {
    public static final ModConfigSpec SPEC;
    public static final ModConfigSpec.BooleanValue SKY_BIOME_CLOUDS;
    public static final ModConfigSpec.BooleanValue OUTSIDE_CLOUDS;
    public static final ModConfigSpec.BooleanValue CLOUD_BLOCK_PARTICLES;
    public static final ModConfigSpec.IntValue CLOUD_DISTANCE;
    public static final ModConfigSpec.DoubleValue CLOUD_DENSITY;
    public static final ModConfigSpec.IntValue MAX_CLOUD_PARTICLES;

    public static final ModConfigSpec.IntValue SKY_CLOUD_MIN_Y;
    public static final ModConfigSpec.IntValue SKY_CLOUD_MAX_Y;
    public static final ModConfigSpec.IntValue OUTSIDE_CLOUD_MIN_Y;
    public static final ModConfigSpec.IntValue OUTSIDE_CLOUD_MAX_Y;

    public static final ModConfigSpec.BooleanValue HIGH_ALTITUDE_WIND;

    public static final ModConfigSpec.BooleanValue SMOOTH_FLIGHT_ANIMATIONS;
    public static final ModConfigSpec.BooleanValue FREEFALL_FOV;
    public static final ModConfigSpec.DoubleValue FREEFALL_FOV_DEGREES;
    public static final ModConfigSpec.DoubleValue DIVING_FOV_DEGREES;
    public static final ModConfigSpec.BooleanValue FREEFALL_THIRD_PERSON;
    public static final ModConfigSpec.BooleanValue FREEFALL_STREAKS;

    public static final ModConfigSpec.EnumValue<net.deepcanion.skylands.client.XaeroLayerMode> XAERO_MAP_MODE;
    public static final ModConfigSpec.BooleanValue XAERO_MAP_ENABLED;
    public static final ModConfigSpec.BooleanValue XAERO_OVERLAY_ENABLED;
    public static final ModConfigSpec.IntValue XAERO_OVERLAY_OPACITY;
    public static final ModConfigSpec.BooleanValue XAERO_OVERLAY_DARK;

    static {
        ModConfigSpec.Builder builder = new ModConfigSpec.Builder();
        builder.push("clouds");
        SKY_BIOME_CLOUDS = builder.comment("Show drifting clouds over Sky Lands biomes.")
                .translation("skylands.configuration.skyBiomeClouds").define("skyBiomeClouds", true);
        OUTSIDE_CLOUDS = builder.comment("Show drifting clouds over other Overworld biomes. Independent of the Sky biome setting.")
                .translation("skylands.configuration.outsideClouds").define("outsideClouds", false);
        CLOUD_DISTANCE = builder.comment("Horizontal cloud range in blocks. Spawning is limited to loaded chunks and your render distance.")
                .translation("skylands.configuration.cloudDistance").defineInRange("cloudDistance", 256, 64, 2048);
        SKY_CLOUD_MIN_Y = builder.comment("Minimum possible Sky biome cloud Y. Default 100 avoids low ground/underground clouds. Noise distribution is not uniform. Reversed min/max values are treated as swapped.")
                .translation("skylands.configuration.skyCloudMinY").defineInRange("skyCloudMinY", 100, -2048, 2048);
        SKY_CLOUD_MAX_Y = builder.comment("Maximum possible Sky biome cloud Y. Default 660 preserves the original upper bound; cosmetic particles can appear above the build ceiling.")
                .translation("skylands.configuration.skyCloudMaxY").defineInRange("skyCloudMaxY", 660, -2048, 2048);
        OUTSIDE_CLOUD_MIN_Y = builder.comment("Minimum possible cloud Y outside Sky biomes. Default 190 preserves the original 310 + noise * 120 formula.")
                .translation("skylands.configuration.outsideCloudMinY").defineInRange("outsideCloudMinY", 190, -2048, 2048);
        OUTSIDE_CLOUD_MAX_Y = builder.comment("Maximum possible cloud Y outside Sky biomes. Default 430 preserves the original formula. Equal endpoints make a single cloud layer.")
                .translation("skylands.configuration.outsideCloudMaxY").defineInRange("outsideCloudMaxY", 430, -2048, 2048);
        CLOUD_DENSITY = builder.comment("Clouds per cluster relative to the default. The particle limit still applies.")
                .translation("skylands.configuration.cloudDensity").defineInRange("cloudDensity", 1.0, 0.25, 2.0);
        MAX_CLOUD_PARTICLES = builder.comment("Maximum ambient Sky Lands cloud particles tracked by this client. Lower this to reduce rendering cost.")
                .translation("skylands.configuration.maxCloudParticles").defineInRange("maxCloudParticles", 192, 32, 512);
        CLOUD_BLOCK_PARTICLES = builder.comment("Show small puffs emitted by Cloud Blocks. Existing puffs fade naturally when disabled.")
                .translation("skylands.configuration.cloudBlockParticles").define("cloudBlockParticles", true);
        builder.pop();
        builder.push("ambientEffects");
        HIGH_ALTITUDE_WIND = builder.comment("Show the original lightweight wind streaks above Y=195 in the Overworld. Disable if you prefer another mod's wind visuals.")
                .translation("skylands.configuration.highAltitudeWind").define("highAltitudeWind", true);
        builder.pop();
        builder.translation("skylands.configuration.freefallVisuals").push("freefallVisuals");
        SMOOTH_FLIGHT_ANIMATIONS = builder.comment("Blend freefall, dive, glider and normal poses over six ticks.")
                .translation("skylands.configuration.smoothFlightAnimations").define("smoothFlightAnimations", true);
        FREEFALL_FOV = builder.comment("Smooth speed-dependent FOV effects during freefall. Respects Minecraft FOV Effects.")
                .translation("skylands.configuration.freefallFov").define("freefallFov", true);
        FREEFALL_FOV_DEGREES = builder.comment("Maximum additional FOV degrees at normal freefall speed.")
                .translation("skylands.configuration.freefallFovDegrees").defineInRange("freefallFovDegrees", 5.0, 0.0, 20.0);
        DIVING_FOV_DEGREES = builder.comment("Maximum additional FOV degrees at diving speed.")
                .translation("skylands.configuration.divingFovDegrees").defineInRange("divingFovDegrees", 10.0, 0.0, 30.0);
        FREEFALL_THIRD_PERSON = builder.comment("Optionally switch to third-person back when entering freefall from first person. Restore on exit unless manually changed.")
                .translation("skylands.configuration.freefallThirdPerson").define("freefallThirdPerson", false);
        FREEFALL_STREAKS = builder.comment("Show vertical wind streaks while freefalling.")
                .translation("skylands.configuration.freefallStreaks").define("freefallStreaks", true);
        builder.pop();
        builder.translation("skylands.configuration.xaeroMaps").push("xaeroMaps");
        XAERO_MAP_ENABLED = builder.comment("Enable Sky Lands map layers in singleplayer Overworlds when Xaero mapping hooks are compatible. Remote multiplayer is not supported. Disable for original Xaero behavior.")
                .translation("skylands.configuration.xaeroMapEnabled").define("enabled", true);
        XAERO_MAP_MODE = builder.comment("SURFACE hides floating islands; SKY shows full-color islands above faded ground; AUTOMATIC switches with altitude. Old COMBINED config values reset to the default. Session changes use the world map button or keybind.")
                .translation("skylands.configuration.xaeroMapMode").defineEnum("defaultLayer", net.deepcanion.skylands.client.XaeroLayerMode.AUTOMATIC);
        XAERO_OVERLAY_ENABLED = builder.comment("Fade surface terrain in the Sky Lands map layer on both Xaero maps. Disabling only the overlay keeps map layer switching enabled.")
                .translation("skylands.configuration.xaeroOverlayEnabled").define("overlayEnabled", true);
        XAERO_OVERLAY_OPACITY = builder.comment("Opacity of the surface overlay, in percent. 1 = subtle, 100 = solid gray. The original appearance is 60.")
                .translation("skylands.configuration.xaeroOverlayOpacity").defineInRange("overlayOpacity", 60, 1, 100);
        XAERO_OVERLAY_DARK = builder.comment("Use dark gray (#303030) instead of light gray (#E0E0E0) for the surface overlay.")
                .translation("skylands.configuration.xaeroOverlayDark").define("overlayDarkMode", false);
        builder.pop();
        SPEC = builder.build();
    }

    private CloudConfig() { }
}
