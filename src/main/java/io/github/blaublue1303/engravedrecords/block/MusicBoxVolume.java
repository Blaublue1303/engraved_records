package io.github.blaublue1303.engravedrecords.block;

/**
 * Lautstaerke der Musikbox in Prozent: 10 bis 100, in 10er-Schritten, Standard 100.
 * Reine Logik ohne Minecraft-Klassen, damit sie im GameTest einfach zu pruefen ist.
 */
public final class MusicBoxVolume {
    public static final int MIN = 10;
    public static final int MAX = 100;
    public static final int STEP = 10;
    public static final int DEFAULT = 100;

    private MusicBoxVolume() {
    }

    /** Auf den naechsten 10er-Schritt runden und in 10..100 begrenzen. */
    public static int clamp(int percent) {
        int stepped = Math.round(percent / (float) STEP) * STEP;
        return Math.max(MIN, Math.min(MAX, stepped));
    }

    /** Naechster Schritt; hinter 100 faengt es wieder bei 10 an. */
    public static int next(int percent) {
        int current = clamp(percent);
        return current >= MAX ? MIN : current + STEP;
    }
}
