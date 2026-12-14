package io.github.blaublue1303.engravedrecords.block;

import net.minecraft.network.chat.Component;
import net.minecraft.util.StringRepresentable;

/** Betriebsart der Musikbox. */
public enum MusicBoxMode implements StringRepresentable {
    /** Redstone-Signal an: einmal abspielen. Signal aus: stoppen. */
    REDSTONE_ONCE("redstone_once", false),
    /** Redstone-Signal an: in Schleife abspielen. Signal aus: stoppen. */
    REDSTONE_LOOP("redstone_loop", true),
    /** Spielt immer in Schleife, Redstone wird ignoriert. */
    ALWAYS("always", true);

    private final String name;
    private final boolean loop;

    MusicBoxMode(String name, boolean loop) {
        this.name = name;
        this.loop = loop;
    }

    public boolean loops() {
        return loop;
    }

    public boolean usesRedstone() {
        return this != ALWAYS;
    }

    public MusicBoxMode next() {
        return values()[(ordinal() + 1) % values().length];
    }

    public Component displayName() {
        return Component.translatable("engravedrecords.music_box.mode." + name);
    }

    @Override
    public String getSerializedName() {
        return name;
    }

    public static MusicBoxMode byName(String name) {
        for (MusicBoxMode m : values()) {
            if (m.name.equals(name)) {
                return m;
            }
        }
        return REDSTONE_ONCE;
    }
}
