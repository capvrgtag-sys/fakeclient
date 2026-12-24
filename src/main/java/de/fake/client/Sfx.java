package de.fake.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.sounds.SoundEvents;

/** Kurzer, sauberer Klick-Ton fuer die Knoepfe. */
public class Sfx {
    public static void click(float pitch, float volume) {
        if (!Config.data.sound) return;
        try {
            Minecraft.getInstance().getSoundManager().play(
                    SimpleSoundInstance.forUI(SoundEvents.EXPERIENCE_ORB_PICKUP, pitch, volume));
        } catch (Exception ignored) {
        }
    }
}
