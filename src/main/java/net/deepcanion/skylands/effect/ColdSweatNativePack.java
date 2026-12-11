package net.deepcanion.skylands.effect;

import java.util.Optional;
import java.util.ArrayList;
import net.deepcanion.skylands.SkyLands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.packs.PackLocationInfo;
import net.minecraft.server.packs.PackSelectionConfig;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.PathPackResources;
import net.minecraft.server.packs.repository.BuiltInPackSource;
import net.minecraft.server.packs.repository.Pack;
import net.minecraft.server.packs.repository.PackSource;
import net.minecraft.world.level.DataPackConfig;
import net.minecraft.world.level.WorldDataConfiguration;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.event.AddPackFindersEvent;

/** Internal native registry pack, selected automatically on supported Cold Sweat versions. */
public final class ColdSweatNativePack {
    public static final String ID = "mod/skylands:cold_sweat_native";
    public static boolean supported() {
        return ModList.get().getModContainerById("cold_sweat")
                .map(mod -> net.deepcanion.skylands.compat.ColdSweatMixinPlugin.VERSION.equals(mod.getModInfo().getVersion().toString())).orElse(false);
    }
    private ColdSweatNativePack() { }

    /** Migrate the former optional pack selection. Required hidden packs are
     * inserted by the repository, and do not belong in saved selection lists.
     * Remove only our former ID, even if Cold Sweat has since been removed. */
    public static WorldDataConfiguration normalizeSelection(WorldDataConfiguration original) {
        var packs = original.dataPacks();
        if (!packs.getEnabled().contains(ID) && !packs.getDisabled().contains(ID)) return original;
        var enabled = new ArrayList<>(packs.getEnabled());
        var disabled = new ArrayList<>(packs.getDisabled());
        enabled.removeIf(ID::equals);
        disabled.removeIf(ID::equals);
        return new WorldDataConfiguration(new DataPackConfig(enabled, disabled), original.enabledFeatures());
    }

    public static void register(AddPackFindersEvent event) {
        if (event.getPackType() != PackType.SERVER_DATA) return;
        if (!supported()) return;
        event.addRepositorySource(acceptor -> {
            var root = ModList.get().getModFileById(SkyLands.MOD_ID).getFile()
                    .findResource("compat_packs", "cold_sweat_native");
            Pack pack = Pack.readMetaAndCreate(
                    new PackLocationInfo(ID, Component.literal("Sky Lands: Native Cold Sweat"),
                            PackSource.create(PackSource.NO_DECORATION, false), Optional.empty()),
                    BuiltInPackSource.fromName(location -> new PathPackResources(location, root)),
                    PackType.SERVER_DATA, new PackSelectionConfig(true, Pack.Position.BOTTOM, false));
            if (pack != null) acceptor.accept(pack.hidden());
            else SkyLands.LOGGER.warn("[SkyLands/ColdSweat] Could not register bundled native pack; legacy integration remains available.");
        });
    }
}
