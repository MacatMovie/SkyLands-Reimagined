package net.deepcanion.skylands.compat;

import java.util.List;
import java.util.Set;
import net.neoforged.fml.loading.FMLLoader;
import org.objectweb.asm.tree.ClassNode;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;

/** Private engine hooks, gated to the two inspected NeoForge binaries. */
public final class ScalableLuxMixinPlugin implements IMixinConfigPlugin {
    @Override public boolean shouldApplyMixin(String target, String mixin) {
        try {
            var file = FMLLoader.getLoadingModList().getModFileById("scalablelux");
            return file != null && file.getMods().stream().anyMatch(m ->
                    "scalablelux".equals(m.getModId()) && ScalableLuxVersions.supported(m.getVersion().toString()));
        } catch (RuntimeException | LinkageError e) { return false; }
    }
    @Override public void onLoad(String p) { }
    @Override public String getRefMapperConfig() { return null; }
    @Override public void acceptTargets(Set<String> own, Set<String> other) { }
    @Override public List<String> getMixins() { return null; }
    @Override public void preApply(String target, ClassNode node, String mixin, IMixinInfo info) { }
    @Override public void postApply(String target, ClassNode node, String mixin, IMixinInfo info) {
        org.slf4j.LoggerFactory.getLogger("SkyLands/LuxDiag").debug("[SkyLands/LuxDiag] Applied {} to {}", mixin, target);
    }
}
