package io.github.blaublue1303.engravedrecords.block;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

import java.util.List;

/**
 * Ein Bereich der Themen-Musikbox: Rechteck in Weltkoordinaten (ganze Hoehe) mit Lautstaerke in Prozent.
 */
public record SoundZone(int minX, int minZ, int maxX, int maxZ, int volume) {
    public static final int MAX_ZONES = 16;
    /** Ueber so viele Bloecke wird es am Rand leiser. */
    public static final double FADE_BLOCKS = 6.0;

    public static final Codec<SoundZone> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.INT.fieldOf("min_x").forGetter(SoundZone::minX),
            Codec.INT.fieldOf("min_z").forGetter(SoundZone::minZ),
            Codec.INT.fieldOf("max_x").forGetter(SoundZone::maxX),
            Codec.INT.fieldOf("max_z").forGetter(SoundZone::maxZ),
            Codec.INT.fieldOf("volume").forGetter(SoundZone::volume)
    ).apply(i, SoundZone::new));

    public static final StreamCodec<FriendlyByteBuf, SoundZone> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, SoundZone::minX,
            ByteBufCodecs.VAR_INT, SoundZone::minZ,
            ByteBufCodecs.VAR_INT, SoundZone::maxX,
            ByteBufCodecs.VAR_INT, SoundZone::maxZ,
            ByteBufCodecs.VAR_INT, SoundZone::volume,
            SoundZone::new);

    public static final StreamCodec<FriendlyByteBuf, List<SoundZone>> LIST_STREAM_CODEC =
            STREAM_CODEC.apply(ByteBufCodecs.list(MAX_ZONES));

    /** Gleicher Bereich, aber mit sortierten Ecken und gueltiger Lautstaerke. */
    public SoundZone normalized() {
        return new SoundZone(Math.min(minX, maxX), Math.min(minZ, maxZ), Math.max(minX, maxX), Math.max(minZ, maxZ),
                Math.max(0, Math.min(100, volume)));
    }

    public SoundZone withVolume(int newVolume) {
        return new SoundZone(minX, minZ, maxX, maxZ, newVolume);
    }

    /** Lautstaerke (0..1) an einer Position, mit weichem Rand. */
    public double volumeAt(double x, double z) {
        double dx = Math.max(0, Math.max(minX - x, x - (maxX + 1)));
        double dz = Math.max(0, Math.max(minZ - z, z - (maxZ + 1)));
        double d = Math.sqrt(dx * dx + dz * dz);
        if (d >= FADE_BLOCKS) {
            return 0;
        }
        return volume / 100.0 * (1.0 - d / FADE_BLOCKS);
    }

    /** Lauteste Lautstaerke aller Bereiche an der Position ("Layering": der lauteste gewinnt). */
    public static double volumeAt(List<SoundZone> zones, double x, double z) {
        double best = 0;
        for (SoundZone zone : zones) {
            best = Math.max(best, zone.volumeAt(x, z));
        }
        return best;
    }
}
