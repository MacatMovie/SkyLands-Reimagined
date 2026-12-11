package net.deepcanion.skylands.item;

import net.deepcanion.skylands.effect.ColdSweatNativeTrial;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.entity.LivingEntity;
import net.deepcanion.skylands.registry.ModEffects;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.Item;

/** Edible Frost Berries: a brief cooling boost, matching a raw Warmth Radish. */
public final class FrostBerriesFoodItem extends Item {
    public FrostBerriesFoodItem() {
        super(new Item.Properties().food(new FoodProperties.Builder()
                .nutrition(1).saturationModifier(0.1F).alwaysEdible()
                .effect(() -> new MobEffectInstance(ModEffects.COOLING, 40, 0), 1.0F)
                .build()));
    }
    @Override public FoodProperties getFoodProperties(ItemStack stack, LivingEntity entity) {
        return ColdSweatNativeTrial.food(super.getFoodProperties(stack, entity), entity, "frost_berries");
    }

    @Override public void appendHoverText(ItemStack stack, TooltipContext context,
            java.util.List<net.minecraft.network.chat.Component> lines, net.minecraft.world.item.TooltipFlag flag) {
        super.appendHoverText(stack, context, lines, flag);
        if (net.deepcanion.skylands.client.TemperatureClientRules.nativeColdSweatItem("frost_berries")) return;
        lines.add(net.minecraft.network.chat.Component.translatable("item.skylands.temperature_consumable.heat", net.deepcanion.skylands.client.TemperatureClientRules.rawFoodProtectionSeconds() == 30 ? "0:30" : "0:02")
                .withStyle(style -> style.withColor(0x54CDDF)));
    }

}
