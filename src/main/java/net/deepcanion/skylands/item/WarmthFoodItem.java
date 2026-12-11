package net.deepcanion.skylands.item;

import net.deepcanion.skylands.effect.ColdSweatNativeTrial;
import net.deepcanion.skylands.registry.ModEffects;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.level.Level;

public final class WarmthFoodItem extends Item {
    private final boolean drink;
    public WarmthFoodItem(boolean drink) {
        super(new Item.Properties().food(new FoodProperties.Builder()
            .nutrition(drink ? 0 : 1).saturationModifier(drink ? 0F : 0.1F).alwaysEdible()
            .effect(() -> new MobEffectInstance(ModEffects.WARMTH, drink ? 3600 : 40, 0), 1.0F)
            .build())
                .stacksTo(drink ? 16 : 64));
        this.drink = drink;
    }
    @Override public UseAnim getUseAnimation(ItemStack stack) { return drink ? UseAnim.DRINK : UseAnim.EAT; }
    @Override public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity entity) {
        ItemStack result = super.finishUsingItem(stack, level, entity);
        // The effect is applied automatically from FoodProperties (and is visible to tooltip mods).
        // Keep the extra instant thaw behavior, which is not a potion effect.
        if (!level.isClientSide() && !ColdSweatNativeTrial.nativeFood(entity, drink ? "warmth_potion" : "hot_radish"))
            entity.setTicksFrozen(0);
        if (!drink || (entity instanceof Player player && player.getAbilities().instabuild)) return result;
        ItemStack bottle = new ItemStack(Items.GLASS_BOTTLE);
        if (result.isEmpty()) return bottle;
        if (!level.isClientSide() && entity instanceof Player player && !player.getInventory().add(bottle)) player.drop(bottle, false);
        return result;
    }
    @Override public FoodProperties getFoodProperties(ItemStack stack, LivingEntity entity) {
        return ColdSweatNativeTrial.food(super.getFoodProperties(stack, entity), entity, drink ? "warmth_potion" : "hot_radish");
    }

    @Override public void appendHoverText(ItemStack stack, TooltipContext context,
            java.util.List<net.minecraft.network.chat.Component> lines, net.minecraft.world.item.TooltipFlag flag) {
        super.appendHoverText(stack, context, lines, flag);
        if (net.deepcanion.skylands.client.TemperatureClientRules.nativeColdSweatItem(drink ? "warmth_potion" : "hot_radish")) return;
        lines.add(net.minecraft.network.chat.Component.translatable("item.skylands.temperature_consumable.cold", drink ? "3:00" : (net.deepcanion.skylands.client.TemperatureClientRules.rawFoodProtectionSeconds() == 30 ? "0:30" : "0:02"))
                .withStyle(style -> style.withColor(0xFFA13D)));
    }

}
