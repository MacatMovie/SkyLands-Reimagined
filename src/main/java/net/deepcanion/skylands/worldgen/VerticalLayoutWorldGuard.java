package net.deepcanion.skylands.worldgen;

import java.io.IOException;
import net.deepcanion.skylands.SkyLands;
import java.nio.file.Path;
import net.minecraft.world.level.storage.LevelResource;
import net.neoforged.neoforge.event.server.ServerAboutToStartEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;

public final class VerticalLayoutWorldGuard {
    private VerticalLayoutWorldGuard() { }
    public static void verify(ServerAboutToStartEvent event) {
        VerticalProfiles.sync(event.getServer().registryAccess());
        int selected = Math.max(0, VerticalProfiles.fromSelection(event.getServer().getPackRepository().getSelectedIds()));
        if (selected != VerticalLayout.offset()) throw new IllegalStateException("Sky Lands world registry and pack selection disagree.");
        SkyLands.LOGGER.info("[SkyLands/Height] World profile offset={}, split={}, minimum build top={}",
                VerticalLayout.offset(), VerticalLayout.splitY(), VerticalLayout.buildTop());
        Path root = event.getServer().getWorldPath(LevelResource.ROOT);
        try {
            VerticalWorldPolicy.verify(root, VerticalLayout.offset(), VerticalRegistryResources.preferUnderlyingNoise());
            VerticalLayout.lockWorld();
        } catch (IOException | NumberFormatException e) {
            throw new IllegalStateException("Cannot verify Sky Lands world vertical layout", e);
        }
    }
    public static void stopped(ServerStoppedEvent event) { VerticalLayout.unlockWorld(); }
}
