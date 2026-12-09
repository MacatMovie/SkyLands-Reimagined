package net.deepcanion.skylands.effect;

import java.util.Optional;
import net.deepcanion.skylands.SkyLands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.packs.PackLocationInfo;
import net.minecraft.server.packs.PackSelectionConfig;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.PathPackResources;
import net.minecraft.server.packs.repository.BuiltInPackSource;
import net.minecraft.server.packs.repository.Pack;
import net.minecraft.server.packs.repository.PackSource;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.event.AddPackFindersEvent;

/** Keep native registry definitions inside an optional built-in pack until
 * gameplay testing confirms the handoff. No external ZIP required. */
public final class ColdSweatNativePack {
    private ColdSweatNativePack() { }
    public static void register(AddPackFindersEvent event) {
        if (event.getPackType() != PackType.SERVER_DATA) return;
        if (!ModList.get().getModContainerById("cold_sweat")
                .map(mod -> "2.4.5".equals(mod.getModInfo().getVersion().toString())).orElse(false)) return;
        event.addRepositorySource(acceptor -> {
            var root = ModList.get().getModFileById(SkyLands.MOD_ID).getFile()
                    .findResource("compat_packs", "cold_sweat_native");
            Pack pack = Pack.readMetaAndCreate(
                    new PackLocationInfo("mod/skylands:cold_sweat_native", Component.literal("Sky Lands: Native Cold Sweat (Experimental)"),
                            PackSource.create(PackSource.NO_DECORATION, false), Optional.empty()),
                    BuiltInPackSource.fromName(location -> new PathPackResources(location, root)),
                    PackType.SERVER_DATA, new PackSelectionConfig(false, Pack.Position.TOP, false));
            if (pack != null) acceptor.accept(pack);
            else SkyLands.LOGGER.warn("[SkyLands/ColdSweat] Could not register bundled native trial pack; legacy integration remains available.");
        });
    }
}
