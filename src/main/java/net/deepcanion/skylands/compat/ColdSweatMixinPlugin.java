package net.deepcanion.skylands.compat;

import java.util.List;
import java.util.Set;
import net.neoforged.fml.loading.FMLLoader;
import org.objectweb.asm.tree.ClassNode;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;

/** Native registry observer, gated to the inspected NeoForge binary. */
public final class ColdSweatMixinPlugin implements IMixinConfigPlugin {
    public static final String VERSION = "2.4.5";
    @Override public boolean shouldApplyMixin(String target, String mixin) {
        try {
            var file = FMLLoader.getLoadingModList().getModFileById("cold_sweat");
            return file != null && file.getMods().stream().anyMatch(m ->
                    "cold_sweat".equals(m.getModId()) && VERSION.equals(m.getVersion().toString()));
        } catch (RuntimeException | LinkageError e) { return false; }
    }
    @Override public void onLoad(String p) { }
    @Override public String getRefMapperConfig() { return null; }
    @Override public void acceptTargets(Set<String> own, Set<String> other) { }
    @Override public List<String> getMixins() { return null; }
    @Override public void preApply(String target, ClassNode node, String mixin, IMixinInfo info) { }
    @Override public void postApply(String target, ClassNode node, String mixin, IMixinInfo info) { }
}
