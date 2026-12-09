package net.deepcanion.skylands.compat;

import java.nio.file.Files;
import java.util.List;
import java.util.Set;
import net.neoforged.fml.loading.FMLLoader;
import org.objectweb.asm.tree.ClassNode;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;
import org.slf4j.LoggerFactory;

/** Gate private mapping hooks by their actual bytecode layout, not release numbers. */
public final class XaeroMixinPlugin implements IMixinConfigPlugin {
    private record Hook(String path, String methods, String fields, String hash) { }
    private record Support(boolean minimap, boolean worldMap) { }
    private static volatile Support support;
    private static final List<Hook> MINIMAP = List.of(
            new Hook("xaero/common/minimap/write/MinimapWriter", "getCaving,writeChunk,beforeWriting,loadBlockColor,findBlock,getLoadedCaving", "loadingCaving,loadingLegibleCaveMode,settingsChanged,loadingIgnoreHeightmaps,loadingCaveMapsDepth,loadedCaving,sun", "bef989bf1e34cc63a3f18447659a7e5004fb8f5d956fdc8731535c5b397a9114"),
            new Hook("xaero/common/mods/SupportMods", "shouldUseWorldMapChunks", "", "e14931864eb094c3b70e332af61d2536f5ac14226b3b60cfdde81c166f909149"),
            new Hook("xaero/common/minimap/MinimapProcessor", "isCaveModeDisplayed", "", "e8b0584612499a426eb4e13a717861c1ab35884a0ffe64d4c256e601e6d846f0"));
    private static final List<Hook> WORLD_MAP = List.of(
            new Hook("xaero/map/MapProcessor", "getBrightness,updateCaveStart,getCaveLayer,getMapWorld", "world", "1a6f05ddd8eb646bc3e0343fdc72f098c701dab1f20af0e37860b83ab47ea572"),
            new Hook("xaero/map/MapWriter", "writeChunk", "writingLayer", "9bf9d6ca9efe83428b33475f730a1625f315e03b0917a60646dc3efeae6a48e3"),
            new Hook("xaero/map/file/worldsave/WorldDataReader", "buildTileChunk,buildTile", "", "535b03eded3a7432718d168f5680ca5c83d3506987912dd7583361f84507cdd8"),
            new Hook("xaero/map/misc/CaveStartCalculator", "getCaving", "", "4123d1771b9c84b2669d790ccf8e9b434b1e59484c1052a8a76e1bff4a29acc6"),
            new Hook("xaero/map/region/MapTileChunk", "updateBuffers,getInRegion", "", "5a80ce91c7e5d2c205a4a91383cfd23ae1b9eac2ddb66d601d79392b1c936ec4"));
    private static final List<Hook> BRIDGE = List.of(
            new Hook("xaero/map/mods/SupportXaeroMinimap", "getUsedCaving", "", "04fb48feaedb0dce0f26d24ffe42940dcf0049dd87fb1c5b093a53ed3f620a93"));
    private static boolean present(String id) {
        return FMLLoader.getLoadingModList().getModFileById(id) != null;
    }
    private static boolean compatible(String id, List<Hook> hooks) {
        var file = FMLLoader.getLoadingModList().getModFileById(id);
        if (file == null) return false;
        try {
            for (Hook hook : hooks) {
                byte[] bytes = Files.readAllBytes(file.getFile().findResource(hook.path() + ".class"));
                if (!hook.hash().equals(XaeroHookFingerprint.fingerprint(bytes, hook.methods(), hook.fields()))) {
                    LoggerFactory.getLogger("SkyLands/Xaero").warn("Unsupported mapping hook {}; leaving native mapping unchanged.", hook.path());
                    return false;
                }
            }
            return true;
        } catch (Exception | LinkageError e) {
            LoggerFactory.getLogger("SkyLands/Xaero").warn("Cannot verify {} mapping hooks; leaving native mapping unchanged.", id, e);
            return false;
        }
    }
    private static synchronized Support resolve() {
        if (support != null) return support;
        try {
            boolean hasMini = present("xaerominimap"), hasWorld = present("xaeroworldmap");
            boolean mini = hasMini && compatible("xaerominimap", MINIMAP);
            boolean world = hasWorld && compatible("xaeroworldmap", WORLD_MAP);
            // With both mods installed, keep the linked mapping pipeline coherent.
            if (hasMini && hasWorld && (!mini || !world || !compatible("xaeroworldmap", BRIDGE))) {
                mini = false;
                world = false;
            }
            support = new Support(mini, world);
        } catch (RuntimeException | LinkageError e) {
            LoggerFactory.getLogger("SkyLands/Xaero").warn("Could not check mapping compatibility; leaving native mapping unchanged.", e);
            support = new Support(false, false);
        }
        return support;
    }
    public static boolean minimapSupported() { return resolve().minimap(); }
    public static boolean worldMapSupported() { return resolve().worldMap(); }
    @Override public boolean shouldApplyMixin(String target, String mixin) {
        if (mixin.endsWith("XaeroWorldMinimapBridgeMixin")) return minimapSupported() && worldMapSupported();
        return mixin.contains("XaeroWorld") ? worldMapSupported() : minimapSupported();
    }
    @Override public void onLoad(String p) { }
    @Override public String getRefMapperConfig() { return null; }
    @Override public void acceptTargets(Set<String> own, Set<String> other) { }
    @Override public List<String> getMixins() { return null; }
    @Override public void preApply(String target, ClassNode node, String mixin, IMixinInfo info) { }
    @Override public void postApply(String target, ClassNode node, String mixin, IMixinInfo info) { }
}
