package net.deepcanion.skylands.worldgen;

import com.mojang.serialization.Codec;
import net.deepcanion.skylands.SkyLands;
import net.deepcanion.skylands.config.GameplayConfig;
import net.minecraft.core.Registry;
import net.minecraft.core.RegistryAccess;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.PackLocationInfo;
import net.minecraft.server.packs.PackSelectionConfig;
import net.minecraft.server.packs.PathPackResources;
import net.minecraft.server.packs.repository.BuiltInPackSource;
import net.minecraft.server.packs.repository.PackRepository;
import net.minecraft.server.packs.repository.Pack;
import net.minecraft.server.packs.repository.PackSource;
import net.minecraft.world.level.DataPackConfig;
import net.minecraft.world.level.WorldDataConfiguration;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.event.AddPackFindersEvent;
import net.neoforged.neoforge.registries.DataPackRegistryEvent;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.Optional;
import java.util.Set;
import java.util.WeakHashMap;

/** Saved datapack selection is the world-specific layout. No machine-global
 * Tectonic setting can silently change a world that has already been created. */
public final class VerticalProfiles {
    public static final String PREFIX = "mod/skylands:height_profiles/";
    public static final ResourceLocation MARKER = SkyLands.id("skylands/vertical_layout/active.json");
    public static final ResourceLocation ACTIVE = SkyLands.id("active");
    public static final ResourceKey<Registry<Profile>> KEY = ResourceKey.createRegistryKey(SkyLands.id("vertical_layout"));
    public record Profile(int offset) {
        public static final Codec<Profile> CODEC = Codec.intRange(0, 1248).fieldOf("offset").xmap(Profile::new, Profile::offset).codec();
        public Profile { VerticalLayout.validate(offset); }
    }
    private static final PackSource MANUAL = PackSource.create(PackSource.NO_DECORATION, false);
    private static final WeakHashMap<PackRepository, Set<Integer>> EXTRA_PROFILES = new WeakHashMap<>();
    private VerticalProfiles() { }
    public static void registerRegistry(DataPackRegistryEvent.NewRegistry event) {
        event.dataPackRegistry(KEY, Profile.CODEC, Profile.CODEC);
    }
    public static void registerPacks(AddPackFindersEvent event) {
        if (event.getPackType() != PackType.SERVER_DATA) return;
        event.addRepositorySource(acceptor -> {
            // Avoid filling the datapack screen with 79 near-identical options.
            Set<Integer> visible = new LinkedHashSet<>(java.util.List.of(0, 112, 432));
            // Include the configured custom or automatically calculated profile in new-world UI.
            try { visible.add(requestedOffset()); }
            catch (IllegalArgumentException ex) { SkyLands.LOGGER.warn("[SkyLands/Height] {}", ex.getMessage()); }
            for (int offset : visible) acceptor.accept(pack(offset));
        });
    }
    private static Pack pack(int offset) {
        VerticalLayout.validate(offset);
        var mod = ModList.get().getModFileById(SkyLands.MOD_ID).getFile();
        var root = mod.findResource("height_profiles", Integer.toString(offset));
        // Profile metadata is sent through the synchronized registry rather than
        // asking a client to reconstruct it using the client's own enabled packs.
        Pack result = Pack.readMetaAndCreate(
                new PackLocationInfo(PREFIX + offset, Component.literal("Sky Lands Height: +" + offset + " (new worlds only)"), MANUAL, Optional.empty()),
                BuiltInPackSource.fromName(location -> new PathPackResources(location, root)),
                PackType.SERVER_DATA, new PackSelectionConfig(false, Pack.Position.TOP, false));
        if (result == null) throw new IllegalStateException("Invalid bundled Sky Lands height profile " + offset);
        return result;
    }
    private static synchronized void ensureProfile(PackRepository repository, int offset) {
        if (offset == 0 || offset == 112 || offset == 432) return;
        if (EXTRA_PROFILES.computeIfAbsent(repository, ignored -> new LinkedHashSet<>()).add(offset))
            repository.addPackFinder(acceptor -> acceptor.accept(pack(offset)));
    }
    public static int fromSelection(Collection<String> ids) {
        int found = -1;
        for (String id : ids) if (id.startsWith(PREFIX)) {
            if (found >= 0) throw new IllegalStateException("Enable only one Sky Lands height profile.");
            found = VerticalLayout.validate(Integer.parseInt(id.substring(PREFIX.length())));
        }
        return found;
    }
    public static WorldDataConfiguration initialSelection(PackRepository repository, WorldDataConfiguration original, boolean initMode, boolean safeMode) {
        if (safeMode) return original;
        int saved = fromSelection(original.dataPacks().getEnabled());
        if (saved >= 0) {
            ensureProfile(repository, saved);
            return original;
        }
        if (!initMode) return original;
        // Internal profiles are chosen through config, not the datapack UI.
        // The creation screen may have listed unselected profiles as disabled.
        int offset = requestedOffset();
        if (offset == 0) return original;
        ensureProfile(repository, offset);
        var enabled = new ArrayList<>(original.dataPacks().getEnabled());
        enabled.add(PREFIX + offset);
        SkyLands.LOGGER.info("[SkyLands/Height] New world selected +{}", offset);
        var disabled = new ArrayList<>(original.dataPacks().getDisabled());
        disabled.removeIf(id -> id.equals(PREFIX + offset));
        return new WorldDataConfiguration(new DataPackConfig(enabled, disabled), original.enabledFeatures());
    }
    private static int requestedOffset() {
        int configured = GameplayConfig.SPEC.isLoaded() ? GameplayConfig.NEW_WORLD_ISLAND_OFFSET.get() : -1;
        if (configured >= 0) return VerticalLayout.validate((configured + 15) / 16 * 16);
        if (!ModList.get().isLoaded("tectonic")) return 0;
        try {
            Class<?> tectonic = Class.forName("dev.worldgen.tectonic.Tectonic");
            var field = tectonic.getField("CONFIG");
            Object holder = field.get(null);
            Object state = field.getType().getMethod("getState").invoke(holder);
            if (!(Boolean) state.getClass().getMethod("enabled").invoke(state)) return 0;
            Object global = state.getClass().getField("globalTerrain").get(state);
            Object limits = global.getClass().getField("heightLimits").get(global);
            int top = limits.getClass().getField("maxY").getInt(limits);
            return VerticalLayout.forTerrainTop(top);
        } catch (ReflectiveOperationException | LinkageError e) {
            SkyLands.LOGGER.warn("[SkyLands/Height] Cannot read Tectonic's settings; select a manual new-world height profile if needed.", e);
            return 0;
        }
    }
    public static void sync(RegistryAccess access) {
        access.registry(KEY).ifPresent(registry -> {
            Profile profile = registry.get(ACTIVE);
            if (profile == null) throw new IllegalStateException("Missing Sky Lands vertical layout registry entry");
            VerticalLayout.resolve(profile.offset());
        });
    }
}
