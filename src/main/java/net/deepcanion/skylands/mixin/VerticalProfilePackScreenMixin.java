package net.deepcanion.skylands.mixin;

import java.util.stream.Stream;
import net.deepcanion.skylands.worldgen.VerticalProfiles;
import net.minecraft.client.gui.screens.packs.PackSelectionModel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Hide internal height profiles in the UI only. Pack.hidden() would also
 * remove their IDs from PackRepository.getSelectedIds(), breaking saved layouts.
 * Leave the model's underlying selected/unselected lists and commit logic alone. */
@Mixin(PackSelectionModel.class)
public abstract class VerticalProfilePackScreenMixin {
    @Inject(method = {"getSelected", "getUnselected"}, at = @At("RETURN"), cancellable = true)
    private void skylands$hideInternalHeightProfiles(CallbackInfoReturnable<Stream<PackSelectionModel.Entry>> cir) {
        cir.setReturnValue(cir.getReturnValue().filter(entry -> !entry.getId().startsWith(VerticalProfiles.PREFIX)));
    }
}
