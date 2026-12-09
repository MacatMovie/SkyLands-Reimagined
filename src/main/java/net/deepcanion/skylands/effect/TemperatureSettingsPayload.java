package net.deepcanion.skylands.effect;

import net.deepcanion.skylands.SkyLands;
import net.deepcanion.skylands.config.GameplayConfig;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/** Synchronizes server temperature rules so the client heat overlay matches gameplay. */
public record TemperatureSettingsPayload(boolean netherHot, boolean overworldCold,
                                         boolean glaciatedCold, boolean lavicHot,
                                         boolean aridDayHot, boolean aridNightCold,
                                         boolean externalHeat, boolean externalCold, boolean helmetsEnabled, boolean nativeColdSweat, int nativeItems)
        implements CustomPacketPayload {
    public static final String CLIENT_NETHER_HEAT = "skylands_nether_heat_enabled";
    public static final String CLIENT_OVERWORLD_COLD = "skylands_overworld_cold_enabled";
    public static final String CLIENT_GLACIATED_COLD = "skylands_glaciated_cold_enabled";
    public static final String CLIENT_LAVIC_HEAT = "skylands_lavic_heat_enabled";
    public static final String CLIENT_ARID_DAY_HEAT = "skylands_arid_day_heat_enabled";
    public static final String CLIENT_ARID_NIGHT_COLD = "skylands_arid_night_cold_enabled";
    public static final String CLIENT_EXTERNAL_HEAT = "skylands_external_heat_enabled";
    public static final String CLIENT_EXTERNAL_COLD = "skylands_external_cold_enabled";
    public static final String CLIENT_HELMETS_ENABLED = "skylands_temperature_helmets_enabled";

    public static final String CLIENT_NATIVE_COLD_SWEAT = "skylands_native_cold_sweat";
    public static final String CLIENT_NATIVE_ITEMS = "skylands_native_cold_sweat_items";

    public static final Type<TemperatureSettingsPayload> TYPE = new Type<>(SkyLands.id("temperature_settings"));
    public static final StreamCodec<RegistryFriendlyByteBuf, TemperatureSettingsPayload> CODEC = new StreamCodec<>() {
        public TemperatureSettingsPayload decode(RegistryFriendlyByteBuf buffer) {
            return new TemperatureSettingsPayload(buffer.readBoolean(), buffer.readBoolean(),
                    buffer.readBoolean(), buffer.readBoolean(), buffer.readBoolean(), buffer.readBoolean(),
                    buffer.readBoolean(), buffer.readBoolean(), buffer.readBoolean(), buffer.readBoolean(), buffer.readUnsignedByte());
        }
        public void encode(RegistryFriendlyByteBuf buffer, TemperatureSettingsPayload settings) {
            buffer.writeBoolean(settings.netherHot());
            buffer.writeBoolean(settings.overworldCold());
            buffer.writeBoolean(settings.glaciatedCold());
            buffer.writeBoolean(settings.lavicHot());
            buffer.writeBoolean(settings.aridDayHot());
            buffer.writeBoolean(settings.aridNightCold());
            buffer.writeBoolean(settings.externalHeat());
            buffer.writeBoolean(settings.externalCold());
            buffer.writeBoolean(settings.helmetsEnabled());
            buffer.writeBoolean(settings.nativeColdSweat());
            buffer.writeByte(settings.nativeItems());
        }
    };

    @Override public Type<TemperatureSettingsPayload> type() { return TYPE; }

    public static void register(RegisterPayloadHandlersEvent event) {
        // Protocol 6 requires the unified vertical-layout registry and matching build.
        event.registrar("6").playToClient(TYPE, CODEC, (payload, context) -> context.enqueueWork(() -> {
            var data = context.player().getPersistentData();
            data.putBoolean(CLIENT_NETHER_HEAT, payload.netherHot());
            data.putBoolean(CLIENT_OVERWORLD_COLD, payload.overworldCold());
            data.putBoolean(CLIENT_GLACIATED_COLD, payload.glaciatedCold());
            data.putBoolean(CLIENT_LAVIC_HEAT, payload.lavicHot());
            data.putBoolean(CLIENT_ARID_DAY_HEAT, payload.aridDayHot());
            data.putBoolean(CLIENT_ARID_NIGHT_COLD, payload.aridNightCold());
            data.putBoolean(CLIENT_EXTERNAL_HEAT, payload.externalHeat());
            data.putBoolean(CLIENT_EXTERNAL_COLD, payload.externalCold());
            data.putBoolean(CLIENT_HELMETS_ENABLED, payload.helmetsEnabled());
            data.putBoolean(CLIENT_NATIVE_COLD_SWEAT, payload.nativeColdSweat());
            data.putInt(CLIENT_NATIVE_ITEMS, payload.nativeItems());
        }));
    }

    private static void send(ServerPlayer player) {
        if (!GameplayConfig.SPEC.isLoaded()) return;
        boolean nether = GameplayConfig.NETHER_TOO_HOT.get();
        boolean overworld = GameplayConfig.OVERWORLD_COLD_FREEZING.get();
        boolean glaciated = GameplayConfig.GLACIATED_TOO_COLD.get();
        boolean lavic = GameplayConfig.LAVIC_TOO_HOT.get();
        boolean aridDay = GameplayConfig.ARID_DAY_TOO_HOT.get();
        boolean aridNight = GameplayConfig.ARID_NIGHT_TOO_COLD.get();
        boolean externalHeat = TemperatureCompatibility.externalHeat();
        boolean externalCold = TemperatureCompatibility.externalCold();
        boolean helmetsEnabled = GameplayConfig.TEMPERATURE_HELMETS_ENABLED.get();
        boolean nativeColdSweat = ColdSweatNativeTrial.active();
        int nativeItems = ColdSweatNativeTrial.nativeItems();
        var data = player.getPersistentData();
        data.putBoolean(CLIENT_NETHER_HEAT, nether);
        data.putBoolean(CLIENT_OVERWORLD_COLD, overworld);
        data.putBoolean(CLIENT_GLACIATED_COLD, glaciated);
        data.putBoolean(CLIENT_LAVIC_HEAT, lavic);
        data.putBoolean(CLIENT_ARID_DAY_HEAT, aridDay);
        data.putBoolean(CLIENT_ARID_NIGHT_COLD, aridNight);
        data.putBoolean(CLIENT_EXTERNAL_HEAT, externalHeat);
        data.putBoolean(CLIENT_EXTERNAL_COLD, externalCold);
        data.putBoolean(CLIENT_HELMETS_ENABLED, helmetsEnabled);
        data.putBoolean(CLIENT_NATIVE_COLD_SWEAT, nativeColdSweat);
        data.putInt(CLIENT_NATIVE_ITEMS, nativeItems);
        PacketDistributor.sendToPlayer(player, new TemperatureSettingsPayload(
                nether, overworld, glaciated, lavic, aridDay, aridNight,
                externalHeat, externalCold, helmetsEnabled, nativeColdSweat, nativeItems));
    }

    public static void login(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) send(player);
    }
    public static void respawn(PlayerEvent.PlayerRespawnEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) send(player);
    }
    public static void changedDimension(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) send(player);
    }
    /** Also catches live Common-config reloads, checking once every five seconds. */
    public static void syncIfChanged(ServerPlayer player) {
        if (player.tickCount % 100 != 0 || !GameplayConfig.SPEC.isLoaded()) return;
        var data = player.getPersistentData();
        if (!data.contains(CLIENT_NETHER_HEAT) || !data.contains(CLIENT_OVERWORLD_COLD)
                || !data.contains(CLIENT_GLACIATED_COLD) || !data.contains(CLIENT_LAVIC_HEAT)
                || !data.contains(CLIENT_ARID_DAY_HEAT) || !data.contains(CLIENT_ARID_NIGHT_COLD)
                || !data.contains(CLIENT_EXTERNAL_HEAT) || !data.contains(CLIENT_EXTERNAL_COLD)
                || !data.contains(CLIENT_HELMETS_ENABLED) || !data.contains(CLIENT_NATIVE_COLD_SWEAT)
                || data.getBoolean(CLIENT_NETHER_HEAT) != GameplayConfig.NETHER_TOO_HOT.get()
                || data.getBoolean(CLIENT_OVERWORLD_COLD) != GameplayConfig.OVERWORLD_COLD_FREEZING.get()
                || data.getBoolean(CLIENT_GLACIATED_COLD) != GameplayConfig.GLACIATED_TOO_COLD.get()
                || data.getBoolean(CLIENT_LAVIC_HEAT) != GameplayConfig.LAVIC_TOO_HOT.get()
                || data.getBoolean(CLIENT_ARID_DAY_HEAT) != GameplayConfig.ARID_DAY_TOO_HOT.get()
                || data.getBoolean(CLIENT_ARID_NIGHT_COLD) != GameplayConfig.ARID_NIGHT_TOO_COLD.get()
                || data.getBoolean(CLIENT_EXTERNAL_HEAT) != TemperatureCompatibility.externalHeat()
                || data.getBoolean(CLIENT_EXTERNAL_COLD) != TemperatureCompatibility.externalCold()
                || data.getBoolean(CLIENT_HELMETS_ENABLED) != GameplayConfig.TEMPERATURE_HELMETS_ENABLED.get()
                || data.getBoolean(CLIENT_NATIVE_COLD_SWEAT) != ColdSweatNativeTrial.active()
                || !data.contains(CLIENT_NATIVE_ITEMS)
                || data.getInt(CLIENT_NATIVE_ITEMS) != ColdSweatNativeTrial.nativeItems())
            send(player);
    }
}
