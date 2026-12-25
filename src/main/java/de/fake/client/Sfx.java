package de.fake.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;

/** Leise, saubere Menue-Toene: glasige Chimes, immer zwei Schichten fuer einen weichen "Plop". */
public class Sfx {
    private static void play(SoundEvent event, float pitch, float volume) {
        try {
            Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(event, pitch, volume));
        } catch (Exception ignored) {
        }
    }

    private static boolean on() {
        return Config.data.sound;
    }

    /** Normaler Knopf: kurzes, weiches Plop. */
    public static void click() {
        if (!on()) return;
        play(SoundEvents.AMETHYST_BLOCK_CHIME, 2.0f, 0.20f);
        play(SoundEvents.EXPERIENCE_ORB_PICKUP, 2.0f, 0.10f);
    }

    /** Tab-Wechsel: etwas tiefer und ruhiger. */
    public static void tab() {
        if (!on()) return;
        play(SoundEvents.AMETHYST_BLOCK_CHIME, 1.5f, 0.24f);
        play(SoundEvents.EXPERIENCE_ORB_PICKUP, 1.7f, 0.08f);
    }

    /** Item oder Design gewaehlt: kleines, helles "Ding". */
    public static void select() {
        if (!on()) return;
        play(SoundEvents.EXPERIENCE_ORB_PICKUP, 1.3f, 0.26f);
        play(SoundEvents.AMETHYST_BLOCK_CHIME, 2.0f, 0.22f);
    }

    /** Schalter an: steigt nach oben. */
    public static void switchOn() {
        if (!on()) return;
        play(SoundEvents.AMETHYST_BLOCK_CHIME, 1.6f, 0.22f);
        play(SoundEvents.AMETHYST_BLOCK_CHIME, 2.0f, 0.18f);
    }

    /** Schalter aus: faellt nach unten. */
    public static void switchOff() {
        if (!on()) return;
        play(SoundEvents.AMETHYST_BLOCK_CHIME, 1.2f, 0.20f);
        play(SoundEvents.EXPERIENCE_ORB_PICKUP, 0.9f, 0.08f);
    }

    /** Dein Name steht im Chat: heller Doppelton, unabhaengig vom Menue-Sound. */
    public static void ping() {
        if (!Config.data.mentionPing) return;
        play(SoundEvents.AMETHYST_BLOCK_CHIME, 1.4f, 0.55f);
        play(SoundEvents.EXPERIENCE_ORB_PICKUP, 1.8f, 0.35f);
    }

    /** Menue geht auf oder Rolle klappt auf. */
    public static void open() {
        if (!on()) return;
        play(SoundEvents.AMETHYST_BLOCK_CHIME, 1.0f, 0.28f);
        play(SoundEvents.AMETHYST_BLOCK_CHIME, 1.5f, 0.16f);
    }
}
