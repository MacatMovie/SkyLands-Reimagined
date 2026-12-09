package net.deepcanion.skylands.client;

import net.deepcanion.skylands.config.CloudConfig;
import net.deepcanion.skylands.glider.FreefallFlight;
import net.deepcanion.skylands.glider.GliderFlight;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.neoforged.neoforge.client.event.ViewportEvent;

/** Local, additive camera effects; never writes the user's FOV option. */
public final class FreefallCamera {
    private static LocalPlayer previousPlayer;
    private static net.minecraft.client.multiplayer.ClientLevel previousLevel;
    private static boolean wasActive;
    private static boolean ownsPerspective;
    private static double lastFov, currentFov;

    static boolean active(LocalPlayer player) {
        return player != null && player.getPersistentData().getBoolean(FreefallFlight.ACTIVE)
                && !player.getPersistentData().getBoolean(GliderFlight.ACTIVE)
                && player.isAlive() && !player.onGround() && !player.isSpectator()
                && !player.getAbilities().flying && !player.isPassenger() && !player.isInWaterOrBubble()
                && !player.isInLava() && !player.isFallFlying();
    }

    static void tick(Minecraft client) {
        LocalPlayer player = client.player;
        if (previousPlayer != player || previousLevel != client.level) {
            restore(client);
            previousPlayer = player;
            previousLevel = client.level;
            wasActive = false;
            lastFov = currentFov = 0;
        }
        if (player == null || client.isPaused()) return;
        boolean active = active(player);
        if (ownsPerspective && client.options.getCameraType() != CameraType.THIRD_PERSON_BACK)
            ownsPerspective = false; // manual override: don't fight F5 or another mod
        if (!active || !CloudConfig.FREEFALL_THIRD_PERSON.get()) restore(client);
        if (active && !wasActive && CloudConfig.FREEFALL_THIRD_PERSON.get()
                && client.options.getCameraType() == CameraType.FIRST_PERSON && client.screen == null) {
            client.options.setCameraType(CameraType.THIRD_PERSON_BACK);
            ownsPerspective = true;
        }
        wasActive = active;
        double target = 0;
        if (active && CloudConfig.FREEFALL_FOV.get()) {
            double speed = Math.max(0, -player.getDeltaMovement().y);
            double normal = CloudConfig.FREEFALL_FOV_DEGREES.get();
            double dive = CloudConfig.DIVING_FOV_DEGREES.get();
            if (speed <= FreefallFlight.NORMAL_SPEED)
                target = normal * Math.clamp(speed / FreefallFlight.NORMAL_SPEED, 0, 1);
            else target = normal + (dive - normal) * Math.clamp((speed - FreefallFlight.NORMAL_SPEED)
                    / (FreefallFlight.FAST_SPEED - FreefallFlight.NORMAL_SPEED), 0, 1);
        }
        if (!CloudConfig.FREEFALL_FOV.get()) {
            lastFov = currentFov = 0;
            return;
        }
        lastFov = currentFov;
        currentFov += (target - currentFov) * 0.33;
        if (Math.abs(currentFov - target) < 0.01) currentFov = target;
    }

    private static void restore(Minecraft client) {
        if (ownsPerspective && client.options.getCameraType() == CameraType.THIRD_PERSON_BACK)
            client.options.setCameraType(CameraType.FIRST_PERSON);
        ownsPerspective = false;
    }

    public static void fov(ViewportEvent.ComputeFov event) {
        Minecraft client = Minecraft.getInstance();
        if (!event.usedConfiguredFov() || client.player == null || event.getCamera().getEntity() != client.player
                || client.player.isScoping() || !CloudConfig.FREEFALL_FOV.get()) return;
        double t = Math.clamp(event.getPartialTick(), 0, 1);
        double extra = (lastFov + (currentFov - lastFov) * t) * client.options.fovEffectScale().get();
        if (Math.abs(extra) > 0.001) event.setFOV(Math.min(170, event.getFOV() + extra));
    }
    private FreefallCamera() { }
}
