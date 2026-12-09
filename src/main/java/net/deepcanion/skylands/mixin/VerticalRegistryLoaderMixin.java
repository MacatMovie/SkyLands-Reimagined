package net.deepcanion.skylands.mixin;

import net.deepcanion.skylands.worldgen.VerticalProfiles;
import net.deepcanion.skylands.worldgen.VerticalRegistryResources;
import net.minecraft.core.RegistryAccess;
import net.minecraft.resources.RegistryDataLoader;
import net.minecraft.server.packs.resources.ResourceManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(RegistryDataLoader.class)
public abstract class VerticalRegistryLoaderMixin {
    @ModifyVariable(method = "load(Lnet/minecraft/server/packs/resources/ResourceManager;Lnet/minecraft/core/RegistryAccess;Ljava/util/List;)Lnet/minecraft/core/RegistryAccess$Frozen;",
            at = @At("HEAD"), argsOnly = true, ordinal = 0)
    private static ResourceManager skylands$prepareHeightResources(ResourceManager resources) {
        return VerticalRegistryResources.prepare(resources);
    }
    // Network registry synchronization finishes before ClientLevel/light engines are created.
    @Inject(method = "load(Ljava/util/Map;Lnet/minecraft/server/packs/resources/ResourceProvider;Lnet/minecraft/core/RegistryAccess;Ljava/util/List;)Lnet/minecraft/core/RegistryAccess$Frozen;", at = @At("RETURN"))
    private static void skylands$syncHeight(CallbackInfoReturnable<RegistryAccess.Frozen> cir) {
        VerticalProfiles.sync(cir.getReturnValue());
    }
}
