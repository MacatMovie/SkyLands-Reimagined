package net.deepcanion.skylands.mixin.coldsweat;

import net.deepcanion.skylands.effect.ColdSweatNativeTrial;
import net.minecraft.core.RegistryAccess;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets = "com.momosoftworks.coldsweat.config.ConfigLoadingHandler", remap = false)
public abstract class ColdSweatRegistryObserverMixin {
    @Inject(method = "logAndAddRegistries(Lnet/minecraft/core/RegistryAccess;Lcom/momosoftworks/coldsweat/util/math/RegistryMultiMap;)V", at = @At("RETURN"), require = 0)
    private static void skylands$acceptedRegistries(RegistryAccess access, @Coerce Object entries, CallbackInfo ci) {
        ColdSweatNativeTrial.captureCommitted(entries);
    }
}
