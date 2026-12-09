package com.pockyl.mekanismadvancedgenerators.client;

import mekanism.common.config.MekanismConfig;
import net.minecraft.SharedConstants;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.core.BlockPos;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.LevelEvent;
import org.jetbrains.annotations.Nullable;

import com.pockyl.mekanismadvancedgenerators.blockentity.SolarGeneratorBlockEntity;
import com.pockyl.mekanismadvancedgenerators.registry.ModSounds;

import java.util.Map;
import java.util.WeakHashMap;

/**
 * The hum of working solar generators, played by the client (see {@link SolarGeneratorBlockEntity#canPlaySound()} why
 * Mekanism's sound handling is not used). Respects Mekanism's machine sound settings and the muffling upgrade.
 */
final class SolarHumSounds {
    private static final double HEARING_DISTANCE_SQR = 8.0 * 8.0;
    private static final float VOLUME_EPSILON = 1.0E-4F;
    private static final Map<SolarGeneratorBlockEntity, Hum> HUMS = new WeakHashMap<>();

    private SolarHumSounds() {
    }

    static void register() {
        SolarGeneratorBlockEntity.setClientHandlers(SolarHumSounds::tick, SolarHumSounds::stop);
        NeoForge.EVENT_BUS.addListener(SolarHumSounds::onLevelUnload);
        NeoForge.EVENT_BUS.addListener(SolarHumSounds::onLoggingOut);
    }

    private static void tick(SolarGeneratorBlockEntity generator) {
        if (!MekanismConfig.client.enableMachineSounds.get() || !generator.getActive() || generator.isRemoved()) {
            stop(generator);
            return;
        }
        Hum hum = HUMS.computeIfAbsent(generator, key -> new Hum());
        if (--hum.cooldown > 0) {
            return;
        }
        hum.cooldown = SharedConstants.TICKS_PER_SECOND;
        Minecraft minecraft = Minecraft.getInstance();
        BlockPos pos = generator.getHumPosition();
        LocalPlayer player = minecraft.player;
        float volume = MekanismConfig.client.baseSoundVolume.get() * generator.getHumVolume();
        if (player == null || player.distanceToSqr(pos.getCenter()) >= HEARING_DISTANCE_SQR || volume <= 0.0F) {
            stopSound(minecraft, hum);
            return;
        }
        if (hum.sound != null && minecraft.getSoundManager().isActive(hum.sound)) {
            if (Math.abs(hum.volume - volume) < VOLUME_EPSILON) {
                return;
            }
            stopSound(minecraft, hum);
        }
        hum.volume = volume;
        hum.sound = new SimpleSoundInstance(ModSounds.SOLAR_GENERATOR.get().getLocation(), generator.getHumCategory(),
                volume, 1.0F, SoundInstance.createUnseededRandom(),
                true, 0, SoundInstance.Attenuation.LINEAR, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, false);
        minecraft.getSoundManager().play(hum.sound);
    }

    private static void stop(SolarGeneratorBlockEntity generator) {
        Hum hum = HUMS.remove(generator);
        if (hum != null) {
            stopSound(Minecraft.getInstance(), hum);
        }
    }

    private static void stopSound(Minecraft minecraft, Hum hum) {
        if (hum.sound != null) {
            minecraft.getSoundManager().stop(hum.sound);
            hum.sound = null;
            hum.volume = 0.0F;
        }
    }

    private static void onLevelUnload(LevelEvent.Unload event) {
        if (event.getLevel().isClientSide()) {
            clear();
        }
    }

    private static void onLoggingOut(ClientPlayerNetworkEvent.LoggingOut event) {
        clear();
    }

    private static void clear() {
        if (HUMS.isEmpty()) {
            return;
        }
        Minecraft minecraft = Minecraft.getInstance();
        for (Hum hum : HUMS.values()) {
            stopSound(minecraft, hum);
        }
        HUMS.clear();
    }

    private static final class Hum {
        @Nullable
        private SoundInstance sound;
        private int cooldown;
        private float volume;
    }
}
