package net.deepcanion.skylands.effect;

import java.util.Set;
import java.util.HashSet;
import com.google.common.collect.Multimap;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceKey;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.deepcanion.skylands.SkyLands;
import net.deepcanion.skylands.config.GameplayConfig;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.food.FoodProperties;
import net.deepcanion.skylands.registry.ModEffects;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.common.conditions.ICondition;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;

/** Developer-only native datapack handoff. No Cold Sweat class linkage.
 * The optional built-in trial pack is NOT enabled by default. An explicitly
 * selected trial pack or its registry entries can select native mode,
 * never merely the presence of Cold Sweat.
 */
public final class ColdSweatNativeTrial {
    private static final String PREFIX = "native_trial/";
    private static final Set<String> REGISTRIES = Set.of("world/biome_temp", "block/block_temp", "item/insulator", "item/food");
    public static final DeferredRegister<MapCodec<? extends ICondition>> CONDITIONS =
            DeferredRegister.create(NeoForgeRegistries.Keys.CONDITION_CODECS, SkyLands.MOD_ID);
    static { CONDITIONS.register("cold_sweat_trial", () -> ConfigCondition.CODEC); }
    private static volatile Set<String> committedEntries;
    private static volatile boolean active;
    private static volatile Set<String> loadedEntries = Set.of();
    private static ColdSweatTrialProfiles loadedConfig = ColdSweatTrialProfiles.DISABLED;
    private static boolean warned;
    private ColdSweatNativeTrial() { }

    public static boolean active() { return active; }
    public static int itemBit(String itemId) { return ColdSweatTrialProfiles.itemBit(itemId); }
    public static int nativeItems() {
        return active ? ColdSweatTrialProfiles.itemMask(loadedEntries) : 0;
    }
    private static ColdSweatTrialProfiles snapshot() {
        if (!GameplayConfig.SPEC.isLoaded()) return ColdSweatTrialProfiles.DISABLED;
        return new ColdSweatTrialProfiles(GameplayConfig.COLD_SWEAT_INTEGRATION.get(), GameplayConfig.GLACIATED_TOO_COLD.get(),
                GameplayConfig.LAVIC_TOO_HOT.get(), GameplayConfig.ARID_DAY_TOO_HOT.get(),
                GameplayConfig.ARID_NIGHT_TOO_COLD.get(), GameplayConfig.TEMPERATURE_HELMETS_ENABLED.get());
    }
    /** Cold Sweat 2.4.5 calls this after its native removal/filter pass. IDs
     * present in the Minecraft registry alone are not proof of acceptance. */
    public static void captureCommitted(Object collection) {
        try {
            if (!(collection instanceof Multimap<?, ?> map)) throw new IllegalStateException("Unexpected native registry collection");
            Set<String> accepted = new HashSet<>();
            for (var entry : map.entries()) {
                if (!(entry.getValue() instanceof Holder<?> holder)) continue;
                var id = holder.unwrapKey().map(ResourceKey::location).orElse(null);
                if (id == null || !id.getNamespace().equals(SkyLands.MOD_ID) || !id.getPath().startsWith(PREFIX)) continue;
                Object key = entry.getKey().getClass().getMethod("key").invoke(entry.getKey());
                if (!(key instanceof ResourceKey<?> registryKey)) continue;
                ResourceLocation registry = registryKey.location();
                if (registry.getNamespace().equals("cold_sweat") && REGISTRIES.contains(registry.getPath()))
                    accepted.add(registry.getPath() + "/" + id.getPath().substring(PREFIX.length()));
            }
            committedEntries = Set.copyOf(accepted);
        } catch (ReflectiveOperationException | LinkageError | RuntimeException e) {
            committedEntries = null;
            SkyLands.LOGGER.warn("[SkyLands/ColdSweat] Could not inspect native accepted entries; registry-ID fallback is unverified.", e);
        }
    }
    public static void started(ServerStartedEvent event) {
        active = false; warned = false; loadedEntries = Set.of(); loadedConfig = snapshot();
        if (!ModList.get().isLoaded("cold_sweat")) return;
        Set<String> found = new HashSet<>();
        event.getServer().registryAccess().registries().forEach(entry -> {
            ResourceLocation registry = entry.key().location();
            if (!registry.getNamespace().equals("cold_sweat") || !REGISTRIES.contains(registry.getPath())) return;
            for (ResourceLocation id : entry.value().keySet()) {
                if (id.getNamespace().equals(SkyLands.MOD_ID) && id.getPath().startsWith(PREFIX))
                    found.add(registry.getPath() + "/" + id.getPath().substring(PREFIX.length()));
            }
        });
        Set<String> accepted = committedEntries;
        if (accepted != null) {
            found.retainAll(accepted);
            SkyLands.LOGGER.info("[SkyLands/ColdSweat] Native loader accepted {} Sky Lands trial IDs after removal processing.", found.size());
        } else if (!found.isEmpty()) {
            SkyLands.LOGGER.warn("[SkyLands/ColdSweat] Native loader acceptance was not observed; registry IDs alone do not prove application.");
        }
        loadedEntries = Set.copyOf(found);
        Set<String> expected = loadedConfig.expectedEntries();
        boolean selected = event.getServer().getResourceManager().getResource(SkyLands.id("cold_sweat_native_trial.marker")).isPresent();
        // A selected pack alone is not evidence that native registrations loaded.
        active = !found.isEmpty();
        if (selected && found.isEmpty() && !expected.isEmpty())
            SkyLands.LOGGER.warn("[SkyLands/ColdSweat] Trial pack selected but no native entries found. Keeping legacy adapter; verify registry loading.");
        if (active) {
            SkyLands.LOGGER.info("[SkyLands/ColdSweat] Native trial selected: {} registry entries (expected {}). Legacy adapter bypassed.", found.size(), expected.size());
            if (!found.equals(expected)) {
                Set<String> missing = new HashSet<>(expected); missing.removeAll(found);
                Set<String> unexpected = new HashSet<>(found); unexpected.removeAll(expected);
                SkyLands.LOGGER.warn("[SkyLands/ColdSweat] Trial NOT verified. Missing={}, unexpected={}. Remove trial pack or verify dumpconfigs; use a disposable world only.", missing, unexpected);
            } else {
                SkyLands.LOGGER.info("[SkyLands/ColdSweat] All expected native trial registry IDs found. Verify actual Cold Sweat config application and balance in-game.");
            }
        } else {
            SkyLands.LOGGER.info("[SkyLands/ColdSweat] No active native trial entries; normal adapter selection remains in effect.");
        }
    }
    public static void stopped(ServerStoppedEvent event) { committedEntries = null; active = false; warned = false; loadedEntries = Set.of(); loadedConfig = ColdSweatTrialProfiles.DISABLED; }
    public static void checkConfig() {
        if (active && !warned && !loadedConfig.equals(snapshot())) {
            warned = true;
            SkyLands.LOGGER.warn("[SkyLands/ColdSweat] Native trial config changed during play. Restart the world/server to rebuild datapack registries. Legacy adapter remains bypassed to avoid double application.");
        }
    }

    public static boolean nativeFood(LivingEntity entity, String itemId) {
        if (!(entity instanceof Player player)) return false;
        if (entity.level().isClientSide()) {
            return (player.getPersistentData().getInt(TemperatureSettingsPayload.CLIENT_NATIVE_ITEMS) & itemBit(itemId)) != 0;
        }
        return active && loadedEntries.contains("item/food/" + itemId);
    }

    public static FoodProperties food(FoodProperties original, LivingEntity entity, String itemId) {
        if (original == null || !nativeFood(entity, itemId)) return original;
        var remaining = original.effects().stream().filter(entry -> {
            var effect = entry.effect().getEffect().value();
            return effect != ModEffects.WARMTH.value() && effect != ModEffects.COOLING.value();
        }).toList();
        if (remaining.size() == original.effects().size()) return original;
        return new FoodProperties(original.nutrition(), original.saturation(), original.canAlwaysEat(),
                original.eatSeconds(), original.usingConvertsTo(), remaining);
    }

    /** Standard NeoForge data load condition; whether Cold Sweat's particular
     * registry loader honors it is deliberately part of the opt-in trial.
     */
    public record ConfigCondition(String profile) implements ICondition {
        public static final MapCodec<ConfigCondition> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
                Codec.STRING.fieldOf("profile").forGetter(ConfigCondition::profile)
        ).apply(instance, ConfigCondition::new));
        @Override public MapCodec<? extends ICondition> codec() { return CODEC; }
        @Override public boolean test(IContext context) {
            if (!ModList.get().getModContainerById("cold_sweat")
                    .map(mod -> net.deepcanion.skylands.compat.ColdSweatMixinPlugin.VERSION.equals(mod.getModInfo().getVersion().toString())).orElse(false)) return false;
            return snapshot().allows(profile);
        }
    }
}
