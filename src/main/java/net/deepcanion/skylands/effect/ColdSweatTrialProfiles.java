package net.deepcanion.skylands.effect;

import java.util.HashSet;
import java.util.Set;

/** Pure config snapshot shared by datapack conditions and startup verification. */
record ColdSweatTrialProfiles(boolean enabled, boolean glaciated, boolean lavic,
                              boolean aridDay, boolean aridNight, boolean helmets) {
    static final ColdSweatTrialProfiles DISABLED = new ColdSweatTrialProfiles(false, false, false, false, false, false);

    static int itemBit(String itemId) {
        return switch (itemId) {
            case "frost_berries" -> 1;
            case "hot_radish" -> 2;
            case "warmth_potion" -> 4;
            case "cooling_potion" -> 8;
            case "frost_helmet" -> 16;
            case "flame_helmet" -> 32;
            default -> 0;
        };
    }

    static int itemMask(Set<String> entries) {
        int mask = 0;
        for (String id : new String[]{"frost_berries", "hot_radish", "warmth_potion", "cooling_potion"})
            if (entries.contains("item/food/" + id)) mask |= itemBit(id);
        for (String id : new String[]{"frost_helmet", "flame_helmet"})
            if (entries.contains("item/insulator/" + id)) mask |= itemBit(id);
        return mask;
    }

    boolean allows(String profile) {
        if (!enabled) return false;
        return switch (profile) {
            case "always" -> true;
            case "glaciated" -> glaciated;
            case "lavic" -> lavic;
            case "arid_both" -> aridDay && aridNight;
            case "arid_day" -> aridDay && !aridNight;
            case "arid_night" -> !aridDay && aridNight;
            case "arid_neither" -> !aridDay && !aridNight;
            case "helmet" -> helmets;
            default -> false;
        };
    }

    Set<String> expectedEntries() {
        if (!enabled) return Set.of();
        Set<String> entries = new HashSet<>(Set.of(
                "world/biome_temp/golden", "world/biome_temp/cherry", "world/biome_temp/swamp",
                "block/block_temp/crystalized_ice", "block/block_temp/molten_metal", "block/block_temp/temporary_fire",
                "block/block_temp/lunero", "block/block_temp/solero",
                "item/food/frost_berries", "item/food/hot_radish", "item/food/warmth_potion", "item/food/cooling_potion"));
        entries.add("world/biome_temp/arid_" + (aridDay ? (aridNight ? "both" : "day") : (aridNight ? "night" : "neither")));
        if (glaciated) entries.add("world/biome_temp/glaciated");
        if (lavic) entries.add("world/biome_temp/lavic");
        if (helmets) entries.addAll(Set.of("item/insulator/frost_helmet", "item/insulator/flame_helmet"));
        return Set.copyOf(entries);
    }
}
