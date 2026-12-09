package net.deepcanion.skylands.worldgen;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.deepcanion.skylands.SkyLands;
import net.deepcanion.skylands.config.GameplayConfig;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.PackResources;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import net.neoforged.fml.ModList;
import java.util.concurrent.ConcurrentHashMap;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Predicate;
import java.util.stream.Stream;

/** Translates only Sky Lands' known, original registry JSON. No generator-wide
 * offset, no editing files on disk, and no changing third-party registry entries. */
public final class VerticalRegistryResources implements ResourceManager {
    private static final ResourceLocation DIMENSION = ResourceLocation.withDefaultNamespace("dimension_type/overworld.json");
    private static final ResourceLocation NOISE = ResourceLocation.withDefaultNamespace("worldgen/noise_settings/overworld.json");
    private static final Map<ResourceLocation, List<List<JsonElement>>> MANIFEST = loadManifest();
    private final ResourceManager delegate;
    private final int offset;
    private final Map<ResourceLocation, Resource> transformed = new ConcurrentHashMap<>();
    private final Resource profileMarker;

    private VerticalRegistryResources(ResourceManager delegate, int offset, Resource profileMarker) {
        this.delegate = delegate;
        this.offset = offset;
        this.profileMarker = profileMarker;
    }
    public static ResourceManager prepare(ResourceManager manager) {
        if (manager instanceof VerticalRegistryResources) return manager;
        var marker = manager.getResource(VerticalProfiles.MARKER);
        int selected = VerticalProfiles.fromSelection(manager.listPacks().map(PackResources::packId).toList());
        if (marker.isEmpty()) {
            if (selected >= 0) throw new IllegalStateException("Missing selected Sky Lands height profile marker");
            return manager; // not a Sky Lands worldgen resource set
        }
        // Explicit profile wins over the base marker even when another mod changes
        // the normal pack order. The selected resource's actual known-pack ID is retained.
        Resource chosen = marker.get();
        if (selected >= 0) {
            String packId = VerticalProfiles.PREFIX + selected;
            chosen = manager.getResourceStack(VerticalProfiles.MARKER).stream()
                    .filter(resource -> resource.sourcePackId().equals(packId)).findFirst()
                    .orElseThrow(() -> new IllegalStateException("Missing selected Sky Lands height profile " + packId));
        }
        int offset;
        try (var reader = chosen.openAsReader()) {
            offset = VerticalLayout.validate(JsonParser.parseReader(reader).getAsJsonObject().get("offset").getAsInt());
        } catch (IOException e) {
            throw new IllegalStateException("Cannot read Sky Lands world height profile", e);
        }
        if (Math.max(0, selected) != offset)
            throw new IllegalStateException("Sky Lands height profile marker does not match the selected profile pack.");
        VerticalLayout.resolve(offset);
        if (offset == 0 && selected < 0 && !preferUnderlyingNoise()) return manager;
        return new VerticalRegistryResources(manager, offset, chosen);
    }
    private static Map<ResourceLocation, List<List<JsonElement>>> loadManifest() {
        try (var in = Files.newInputStream(ModList.get().getModFileById(SkyLands.MOD_ID).getFile().findResource("skylands-internal", "vertical-height-manifest.json"))) {
            var json = JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
            Map<ResourceLocation, List<List<JsonElement>>> out = new HashMap<>();
            for (var entry : json.entrySet()) {
                String[] parts = entry.getKey().split("/", 3);
                List<List<JsonElement>> paths = new ArrayList<>();
                for (var path : entry.getValue().getAsJsonArray()) {
                    List<JsonElement> keys = new ArrayList<>();
                    for (var key : path.getAsJsonArray()) keys.add(key);
                    paths.add(List.copyOf(keys));
                }
                out.put(ResourceLocation.fromNamespaceAndPath(parts[1], parts[2]), List.copyOf(paths));
            }
            return Map.copyOf(out);
        } catch (IOException e) { throw new IllegalStateException(e); }
    }
    private static JsonElement original(ResourceLocation id) throws IOException {
        try (var in = Files.newInputStream(ModList.get().getModFileById(SkyLands.MOD_ID).getFile().findResource("data", id.getNamespace(), id.getPath()))) {
            return JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8));
        }
    }
    private static JsonElement json(Resource resource) throws IOException {
        try (var reader = resource.openAsReader()) { return JsonParser.parseReader(reader); }
    }
    private static JsonElement child(JsonElement parent, JsonElement key) {
        return key.getAsJsonPrimitive().isNumber() ? parent.getAsJsonArray().get(key.getAsInt()) : parent.getAsJsonObject().get(key.getAsString());
    }
    private static JsonElement node(JsonElement document, List<JsonElement> path, int stop) {
        for (int i = 0; i < stop; i++) document = child(document, path.get(i));
        return document;
    }
    static void translate(JsonElement document, List<List<JsonElement>> paths, int offset) {
        for (var path : paths) {
            JsonObject parent = node(document, path, path.size() - 1).getAsJsonObject();
            String key = path.getLast().getAsString();
            int old = parent.get(key).getAsInt();
            if (key.equals("below_top")) {
                // Matches the successful Dev 5 trial's original noise-ceiling anchor resolution.
                parent.remove(key);
                var height = node(document, path, path.size() - 2).getAsJsonObject();
                int minimum = height.getAsJsonObject("min_inclusive").get("absolute").getAsInt();
                parent.addProperty("absolute", Math.max(minimum, 319 - old + offset));
            } else parent.addProperty(key, old + offset);
        }
    }
    static boolean preferUnderlyingNoise() {
        return GameplayConfig.SPEC.isLoaded() && GameplayConfig.PREFER_UNDERLYING_NOISE.get();
    }
    private Resource chooseNoise(Resource selected) throws IOException {
        // Reproduce the trial's omission of our redundant override, but only when
        // that exact bundled resource is currently winning. Leave external overrides alone.
        if (!selected.sourcePackId().equals("mod/skylands")) return selected;
        if (!json(selected).equals(original(NOISE))) return selected;
        List<Resource> stack = delegate.getResourceStack(NOISE);
        if (offset == 0) {
            if (!preferUnderlyingNoise()) return selected;
            // Do not change standalone generation merely on the assumption that
            // our old override is vanilla. Compare against the actual loaded
            // base-game resource; if no exact match, preserve the old override.
            boolean matchesVanilla = false;
            for (Resource candidate : stack) {
                if (candidate.sourcePackId().equals("vanilla")) {
                    matchesVanilla = json(candidate).equals(json(selected));
                    break;
                }
            }
            if (!matchesVanilla) return selected;
        }
        for (int i = stack.size() - 1; i >= 0; i--) {
            Resource candidate = stack.get(i);
            if (!candidate.sourcePackId().equals("mod/skylands")) {
                SkyLands.LOGGER.info("[SkyLands/Height] Using underlying Overworld noise from {} (offset={})", candidate.sourcePackId(), offset);
                return candidate;
            }
        }
        throw new IllegalStateException("Sky Lands could not locate the underlying Overworld noise settings");
    }
    private Resource transform(ResourceLocation id, Resource selected) {
        if (id.equals(VerticalProfiles.MARKER)) return profileMarker;
        if (!id.equals(NOISE) && (offset == 0 || (!id.equals(DIMENSION) && !MANIFEST.containsKey(id)))) return selected;
        return transformed.computeIfAbsent(id, ignored -> {
            try {
                if (id.equals(NOISE)) return chooseNoise(selected);
                var document = json(selected);
                if (!document.equals(original(id))) {
                    if (id.equals(DIMENSION)) return selected; // final Lithostitched hook extends only if needed
                    throw new IllegalStateException("A datapack changes a Sky Lands height-dependent registry entry: " + id + ". Use the original layout or adapt that datapack.");
                }
                if (id.equals(DIMENSION)) {
                    var obj = document.getAsJsonObject();
                    obj.addProperty("height", obj.get("height").getAsInt() + offset);
                    obj.addProperty("logical_height", obj.get("logical_height").getAsInt() + offset);
                } else translate(document, MANIFEST.get(id), offset);
                byte[] bytes = document.toString().getBytes(StandardCharsets.UTF_8);
                return new Resource(selected.source(), () -> new ByteArrayInputStream(bytes), selected::metadata);
            } catch (IOException e) { throw new IllegalStateException("Cannot translate Sky Lands registry resource " + id, e); }
        });
    }
    @Override public Set<String> getNamespaces() { return delegate.getNamespaces(); }
    @Override public Optional<Resource> getResource(ResourceLocation id) { return delegate.getResource(id).map(resource -> transform(id, resource)); }
    @Override public List<Resource> getResourceStack(ResourceLocation id) { return delegate.getResourceStack(id); }
    @Override public Map<ResourceLocation, Resource> listResources(String path, Predicate<ResourceLocation> filter) {
        var result = new LinkedHashMap<ResourceLocation, Resource>();
        delegate.listResources(path, filter).forEach((id, resource) -> result.put(id, transform(id, resource)));
        return result;
    }
    @Override public Map<ResourceLocation, List<Resource>> listResourceStacks(String path, Predicate<ResourceLocation> filter) { return delegate.listResourceStacks(path, filter); }
    @Override public Stream<PackResources> listPacks() { return delegate.listPacks(); }
}
