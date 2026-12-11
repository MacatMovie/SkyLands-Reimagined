package net.deepcanion.skylands.mixin;

import net.deepcanion.skylands.worldgen.VerticalLayout;
import net.deepcanion.skylands.effect.ColdSweatNativePack;
import net.deepcanion.skylands.worldgen.VerticalProfiles;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.packs.repository.PackRepository;
import net.minecraft.world.level.WorldDataConfiguration;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import java.util.Collection;
import java.util.concurrent.CompletableFuture;

@Mixin(MinecraftServer.class)
public abstract class VerticalPackSelectionMixin {
    @ModifyVariable(method = "configurePackRepository", at = @At("HEAD"), argsOnly = true, ordinal = 0)
    private static WorldDataConfiguration skylands$chooseNewWorldProfile(WorldDataConfiguration config,
            PackRepository repository, WorldDataConfiguration original, boolean initMode, boolean safeMode) {
        return VerticalProfiles.initialSelection(repository,
                ColdSweatNativePack.normalizeSelection(config), initMode, safeMode);
    }
    @Inject(method = "reloadResources", at = @At("HEAD"), cancellable = true)
    private void skylands$keepWorldProfile(Collection<String> packs, CallbackInfoReturnable<CompletableFuture<Void>> cir) {
        try {
            if (Math.max(0, VerticalProfiles.fromSelection(packs)) != VerticalLayout.offset())
                throw new IllegalStateException("Sky Lands height profiles cannot be changed in an existing world.");
        } catch (RuntimeException e) {
            cir.setReturnValue(CompletableFuture.failedFuture(e));
        }
    }
}
