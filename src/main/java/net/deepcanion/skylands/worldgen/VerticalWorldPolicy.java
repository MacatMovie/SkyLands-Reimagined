package net.deepcanion.skylands.worldgen;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;

/** Persist the world-generation settings independently of machine-wide config.
 * Pure filesystem code, so it can also be exercised without Minecraft. */
public final class VerticalWorldPolicy {
    private VerticalWorldPolicy() { }

    public static void verify(Path root, int offset, boolean preferUnderlyingNoise) throws IOException {
        VerticalLayout.validate(offset);
        Path height = root.resolve("skylands-vertical-layout.txt");
        Path noise = root.resolve("skylands-overworld-noise.txt");
        boolean existing = hasRegions(root);
        boolean hasHeight = Files.exists(height);
        boolean hasNoise = Files.exists(noise);
        // Raised profiles always use the underlying noise; the separate option
        // only influences the original-height profile.
        boolean requestedNoise = offset != 0 || preferUnderlyingNoise;
        if (hasHeight) {
            int saved = VerticalLayout.validate(Integer.parseInt(Files.readString(height).trim()));
            if (saved != offset)
                throw new IllegalStateException("This world uses Sky Lands offset " + saved
                        + "; selected profile uses " + offset + ". Restore the matching datapack profile.");
        } else if (offset != 0 && existing) {
            throw new IllegalStateException("Changing Sky Lands height requires a new world. Existing regions detected.");
        }
        if (hasNoise) {
            String saved = Files.readString(noise).trim();
            if (!saved.equals("true") && !saved.equals("false"))
                throw new IllegalStateException("Invalid saved Sky Lands Overworld noise policy: " + saved);
            if (Boolean.parseBoolean(saved) != requestedNoise)
                throw new IllegalStateException("This world uses preferUnderlyingOverworldNoise=" + saved
                        + ". Restore that setting before opening the world; changing terrain generation can create chunk seams.");
        } else if (offset == 0 && requestedNoise && existing) {
            throw new IllegalStateException("Prefer Underlying Overworld Noise is a new-world-only experiment. Existing regions detected without a saved noise policy. Disable it for this world.");
        }
        // Validate every setting before creating either marker. Old, normal
        // worlds acquire the original policy without changing terrain.
        Files.createDirectories(root);
        if (!hasHeight) Files.writeString(height, offset + "\n", StandardOpenOption.CREATE_NEW);
        if (!hasNoise) Files.writeString(noise, requestedNoise + "\n", StandardOpenOption.CREATE_NEW);
    }

    private static boolean hasRegions(Path root) throws IOException {
        Path region = root.resolve("region");
        if (!Files.isDirectory(region)) return false;
        try (var files = Files.list(region)) {
            return files.anyMatch(p -> p.getFileName().toString().endsWith(".mca"));
        }
    }
}
