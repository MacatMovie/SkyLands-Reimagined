package net.deepcanion.skylands.glider;

import com.mojang.serialization.MapCodec;
import net.deepcanion.skylands.SkyLands;
import net.deepcanion.skylands.config.GameplayConfig;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;
import net.minecraft.world.level.storage.loot.predicates.LootItemConditionType;
import net.neoforged.neoforge.common.conditions.ICondition;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

public final class GliderAvailability {
    private GliderAvailability() {}
    public static boolean enabled() { return !GameplayConfig.SPEC.isLoaded() || GameplayConfig.GLIDER_ENABLED.get(); }
    public static boolean isGlider(String path) { return path.equals("glider") || path.endsWith("_glider_design"); }
    public static final DeferredRegister<MapCodec<? extends ICondition>> CONDITIONS = DeferredRegister.create(NeoForgeRegistries.Keys.CONDITION_CODECS, SkyLands.MOD_ID);
    public static final DeferredRegister<LootItemConditionType> LOOT = DeferredRegister.create(Registries.LOOT_CONDITION_TYPE, SkyLands.MOD_ID);
    private static final net.neoforged.neoforge.registries.DeferredHolder<LootItemConditionType, LootItemConditionType> LOOT_TYPE = LOOT.register("glider_enabled", () -> new LootItemConditionType(LootGate.CODEC));
    static { CONDITIONS.register("glider_enabled", () -> RecipeGate.CODEC); }
    public record RecipeGate() implements ICondition {
        public static final MapCodec<RecipeGate> CODEC = MapCodec.unit(new RecipeGate());
        @Override public MapCodec<? extends ICondition> codec() { return CODEC; }
        @Override public boolean test(IContext context) { return enabled(); }
    }
    public record LootGate() implements LootItemCondition {
        public static final MapCodec<LootGate> CODEC = MapCodec.unit(new LootGate());
        @Override public LootItemConditionType getType() { return LOOT_TYPE.get(); }
        @Override public boolean test(LootContext context) { return enabled(); }
    }
}
