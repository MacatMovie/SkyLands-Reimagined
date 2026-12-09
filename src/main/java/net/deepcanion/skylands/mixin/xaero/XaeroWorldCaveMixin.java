package net.deepcanion.skylands.mixin.xaero;
import net.deepcanion.skylands.client.XaeroLayerClient;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** This calculator is invoked only for native automatic cave mode. */
@Mixin(targets = "xaero.map.misc.CaveStartCalculator", remap = false)
public abstract class XaeroWorldCaveMixin {
    @ModifyVariable(method = "getCaving", at = @At("STORE"), index = 11)
    private int skylands$automaticCeiling(int top, double x, double y, double z, Level level) {
        return XaeroLayerClient.caveCeiling(level, true, y, top);
    }
}
